package com.crazycircle.truthordare.ui

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.crazycircle.truthordare.BuildConfig
import com.crazycircle.truthordare.R
import com.crazycircle.truthordare.data.Level
import com.crazycircle.truthordare.notify.Reminder
import com.crazycircle.truthordare.util.Links
import com.crazycircle.truthordare.util.Share

private enum class Pick { NONE, LANG, THEME, LEVEL, TIMER, HOUR, RESET }

@Composable
fun SettingsScreen(state: AppState, onLanguage: (String) -> Unit) {
    val p = pal()
    val ctx = LocalContext.current
    val act = ctx as? Activity
    var pick by remember { mutableStateOf(Pick.NONE) }
    var customs by remember { mutableStateOf(false) }
    val denied = stringResource(R.string.notif_denied)

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) state.setReminderOn(true) else { state.setReminderOn(false); state.toast = denied }
    }

    if (customs) {
        CustomChallenges(state) { customs = false }
        return
    }

    val langLabel = when (state.langPref) {
        "en" -> stringResource(R.string.lang_en); "ta" -> stringResource(R.string.lang_ta)
        "te" -> stringResource(R.string.lang_te); "hi" -> stringResource(R.string.lang_hi)
        else -> stringResource(R.string.lang_system)
    }
    val themeLabel = when (state.themePref) {
        "light" -> stringResource(R.string.theme_light); "dark" -> stringResource(R.string.theme_dark)
        else -> stringResource(R.string.theme_system)
    }
    val hourText = hourLabel(state.reminderHour)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(stringResource(R.string.settings_title))
        Column(Modifier.padding(horizontal = 20.dp)) {
            Group {
                Row1(Ic.globe, stringResource(R.string.language), langLabel) { pick = Pick.LANG }
                Divider()
                Row1(Ic.palette, stringResource(R.string.theme), themeLabel) { pick = Pick.THEME }
                Divider()
                Row1(Ic.levelUp, stringResource(R.string.default_level), stringResource(AppState.levelName(state.defaultLevel))) { pick = Pick.LEVEL }
                Divider()
                Row1(Ic.timer, stringResource(R.string.timer_length), stringResource(R.string.seconds, state.timerSeconds)) { pick = Pick.TIMER }
            }
            Spacer(Modifier.height(14.dp))
            Group {
                SwitchRow(Ic.speaker, stringResource(R.string.sound), state.sound) { state.setSoundOn(it) }
                Divider()
                SwitchRow(Ic.vibrate, stringResource(R.string.vibration), state.vibration) { state.setVibrationOn(it) }
                Divider()
                SwitchRow(Ic.bell, stringResource(R.string.reminder), state.reminder, stringResource(R.string.reminder_sub, hourText)) { on ->
                    if (on && Build.VERSION.SDK_INT >= 33 && !Reminder.canNotify(ctx)) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else state.setReminderOn(on)
                }
                if (state.reminder) {
                    Divider()
                    Row1(Ic.clock, stringResource(R.string.reminder_time), hourText) { pick = Pick.HOUR }
                }
            }
            Spacer(Modifier.height(14.dp))
            Group {
                Row1(Ic.pencil, stringResource(R.string.my_challenges), stringResource(R.string.my_challenges_sub, state.customs.size)) { customs = true }
            }
            Spacer(Modifier.height(14.dp))
            val referText = stringResource(R.string.refer_message, Links.REFER_URL)
            Group {
                Row1(Ic.userPlus, stringResource(R.string.refer), stringResource(R.string.refer_sub)) {
                    act?.let { Share.text(it, referText, whatsapp = true) }
                }
                Divider()
                Row1(Ic.share, stringResource(R.string.share_app), null) {
                    act?.let { Share.text(it, referText, whatsapp = false) }
                }
                Divider()
                Row1(Ic.grid, stringResource(R.string.explore), stringResource(R.string.explore_sub)) {
                    act?.let {
                        Share.openStore(
                            it,
                            "market://search?q=pub:" + Links.PUBLISHER,
                            "https://play.google.com/store/search?q=pub:" + Links.PUBLISHER.replace(" ", "%20") + "&c=apps",
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Group {
                Row1(Ic.trash, stringResource(R.string.reset_progress), null) { pick = Pick.RESET }
                Divider()
                Row1(Ic.info, stringResource(R.string.about), stringResource(R.string.about_text, BuildConfig.VERSION_NAME), chevron = false) {}
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.safety_note), color = p.muted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(28.dp))
        }
    }

    when (pick) {
        Pick.LANG -> Choice(
            stringResource(R.string.language),
            listOf("system" to stringResource(R.string.lang_system), "en" to stringResource(R.string.lang_en),
                "ta" to stringResource(R.string.lang_ta), "te" to stringResource(R.string.lang_te), "hi" to stringResource(R.string.lang_hi)),
            state.langPref, { pick = Pick.NONE },
        ) { v -> pick = Pick.NONE; if (v != state.langPref) onLanguage(v) }
        Pick.THEME -> Choice(
            stringResource(R.string.theme),
            listOf("system" to stringResource(R.string.theme_system), "light" to stringResource(R.string.theme_light),
                "dark" to stringResource(R.string.theme_dark)),
            state.themePref, { pick = Pick.NONE },
        ) { v -> pick = Pick.NONE; state.setTheme(v) }
        Pick.LEVEL -> Choice(
            stringResource(R.string.default_level),
            Level.entries.map { it.id.toString() to stringResource(AppState.levelName(it)) },
            state.defaultLevel.id.toString(), { pick = Pick.NONE },
        ) { v -> pick = Pick.NONE; state.setLevel(Level.of(v.toInt())) }
        Pick.TIMER -> Choice(
            stringResource(R.string.timer_length),
            listOf(15, 30, 45, 60, 90).map { it.toString() to stringResource(R.string.seconds, it) },
            state.timerSeconds.toString(), { pick = Pick.NONE },
        ) { v -> pick = Pick.NONE; state.setTimer(v.toInt()) }
        Pick.HOUR -> Choice(
            stringResource(R.string.reminder_time),
            listOf(7, 9, 12, 17, 19, 21).map { it.toString() to hourLabel(it) },
            state.reminderHour.toString(), { pick = Pick.NONE },
        ) { v ->
            pick = Pick.NONE
            state.changeReminderHour(v.toInt())
        }
        Pick.RESET -> AlertDialog(
            onDismissRequest = { pick = Pick.NONE },
            title = { Text(stringResource(R.string.reset_progress)) },
            text = { Text(stringResource(R.string.reset_confirm)) },
            confirmButton = { TextButton(onClick = { state.resetProgress(); pick = Pick.NONE }) { Text(stringResource(R.string.reset_progress)) } },
            dismissButton = { TextButton(onClick = { pick = Pick.NONE }) { Text(stringResource(R.string.cancel)) } },
        )
        Pick.NONE -> {}
    }
}

fun hourLabel(h: Int): String {
    val hh = if (h % 12 == 0) 12 else h % 12
    return "$hh:00 " + if (h < 12) "AM" else "PM"
}

@Composable
private fun Group(content: @Composable () -> Unit) {
    val p = pal()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.surface).border(1.dp, p.outline, RoundedCornerShape(20.dp))) {
        content()
    }
}

@Composable
private fun Row1(icon: ImageVector, title: String, value: String?, chevron: Boolean = true, onClick: () -> Unit) {
    val p = pal()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 58.dp).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = p.text, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, style = MaterialTheme.typography.titleMedium)
            if (value != null) Text(value, color = p.muted, style = MaterialTheme.typography.bodyMedium)
        }
        if (chevron) Icon(Ic.chevron, null, tint = p.muted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, on: Boolean, sub: String? = null, onChange: (Boolean) -> Unit) {
    val p = pal()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 58.dp).clickable { onChange(!on) }.padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics { contentDescription = title },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = p.text, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = p.text, style = MaterialTheme.typography.titleMedium)
            if (sub != null) Text(sub, color = p.muted, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(
            checked = on, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = p.primary, checkedThumbColor = p.onPrimary,
                uncheckedTrackColor = p.surface2, uncheckedThumbColor = p.muted, uncheckedBorderColor = p.muted,
            ),
        )
    }
}

@Composable
private fun Choice(
    title: String,
    options: List<Pair<String, String>>,
    current: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    val p = pal()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (value == current) p.surface2 else p.surface)
                            .clickable { onPick(value) }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, color = p.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        if (value == current) Icon(Ic.check, null, tint = p.primary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
        containerColor = p.surface,
    )
}

@Composable
private fun CustomChallenges(state: AppState, onBack: () -> Unit) {
    val p = pal()
    var text by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("truth") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopBar(stringResource(R.string.my_challenges), onBack = onBack)
        Column(Modifier.padding(horizontal = 20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(stringResource(R.string.type_truth), kind == "truth", Modifier.weight(1f)) { kind = "truth" }
                Chip(stringResource(R.string.type_dare), kind == "dare", Modifier.weight(1f)) { kind = "dare" }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(240) },
                placeholder = { Text(stringResource(R.string.challenge_hint)) },
                minLines = 2,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = p.primary, unfocusedBorderColor = p.outline,
                    focusedTextColor = p.text, unfocusedTextColor = p.text,
                    focusedContainerColor = p.surface, unfocusedContainerColor = p.surface,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton(stringResource(R.string.add_challenge), Modifier.fillMaxWidth(), Ic.plus) {
                if (text.isNotBlank()) { state.addCustom(kind, text); text = "" }
            }
            Spacer(Modifier.height(18.dp))
            if (state.customs.isEmpty()) {
                Text(stringResource(R.string.no_custom), color = p.muted, style = MaterialTheme.typography.bodyLarge)
            } else {
                Group {
                    state.customs.forEachIndexed { i, c ->
                        if (i > 0) Divider()
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(kindColor(c.kind, p)),
                                contentAlignment = Alignment.Center) {
                                Icon(kindIcon(c.kind), null, tint = p.onTile, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(c.text, color = p.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            RoundIconButton(Ic.trash, stringResource(R.string.delete), { state.deleteCustom(c.id) })
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}
