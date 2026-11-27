package com.musicplayer.phptv.data

object SubtitleParser {
    private val TIMESTAMP_REGEX = Regex("""^(?:(\d{1,2}):)?(\d{1,2}):(\d{2})(?:[.,](\d{1,3}))?$""")
    private val SRT_ARROW_REGEX = Regex(
        """((?:\d{1,2}:)?\d{1,2}:\d{2}(?:[.,]\d{1,3})?)\s*-->\s*((?:\d{1,2}:)?\d{1,2}:\d{2}(?:[.,]\d{1,3})?)"""
    )
    private val LRC_TAG_REGEX = Regex("""\[(\d{1,2}:\d{2}(?:[.,]\d{1,3})?)]""")
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val ANY_BRACKET_TAG_REGEX = Regex("""\[[^\]]+]""")

    private fun parseTimestamp(raw: String): Double? {
        val clean = raw.trim().replace(',', '.')
        val match = TIMESTAMP_REGEX.matchEntire(clean) ?: return null
        val h = match.groupValues[1].toIntOrNull() ?: 0
        val m = match.groupValues[2].toIntOrNull() ?: return null
        val s = match.groupValues[3].toIntOrNull() ?: return null
        val msRaw = match.groupValues[4]
        val ms = if (msRaw.isNotEmpty()) msRaw.padEnd(3, '0').toIntOrNull() ?: 0 else 0
        return h * 3600.0 + m * 60.0 + s + (ms / 1000.0)
    }

    private fun cleanCueText(raw: String): String {
        return raw
            .replace(HTML_TAG_REGEX, "")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
            .trim()
    }

    fun parseSubtitle(
        rawText: String,
        chapterStartSec: Double = 0.0,
        nextChapterStartSec: Double? = null,
        applyChapterOffset: Boolean = true
    ): List<SubtitleCue> {
        val raw = rawText
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .trim()
        if (raw.isEmpty()) return emptyList()

        val chStart = chapterStartSec.coerceAtLeast(0.0)
        val chEnd = if (nextChapterStartSec != null && nextChapterStartSec > chStart) {
            nextChapterStartSec
        } else {
            chStart + 36000.0
        }

        // 1. Formato SRT / WebVTT ("-->")
        if (raw.contains("-->")) {
            val cues = mutableListOf<SubtitleCue>()
            val lines = raw.split("\n")
            var i = 0
            while (i < lines.size) {
                val ln = lines[i].trim()
                if (ln.contains("-->")) {
                    val m = SRT_ARROW_REGEX.find(ln)
                    if (m != null) {
                        val s = parseTimestamp(m.groupValues[1])
                        val e = parseTimestamp(m.groupValues[2])
                        val textLines = mutableListOf<String>()
                        i++
                        while (i < lines.size && lines[i].trim().isNotEmpty()) {
                            textLines.add(lines[i])
                            i++
                        }
                        val txt = cleanCueText(textLines.joinToString("\n"))
                        if (s != null && e != null && e > s && txt.isNotEmpty()) {
                            cues.add(SubtitleCue(s, e, txt))
                        }
                        continue
                    }
                }
                i++
            }
            if (cues.isNotEmpty()) {
                val sorted = cues.sortedBy { it.startSec }
                val needsOffset = applyChapterOffset && chStart > 5.0 && sorted.first().startSec < (chStart - 2.0)
                val offset = if (needsOffset) chStart else 0.0
                return sorted.map { SubtitleCue(it.startSec + offset, it.endSec + offset, it.text) }
            }
        }

        // 2. Formato LRC ([mm:ss.xx] Texto)
        val lrcEntries = mutableListOf<Pair<Double, String>>()
        for (line in raw.split("\n")) {
            val matches = LRC_TAG_REGEX.findAll(line).toList()
            if (matches.isEmpty()) continue
            val txt = cleanCueText(line.replace(ANY_BRACKET_TAG_REGEX, ""))
            if (txt.isEmpty()) continue
            for (m in matches) {
                val sec = parseTimestamp(m.groupValues[1])
                if (sec != null) lrcEntries.add(sec to txt)
            }
        }
        if (lrcEntries.isNotEmpty()) {
            lrcEntries.sortBy { it.first }
            val needsOffset = applyChapterOffset && chStart > 5.0 && lrcEntries.first().first < (chStart - 2.0)
            val offset = if (needsOffset) chStart else 0.0
            val out = mutableListOf<SubtitleCue>()
            for (k in lrcEntries.indices) {
                val st = lrcEntries[k].first + offset
                val rawEnd = if (k + 1 < lrcEntries.size) lrcEntries[k + 1].first + offset else st + 6.0
                val en = rawEnd.coerceIn(st + 1.5, st + 12.0)
                out.add(SubtitleCue(st, en, lrcEntries[k].second))
            }
            return out
        }

        // 3. Texto livre (nota / legenda durante o capítulo)
        val plain = cleanCueText(raw)
        if (plain.isEmpty()) return emptyList()
        return listOf(SubtitleCue(chStart, chEnd, plain))
    }

    fun buildChapterCues(chapters: List<VideoChapter>): List<SubtitleCue> {
        if (chapters.isEmpty()) return emptyList()
        val all = mutableListOf<SubtitleCue>()
        for (i in chapters.indices) {
            val ch = chapters[i]
            if (ch.subtitle.isBlank()) continue
            val nextStart = chapters.getOrNull(i + 1)?.timeSeconds
            all.addAll(parseSubtitle(ch.subtitle, ch.timeSeconds, nextStart, applyChapterOffset = true))
        }
        return all.sortedBy { it.startSec }
    }

    fun findActiveText(
        showCues: List<SubtitleCue>,
        chapterCues: List<SubtitleCue>,
        currentSec: Double
    ): String {
        val activeShow = showCues
            .filter { currentSec >= it.startSec - 0.1 && currentSec < it.endSec }
            .map { it.text }
        if (activeShow.isNotEmpty()) {
            return activeShow.joinToString("\n").trim()
        }
        val activeCh = chapterCues
            .filter { currentSec >= it.startSec - 0.1 && currentSec < it.endSec }
            .map { it.text }
        return activeCh.joinToString("\n").trim()
    }
}
