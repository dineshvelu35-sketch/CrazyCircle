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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import com.crazycircle.truthordare.R
import com.crazycircle.truthordare.data.Level
import com.crazycircle.truthordare.data.Mode
import com.crazycircle.truthordare.util.Sfx

@Composable
fun PlayScreen(state: AppState, askAge: () -> Unit) {
    when {
        state.tool != Tool.NONE -> ToolScreen(state)
        state.showSetup -> SetupScreen(state, state.setupMode)
        state.session == null || state.pickingMode -> ModePicker(state, askAge)
        else -> GameScreen(state)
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
fun ModePicker(state: AppState, askAge: () -> Unit) {
    val p = pal()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(
            stringResource(R.string.pick_mode),
            onBack = if (state.session != null) ({ state.pickingMode = false }) else null,
        )
        Column(Modifier.padding(horizontal = 20.dp)) {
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
fun SetupScreen(state: AppState, mode: Mode) {
    val p = pal()
    var level by remember { mutableStateOf(if (mode == Mode.CRAZY && state.defaultLevel == Level.EASY) Level.HARD else state.defaultLevel) }
    val saved = state.store.players
    val defaultName = stringResource(R.string.player_default, 1)
    val names = remember {
        mutableStateListOf<String>().apply {
            if (saved.isNotEmpty()) addAll(saved) else { add(""); add("") }
        }
    }
    val playerFallback = (1..names.size.coerceAtLeast(2)).map { stringResource(R.string.player_default, it) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(stringResource(AppState.modeName(mode)), stringResource(AppState.modeDesc(mode)), onBack = { state.showSetup = false })
        Column(Modifier.padding(horizontal = 20.dp)) {
            SectionTitle(stringResource(R.string.level_title))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Level.entries.forEach { l ->
                    Chip(stringResource(AppState.levelName(l)), l == level, Modifier.weight(1f)) { level = l; state.fx.play(Sfx.TICK) }
                }
            }
            SectionTitle(stringResource(R.string.players_title))
            names.forEachIndexed { i, name ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { v -> if (i < names.size) names[i] = v.take(20) },
                        placeholder = { Text(playerFallback.getOrElse(i) { defaultName }) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = p.primary, unfocusedBorderColor = p.outline,
                            focusedTextColor = p.text, unfocusedTextColor = p.text,
                            focusedContainerColor = p.surface, unfocusedContainerColor = p.surface,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    if (names.size > 2) {
                        Spacer(Modifier.width(8.dp))
                        RoundIconButton(Ic.close, stringResource(R.string.remove_player), { if (i < names.size) names.removeAt(i) })
                    }
                }
            }
            if (names.size < 12) {
                SecondaryButton(stringResource(R.string.add_player), Modifier.fillMaxWidth(), Ic.plus) { names.add("") }
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(stringResource(R.string.start_game), Modifier.fillMaxWidth(), Ic.playTri) {
                val final = names.mapIndexed { i, n -> n.trim().ifEmpty { playerFallback.getOrElse(i) { "P${i + 1}" } } }
                state.startGame(mode, level, final)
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

@Composable
fun GameScreen(state: AppState) {
    val p = pal()
    val s = state.session ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(
            stringResource(AppState.modeName(s.mode)),
            stringResource(R.string.your_turn, s.currentPlayer) + " (" + stringResource(R.string.round, s.round) + ")",
            trailing = {
                RoundIconButton(Ic.grid, stringResource(R.string.change_mode), { state.pickingMode = true })
                Spacer(Modifier.width(8.dp))
                RoundIconButton(Ic.close, stringResource(R.string.end_game), { state.endGame() })
            },
        )
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(stringResource(R.string.pick_next), color = p.muted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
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
                    Modifier.fillMaxWidth().heightIn(min = 180.dp).clip(RoundedCornerShape(28.dp))
                        .border(2.dp, p.outline, RoundedCornerShape(28.dp)).padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.pick_next), color = p.muted, style = MaterialTheme.typography.titleMedium)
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
fun ToolRow(state: AppState) {
    val p = pal()
    val surprise = stringResource(R.string.surprise_hint)
    TOOLS.chunked(3).forEachIndexed { r, row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEachIndexed { c, t ->
                val color: Color = p.tiles[(r * 3 + c + 2) % p.tiles.size]
                Column(
                    Modifier.weight(1f).heightIn(min = 92.dp).clip(RoundedCornerShape(18.dp)).background(color)
                        .clickable {
                            if (t.tool == null) {
                                state.toast = surprise
                                state.tool = listOf(Tool.WHEEL, Tool.BOTTLE, Tool.BOX, Tool.WILD, Tool.MINI, Tool.RAPID).random()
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
        }
    }
}
