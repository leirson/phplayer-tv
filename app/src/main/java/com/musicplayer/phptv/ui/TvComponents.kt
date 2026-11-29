package com.musicplayer.phptv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest

@Composable
fun TvFocusableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusColor: Color = TvColors.Cyan,
    containerColor: Color = TvColors.Surface,
    cornerRadius: Dp = 14.dp,
    scaleOnFocus: Float = 1.04f,
    content: @Composable BoxScope.(Boolean) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) scaleOnFocus else 1f, label = "tvCardScale")

    Surface(
        modifier = modifier
            .scale(scale)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(cornerRadius),
        color = if (focused) TvColors.SurfaceElevated else containerColor,
        border = BorderStroke(
            width = if (focused) 2.5.dp else 1.dp,
            color = if (focused) focusColor else TvColors.CardBorder
        ),
        shadowElevation = if (focused) 14.dp else 2.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            content(focused)
        }
    }
}

@Composable
fun TvActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = TvColors.Cyan,
    active: Boolean = false,
    compact: Boolean = false
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "tvBtnScale")
    val bg = when {
        focused -> accent
        active -> accent.copy(alpha = 0.22f)
        else -> TvColors.SurfaceElevated
    }
    val fg = when {
        focused -> Color(0xFF050A14)
        active -> TvColors.TextPrimary
        else -> TvColors.TextPrimary
    }

    Surface(
        modifier = modifier
            .scale(scale)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(
            width = if (focused) 2.5.dp else 1.dp,
            color = if (focused) Color.White else if (active) accent.copy(alpha = 0.7f) else TvColors.CardBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 12.dp else 16.dp,
                vertical = if (compact) 8.dp else 11.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = fg,
                    modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                )
                if (label.isNotBlank()) Spacer(Modifier.width(7.dp))
            }
            if (label.isNotBlank()) {
                Text(
                    text = label,
                    color = fg,
                    fontSize = if (compact) 12.sp else 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TvCoverImage(
    url: String,
    contentDescription: String,
    fallbackIcon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Color = TvColors.Cyan
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.linearGradient(
                    listOf(TvColors.SurfaceElevated, accent.copy(alpha = 0.18f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = fallbackIcon,
            contentDescription = null,
            tint = accent.copy(alpha = 0.45f),
            modifier = Modifier.size(34.dp)
        )
        if (url.isNotBlank()) {
            val ctx = LocalContext.current
            val imageReq = remember(url) {
                ImageRequest.Builder(ctx)
                    .data(url)
                    .addHeader(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 13; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
                    )
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = imageReq,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun TvAlphabetBar(
    selectedLetter: String?,
    onSelectLetter: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val letters = remember { listOf("TODOS") + ('A'..'Z').map { it.toString() } + "#" }
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        items(letters) { letter ->
            val isSelected = (letter == "TODOS" && selectedLetter == null) || selectedLetter == letter
            TvActionButton(
                label = letter,
                onClick = { onSelectLetter(if (letter == "TODOS") null else letter) },
                accent = TvColors.Cyan,
                active = isSelected,
                compact = true
            )
        }
    }
}
