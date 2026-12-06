package com.musicplayer.phptv.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

object TvAppUpdater {

    private const val GITHUB_RAW_BASE = "https://raw.githubusercontent.com/leirson/phplayer/main"
    private const val GITHUB_REPO_URL = "https://github.com/leirson/phplayer"
    private const val APK_FILENAME = "phplayertv.apk"
    private const val MIN_VALID_APK_BYTES = 100 * 1024L

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun getCurrentVersion(context: Context): String {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName?.trim()?.ifBlank { "2.0.5" } ?: "2.0.5"
        } catch (_: Exception) {
            "2.0.5"
        }
    }

    fun compareVersions(v1: String, v2: String): Int {
        val p1 = v1.trim().removePrefix("v").removePrefix("V").split(".").map {
            it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0
        }
        val p2 = v2.trim().removePrefix("v").removePrefix("V").split(".").map {
            it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0
        }
        val maxLen = maxOf(p1.size, p2.size)
        for (i in 0 until maxLen) {
            val a = p1.getOrElse(i) { 0 }
            val b = p2.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return 0
    }

    suspend fun checkForUpdate(context: Context, serverUrl: String): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        val currentVersion = getCurrentVersion(context)
        val ts = System.currentTimeMillis()
        val downloadUrls = buildDownloadUrls(serverUrl)

        var latestVersion = ""
        var changelogNotes = ""

        // 1. Verificar diretamente no GitHub (repositório oficial fixado)
        val gradleRaw = fetchText("$GITHUB_RAW_BASE/android-tv/app/build.gradle.kts?t=$ts")
        if (gradleRaw != null) {
            val m = Regex("""versionName\s*=\s*["']([0-9]+(?:\.[0-9]+)*)["']""").find(gradleRaw)
            val parsed = m?.groupValues?.getOrNull(1).orEmpty()
            if (parsed.isNotBlank()) latestVersion = parsed
        }

        val versionPhpRaw = fetchText("$GITHUB_RAW_BASE/version.php?t=$ts")
        if (versionPhpRaw != null) {
            val m = Regex("""PHPLAYER_VERSION['"]\s*,\s*['"]([0-9]+(?:\.[0-9]+)*)['"]""").find(versionPhpRaw)
            val parsed = m?.groupValues?.getOrNull(1).orEmpty()
            if (parsed.isNotBlank() && (latestVersion.isBlank() || compareVersions(parsed, latestVersion) > 0)) {
                latestVersion = parsed
            }
        }

        if (latestVersion.isNotBlank()) {
            val changelogRaw = fetchText("$GITHUB_RAW_BASE/changelog.php?t=$ts")
            if (changelogRaw != null) {
                changelogNotes = extractFirstChangelogSummary(changelogRaw)
            }
        } else {
            // 2. Fallback via servidor PHP local (api.php?route=check_app_update&platform=android_tv)
            val cleanBase = serverUrl.trim().trimEnd('/')
            if (cleanBase.startsWith("http://") || cleanBase.startsWith("https://")) {
                val apiJson = fetchText("$cleanBase/api.php?route=check_app_update&platform=android_tv&current=$currentVersion&t=$ts")
                if (apiJson != null) {
                    runCatching {
                        val obj = JSONObject(apiJson)
                        if (obj.optBoolean("ok", false)) {
                            latestVersion = obj.optString("latest_version", "").trim()
                            changelogNotes = obj.optString("changelog", "").trim()
                        }
                    }
                }
            }
        }

        if (latestVersion.isBlank()) {
            return@withContext Result.failure(
                Exception("Não foi possível consultar a versão no GitHub. Verifique a conexão com a internet.")
            )
        }

        val hasUpdate = compareVersions(latestVersion, currentVersion) > 0
        Result.success(
            AppUpdateInfo(
                currentVersion = currentVersion,
                latestVersion = latestVersion,
                hasUpdate = hasUpdate,
                downloadUrl = downloadUrls.first(),
                fallbackUrls = downloadUrls,
                changelog = changelogNotes,
                repoUrl = "$GITHUB_REPO_URL/$APK_FILENAME"
            )
        )
    }

    suspend fun downloadApk(
        context: Context,
        urls: List<String>,
        onProgress: (percent: Int, status: String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, APK_FILENAME)
        val tempFile = File(updatesDir, "$APK_FILENAME.part")
        var lastError = "Falha ao baixar $APK_FILENAME."

        for ((index, url) in urls.withIndex()) {
            if (!isAllowedDownloadUrl(url)) continue
            try {
                onProgress(0, if (index == 0) "Conectando ao GitHub..." else "Tentando servidor alternativo (${index + 1})...")
                val req = Request.Builder()
                    .url(if (url.contains("?")) "$url&t=${System.currentTimeMillis()}" else "$url?t=${System.currentTimeMillis()}")
                    .header("User-Agent", "PHPlayerTV-Updater/2.0.5")
                    .header("Cache-Control", "no-cache")
                    .header("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastError = "HTTP ${resp.code} ao baixar de ${Uri.parse(url).host ?: "origem"}"
                        return@use
                    }
                    val body = resp.body ?: run {
                        lastError = "Resposta vazia ao baixar atualização."
                        return@use
                    }

                    val totalBytes = body.contentLength()
                    var downloaded = 0L
                    var lastReportedPct = -1

                    if (tempFile.exists()) tempFile.delete()
                    FileOutputStream(tempFile).use { fos ->
                        body.byteStream().use { input ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                fos.write(buf, 0, read)
                                downloaded += read
                                val pct = if (totalBytes > 0L) {
                                    ((downloaded * 100L) / totalBytes).toInt().coerceIn(1, 99)
                                } else {
                                    ((downloaded / (128 * 1024L)).toInt() % 90).coerceIn(5, 95)
                                }
                                if (pct != lastReportedPct) {
                                    lastReportedPct = pct
                                    val mb = String.format("%.1f MB", downloaded / (1024.0 * 1024.0))
                                    val label = if (totalBytes > 0L) {
                                        val totalMb = String.format("%.1f MB", totalBytes / (1024.0 * 1024.0))
                                        "Baixando $APK_FILENAME ($mb / $totalMb)..."
                                    } else {
                                        "Baixando $APK_FILENAME ($mb)..."
                                    }
                                    onProgress(pct, label)
                                }
                            }
                            fos.flush()
                        }
                    }

                    // Validação básica de integridade (assinatura ZIP/APK PK\x03\x04 e tamanho mínimo)
                    if (isValidApkFile(tempFile)) {
                        if (targetFile.exists()) targetFile.delete()
                        tempFile.renameTo(targetFile)
                        onProgress(100, "Download concluído! Abrindo instalador...")
                        return@withContext Result.success(targetFile)
                    } else {
                        tempFile.delete()
                        lastError = "Arquivo recebido de ${Uri.parse(url).host ?: "GitHub"} não é um APK válido."
                    }
                }
            } catch (e: Exception) {
                if (tempFile.exists()) tempFile.delete()
                lastError = e.message ?: "Erro de rede ao baixar atualização."
            }
        }

        Result.failure(Exception(lastError))
    }

    fun launchApkInstall(context: Context, apkFile: File): Result<String> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                val settingsIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(settingsIntent)
                return Result.success("Autorize \"Instalar apps desconhecidos\" para o PHPlayer TV e clique em Atualizar Agora novamente.")
            }

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            Result.success("Instalador aberto. Confirme a atualização na tela da TV.")
        } catch (e: Exception) {
            Result.failure(Exception("Não foi possível iniciar a instalação: ${e.message ?: "erro desconhecido"}"))
        }
    }

    private fun buildDownloadUrls(serverUrl: String): List<String> {
        val urls = mutableListOf(
            "$GITHUB_RAW_BASE/$APK_FILENAME",
            "$GITHUB_REPO_URL/raw/main/$APK_FILENAME",
            "$GITHUB_REPO_URL/releases/latest/download/$APK_FILENAME"
        )
        val cleanBase = serverUrl.trim().trimEnd('/')
        if (cleanBase.startsWith("http://") || cleanBase.startsWith("https://")) {
            urls.add("$cleanBase/$APK_FILENAME")
        }
        return urls.distinct()
    }

    private fun isAllowedDownloadUrl(url: String): Boolean {
        val clean = url.substringBefore("?")
        return clean.startsWith("https://raw.githubusercontent.com/leirson/phplayer/") ||
            clean.startsWith("https://github.com/leirson/phplayer/") ||
            clean.endsWith("/$APK_FILENAME")
    }

    private fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || file.length() < MIN_VALID_APK_BYTES) return false
        return try {
            val header = ByteArray(4)
            file.inputStream().use { it.read(header) }
            header[0] == 0x50.toByte() &&
                header[1] == 0x4B.toByte() &&
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()
        } catch (_: Exception) {
            false
        }
    }

    private fun fetchText(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "PHPlayerTV-Updater/2.0.5")
                .header("Cache-Control", "no-cache")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.string()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractFirstChangelogSummary(phpSource: String): String {
        val m = Regex("""-\s*\*\*([^*]+)\*\*""").find(phpSource)
        return m?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }
}
