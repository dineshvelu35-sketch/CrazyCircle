package com.crazycircle.truthordare.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.crazycircle.truthordare.notify.Reminder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.crazycircle.truthordare.R
import com.crazycircle.truthordare.data.Mode

fun modeIcon(m: Mode): ImageVector = when (m) {
    Mode.CLASSIC -> Ic.bubble; Mode.KIDS -> Ic.balloon; Mode.FAMILY -> Ic.house; Mode.TEENS -> Ic.headphones
    Mode.FRIENDS -> Ic.friends; Mode.FRIENDS_FUNNY -> Ic.laugh; Mode.FRIENDS_18 -> Ic.wink; Mode.BEST_FRIENDS -> Ic.rings
    Mode.COLLEGE -> Ic.cap; Mode.HOSTEL -> Ic.bunk; Mode.COUPLES_ROMANTIC -> Ic.hearts; Mode.COUPLES_18 -> Ic.heartBolt
    Mode.PARTY -> Ic.party; Mode.CRAZY -> Ic.spiral; Mode.OFFICE -> Ic.briefcase; Mode.TRAVEL -> Ic.suitcase
    Mode.CUSTOM -> Ic.pencil
}

fun modeColor(m: Mode, p: Palette): Color = p.tiles[m.ordinal % p.tiles.size]

/** Picking a deck opens the setup sheet. The two 18+ decks ask for age first. */
fun openMode(state: AppState, m: Mode, askAge: () -> Unit) {
    if (m.adult && !state.adultOk) { state.pendingAdult = m; askAge(); return }
    state.setupMode = m
    state.showSetup = true
    state.tab = Tab.PLAY
}

@Composable
fun HomeScreen(state: AppState, dark: Boolean, askAge: () -> Unit) {
    val p = pal()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header(state, dark)
        Column(Modifier.padding(horizontal = 20.dp)) {
            // hero
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(p.hero).padding(20.dp)
            ) {
                Column(Modifier.fillMaxWidth(0.68f)) {
                    Text(stringResource(R.string.hero_title), style = MaterialTheme.typography.displaySmall, color = p.onHero)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.hero_sub), style = MaterialTheme.typography.bodyMedium, color = p.onHero.copy(alpha = 0.75f))
                    Spacer(Modifier.height(16.dp))
                    HeroButton(stringResource(R.string.quick_play)) { state.quickPlay() }
                }
                Image(
                    painterResource(R.drawable.ic_logo), null,
                    modifier = Modifier.align(Alignment.CenterEnd).size(110.dp).offset(x = 14.dp).rotate(-8f),
                )
            }
            // streak + badges (no points: this is a party game, nobody is keeping score)
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(stringResource(R.string.streak_days, state.streak.shown(state.today)), Ic.flame, p.butter)
                Pill(stringResource(R.string.badges_count, state.unlocked.size), Ic.trophy, p.mint)
            }
            // resume
            state.saved.firstOrNull()?.let { g ->
                Spacer(Modifier.height(14.dp))
                ListCard(
                    icon = Ic.playTri, color = p.truth,
                    title = stringResource(R.string.resume_title),
                    subtitle = savedLine(g),
                ) { state.resume(g.id) }
            }
            SectionTitle(stringResource(R.string.pick_mode)) {
                Text(
                    stringResource(R.string.all_modes), color = if (p.dark) p.dare else p.primary,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                        state.tab = Tab.PLAY; state.showSetup = false; state.tool = Tool.NONE; state.pickingMode = true
                    }.padding(8.dp),
                )
            }
            val featured = listOf(Mode.CLASSIC, Mode.FRIENDS_FUNNY, Mode.FAMILY, Mode.KIDS, Mode.PARTY, Mode.FRIENDS)
            featured.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { m ->
                        Tile(stringResource(AppState.modeName(m)), modeIcon(m), modeColor(m, p), Modifier.weight(1f)) {
                            openMode(state, m, askAge)
                        }
                    }
                }
            }
            // daily challenge
            SectionTitle(stringResource(R.string.daily_title))
            state.dailyCard()?.let { card ->
                val done = state.dailyDoneDay == state.today
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.surface)
                        .border(1.dp, p.outline, RoundedCornerShape(22.dp)).padding(18.dp)
                ) {
                    Text(state.text(card), style = MaterialTheme.typography.titleMedium, color = p.text)
                    Spacer(Modifier.height(14.dp))
                    if (done) {
                        Text(stringResource(R.string.daily_done_msg), color = p.muted, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!done) {
                            PrimaryButton(stringResource(R.string.daily_done), Modifier.weight(1f), Ic.check) { state.completeDaily() }
                        }
                        ShareMenu(state, stringResource(R.string.daily_title), state.text(card))
                    }
                }
            }
            ReminderPrompt(state)
            Spacer(Modifier.height(12.dp))
            ListCard(
                icon = Ic.gift, color = p.butter,
                title = stringResource(R.string.daily_surprise),
                subtitle = stringResource(R.string.daily_surprise_sub),
            ) { state.tab = Tab.PLAY; state.showSetup = false; state.tool = Tool.BOX }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun HeroButton(text: String, onClick: () -> Unit) {
    val p = pal()
    Row(
        Modifier.clip(RoundedCornerShape(16.dp)).background(if (p.dark) Color(0xFF3A2F38) else p.primary)
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Ic.playTri, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun ListCard(icon: ImageVector, color: Color, title: String, subtitle: String?, onClick: () -> Unit) {
    val p = pal()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (p.dark) p.surface else color)
            .border(1.dp, if (p.dark) p.outline else color, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(if (p.dark) color else Color.White.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = p.onTile, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (p.dark) p.text else p.onTile)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = if (p.dark) p.muted else p.onTile.copy(alpha = 0.7f))
            }
        }
        Icon(Ic.chevron, null, tint = if (p.dark) p.text else p.onTile, modifier = Modifier.size(20.dp))
    }
}

/** One-time nudge to switch on the evening reminder (the only notification the app sends). */
@Composable
fun ReminderPrompt(state: AppState) {
    val p = pal()
    val ctx = LocalContext.current
    var hidden by remember { mutableStateOf(state.store.prefs.getBoolean("reminder_prompt_hidden", false)) }
    if (state.reminder || hidden) return
    val denied = stringResource(R.string.notif_denied)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        state.setReminderOn(ok)
        if (!ok) state.toast = denied
    }
    Spacer(Modifier.height(12.dp))
    ListCard(
        icon = Ic.bell, color = p.pink,
        title = stringResource(R.string.reminder),
        subtitle = stringResource(R.string.reminder_sub, hourLabel(state.reminderHour)),
    ) {
        hidden = true
        state.store.prefs.edit().putBoolean("reminder_prompt_hidden", true).apply()
        if (Build.VERSION.SDK_INT >= 33 && !Reminder.canNotify(ctx)) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else state.setReminderOn(true)
    }
}
