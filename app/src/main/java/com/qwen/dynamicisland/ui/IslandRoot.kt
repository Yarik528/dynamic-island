package com.qwen.dynamicisland.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qwen.dynamicisland.IslandBus
import com.qwen.dynamicisland.IslandController
import com.qwen.dynamicisland.IslandState
import com.qwen.dynamicisland.NotifInfo
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IslandRoot(controller: IslandController) {
    val state by controller.state.collectAsState()
    var dragTotal by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val corner = minOf(maxHeight / 2, 36.dp)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(corner))
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { dragTotal = 0f },
                        onVerticalDrag = { _, dy -> dragTotal += dy },
                        onDragEnd = { if (dragTotal < -50f) controller.collapse() },
                        onDragCancel = { dragTotal = 0f }
                    )
                }
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { controller.tap() },
                    onLongClick = { controller.longPress() }
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = state,
                transitionSpec = {
                    if (targetState is IslandState.Notif) {
                        (slideInVertically(tween(260)) { -it } + fadeIn(tween(260))) togetherWith
                            fadeOut(tween(120)) using SizeTransform(clip = false)
                    } else {
                        (fadeIn(tween(240)) + scaleIn(tween(240), initialScale = 0.9f)) togetherWith
                            fadeOut(tween(120)) using SizeTransform(clip = false)
                    }
                },
                contentAlignment = Alignment.Center,
                label = "island"
            ) { st ->
                when (st) {
                    IslandState.Idle -> IdleContent()
                    IslandState.Music -> MusicCompactContent()
                    is IslandState.Charging -> ChargingContent(st.level)
                    is IslandState.Notif -> NotifContent(st.info)
                    IslandState.TimerCompact -> TimerCompactContent(controller)
                    IslandState.Player -> PlayerContent(controller)
                    IslandState.Dashboard -> DashboardContent(controller)
                    IslandState.TimerDone -> TimerDoneContent()
                }
            }
        }
    }
}

@Composable
private fun IdleContent() {
    var time by remember { mutableStateOf(currentTime()) }
    LaunchedEffect(Unit) {
        while (true) {
            time = currentTime()
            delay(1000)
        }
    }
    val infinite = rememberInfiniteTransition(label = "idle")
    val glow by infinite.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(time, color = IslandColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Box(
            Modifier
                .size(7.dp)
                .graphicsLayer { alpha = glow }
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(IslandColors.Accent, IslandColors.Accent2)))
        )
    }
}

@Composable
private fun MusicCompactContent() {
    val media by IslandBus.media.collectAsState()
    val m = media ?: return
    Row(
        Modifier.fillMaxSize().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AlbumArt(m.art, 28.dp, 8.dp)
        Text(
            m.title,
            fontSize = 12.sp,
            color = IslandColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Waveform(Modifier.height(16.dp).width(24.dp), m.isPlaying, IslandColors.Accent2)
    }
}

@Composable
private fun ChargingContent(level: Int) {
    val infinite = rememberInfiniteTransition(label = "charge")
    val pulse by infinite.animateFloat(
        initialValue = 1f, targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulse"
    )
    val glow by infinite.animateFloat(
        initialValue = 0.25f, targetValue = 0.7f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "glow"
    )
    Row(
        Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(28.dp)
                    .graphicsLayer { alpha = glow }
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(IslandColors.Accent2, Color.Transparent)))
            )
            Icon(
                Icons.Filled.Bolt, null,
                tint = IslandColors.Accent2,
                modifier = Modifier.size(20.dp).graphicsLayer { scaleX = pulse; scaleY = pulse }
            )
        }
        Spacer(Modifier.width(8.dp))
        Text("Зарядка · $level%", color = IslandColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun NotifContent(info: NotifInfo) {
    Row(
        Modifier.fillMaxSize().padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(IslandColors.SurfaceLight),
            contentAlignment = Alignment.Center
        ) {
            if (info.icon != null) {
                Image(info.icon.asImageBitmap(), null, Modifier.size(18.dp))
            } else {
                Icon(Icons.Filled.Notifications, null, tint = IslandColors.Accent, modifier = Modifier.size(16.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(info.appName, fontSize = 9.sp, color = IslandColors.TextDim, maxLines = 1)
            Text(
                info.title.ifBlank { info.text },
                fontSize = 12.sp,
                color = IslandColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (info.text.isNotBlank() && info.title.isNotBlank()) {
                Text(info.text, fontSize = 10.sp, color = IslandColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun TimerCompactContent(controller: IslandController) {
    val timer by controller.timer.collectAsState()
    Row(
        Modifier.fillMaxSize().padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TimerRing(
            fraction = if (timer.totalMs > 0) timer.remainingMs.toFloat() / timer.totalMs else 0f,
            size = 22.dp
        )
        Text(formatMs(timer.remainingMs), fontSize = 13.sp, color = IslandColors.TextPrimary, fontWeight = FontWeight.SemiBold)
        if (!timer.running) {
            Icon(Icons.Filled.Pause, null, tint = IslandColors.TextDim, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun PlayerContent(controller: IslandController) {
    val media by IslandBus.media.collectAsState()
    val m = media ?: return
    val position by produceState(m.positionMs, m) {
        while (true) {
            value = m.livePosition()
            delay(500)
        }
    }
    Column(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AlbumArt(m.art, 50.dp, 12.dp)
            Column(Modifier.weight(1f)) {
                Text(m.title, fontSize = 14.sp, color = IslandColors.TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(m.artist, fontSize = 11.sp, color = IslandColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Waveform(Modifier.height(18.dp).width(24.dp), m.isPlaying, IslandColors.Accent)
        }
        if (m.durationMs > 0) {
            SeekBar(
                fraction = position.toFloat() / m.durationMs,
                enabled = m.canSeek,
                onSeek = { f -> controller.seekTo((f * m.durationMs).toLong()) }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatMs(position), fontSize = 9.sp, color = IslandColors.TextDim)
                Text(formatMs(m.durationMs), fontSize = 9.sp, color = IslandColors.TextDim)
            }
        } else {
            Spacer(Modifier.height(4.dp))
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { controller.previous() }) {
                Icon(Icons.Filled.SkipPrevious, null, tint = IslandColors.TextPrimary, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(14.dp))
            Box(
                Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(IslandColors.Accent, IslandColors.AccentDeep)))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { controller.playPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (m.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            IconButton(onClick = { controller.next() }) {
                Icon(Icons.Filled.SkipNext, null, tint = IslandColors.TextPrimary, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun DashboardContent(controller: IslandController) {
    val battery by IslandBus.battery.collectAsState()
    val timer by controller.timer.collectAsState()
    val media by IslandBus.media.collectAsState()
    val prefs = androidx.compose.ui.platform.LocalContext.current
    val timerEnabled = remember { com.qwen.dynamicisland.Prefs(prefs).timerEnabled }

    Column(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Островок",
                fontSize = 12.sp,
                color = IslandColors.TextDim,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Filled.Bolt, null,
                tint = if (battery.charging) IslandColors.Accent2 else IslandColors.TextDim,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text("${battery.level}%", fontSize = 12.sp, color = IslandColors.TextPrimary)
            Spacer(Modifier.width(10.dp))
            Icon(
                Icons.Filled.Close, null,
                tint = IslandColors.TextDim,
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { controller.collapse() }
            )
        }

        if (timerEnabled) {
            if (timer.active) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TimerRing(
                        fraction = timer.remainingMs.toFloat() / timer.totalMs.coerceAtLeast(1),
                        size = 32.dp
                    )
                    Column(Modifier.weight(1f)) {
                        Text(formatMs(timer.remainingMs), fontSize = 18.sp, color = IslandColors.TextPrimary, fontWeight = FontWeight.Bold)
                        Text(if (timer.running) "Таймер идёт" else "Пауза", fontSize = 10.sp, color = IslandColors.TextDim)
                    }
                    CircleButton(if (timer.running) Icons.Filled.Pause else Icons.Filled.PlayArrow) {
                        if (timer.running) controller.pauseTimer() else controller.resumeTimer()
                    }
                    CircleButton(Icons.Filled.Refresh) { controller.resetTimer() }
                }
            } else {
                Text("Таймер", fontSize = 11.sp, color = IslandColors.TextDim)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 5, 10, 25).forEach { minutes ->
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(IslandColors.SurfaceLight)
                                .clickable { controller.startTimer(minutes) }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text("$minutes мин", fontSize = 12.sp, color = IslandColors.TextPrimary)
                        }
                    }
                }
            }
        }

        val m = media
        if (m != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF16161E))
                    .clickable { controller.openPlayer() }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AlbumArt(m.art, 26.dp, 6.dp)
                Text(
                    m.title,
                    fontSize = 12.sp,
                    color = IslandColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (m.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    null,
                    tint = IslandColors.Accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            Text("Музыка появится здесь, когда что-то заиграет", fontSize = 10.sp, color = IslandColors.TextDim)
        }
    }
}

@Composable
private fun TimerDoneContent() {
    val infinite = rememberInfiniteTransition(label = "done")
    val pulse by infinite.animateFloat(
        initialValue = 1f, targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "pulse"
    )
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier
                .size(40.dp)
                .graphicsLayer { scaleX = pulse; scaleY = pulse }
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF1E5C43), Color(0xFF10281C)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Check, null, tint = IslandColors.Accent2, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text("Время вышло!", fontSize = 14.sp, color = IslandColors.TextPrimary, fontWeight = FontWeight.Bold)
        Text("Нажмите, чтобы закрыть", fontSize = 9.sp, color = IslandColors.TextDim)
    }
}

@Composable
private fun AlbumArt(bitmap: Bitmap?, size: Dp, corner: Dp) {
    if (bitmap != null) {
        Image(
            bitmap.asImageBitmap(), null,
            modifier = Modifier.size(size).clip(RoundedCornerShape(corner)),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            Modifier
                .size(size)
                .clip(RoundedCornerShape(corner))
                .background(Brush.linearGradient(listOf(IslandColors.AccentDeep, Color(0xFF2A2A45)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.MusicNote, null, tint = Color.White, modifier = Modifier.size(size * 0.55f))
        }
    }
}

@Composable
private fun Waveform(modifier: Modifier = Modifier, playing: Boolean, color: Color, bars: Int = 4) {
    val transition = rememberInfiniteTransition(label = "wave")
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(bars) { i ->
            val anim by transition.animateFloat(
                initialValue = 0.25f, targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    tween(340 + i * 110, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse
                ),
                label = "bar$i"
            )
            val frac = if (playing) anim else 0.25f
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight(frac)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun TimerRing(fraction: Float, size: Dp) {
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(260, easing = LinearEasing),
        label = "ring"
    )
    Canvas(Modifier.size(size)) {
        val stroke = 3.dp.toPx()
        val inset = stroke / 2
        val arcSize = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke)
        val topLeft = Offset(inset, inset)
        drawArc(
            color = IslandColors.Track,
            startAngle = -90f, sweepAngle = 360f, useCenter = false,
            topLeft = topLeft, size = arcSize,
            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = StrokeCap.Round)
        )
        drawArc(
            color = IslandColors.Accent2,
            startAngle = -90f, sweepAngle = 360f * animated, useCenter = false,
            topLeft = topLeft, size = arcSize,
            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun SeekBar(fraction: Float, enabled: Boolean, onSeek: (Float) -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    // Без этого обработчики жестов помнят длительность первого трека
    val seek by rememberUpdatedState(onSeek)
    val f = (drag ?: fraction).coerceIn(0f, 1f)
    val dragModifier = if (enabled) {
        Modifier
            .pointerInput(Unit) {
                detectTapGestures { off ->
                    seek(seekFraction(off.x, size.width, SeekThumbRadius.toPx()))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { off -> drag = seekFraction(off.x, size.width, SeekThumbRadius.toPx()) },
                    onDragEnd = { drag?.let(seek); drag = null },
                    onDragCancel = { drag = null },
                    onHorizontalDrag = { change, _ ->
                        drag = seekFraction(change.position.x, size.width, SeekThumbRadius.toPx())
                    }
                )
            }
    } else Modifier

    Canvas(Modifier.fillMaxWidth().height(16.dp).then(dragModifier)) {
        val y = size.height / 2f
        val radius = SeekThumbRadius.toPx()
        val line = 4.dp.toPx()
        val startX = radius
        val stopX = size.width - radius
        val x = startX + (stopX - startX) * f
        drawLine(IslandColors.Track, Offset(startX, y), Offset(stopX, y), strokeWidth = line, cap = StrokeCap.Round)
        drawLine(IslandColors.Accent, Offset(startX, y), Offset(x, y), strokeWidth = line, cap = StrokeCap.Round)
        drawCircle(Color.White, radius = radius, center = Offset(x, y))
    }
}

private val SeekThumbRadius = 6.dp

private fun seekFraction(x: Float, width: Int, radius: Float): Float =
    ((x - radius) / (width - 2 * radius)).coerceIn(0f, 1f)

@Composable
private fun CircleButton(icon: ImageVector, onClick: () -> Unit) {
    Box(
        Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(Color(0xFF23232E))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = IslandColors.TextPrimary, modifier = Modifier.size(16.dp))
    }
}

private fun currentTime(): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

private fun formatMs(ms: Long): String {
    val totalSec = ms / 1000
    val minutes = totalSec / 60
    val seconds = totalSec % 60
    return String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
}
