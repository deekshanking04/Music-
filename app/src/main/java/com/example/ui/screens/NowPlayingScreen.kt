package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.DynamicColors
import com.example.domain.model.LyricLine
import com.example.domain.model.RepeatModeState
import com.example.domain.model.SleepTimerState
import com.example.domain.model.Song
import com.example.domain.model.formatDuration
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.sin

@Composable
fun NowPlayingScreen(
    song: Song,
    queue: List<Song>,
    currentIndex: Int,
    contextLabel: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: RepeatModeState,
    playbackSpeed: Float,
    lyrics: List<LyricLine>,
    dynamicColors: DynamicColors,
    sleepTimer: SleepTimerState,
    fftBands: List<Float>,
    onCollapse: () -> Unit,
    onMoreClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipToIndex: (Int) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onOpenSleepTimerSheet: () -> Unit,
    onOpenQueueSheet: () -> Unit,
    onRequestVisualizerPermission: () -> Unit
) {
    val accent = dynamicColors.primary ?: MaterialTheme.colorScheme.primary
    val accentSecondary = dynamicColors.secondary ?: MaterialTheme.colorScheme.secondary
    val bgTop = dynamicColors.backdropTop
    val bgBottom = dynamicColors.backdropBottom

    var showLyrics by remember { mutableStateOf(false) }
    var showVisualizer by remember { mutableStateOf(false) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragPositionMs by remember { mutableFloatStateOf(0f) }

    val favoriteScale by animateFloatAsState(
        targetValue = if (song.isFavorite) 1.18f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "fav_bounce"
    )

    val displayPosition = if (isDraggingSlider) dragPositionMs.toLong() else positionMs
    val safeDuration = durationMs.coerceAtLeast(1L)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(bgTop, Color(0xFF10131E), bgBottom)
                )
            )
            .pointerInput(Unit) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onDragEnd = {
                        if (totalDrag > 180f) onCollapse()
                        totalDrag = 0f
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount > 0) totalDrag += dragAmount
                    }
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier.testTag("np_collapse_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_collapse),
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "PLAYING FROM",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                    Text(
                        text = contextLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.testTag("np_more_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = Color.White
                    )
                }
            }

            // View toggle pills: Artwork / Lyrics / Spectrum
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                ModePill(
                    label = "Artwork",
                    selected = !showLyrics && !showVisualizer,
                    accent = accent,
                    onClick = { showLyrics = false; showVisualizer = false }
                )
                ModePill(
                    label = "Lyrics",
                    icon = Icons.Rounded.Lyrics,
                    selected = showLyrics,
                    accent = accent,
                    onClick = { showLyrics = true; showVisualizer = false }
                )
                ModePill(
                    label = "Spectrum",
                    icon = Icons.Rounded.GraphicEq,
                    selected = showVisualizer,
                    accent = accent,
                    onClick = {
                        showVisualizer = true
                        showLyrics = false
                        onRequestVisualizerPermission()
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Center Stage: Album Art Pager OR Synced Lyrics OR Spectrum Visualizer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = when {
                        showLyrics -> 1
                        showVisualizer -> 2
                        else -> 0
                    },
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "np_center_view"
                ) { mode ->
                    when (mode) {
                        1 -> SyncedLyricsView(
                            lyrics = lyrics,
                            currentPositionMs = positionMs,
                            accent = accent,
                            onSeekTo = onSeekTo
                        )
                        2 -> AudioSpectrumVisualizer(
                            fftBands = fftBands,
                            isPlaying = isPlaying,
                            accent = accent,
                            accentSecondary = accentSecondary
                        )
                        else -> SwipeableArtworkPager(
                            queue = queue.ifEmpty { listOf(song) },
                            currentIndex = currentIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
                            accent = accent,
                            onPageSelected = onSkipToIndex
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Track Info + Favorite Bounce Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${song.artist} — ${song.album}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("np_favorite_button")
                ) {
                    Icon(
                        imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = if (song.isFavorite) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.8f),
                        modifier = Modifier
                            .size(28.dp)
                            .scale(favoriteScale)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Glowing Seekbar
            Column(modifier = Modifier.fillMaxWidth()) {
                Slider(
                    value = displayPosition.toFloat().coerceIn(0f, safeDuration.toFloat()),
                    onValueChange = {
                        isDraggingSlider = true
                        dragPositionMs = it
                    },
                    onValueChangeFinished = {
                        onSeekTo(dragPositionMs.toLong())
                        isDraggingSlider = false
                    },
                    valueRange = 0f..safeDuration.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.18f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("np_seekbar")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDuration(displayPosition),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Text(
                        text = formatDuration(durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier.testTag("np_shuffle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.cd_shuffle),
                        tint = if (shuffleEnabled) accent else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier.testTag("np_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_track),
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Surface(
                    modifier = Modifier
                        .size(72.dp)
                        .shadow(16.dp, CircleShape, ambientColor = accent, spotColor = accent)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("np_play_pause_button"),
                    shape = CircleShape,
                    color = Color.Transparent
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(listOf(accent, accentSecondary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = Color(0xFF061018),
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.testTag("np_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier.testTag("np_repeat_button")
                ) {
                    Icon(
                        imageVector = if (repeatMode == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = stringResource(R.string.cd_repeat),
                        tint = if (repeatMode != RepeatModeState.OFF) accent else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Bottom utility row: Equalizer, Speed, Sleep Timer, Queue
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                UtilityAction(
                    icon = Icons.Rounded.Equalizer,
                    label = "EQ",
                    active = false,
                    accent = accent,
                    onClick = onOpenEqualizer
                )
                UtilityAction(
                    icon = Icons.Rounded.Speed,
                    label = "%.2fx".format(playbackSpeed).trimEnd('0').trimEnd('.') + "x",
                    active = kotlin.math.abs(playbackSpeed - 1f) > 0.02f,
                    accent = accent,
                    onClick = onOpenSpeedSheet
                )
                UtilityAction(
                    icon = Icons.Rounded.Timer,
                    label = when {
                        !sleepTimer.isActive -> "Timer"
                        sleepTimer.endOfTrack -> "End"
                        else -> formatDuration(sleepTimer.remainingMs)
                    },
                    active = sleepTimer.isActive,
                    accent = accent,
                    onClick = onOpenSleepTimerSheet
                )
                UtilityAction(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = "Queue",
                    active = false,
                    accent = accent,
                    onClick = onOpenQueueSheet
                )
            }
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) accent else Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) accent else Color.White.copy(alpha = 0.72f)
            )
        }
    }
}

@Composable
private fun UtilityAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accent else Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) accent else Color.White.copy(alpha = 0.65f)
        )
    }
}

@Composable
private fun SwipeableArtworkPager(
    queue: List<Song>,
    currentIndex: Int,
    accent: Color,
    onPageSelected: (Int) -> Unit
) {
    val pagerState = rememberPagerState(
        initialPage = currentIndex.coerceIn(0, queue.lastIndex),
        pageCount = { queue.size }
    )

    LaunchedEffect(currentIndex) {
        if (currentIndex in queue.indices && pagerState.currentPage != currentIndex) {
            pagerState.animateScrollToPage(currentIndex)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                if (settled != currentIndex && settled in queue.indices) {
                    onPageSelected(settled)
                }
            }
    }

    HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(horizontal = 14.dp),
        pageSpacing = 18.dp,
        modifier = Modifier.fillMaxWidth()
    ) { page ->
        val track = queue[page]
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            com.example.ui.components.AlbumArtwork(
                artUri = track.albumArtUri,
                contentDescription = track.title,
                cornerRadius = 28.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .shadow(
                        elevation = 24.dp,
                        shape = RoundedCornerShape(28.dp),
                        ambientColor = accent,
                        spotColor = accent.copy(alpha = 0.6f)
                    )
            )
        }
    }
}

@Composable
private fun SyncedLyricsView(
    lyrics: List<LyricLine>,
    currentPositionMs: Long,
    accent: Color,
    onSeekTo: (Long) -> Unit
) {
    if (lyrics.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Lyrics,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.no_lyrics_found),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.no_lyrics_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.65f),
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val activeIndex = remember(lyrics, currentPositionMs) {
        lyrics.indexOfLast { it.timestampMs <= currentPositionMs }.coerceAtLeast(0)
    }
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        contentPadding = PaddingValues(vertical = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        itemsIndexed(lyrics) { idx, line ->
            val isActive = idx == activeIndex
            Text(
                text = line.text,
                style = if (isActive) {
                    MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                } else {
                    MaterialTheme.typography.titleMedium
                },
                color = if (isActive) accent else Color.White.copy(alpha = 0.48f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSeekTo(line.timestampMs) }
                    .padding(vertical = 4.dp, horizontal = 8.dp)
            )
        }
    }
}

@Composable
private fun AudioSpectrumVisualizer(
    fftBands: List<Float>,
    isPlaying: Boolean,
    accent: Color,
    accentSecondary: Color
) {
    val transition = rememberInfiniteTransition(label = "spectrum_phase")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val hasRealFft = fftBands.any { it > 0.02f }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(28.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val barCount = 28
            val spacing = 6.dp.toPx()
            val barWidth = (size.width - spacing * (barCount - 1)) / barCount
            val midY = size.height * 0.5f

            for (i in 0 until barCount) {
                val normalized = if (hasRealFft) {
                    fftBands.getOrElse(i % fftBands.size) { 0.1f }
                } else if (isPlaying) {
                    (0.28f + 0.52f * kotlin.math.abs(sin(phase + i * 0.38f))).toFloat()
                } else {
                    0.08f
                }
                val barHeight = (normalized.coerceIn(0.06f, 1f)) * (size.height * 0.78f)
                val x = i * (barWidth + spacing)
                val y = midY - barHeight / 2f

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(accent, accentSecondary),
                        startY = y,
                        endY = y + barHeight
                    ),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}
