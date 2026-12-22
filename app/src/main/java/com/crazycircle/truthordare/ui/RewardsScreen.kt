package com.crazycircle.truthordare.ui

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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crazycircle.truthordare.R
import com.crazycircle.truthordare.data.Achievement
import com.crazycircle.truthordare.data.Stat

@Composable
fun RewardsScreen(state: AppState) {
    val p = pal()
    var section by remember { mutableIntStateOf(0) }
    val res = androidx.compose.ui.platform.LocalContext.current.resources
    val cur = state.streak.shown(state.today)
    val best = state.streak.best
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(stringResource(R.string.rewards_title))
        Column(Modifier.padding(horizontal = 20.dp)) {
            // streak banner
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(p.hero).padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.streak_days, state.streak.shown(state.today)), style = MaterialTheme.typography.displaySmall, color = p.onHero)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.badges_count, state.unlocked.size), color = p.onHero.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.bodyMedium)
                }
                Icon(Ic.trophy, null, tint = p.onHero, modifier = Modifier.size(46.dp))
            }
            Spacer(Modifier.height(10.dp))
            // stats as a plain list
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.surface).border(1.dp, p.outline, RoundedCornerShape(20.dp))) {
                StatRow(Ic.flame, stringResource(R.string.streak_current), res.getQuantityString(R.plurals.days_count, cur, cur))
                Divider()
                StatRow(Ic.star, stringResource(R.string.streak_best), res.getQuantityString(R.plurals.days_count, best, best))
                Divider()
                StatRow(Ic.check, stringResource(R.string.stat_completed), (state.stats[Stat.COMPLETED] ?: 0).toString())
                Divider()
                StatRow(Ic.gift, stringResource(R.string.stat_daily), (state.stats[Stat.DAILY] ?: 0).toString())
                Divider()
                StatRow(Ic.skip, stringResource(R.string.stat_skipped), (state.stats[Stat.SKIPPED] ?: 0).toString())
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(R.string.achievements, R.string.favourites, R.string.history).forEachIndexed { i, res ->
                    Chip(stringResource(res), section == i, Modifier.weight(1f)) { section = i }
                }
            }
            Spacer(Modifier.height(12.dp))
            when (section) {
                0 -> Achievements(state)
                1 -> Favourites(state)
                else -> History(state)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun StatRow(icon: ImageVector, title: String, value: String) {
    val p = pal()
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = p.muted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, color = p.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, color = p.text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Achievements(state: AppState) {
    val p = pal()
    Achievement.entries.toList().chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { a ->
                val on = a.id in state.unlocked
                val have = (state.stats[a.stat] ?: 0).coerceAtMost(a.target)
                Column(
                    Modifier.weight(1f).heightIn(min = 120.dp).clip(RoundedCornerShape(18.dp))
                        .background(if (on) p.tiles[a.ordinal % p.tiles.size] else p.surface)
                        .border(1.dp, if (on) p.tiles[a.ordinal % p.tiles.size] else p.outline, RoundedCornerShape(18.dp))
                        .padding(12.dp),
                ) {
                    Icon(if (on) Ic.trophy else Ic.lock, null, tint = if (on) p.onTile else p.muted, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(AppState.achievementTitle(a)), color = if (on) p.onTile else p.text, style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(AppState.achievementDesc(a)), color = if (on) p.onTile.copy(alpha = 0.75f) else p.muted,
                        style = MaterialTheme.typography.labelMedium)
                    if (!on) {
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(p.surface2)) {
                            Box(Modifier.fillMaxWidth(have / a.target.toFloat()).height(6.dp).background(p.primary))
                        }
                    }
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Favourites(state: AppState) {
    val p = pal()
    val cards = state.favourites.mapNotNull { k -> state.cardForKey(k)?.let { k to it } }
    if (cards.isEmpty()) {
        Text(stringResource(R.string.empty_favourites), color = p.muted, style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(vertical = 20.dp))
        return
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.surface).border(1.dp, p.outline, RoundedCornerShape(20.dp))) {
        cards.forEachIndexed { i, (key, card) ->
            if (i > 0) Divider()
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(kindColor(card.kind, p)), contentAlignment = Alignment.Center) {
                    Icon(kindIcon(card.kind), null, tint = p.onTile, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(state.text(card), color = p.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(6.dp))
                RoundIconButton(Ic.playTri, stringResource(R.string.play_this), { state.looseCard = card })
                Spacer(Modifier.width(6.dp))
                RoundIconButton(Ic.trash, stringResource(R.string.favourite_remove), { state.removeFavourite(key) })
            }
        }
    }
}

@Composable
private fun History(state: AppState) {
    val p = pal()
    val rows = remember(state.history) { state.history.take(60) }
    if (rows.isEmpty()) {
        Text(stringResource(R.string.empty_history), color = p.muted, style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(vertical = 20.dp))
        return
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.surface).border(1.dp, p.outline, RoundedCornerShape(20.dp))) {
        rows.forEachIndexed { i, h ->
            if (i > 0) Divider()
            val text = state.textForKey(h.cardKey)
            Row(
                Modifier.fillMaxWidth().clickable { state.cardForKey(h.cardKey)?.let { state.looseCard = it } }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(kindColor(h.kind, p)), contentAlignment = Alignment.Center) {
                    Icon(if (h.done) Ic.check else Ic.skip, null, tint = p.onTile, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(text, color = p.text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(if (h.done) R.string.history_done else R.string.history_skipped) + ", " +
                        stringResource(state.kindLabel(h.kind)), color = p.muted, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    SecondaryButton(stringResource(R.string.clear_history), Modifier.fillMaxWidth(), Ic.trash) { state.clearHistory() }
}
