package com.crazycircle.truthordare.ui

import android.app.Activity
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.crazycircle.truthordare.R
import com.crazycircle.truthordare.data.Level
import com.crazycircle.truthordare.data.Mode
import com.crazycircle.truthordare.data.Player
import com.crazycircle.truthordare.data.Session
import com.crazycircle.truthordare.data.TurnOrder
import com.crazycircle.truthordare.util.Links
import com.crazycircle.truthordare.util.Sfx
import com.crazycircle.truthordare.util.Share

@Composable
fun PlayScreen(state: AppState, askAge: () -> Unit) {
    val s = state.session
    when {
        state.tool == Tool.SCORES && s != null -> ScoresScreen(state, s)
        state.tool != Tool.NONE && state.tool != Tool.SCORES -> ToolScreen(state)
        state.showSetup -> SetupScreen(state, state.setupMode)
        s != null && s.finished && !state.pickingMode -> ResultsScreen(state, s)
        s == null || state.pickingMode -> ModePicker(state, askAge)
        else -> GameScreen(state, s)
    }
}

@Composable
fun TopBar(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    val p = pal()
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            RoundIconButton(Ic.back, stringResource(R.string.back), onBack)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = p.text)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = p.muted)
        }
        trailing?.invoke()
    }
}

@Composable
fun fieldColors(): TextFieldColors {
    val p = pal()
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = p.primary, unfocusedBorderColor = p.outline,
        focusedTextColor = p.text, unfocusedTextColor = p.text,
        focusedContainerColor = p.surface, unfocusedContainerColor = p.surface,
        focusedPlaceholderColor = p.muted, unfocusedPlaceholderColor = p.muted,
    )
}

// ---------------- mode picker + saved games ----------------
@Composable
fun ModePicker(state: AppState, askAge: () -> Unit) {
    val p = pal()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(
            stringResource(R.string.pick_mode),
            onBack = if (state.session != null && !state.session!!.finished) ({ state.pickingMode = false }) else null,
        )
        Column(Modifier.padding(horizontal = 20.dp)) {
            val saved = state.saved.filter { !it.finished }
            if (saved.isNotEmpty()) {
                SectionTitle(stringResource(R.string.saved_games), Modifier.padding(top = 0.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.surface).border(1.dp, p.outline, RoundedCornerShape(20.dp))) {
                    saved.forEachIndexed { i, g ->
                        if (i > 0) Divider()
                        SavedRow(state, g)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Mode.entries.toList().chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { m ->
                        Tile(
                            stringResource(AppState.modeName(m)), modeIcon(m), modeColor(m, p), Modifier.weight(1f),
                            subtitle = stringResource(AppState.modeDesc(m)),
                        ) { openMode(state, m, askAge) }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.safety_note), color = p.muted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun savedLine(g: Session): String {
    val mode = stringResource(AppState.modeName(g.mode))
    return if (g.solo) stringResource(R.string.saved_solo_line, mode, g.round)
    else stringResource(R.string.saved_line, mode, g.players.size, g.round)
}

@Composable
private fun SavedRow(state: AppState, g: Session) {
    val p = pal()
    Row(Modifier.fillMaxWidth().clickable { state.resume(g.id) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(modeColor(g.mode, p)), contentAlignment = Alignment.Center) {
            Icon(modeIcon(g.mode), null, tint = p.onTile, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(savedLine(g), color = p.text, style = MaterialTheme.typography.titleMedium)
            Text(
                g.players.joinToString(", ") { it.name } + "  |  " +
                    DateUtils.getRelativeTimeSpanString(g.updated, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS),
                color = p.muted, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
            )
        }
        RoundIconButton(Ic.trash, stringResource(R.string.delete_game), { state.deleteSaved(g.id) })
    }
}

// ---------------- setup ----------------
@Composable
fun SetupScreen(state: AppState, mode: Mode) {
    val p = pal()
    var level by remember { mutableStateOf(if (mode == Mode.CRAZY && state.defaultLevel == Level.EASY) Level.HARD else state.defaultLevel) }
    var solo by remember { mutableStateOf(false) }
    var order by remember { mutableStateOf(TurnOrder.of(state.store.order)) }
    var rounds by remember { mutableIntStateOf(state.store.rounds) }
    var soloName by remember { mutableStateOf("") }
    val saved = state.store.players
    val names = remember {
        mutableStateListOf<String>().apply { if (saved.size >= 2) addAll(saved) else { add(""); add("") } }
    }
    val you = stringResource(R.string.you)
    val fallback = (1..names.size.coerceAtLeast(2)).map { stringResource(R.string.player_default, it) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(stringResource(AppState.modeName(mode)), stringResource(AppState.modeDesc(mode)), onBack = { state.showSetup = false })
        Column(Modifier.padding(horizontal = 20.dp)) {
            SectionTitle(stringResource(R.string.who_playing), Modifier.padding(top = 0.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(stringResource(R.string.solo), solo, Modifier.weight(1f)) { solo = true; state.fx.play(Sfx.TICK) }
                Chip(stringResource(R.string.group), !solo, Modifier.weight(1f)) { solo = false; state.fx.play(Sfx.TICK) }
            }
            Spacer(Modifier.height(12.dp))
            if (solo) {
                OutlinedTextField(
                    value = soloName, onValueChange = { soloName = it.take(Session.MAX_NAME) },
                    placeholder = { Text(stringResource(R.string.your_name)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.solo_hint), color = p.muted, style = MaterialTheme.typography.bodyMedium)
            } else {
                names.forEachIndexed { i, name ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(i, (name.ifBlank { fallback.getOrElse(i) { "P" } }))
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(
                            value = name,
                            onValueChange = { v -> if (i < names.size) names[i] = v.take(Session.MAX_NAME) },
                            placeholder = { Text(fallback.getOrElse(i) { "P${i + 1}" }) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                            colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f),
                        )
                        if (names.size > 2) {
                            Spacer(Modifier.width(8.dp))
                            RoundIconButton(Ic.close, stringResource(R.string.remove_player), { if (i < names.size) names.removeAt(i) })
                        }
                    }
                }
                if (names.size < Session.MAX_PLAYERS) {
                    SecondaryButton(stringResource(R.string.add_player), Modifier.fillMaxWidth(), Ic.plus) { names.add("") }
                } else {
                    Text(stringResource(R.string.max_players), color = p.muted, style = MaterialTheme.typography.bodyMedium)
                }
                SectionTitle(stringResource(R.string.turn_order))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(stringResource(R.string.order_in), order == TurnOrder.IN_ORDER, Modifier.weight(1f)) { order = TurnOrder.IN_ORDER }
                    Chip(stringResource(R.string.order_random), order == TurnOrder.RANDOM, Modifier.weight(1f)) { order = TurnOrder.RANDOM }
                }
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.order_hint), color = p.muted, style = MaterialTheme.typography.bodyMedium)
            }
            SectionTitle(stringResource(R.string.rounds_title))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 3, 5, 10).forEach { n ->
                    Chip(if (n == 0) stringResource(R.string.rounds_none) else stringResource(R.string.rounds_n, n), rounds == n, Modifier.weight(1f)) { rounds = n }
                }
            }
            SectionTitle(stringResource(R.string.level_title))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Level.entries.forEach { l ->
                    Chip(stringResource(AppState.levelName(l)), l == level, Modifier.weight(1f)) { level = l; state.fx.play(Sfx.TICK) }
                }
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(stringResource(R.string.start_game), Modifier.fillMaxWidth(), Ic.playTri) {
                val final = if (solo) listOf(soloName.trim().ifEmpty { you })
                else names.mapIndexed { i, n -> n.trim().ifEmpty { fallback.getOrElse(i) { "P${i + 1}" } } }
                state.startGame(mode, level, final, order, rounds)
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = pal()
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) p.primary else p.surface)
            .border(1.dp, if (selected) p.primary else p.outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .semantics { contentDescription = text + if (selected) " selected" else "" },
        contentAlignment = Alignment.Center,
    ) {
        FitText(text, MaterialTheme.typography.labelLarge, if (selected) p.onPrimary else p.text)
    }
}

/** Round badge with the first letter of the name, coloured by seat. */
@Composable
fun Avatar(seat: Int, name: String, size: Int = 40, ring: Boolean = false) {
    val p = pal()
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(p.tiles[seat % p.tiles.size])
            .then(if (ring) Modifier.border(3.dp, p.primary, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.trim().take(1).uppercase(), color = p.onTile, style = MaterialTheme.typography.titleMedium)
    }
}

// ---------------- game table ----------------
@Composable
fun GameScreen(state: AppState, s: Session) {
    val p = pal()
    var leaving by remember { mutableStateOf(false) }
    val roundText = if (s.roundLimit > 0) stringResource(R.string.round_of, s.round, s.roundLimit) else stringResource(R.string.round, s.round)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(
            stringResource(AppState.modeName(s.mode)),
            roundText,
            trailing = {
                RoundIconButton(Ic.trophy, stringResource(R.string.scoreboard), { state.tool = Tool.SCORES })
                Spacer(Modifier.width(8.dp))
                RoundIconButton(Ic.close, stringResource(R.string.end_game), { leaving = true })
            },
        )
        Column(Modifier.padding(horizontal = 20.dp)) {
            TurnBanner(state, s)
            if (!s.solo) {
                Spacer(Modifier.height(10.dp))
                PlayerStrip(state, s)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile(stringResource(R.string.type_truth), Ic.bubble, p.truth, Modifier.weight(1f)) { state.draw("truth") }
                Tile(stringResource(R.string.type_dare), Ic.bolt, p.dare, Modifier.weight(1f)) { state.draw("dare") }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile(stringResource(R.string.mystery_chip), Ic.gift, p.orchid, Modifier.weight(1f)) { state.draw("any", hidden = true) }
                Tile(stringResource(R.string.rapid_chip), Ic.timer, p.butter, Modifier.weight(1f)) { state.tool = Tool.RAPID }
            }
            Spacer(Modifier.height(16.dp))
            val card = s.card
            if (card == null) {
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 150.dp).clip(RoundedCornerShape(28.dp))
                        .border(2.dp, p.outline, RoundedCornerShape(28.dp)).padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.pick_next), color = p.muted, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                }
            } else {
                ChallengeCard(state, card, revealed = s.revealed, onReveal = { state.reveal() })
                Spacer(Modifier.height(14.dp))
                if (s.revealed) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (s.passes > 0) {
                            SecondaryButton(stringResource(R.string.use_pass), Modifier.weight(1f), Ic.skip) { state.skip(usePass = true) }
                        } else {
                            SecondaryButton(stringResource(R.string.skip), Modifier.weight(1f), Ic.skip) { state.skip() }
                        }
                        PrimaryButton(stringResource(R.string.completed), Modifier.weight(1f), Ic.check) { state.complete() }
                    }
                    if (s.passes > 0) {
                        Text(stringResource(R.string.pass_left, s.passes), color = p.muted, style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
            SectionTitle(stringResource(R.string.tools_title))
            ToolRow(state, solo = s.solo)
            Spacer(Modifier.height(24.dp))
        }
    }
    if (leaving) LeaveDialog(state, s) { leaving = false }
}

@Composable
private fun TurnBanner(state: AppState, s: Session) {
    val p = pal()
    val me = s.currentPlayerObj ?: return
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.hero).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(s.currentIndex, me.name, 48)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.your_turn, me.name), color = p.onHero, style = MaterialTheme.typography.titleLarge)
            val lead = s.leader()
            if (!s.solo && lead != null) {
                Text(stringResource(R.string.leading, lead.name), color = p.onHero.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text(stringResource(R.string.pts, me.score), color = p.onHero, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun PlayerStrip(state: AppState, s: Session) {
    val p = pal()
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        s.players.forEachIndexed { i, pl ->
            val on = pl.id == s.current
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(if (on) p.surface else p.surface2)
                    .border(if (on) 2.dp else 1.dp, if (on) p.primary else p.outline, RoundedCornerShape(50))
                    .clickable { state.tool = Tool.SCORES }
                    .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(i, pl.name, 28)
                Spacer(Modifier.width(6.dp))
                Text("${pl.name}  ${pl.score}", color = p.text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

@Composable
private fun LeaveDialog(state: AppState, s: Session, onClose: () -> Unit) {
    val p = pal()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.end_title)) },
        text = {
            Column {
                Text(stringResource(R.string.end_body))
                Spacer(Modifier.height(16.dp))
                PrimaryButton(stringResource(if (s.solo) R.string.finish_solo else R.string.finish_game), Modifier.fillMaxWidth(), Ic.trophy) {
                    onClose(); state.finishGame()
                }
                Spacer(Modifier.height(10.dp))
                SecondaryButton(stringResource(R.string.save_exit), Modifier.fillMaxWidth(), Ic.check) { onClose(); state.saveAndExit() }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
        containerColor = p.surface,
    )
}

// ---------------- players and scores ----------------
@Composable
fun ScoresScreen(state: AppState, s: Session) {
    val p = pal()
    var renaming by remember { mutableStateOf<Player?>(null) }
    var newName by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(stringResource(R.string.players_scores), onBack = { state.tool = Tool.NONE })
        Column(Modifier.padding(horizontal = 20.dp)) {
            if (!s.solo) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(stringResource(R.string.order_in), s.order == TurnOrder.IN_ORDER, Modifier.weight(1f)) { state.setOrder(TurnOrder.IN_ORDER) }
                    Chip(stringResource(R.string.order_random), s.order == TurnOrder.RANDOM, Modifier.weight(1f)) { state.setOrder(TurnOrder.RANDOM) }
                }
                Spacer(Modifier.height(12.dp))
            }
            val seats = s.players.withIndex().associate { it.value.id to it.index }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.surface).border(1.dp, p.outline, RoundedCornerShape(20.dp))) {
                s.ranking().forEachIndexed { rank, pl ->
                    if (rank > 0) Divider()
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${rank + 1}", color = p.muted, style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(26.dp))
                        Avatar(seats[pl.id] ?: rank, pl.name, 38, ring = pl.id == s.current)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(pl.name, color = p.text, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(stringResource(R.string.rank_line, pl.done, pl.skipped), color = p.muted, style = MaterialTheme.typography.labelMedium)
                        }
                        Text(stringResource(R.string.pts, pl.score), color = p.text, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.width(6.dp))
                        RoundIconButton(Ic.pencil, stringResource(R.string.edit_name) + " " + pl.name, { renaming = pl; newName = pl.name })
                        if (s.players.size > 1) {
                            Spacer(Modifier.width(6.dp))
                            RoundIconButton(Ic.trash, stringResource(R.string.remove_player) + " " + pl.name, { state.removePlayer(pl.id) })
                        }
                    }
                }
            }
            if (s.players.size < Session.MAX_PLAYERS) {
                Spacer(Modifier.height(12.dp))
                var add by remember { mutableStateOf("") }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = add, onValueChange = { add = it.take(Session.MAX_NAME) },
                        placeholder = { Text(stringResource(R.string.player_name)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    RoundIconButton(Ic.plus, stringResource(R.string.add_player), {
                        if (add.isNotBlank()) { state.addPlayer(add); add = "" }
                    })
                }
            }
            Spacer(Modifier.height(18.dp))
            PrimaryButton(stringResource(if (s.solo) R.string.finish_solo else R.string.finish_game), Modifier.fillMaxWidth(), Ic.trophy) {
                state.tool = Tool.NONE
                state.finishGame()
            }
            Spacer(Modifier.height(28.dp))
        }
    }
    renaming?.let { pl ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.edit_name)) },
            text = {
                OutlinedTextField(value = newName, onValueChange = { newName = it.take(Session.MAX_NAME) }, singleLine = true,
                    colors = fieldColors(), shape = RoundedCornerShape(14.dp))
            },
            confirmButton = { TextButton(onClick = { state.renamePlayer(pl.id, newName); renaming = null }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(stringResource(R.string.cancel)) } },
            containerColor = p.surface,
        )
    }
}

// ---------------- results ----------------
@Composable
fun ResultsScreen(state: AppState, s: Session) {
    val p = pal()
    val ctx = LocalContext.current
    val ranking = s.ranking()
    val winners = s.winners()
    val headline = when {
        s.solo -> stringResource(R.string.solo_result, s.players.firstOrNull()?.score ?: 0)
        winners.size == 1 -> stringResource(R.string.winner_is, winners[0].name)
        else -> stringResource(R.string.winners_tie, winners.joinToString(", ") { it.name })
    }
    val scoresText = ranking.joinToString(", ") { "${it.name} ${it.score}" }
    val shareText = if (s.solo) stringResource(R.string.solo_share_text, s.players.firstOrNull()?.score ?: 0)
    else stringResource(R.string.result_share_text, winners.joinToString(" & ") { it.name }, winners.firstOrNull()?.score ?: 0, scoresText)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(stringResource(R.string.game_over), stringResource(AppState.modeName(s.mode)))
        Column(Modifier.padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(p.hero).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Ic.trophy, null, tint = p.onHero, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(10.dp))
                Text(headline, style = MaterialTheme.typography.displaySmall, color = p.onHero, textAlign = TextAlign.Center)
                if (s.solo) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (state.newBest) stringResource(R.string.new_best)
                        else stringResource(R.string.solo_best, state.stats[com.crazycircle.truthordare.data.Stat.SOLO_BEST] ?: 0),
                        color = p.onHero.copy(alpha = 0.8f), style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (!s.solo) {
                SectionTitle(stringResource(R.string.final_scores))
                val seats = s.players.withIndex().associate { it.value.id to it.index }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.surface).border(1.dp, p.outline, RoundedCornerShape(20.dp))) {
                    ranking.forEachIndexed { rank, pl ->
                        if (rank > 0) Divider()
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${rank + 1}", color = p.muted, style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(26.dp))
                            Avatar(seats[pl.id] ?: rank, pl.name, 36, ring = pl in winners)
                            Spacer(Modifier.width(10.dp))
                            Text(pl.name, color = p.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(stringResource(R.string.pts, pl.score), color = p.text, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(stringResource(R.string.share_result), Modifier.fillMaxWidth(), Ic.send) {
                (ctx as? Activity)?.let { Share.text(it, shareText + "\n" + Links.SHARE_URL, whatsapp = true) }
            }
            Spacer(Modifier.height(10.dp))
            SecondaryButton(stringResource(R.string.play_again_same), Modifier.fillMaxWidth(), Ic.playTri) { state.rematch() }
            Spacer(Modifier.height(10.dp))
            SecondaryButton(stringResource(R.string.close), Modifier.fillMaxWidth(), Ic.home) { state.leaveResults() }
            Spacer(Modifier.height(28.dp))
        }
    }
}

// ---------------- tools grid ----------------
data class ToolDef(val tool: Tool?, val label: Int, val icon: ImageVector)

val TOOLS = listOf(
    ToolDef(Tool.WHEEL, R.string.tool_wheel, Ic.wheel),
    ToolDef(Tool.BOTTLE, R.string.tool_bottle, Ic.bottle),
    ToolDef(Tool.BOX, R.string.tool_box, Ic.box),
    ToolDef(Tool.WILD, R.string.tool_wild, Ic.cards),
    ToolDef(null, R.string.tool_surprise, Ic.shuffle),
    ToolDef(Tool.MINI, R.string.tool_mini, Ic.puzzle),
)

@Composable
fun ToolRow(state: AppState, solo: Boolean = false) {
    val p = pal()
    val surprise = stringResource(R.string.surprise_hint)
    val tools = if (solo) TOOLS.filter { it.tool != Tool.BOTTLE } else TOOLS
    tools.chunked(3).forEachIndexed { r, row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEachIndexed { c, t ->
                val color: Color = p.tiles[(r * 3 + c + 2) % p.tiles.size]
                Column(
                    Modifier.weight(1f).heightIn(min = 92.dp).clip(RoundedCornerShape(18.dp)).background(color)
                        .clickable {
                            if (t.tool == null) {
                                state.toast = surprise
                                val pool = listOf(Tool.WHEEL, Tool.BOTTLE, Tool.BOX, Tool.WILD, Tool.MINI, Tool.RAPID)
                                state.tool = (if (solo) pool - Tool.BOTTLE else pool).random()
                            } else state.tool = t.tool
                            state.fx.play(Sfx.WHOOSH)
                        }
                        .padding(12.dp),
                ) {
                    Icon(t.icon, null, tint = p.onTile, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(t.label), color = p.onTile, style = MaterialTheme.typography.labelMedium, maxLines = 2)
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
