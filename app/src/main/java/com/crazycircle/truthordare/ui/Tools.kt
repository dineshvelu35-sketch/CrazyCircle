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

@Composable
fun ToolScreen(state: AppState) {
    val title = when (state.tool) {
        Tool.WHEEL -> R.string.tool_wheel
        Tool.BOTTLE -> R.string.tool_bottle
        Tool.BOX -> R.string.tool_box
        Tool.RAPID -> R.string.rapid_chip
        Tool.WILD -> R.string.tool_wild
        else -> R.string.tool_mini
    }
    val back = {
        if (state.session == null) state.looseCard = null
        state.tool = Tool.NONE
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        val s = state.session
        TopBar(
            stringResource(title),
            subtitle = s?.let { stringResource(R.string.your_turn, it.currentPlayer) },
            onBack = back,
        )
        Column(Modifier.padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            when (state.tool) {
                Tool.WHEEL -> WheelTool(state)
                Tool.BOTTLE -> BottleTool(state)
                Tool.BOX -> BoxTool(state)
                Tool.RAPID -> RapidTool(state)
                Tool.WILD -> SimpleDrawTool(state, "wild", R.string.wild_hint, R.string.draw_card)
                else -> SimpleDrawTool(state, "mini", R.string.mini_hint, R.string.draw_card)
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

/** The card a tool produced, with Skip and Completed. Works inside a game or on its own. */
@Composable
fun ResultArea(state: AppState) {
    val s = state.session
    val card = s?.card ?: state.looseCard ?: return
    val revealed = s?.revealed ?: true
    Spacer(Modifier.height(18.dp))
    ChallengeCard(state, card, revealed = revealed, onReveal = { state.reveal() })
    if (revealed) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton(stringResource(R.string.skip), Modifier.weight(1f), Ic.skip) {
                if (s != null) state.skip() else state.completeLoose(false)
            }
            PrimaryButton(stringResource(R.string.completed), Modifier.weight(1f), Ic.check) {
                if (s != null) state.complete() else state.completeLoose(true)
            }
        }
    }
}

// ---------------- wheel ----------------
private val WHEEL_KINDS = listOf("truth", "dare", "funny", "mini", "wild", "any")
private val WHEEL_LABELS = listOf(
    R.string.type_truth, R.string.type_dare, R.string.type_funny, R.string.type_mini, R.string.type_wild, R.string.mystery_chip,
)

fun wheelSegment(rotation: Float): Int {
    val a = ((360f - (rotation % 360f)) % 360f + 360f) % 360f
    return (a / 60f).toInt().coerceIn(0, 5)
}

@Composable
fun WheelTool(state: AppState) {
    val p = pal()
    val rot = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var spinning by remember { mutableStateOf(false) }
    var drag by remember { mutableStateOf(0f) }
    val measurer = rememberTextMeasurer()
    val labels = WHEEL_LABELS.map { stringResource(it) }
    val colors = listOf(p.truth, p.dare, p.butter, p.mint, p.pink, p.orchid)

    LaunchedEffect(Unit) {
        snapshotFlow { wheelSegment(rot.value) }.collect { if (spinning) state.fx.tick() }
    }

    fun spin(power: Float) {
        if (spinning) return
        spinning = true
        state.fx.play(Sfx.WHOOSH)
        scope.launch {
            val extra = 1080f + power.coerceIn(0f, 1400f) + (0..359).random()
            rot.animateTo(rot.value + extra, tween(3400, easing = SpinEase))
            spinning = false
            state.bump(Stat.WHEEL)
            state.checkAchievements()
            state.draw(WHEEL_KINDS[wheelSegment(rot.value)])
        }
    }

    Text(stringResource(R.string.wheel_hint), color = p.muted, style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(12.dp))
    Box(contentAlignment = Alignment.TopCenter) {
        Canvas(
            Modifier.size(300.dp)
                .semantics { contentDescription = "wheel" }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { drag = 0f },
                        onDragEnd = { spin(drag) },
                    ) { change, amount ->
                        change.consume()
                        drag += abs(amount.x) + abs(amount.y)
                    }
                }
        ) {
            val r = size.minDimension / 2f
            val c = center
            rotate(rot.value, c) {
                for (i in 0 until 6) {
                    drawArc(colors[i], -90f + i * 60f, 60f, true, topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2))
                    drawArc(p.surface, -90f + i * 60f, 60f, true, topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2),
                        style = Stroke(3.dp.toPx()))
                    val mid = Math.toRadians((-90.0 + i * 60.0 + 30.0))
                    val tx = c.x + (r * 0.62f) * cos(mid).toFloat()
                    val ty = c.y + (r * 0.62f) * sin(mid).toFloat()
                    val layout = measurer.measure(
                        labels[i],
                        TextStyle(color = p.onTile, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = Body, textAlign = TextAlign.Center),
                        constraints = androidx.compose.ui.unit.Constraints(maxWidth = (r * 0.62f).toInt()),
                    )
                    rotate((-90f + i * 60f + 30f) + 90f, Offset(tx, ty)) {
                        drawText(layout, topLeft = Offset(tx - layout.size.width / 2f, ty - layout.size.height / 2f))
                    }
                }
            }
            drawCircle(p.surface, radius = r * 0.16f, center = c)
            drawCircle(p.coral, radius = r * 0.08f, center = c)
        }
        // pointer
        Canvas(Modifier.size(30.dp).offset(y = (-6).dp)) {
            val path = Path().apply {
                moveTo(size.width / 2f, size.height); lineTo(0f, 0f); lineTo(size.width, 0f); close()
            }
            drawPath(path, p.coral)
        }
    }
    Spacer(Modifier.height(14.dp))
    PrimaryButton(stringResource(R.string.spin), Modifier.fillMaxWidth(), Ic.wheel) { spin((200..900).random().toFloat()) }
    ResultArea(state)
}

// ---------------- bottle ----------------
fun bottlePlayer(rotation: Float, n: Int): Int {
    if (n <= 0) return 0
    val a = ((rotation % 360f) + 360f) % 360f
    return ((a / (360f / n)).roundToInt()) % n
}

@Composable
fun BottleTool(state: AppState) {
    val p = pal()
    val s = state.session
    val fallback = (1..4).map { stringResource(R.string.player_default, it) }
    val players = s?.players?.map { it.name } ?: state.store.players.ifEmpty { fallback }
    val n = players.size
    var picked by remember { mutableIntStateOf(-1) }
    Text(stringResource(R.string.bottle_hint), color = p.muted, style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(10.dp))
    BottleSpinner(state, players, onStart = { picked = -1 }) {
        picked = it
        state.bump(Stat.BOTTLE)
        state.checkAchievements()
    }
    if (picked in 0 until n) {
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.bottle_points, players[picked]), style = MaterialTheme.typography.titleLarge, color = p.text)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(stringResource(R.string.type_truth), Ic.bubble, p.truth, Modifier.weight(1f)) {
                state.setTurn(picked); state.draw("truth")
            }
            Tile(stringResource(R.string.type_dare), Ic.bolt, p.dare, Modifier.weight(1f)) {
                state.setTurn(picked); state.draw("dare")
            }
        }
    }
    ResultArea(state)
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
@Composable
fun BoxTool(state: AppState) {
    val p = pal()
    val shake = remember { Animatable(0f) }
    val lid = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var opened by remember { mutableStateOf(false) }

    fun open() {
        if (busy || opened) return
        busy = true
        scope.launch {
            state.fx.play(Sfx.WHOOSH)
            repeat(3) {
                shake.animateTo(-9f, tween(70)); state.fx.buzz(10)
                shake.animateTo(9f, tween(70))
            }
            shake.animateTo(0f, tween(60))
            lid.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
            opened = true
            busy = false
            state.bump(Stat.BOX)
            state.checkAchievements()
            state.draw("any")
        }
    }

    Text(stringResource(R.string.box_hint), color = p.muted, style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(16.dp))
    Canvas(
        Modifier.size(220.dp).clickable { open() }.semantics { contentDescription = "mystery box" }
    ) {
        val w = size.width
        val h = size.height
        rotate(shake.value, Offset(w / 2, h * 0.8f)) {
            // base
            drawRoundRect(p.butter, Offset(w * 0.14f, h * 0.42f), Size(w * 0.72f, h * 0.5f), CornerRadius(18f))
            drawRect(p.coral, Offset(w * 0.45f, h * 0.42f), Size(w * 0.1f, h * 0.5f))
            // lid lifts and tilts away
            val lift = lid.value
            rotate(-22f * lift, Offset(w * 0.86f, h * 0.36f)) {
                translate(0f, -h * 0.2f * lift) {
                    drawRoundRect(p.dare, Offset(w * 0.08f, h * 0.3f), Size(w * 0.84f, h * 0.14f), CornerRadius(14f))
                    drawRect(p.coral, Offset(w * 0.45f, h * 0.3f), Size(w * 0.1f, h * 0.14f))
                    drawOval(p.orchid, Offset(w * 0.3f, h * 0.17f), Size(w * 0.2f, h * 0.14f))
                    drawOval(p.orchid, Offset(w * 0.5f, h * 0.17f), Size(w * 0.2f, h * 0.14f))
                    drawCircle(p.coral, radius = w * 0.045f, center = Offset(w * 0.5f, h * 0.3f))
                }
            }
        }
    }
    if (opened && !busy) {
        Spacer(Modifier.height(10.dp))
        SecondaryButton(stringResource(R.string.open_another), Modifier.fillMaxWidth(), Ic.gift) {
            scope.launch { lid.snapTo(0f) }
            opened = false
            if (state.session == null) state.looseCard = null
        }
    } else if (!busy) {
        Spacer(Modifier.height(10.dp))
        PrimaryButton(stringResource(R.string.open_box), Modifier.fillMaxWidth(), Ic.gift) { open() }
    }
    ResultArea(state)
}

// ---------------- rapid fire ----------------
@Composable
fun RapidTool(state: AppState) {
    val p = pal()
    var phase by remember { mutableIntStateOf(0) } // 0 intro, 1 running, 2 done
    var left by remember { mutableIntStateOf(60) }
    var count by remember { mutableIntStateOf(0) }
    var question by remember { mutableStateOf("") }
    val seen = remember { HashSet<Int>() }
    val mode = state.session?.mode ?: com.crazycircle.truthordare.data.Mode.CLASSIC
    val level = state.session?.level ?: state.defaultLevel

    fun next() {
        val c = state.makeCard("truth", mode, level, seen, rapid = true)
        if (c != null) {
            seen.add(c.index)
            question = state.text(c)
        }
    }

    LaunchedEffect(phase) {
        if (phase == 1) {
            while (left > 0 && phase == 1) {
                delay(1000)
                left -= 1
                if (left in 1..5) state.fx.tick()
            }
            if (phase == 1) {
                phase = 2
                state.fx.play(Sfx.BUZZ)
                state.fx.buzz(300)
                state.rapidDone(count)
            }
        }
    }

    when (phase) {
        0 -> {
            Text(stringResource(R.string.rapid_intro), style = MaterialTheme.typography.titleMedium, color = p.text, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            PrimaryButton(stringResource(R.string.rapid_start), Modifier.fillMaxWidth(), Ic.timer) {
                count = 0; left = 60; seen.clear(); next(); phase = 1; state.fx.play(Sfx.POP)
            }
        }
        1 -> {
            Box(contentAlignment = Alignment.Center) {
                Ring(left / 60f, p.outline, if (left <= 10) p.coral else p.primary, 120.dp, 8.dp)
                Text("$left", style = MaterialTheme.typography.displaySmall, color = p.text)
            }
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(p.butter).padding(22.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(question, style = MaterialTheme.typography.titleLarge, color = p.onTile, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.rapid_result, count), color = p.muted, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(12.dp))
            PrimaryButton(stringResource(R.string.next), Modifier.fillMaxWidth(), Ic.skip) { count += 1; next(); state.fx.tick() }
        }
        else -> {
            Text(stringResource(R.string.rapid_result, count), style = MaterialTheme.typography.displaySmall, color = p.text)
            Spacer(Modifier.height(20.dp))
            PrimaryButton(stringResource(R.string.play_again), Modifier.fillMaxWidth(), Ic.timer) {
                count = 0; left = 60; seen.clear(); next(); phase = 1
            }
        }
    }
}

// ---------------- wild cards and mini-games ----------------
@Composable
fun SimpleDrawTool(state: AppState, kind: String, hint: Int, button: Int) {
    val p = pal()
    Text(stringResource(hint), color = p.muted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    Spacer(Modifier.height(16.dp))
    PrimaryButton(stringResource(button), Modifier.fillMaxWidth(), if (kind == "wild") Ic.cards else Ic.puzzle) {
        state.draw(kind)
    }
    ResultArea(state)
}
