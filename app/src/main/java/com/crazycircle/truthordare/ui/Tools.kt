package com.crazycircle.truthordare.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crazycircle.truthordare.R
import com.crazycircle.truthordare.data.Stat
import com.crazycircle.truthordare.util.Sfx
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private val SpinEase = CubicBezierEasing(0.12f, 0.8f, 0.2f, 1f)

fun bottlePlayer(rotation: Float, n: Int): Int {
    if (n <= 0) return 0
    val a = ((rotation % 360f) + 360f) % 360f
    return ((a / (360f / n)).roundToInt()) % n
}

/**
 * The spinning bottle. Flick it or press Spin. It always stops on a fair player: during a game that is the
 * player picked for this turn (one turn each per round, never twice in a row).
 */
@Composable
fun BottleSpinner(state: AppState, players: List<String>, onStart: () -> Unit = {}, onLanded: (Int) -> Unit) {
    val p = pal()
    val s = state.session
    val n = players.size
    val rot = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var spinning by remember { mutableStateOf(false) }
    var picked by remember { mutableIntStateOf(-1) }
    var lastPicked by remember { mutableIntStateOf(-1) }
    val tracker = remember { VelocityTracker() }
    var dragStart by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(n) {
        snapshotFlow { bottlePlayer(rot.value, n) }.collect { if (spinning) state.fx.tick() }
    }

    fun spin(speed: Float, dir: Float) {
        if (spinning) return
        spinning = true
        picked = -1
        onStart()
        state.fx.play(Sfx.WHOOSH)
        // Aim for a fair player: never the one whose turn just was, never someone who already played this round.
        val fair = if (s != null) state.fairBottleIndex() else -1
        val target = if (fair in 0 until n) fair else {
            var t = (0 until n).random()
            if (n > 1 && t == lastPicked) t = (t + 1) % n
            t
        }
        scope.launch {
            val seg = 360f / n
            val now = ((rot.value % 360f) + 360f) % 360f
            val want = target * seg + (kotlin.random.Random.nextFloat() - 0.5f) * 0.6f * seg
            val spins = (2 + (speed / 1500f).toInt().coerceIn(0, 4)) * 360f
            val dest = if (dir >= 0) rot.value + spins + ((want - now + 720f) % 360f)
            else rot.value - spins - ((now - want + 720f) % 360f)
            rot.animateTo(dest, tween((2400 + speed * 0.3f).toInt().coerceAtMost(4600), easing = SpinEase))
            spinning = false
            picked = bottlePlayer(rot.value, n)
            lastPicked = picked
            state.fx.play(Sfx.DING)
            state.fx.buzz(40)
            delay(900) // let everyone see who it points at
            onLanded(picked)
        }
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.size(320.dp)) {
        Canvas(
            Modifier.fillMaxSize()
                .semantics { contentDescription = "bottle" }
                .pointerInput(n) {
                    detectDragGestures(
                        onDragStart = { tracker.resetTracking(); dragStart = it },
                        onDragEnd = {
                            val v = tracker.calculateVelocity()
                            val c = Offset(size.width / 2f, size.height / 2f)
                            val rel = dragStart - c
                            val cross = rel.x * v.y - rel.y * v.x
                            spin(sqrt(v.x * v.x + v.y * v.y), if (cross >= 0) 1f else -1f)
                        },
                    ) { change, _ ->
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                    }
                }
        ) {
            val c = center
            val rad = size.minDimension / 2f
            drawCircle(p.surface2, radius = rad * 0.72f, center = c)
            drawCircle(p.outline, radius = rad * 0.72f, center = c, style = Stroke(2.dp.toPx()))
            rotate(rot.value, c) {
                val L = rad * 1.05f
                val bodyW = L * 0.26f
                val neckW = L * 0.10f
                translate(c.x, c.y) {
                    // body, shoulder, neck, cap: bottle points up (towards 0 degrees)
                    drawRoundRect(Color(0xFF6FBF8E), Offset(-bodyW / 2, -L * 0.05f), Size(bodyW, L * 0.45f), CornerRadius(bodyW * 0.35f))
                    val shoulder = Path().apply {
                        moveTo(-bodyW / 2, 0f); lineTo(-neckW / 2, -L * 0.18f); lineTo(neckW / 2, -L * 0.18f); lineTo(bodyW / 2, 0f); close()
                    }
                    drawPath(shoulder, Color(0xFF6FBF8E))
                    drawRect(Color(0xFF5FAE7E), Offset(-neckW / 2, -L * 0.42f), Size(neckW, L * 0.25f))
                    drawRoundRect(p.coral, Offset(-neckW * 0.65f, -L * 0.47f), Size(neckW * 1.3f, L * 0.06f), CornerRadius(4f))
                    drawRect(p.butter, Offset(-bodyW / 2, L * 0.12f), Size(bodyW, L * 0.12f))
                    drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(-bodyW * 0.32f, L * 0.0f), Size(bodyW * 0.12f, L * 0.32f), CornerRadius(8f))
                }
            }
            drawCircle(p.coral, radius = 6.dp.toPx(), center = c)
        }
        players.forEachIndexed { i, name ->
            val a = Math.toRadians(i * 360.0 / n)
            val on = i == picked
            if (n <= 10) {
                val x = 160 + 138 * sin(a) - 46
                val y = 160 - 138 * cos(a) - 16
                Box(
                    Modifier.offset(x = x.dp, y = y.dp).width(92.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (on) p.coral else p.surface)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(name, color = if (on) Color.White else p.text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            } else {
                // many players: letter badges round the circle, the picked one in coral
                val d = if (n > 20) 24 else 30
                val x = 160 + 146 * sin(a) - d / 2.0
                val y = 160 - 146 * cos(a) - d / 2.0
                Box(Modifier.offset(x = x.dp, y = y.dp)) {
                    if (on) {
                        Box(Modifier.size(d.dp).clip(androidx.compose.foundation.shape.CircleShape).background(p.coral),
                            contentAlignment = Alignment.Center) {
                            Text(name.take(1).uppercase(), color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    } else Avatar(i, name, d)
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    PrimaryButton(stringResource(R.string.spin), Modifier.fillMaxWidth(), Ic.bottle) {
        spin((800..3000).random().toFloat(), 1f)
    }
    }
}

// ---------------- mystery box ----------------

// ---------------- player wheel ----------------
/** Which segment sits under the pointer at the top when the wheel is turned by [rotation] degrees. */
fun wheelPlayer(rotation: Float, n: Int): Int {
    if (n <= 0) return 0
    val a = (((-rotation) % 360f) + 360f) % 360f
    return ((a / (360f / n)).roundToInt()) % n
}

/**
 * A prize wheel with every player's name on a slice. Flick it or press Spin. Like the bottle, it always stops
 * on the fair player for this turn (one turn each per round, never twice in a row).
 */
@Composable
fun WheelSpinner(state: AppState, players: List<String>, onLanded: (Int) -> Unit) {
    val p = pal()
    val n = players.size.coerceAtLeast(1)
    val rot = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var spinning by remember { mutableStateOf(false) }
    var picked by remember { mutableIntStateOf(-1) }
    val tracker = remember { VelocityTracker() }
    val measurer = rememberTextMeasurer()
    val colours = p.tiles

    LaunchedEffect(n) {
        snapshotFlow { wheelPlayer(rot.value, n) }.collect { if (spinning) state.fx.tick() }
    }

    fun spin(speed: Float) {
        if (spinning) return
        spinning = true
        picked = -1
        state.fx.play(Sfx.WHOOSH)
        val fair = state.fairBottleIndex()
        val target = if (fair in 0 until n) fair else (0 until n).random()
        scope.launch {
            val seg = 360f / n
            val want = target * seg + (kotlin.random.Random.nextFloat() - 0.5f) * 0.6f * seg
            // final rotation r must satisfy (-r mod 360) == want
            val now = ((rot.value % 360f) + 360f) % 360f
            val goal = ((360f - want) % 360f + 360f) % 360f
            val spins = (3 + (speed / 1500f).toInt().coerceIn(0, 4)) * 360f
            val dest = rot.value + spins + ((goal - now + 720f) % 360f)
            rot.animateTo(dest, tween((2600 + speed * 0.3f).toInt().coerceAtMost(4800), easing = SpinEase))
            spinning = false
            picked = wheelPlayer(rot.value, n)
            state.fx.play(Sfx.DING)
            state.fx.buzz(40)
            delay(900)
            onLanded(picked)
        }
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(320.dp)) {
            Canvas(
                Modifier.fillMaxSize()
                    .semantics { contentDescription = "wheel" }
                    .pointerInput(n) {
                        detectDragGestures(
                            onDragStart = { tracker.resetTracking() },
                            onDragEnd = {
                                val v = tracker.calculateVelocity()
                                spin(sqrt(v.x * v.x + v.y * v.y))
                            },
                        ) { change, _ ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                        }
                    }
            ) {
                val c = center
                val rad = size.minDimension / 2f * 0.92f
                val seg = 360f / n
                rotate(rot.value, c) {
                    for (i in 0 until n) {
                        val col = colours[i % colours.size]
                        drawArc(
                            if (i == picked && !spinning) p.coral else col,
                            startAngle = -90f + i * seg - seg / 2f, sweepAngle = seg, useCenter = true,
                            topLeft = Offset(c.x - rad, c.y - rad), size = Size(rad * 2, rad * 2),
                        )
                        drawArc(
                            p.bg, startAngle = -90f + i * seg - seg / 2f, sweepAngle = seg, useCenter = true,
                            topLeft = Offset(c.x - rad, c.y - rad), size = Size(rad * 2, rad * 2), style = Stroke(2.dp.toPx()),
                        )
                        // name along the slice, reading outwards from the hub
                        val label = if (n > 12) players[i].take(2) else players[i].take(12)
                        val layout = measurer.measure(
                            label,
                            TextStyle(
                                color = if (i == picked && !spinning) Color.White else p.onTile,
                                fontSize = if (n > 12) 11.sp else if (n > 8) 12.sp else 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        rotate(i * seg, c) {
                            rotate(-90f, Offset(c.x, c.y - rad * 0.58f)) {
                                drawText(
                                    layout,
                                    topLeft = Offset(c.x - layout.size.width / 2f, c.y - rad * 0.58f - layout.size.height / 2f),
                                )
                            }
                        }
                    }
                }
                drawCircle(p.surface, radius = rad * 0.16f, center = c)
                drawCircle(p.outline, radius = rad * 0.16f, center = c, style = Stroke(2.dp.toPx()))
                // the pointer at the top
                val tip = Path().apply {
                    moveTo(c.x - 14.dp.toPx(), c.y - rad - 6.dp.toPx())
                    lineTo(c.x + 14.dp.toPx(), c.y - rad - 6.dp.toPx())
                    lineTo(c.x, c.y - rad + 16.dp.toPx())
                    close()
                }
                drawPath(tip, p.text)
            }
        }
        if (picked in players.indices && !spinning) {
            Spacer(Modifier.height(6.dp))
            Text(players[picked], color = p.text, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(10.dp))
        PrimaryButton(stringResource(R.string.spin), Modifier.fillMaxWidth(), Ic.wheel) { spin((800..3000).random().toFloat()) }
    }
}
