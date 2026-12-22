package com.crazycircle.truthordare.ui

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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.crazycircle.truthordare.util.Sfx

@Composable
fun PlayScreen(state: AppState, askAge: () -> Unit) {
    val s = state.session
    when {
        state.tool == Tool.PLAYERS && s != null -> PlayersScreen(state, s)
        state.tool != Tool.NONE && state.tool != Tool.PLAYERS -> ToolScreen(state)
        state.showSetup -> SetupScreen(state, state.setupMode)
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
            onBack = if (state.session != null) ({ state.pickingMode = false }) else null,
        )
        Column(Modifier.padding(horizontal = 20.dp)) {
            val saved = state.saved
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
            (Mode.decks + Mode.CUSTOM).chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { m ->
                        Tile(
                            stringResource(AppState.modeName(m)), modeIcon(m), modeColor(m, p), Modifier.weight(1f),
                            subtitle = stringResource(AppState.modeDesc(m)),
                            badge = if (m.adult) "18+" else null,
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
                OrderChips(order) { order = it; state.fx.play(Sfx.TICK) }
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.order_hint), color = p.muted, style = MaterialTheme.typography.bodyMedium)
            }
            if (mode.adult) {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.consent_note), color = p.muted, style = MaterialTheme.typography.bodyMedium)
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
                state.startGame(mode, level, final, order)
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
fun OrderChips(order: TurnOrder, onPick: (TurnOrder) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip(stringResource(R.string.order_bottle), order == TurnOrder.BOTTLE, Modifier.weight(1f)) { onPick(TurnOrder.BOTTLE) }
        Chip(stringResource(R.string.order_in), order == TurnOrder.IN_ORDER, Modifier.weight(1f)) { onPick(TurnOrder.IN_ORDER) }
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(
            stringResource(AppState.modeName(s.mode)),
            stringResource(R.string.round, s.round),
            trailing = {
                if (!s.solo) {
                    RoundIconButton(Ic.friends, stringResource(R.string.players_title), { state.tool = Tool.PLAYERS })
                    Spacer(Modifier.width(8.dp))
                }
                RoundIconButton(Ic.close, stringResource(R.string.end_game), { leaving = true })
            },
        )
        Column(Modifier.padding(horizontal = 20.dp)) {
            if (s.needsSpin) {
                // Every group turn starts with the bottle. It lands on the player picked fairly for this turn.
                Text(stringResource(R.string.spin_to_pick), color = p.text, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.spin_to_pick_hint), color = p.muted, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                BottleSpinner(state, s.players.map { it.name }) { state.spinDone() }
                Spacer(Modifier.height(10.dp))
                PlayerStrip(state, s)
                Spacer(Modifier.height(24.dp))
            } else {
            TurnBanner(s)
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
            ToolRow(state)
            Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (leaving) LeaveDialog(state) { leaving = false }
}

@Composable
private fun TurnBanner(s: Session) {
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
            Text(stringResource(R.string.turn_pick_hint), color = p.onHero.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Who is at the table. Players who already had their turn this round are dimmed. */
@Composable
private fun PlayerStrip(state: AppState, s: Session) {
    val p = pal()
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        s.players.forEachIndexed { i, pl ->
            val on = pl.id == s.current && !s.needsSpin
            val done = pl.id in s.playedThisRound
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(if (on) p.surface else p.surface2)
                    .border(if (on) 2.dp else 1.dp, if (on) p.primary else p.outline, RoundedCornerShape(50))
                    .clickable { state.tool = Tool.PLAYERS }
                    .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(i, pl.name, 28)
                Spacer(Modifier.width(6.dp))
                Text(pl.name, color = if (done) p.muted else p.text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

@Composable
private fun LeaveDialog(state: AppState, onClose: () -> Unit) {
    val p = pal()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.end_title)) },
        text = {
            Column {
                Text(stringResource(R.string.end_body))
                Spacer(Modifier.height(16.dp))
                PrimaryButton(stringResource(R.string.save_exit), Modifier.fillMaxWidth(), Ic.check) { onClose(); state.saveAndExit() }
                Spacer(Modifier.height(10.dp))
                SecondaryButton(stringResource(R.string.end_no_save), Modifier.fillMaxWidth(), Ic.close) { onClose(); state.endGame() }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
        containerColor = p.surface,
    )
}

// ---------------- players ----------------
@Composable
fun PlayersScreen(state: AppState, s: Session) {
    val p = pal()
    var renaming by remember { mutableStateOf<Player?>(null) }
    var newName by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(stringResource(R.string.players_title), stringResource(R.string.players_count, s.players.size), onBack = { state.tool = Tool.NONE })
        Column(Modifier.padding(horizontal = 20.dp)) {
            if (!s.solo) {
                OrderChips(s.order) { state.setOrder(it) }
                Spacer(Modifier.height(12.dp))
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.surface).border(1.dp, p.outline, RoundedCornerShape(20.dp))) {
                s.players.forEachIndexed { seat, pl ->
                    if (seat > 0) Divider()
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(seat, pl.name, 38, ring = pl.id == s.current)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(pl.name, color = p.text, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(
                                stringResource(if (pl.id in s.playedThisRound) R.string.played_this_round else R.string.waiting_turn),
                                color = p.muted, style = MaterialTheme.typography.labelMedium,
                            )
                        }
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
            } else {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.max_players), color = p.muted, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(18.dp))
            PrimaryButton(stringResource(R.string.back_to_game), Modifier.fillMaxWidth(), Ic.playTri) { state.tool = Tool.NONE }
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

// ---------------- tools grid ----------------
data class ToolDef(val tool: Tool?, val label: Int, val icon: ImageVector)

// The bottle is not here: in a group game every turn already starts with it.
val TOOLS = listOf(
    ToolDef(Tool.WHEEL, R.string.tool_wheel, Ic.wheel),
    ToolDef(Tool.BOX, R.string.tool_box, Ic.box),
    ToolDef(Tool.WILD, R.string.tool_wild, Ic.cards),
    ToolDef(null, R.string.tool_surprise, Ic.shuffle),
    ToolDef(Tool.MINI, R.string.tool_mini, Ic.puzzle),
)

@Composable
fun ToolRow(state: AppState) {
    val p = pal()
    val surprise = stringResource(R.string.surprise_hint)
    val tools = TOOLS
    tools.chunked(3).forEachIndexed { r, row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEachIndexed { c, t ->
                val color: Color = p.tiles[(r * 3 + c + 2) % p.tiles.size]
                Column(
                    Modifier.weight(1f).heightIn(min = 92.dp).clip(RoundedCornerShape(18.dp)).background(color)
                        .clickable {
                            if (t.tool == null) {
                                state.toast = surprise
                                state.tool = listOf(Tool.WHEEL, Tool.BOX, Tool.WILD, Tool.MINI, Tool.RAPID).random()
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
