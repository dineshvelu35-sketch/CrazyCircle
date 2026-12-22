package com.crazycircle.truthordare.ui

import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crazycircle.truthordare.R
import com.crazycircle.truthordare.data.Card
import com.crazycircle.truthordare.util.Share
import com.crazycircle.truthordare.util.Links
import com.crazycircle.truthordare.util.Sfx
import kotlinx.coroutines.delay

@Composable
fun pal(): Palette = LocalPalette.current

@Composable
fun Header(state: AppState, dark: Boolean) {
    val p = pal()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.ic_logo), contentDescription = null, modifier = Modifier.size(44.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            "CrazyCircle",
            style = MaterialTheme.typography.headlineSmall,
            color = if (p.dark) p.text else p.primary,
            modifier = Modifier.weight(1f),
        )
        RoundIconButton(
            icon = if (dark) Ic.sun else Ic.moon,
            label = stringResource(R.string.theme_toggle),
            onClick = { state.setTheme(if (dark) "light" else "dark"); state.fx.play(Sfx.TICK) },
        )
    }
}

@Composable
fun RoundIconButton(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color? = null) {
    val p = pal()
    Box(
        Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(p.surface)
            .border(1.dp, p.outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint ?: p.text, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    val p = pal()
    Row(
        modifier
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(p.primary)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = p.onPrimary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = p.onPrimary, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    val p = pal()
    Row(
        modifier
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(p.surface)
            .border(1.dp, p.outline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = p.text, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = p.text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Pastel tile with an icon chip, as in the supplied mode grid. */
@Composable
fun Tile(
    title: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    selected: Boolean = false,
    badge: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val p = pal()
    Row(
        modifier
            .heightIn(min = 64.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(RoundedCornerShape(18.dp))
            .background(color)
            .then(if (selected) Modifier.border(2.dp, p.text, RoundedCornerShape(18.dp)) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(Color.White.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = p.onTile, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            FitText(title, MaterialTheme.typography.labelLarge, p.onTile)
            if (subtitle != null) {
                Text(subtitle, color = p.onTile.copy(alpha = 0.72f), style = MaterialTheme.typography.labelMedium, maxLines = 2)
            }
        }
        if (badge != null) {
            Spacer(Modifier.width(6.dp))
            Text(
                badge, color = p.onTile, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).border(1.5.dp, p.onTile, RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = pal().text, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

fun kindColor(kind: String, p: Palette): Color = when (kind) {
    "truth" -> p.truth
    "dare" -> p.dare
    "funny" -> p.butter
    "mini" -> p.mint
    "daily" -> p.orchid
    "custom" -> p.lime
    else -> p.pink
}

fun kindIcon(kind: String): ImageVector = when (kind) {
    "truth" -> Ic.bubble
    "dare" -> Ic.bolt
    "funny" -> Ic.laugh
    "mini" -> Ic.puzzle
    "daily" -> Ic.gift
    "custom" -> Ic.pencil
    else -> Ic.cards
}

/** The challenge card: label, text, favourite, share, and an optional timer. */
@Composable
fun ChallengeCard(
    state: AppState,
    card: Card,
    revealed: Boolean = true,
    onReveal: () -> Unit = {},
    showTimer: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val p = pal()
    val label = stringResource(state.kindLabel(card.kind))
    val body = state.text(card)
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(p.surface)
            .border(1.dp, p.outline, RoundedCornerShape(28.dp))
            .then(if (!revealed) Modifier.clickable(onClick = onReveal) else Modifier)
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(kindColor(card.kind, p)), contentAlignment = Alignment.Center) {
            Icon(if (revealed) kindIcon(card.kind) else Ic.question, null, tint = p.onTile, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(
            label.uppercase(),
            color = if (p.dark) p.dare else p.primary,
            style = MaterialTheme.typography.labelMedium,
            letterSpacing = 1.5.sp,
        )
        Spacer(Modifier.height(10.dp))
        AnimatedContent(
            targetState = revealed to card.key,
            transitionSpec = { (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f)) togetherWith fadeOut(tween(120)) },
            label = "card",
        ) { (shown, _) ->
            Text(
                if (shown) body else stringResource(R.string.tap_to_reveal),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 30.sp),
                fontWeight = FontWeight.Bold,
                color = p.text,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = if (shown) body else "hidden card" },
            )
        }
        if (revealed && state.isContact(card)) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(p.primary.copy(alpha = 0.12f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Ic.hearts, null, tint = p.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.contact_rule), color = p.text, style = MaterialTheme.typography.labelMedium)
            }
        }
        if (revealed) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val fav = state.isFavourite(card)
                RoundIconButton(
                    icon = if (fav) Ic.heartFull else Ic.heart,
                    label = stringResource(if (fav) R.string.favourite_remove else R.string.favourite_add),
                    onClick = { state.toggleFavourite(card) },
                    tint = if (fav) p.coral else null,
                )
                ShareMenu(state, label, body)
                if (showTimer) TimerChip(state)
            }
        }
    }
}

@Composable
fun ShareMenu(state: AppState, label: String, body: String) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    val intro = stringResource(R.string.share_intro)
    val footer = stringResource(R.string.share_footer)
    val caption = "$intro\n$body\n\n$footer\n${Links.SHARE_URL}"
    val dark = pal().dark
    Box {
        RoundIconButton(Ic.share, stringResource(R.string.share), onClick = { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.share_whatsapp)) },
                leadingIcon = { Icon(Ic.send, null) },
                onClick = { open = false; (ctx as? Activity)?.let { Share.image(it, label, body, caption, dark, true) } },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.share_image)) },
                leadingIcon = { Icon(Ic.image, null) },
                onClick = { open = false; (ctx as? Activity)?.let { Share.image(it, label, body, caption, dark, false) } },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.share)) },
                leadingIcon = { Icon(Ic.share, null) },
                onClick = { open = false; (ctx as? Activity)?.let { Share.text(it, caption, false) } },
            )
        }
    }
}

/** Countdown chip with a ring. Tapping starts or stops it; plays a buzz at zero. */
@Composable
fun TimerChip(state: AppState) {
    val p = pal()
    val total = state.timerSeconds
    var left by remember(total) { mutableIntStateOf(total) }
    var running by remember { mutableStateOf(false) }
    val frac by animateFloatAsState(left / total.toFloat(), tween(900), label = "timer")
    val timesUpText = stringResource(R.string.times_up)
    LaunchedEffect(running) {
        while (running && left > 0) {
            delay(1000)
            left -= 1
            if (left in 1..3) state.fx.tick()
        }
        if (running && left == 0) {
            state.fx.play(Sfx.BUZZ)
            state.fx.buzz(300)
            state.toast = timesUpText
            running = false
        }
    }
    val label = if (running) stringResource(R.string.stop_timer) else stringResource(R.string.start_timer)
    Row(
        Modifier
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(p.surface)
            .border(1.dp, p.outline, RoundedCornerShape(14.dp))
            .clickable {
                if (running) running = false else { if (left == 0) left = total; running = true }
                state.fx.play(Sfx.TICK)
            }
            .padding(horizontal = 12.dp)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
            Ring(frac, p.outline, if (left <= 3 && running) p.coral else p.primary, 26.dp, 3.dp)
            Icon(Ic.timer, null, tint = p.text, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text("${left}s", color = p.text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun Ring(frac: Float, track: Color, color: Color, size: Dp, stroke: Dp) {
    Canvas(Modifier.size(size)) {
        val s = stroke.toPx()
        val r = Size(this.size.width - s, this.size.height - s)
        drawArc(track, 0f, 360f, false, topLeft = Offset(s / 2, s / 2), size = r, style = Stroke(s))
        drawArc(color, -90f, 360f * frac.coerceIn(0f, 1f), false, topLeft = Offset(s / 2, s / 2), size = r,
            style = Stroke(s, cap = StrokeCap.Round))
    }
}

/** Small pill showing a value, used for streak and points. */
@Composable
fun Pill(text: String, icon: ImageVector, color: Color) {
    val p = pal()
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = p.onTile, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = p.onTile, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(pal().outline))
}

@Composable
fun outlineBorder(): BorderStroke = BorderStroke(1.dp, pal().outline)

/** One line of text that shrinks (down to [minSize]) instead of breaking a word in two. */
@Composable
fun FitText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, minSize: TextUnit = 11.sp) {
    var size by remember(text, style) { mutableStateOf(style.fontSize) }
    var ready by remember(text, style) { mutableStateOf(false) }
    Text(
        text,
        modifier.drawWithContent { if (ready) drawContent() },
        color = color,
        style = style.copy(fontSize = size, lineHeight = size * 1.25f),
        maxLines = 1,
        softWrap = false,
        onTextLayout = { r ->
            if (r.hasVisualOverflow && size > minSize) size = (size.value - 1f).sp else ready = true
        },
    )
}
