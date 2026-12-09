package com.tapbook.app.ui.sponsor

import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.tapbook.app.sponsor.SponsorActions
import com.tapbook.app.sponsor.SponsorConfig
import com.tapbook.app.sponsor.SponsorSlide
import com.tapbook.app.ui.theme.Gold
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SponsorCarousel(
    slides: List<SponsorSlide>,
    amharic: Boolean,
    modifier: Modifier = Modifier
) {
    val now = System.currentTimeMillis()
    val items = slides.filter { it.isLive(now) }
        .ifEmpty { SponsorConfig.defaults.filter { it.isLive(now) } }
    val pagerState = rememberPagerState(pageCount = { items.size.coerceAtLeast(1) })
    var paused by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(items.size, paused, pagerState.currentPage) {
        if (items.size < 2) return@LaunchedEffect
        while (true) {
            delay(SponsorConfig.AUTO_SLIDE_MS)
            if (!paused && !pagerState.isScrollInProgress) {
                val next = (pagerState.currentPage + 1) % items.size
                pagerState.animateScrollToPage(next, animationSpec = tween(420))
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(SponsorConfig.CAROUSEL_HEIGHT_DP.dp)
            .background(Color(0xFFF3F8FF))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        paused = event.changes.any { it.pressed }
                    }
                }
            }
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) { page ->
            val slide = items[page]
            SponsorCard(
                slide = slide,
                amharic = amharic,
                onClick = { SponsorActions.open(context, slide.actionUrl) }
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items.indices.forEach { index ->
                Box(
                    modifier = Modifier
                        .size(if (pagerState.currentPage == index) 7.dp else 5.dp)
                        .clip(CircleShape)
                        .background(
                            if (pagerState.currentPage == index) Color.White
                            else Color.White.copy(alpha = 0.45f)
                        )
                )
            }
        }
    }
}

@Composable
private fun SponsorCard(
    slide: SponsorSlide,
    amharic: Boolean,
    onClick: () -> Unit
) {
    val bg = parseHex(slide.bgColorHex)
    val onBg = if (bg.luminance() < 0.45f) Color.White else Color(0xFF0D47A1)
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SponsorPhotos(
                url1 = slide.imageUrl1,
                url2 = slide.imageUrl2,
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(if (slide.hasSecondImage) 0.40f else 0.30f)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = slide.title(amharic),
                    color = onBg,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = slide.subtitle(amharic),
                    color = onBg.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Gold)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = slide.ctaLabel.ifBlank { "Open" },
                    color = Color(0xFF083F2E),
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SponsorPhotos(url1: String, url2: String?, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(10.dp)),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        SponsorImage(url1, Modifier.weight(1f).fillMaxHeight())
        if (!url2.isNullOrBlank()) {
            SponsorImage(url2, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun SponsorImage(url: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    SubcomposeAsyncImage(
        model = ImageRequest.Builder(context)
            .data(url)
            .crossfade(true)
            .build(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp)),
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = Gold
                )
            }
        },
        error = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF1E88E5), Color(0xFF0B6E4F)))
                    )
            )
        }
    )
}

private fun parseHex(raw: String): Color {
    val hex = raw.trim().removePrefix("#")
    return runCatching {
        when (hex.length) {
            6, 8 -> Color(android.graphics.Color.parseColor("#$hex"))
            else -> Color(0xFF1E88E5)
        }
    }.getOrDefault(Color(0xFF1E88E5))
}
