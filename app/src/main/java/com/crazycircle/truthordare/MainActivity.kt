package com.crazycircle.truthordare

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.crazycircle.truthordare.data.ContentRepo
import com.crazycircle.truthordare.data.LocaleHelper
import com.crazycircle.truthordare.data.Mode
import com.crazycircle.truthordare.data.Store
import com.crazycircle.truthordare.ui.AppState
import com.crazycircle.truthordare.ui.ChallengeCard
import com.crazycircle.truthordare.ui.CrazyTheme
import com.crazycircle.truthordare.ui.HomeScreen
import com.crazycircle.truthordare.ui.Ic
import com.crazycircle.truthordare.ui.MidnightCharm
import com.crazycircle.truthordare.ui.PlayScreen
import com.crazycircle.truthordare.ui.PrimaryButton
import com.crazycircle.truthordare.ui.RewardsScreen
import com.crazycircle.truthordare.ui.SecondaryButton
import com.crazycircle.truthordare.ui.SettingsScreen
import com.crazycircle.truthordare.ui.SunshinePop
import com.crazycircle.truthordare.ui.Tab
import com.crazycircle.truthordare.ui.Tool
import com.crazycircle.truthordare.ui.openMode
import com.crazycircle.truthordare.ui.pal
import com.crazycircle.truthordare.util.Feedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var fx: Feedback? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Belt and braces for the theme inversion bug: some phones apply "dark mode for all apps" to the window
        // itself. Switching force-dark off on the decor view stops them repainting our colours.
        if (android.os.Build.VERSION.SDK_INT >= 29) window.decorView.isForceDarkAllowed = false
        // The daily reminder was removed in 1.2.0; drop its notification channel from older installs.
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            (getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager)?.deleteNotificationChannel("daily")
        }
        val store = Store(this)
        // Paint the very first frame in the theme the app will use, so there is no light/dark flash and the
        // status bar icons are right from the start (before this, Compose fixed them a frame later).
        val startDark = when (store.theme) {
            "light" -> false
            "dark" -> true
            else -> (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        val clear = android.graphics.Color.TRANSPARENT
        val bars = if (startDark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        window.setBackgroundDrawable(ColorDrawable((if (startDark) MidnightCharm else SunshinePop).bg.toArgb()))
        val feedback = Feedback(this).also { fx = it }
        val state = AppState(this, store, ContentRepo(applicationContext), feedback)
        setContent {
            App(state, this) { lang ->
                store.lang = lang
                recreate()
            }
        }
    }

    override fun onDestroy() {
        fx?.release()
        super.onDestroy()
    }
}

@Composable
fun App(state: AppState, activity: ComponentActivity, onLanguage: (String) -> Unit) {
    val dark = when (state.themePref) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val palette = if (dark) MidnightCharm else SunshinePop

    // Keep the system bars and window in step with our theme (no auto-inversion, readable icons).
    LaunchedEffect(dark) {
        val clear = android.graphics.Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        activity.window.setBackgroundDrawable(ColorDrawable(palette.bg.toArgb()))
    }

    LaunchedEffect(Unit) {
        try {
            withContext(Dispatchers.IO) { state.loadContent() }
        } catch (e: Exception) {
            // assets are bundled; if this ever fails the app still opens with an empty deck
        }
        state.ready = true
    }

    var askAge by remember { mutableStateOf(false) }

    BackHandler(enabled = !(state.tab == Tab.HOME && state.tool == Tool.NONE && state.looseCard == null)) {
        when {
            state.looseCard != null && state.tool == Tool.NONE -> state.looseCard = null
            state.tool != Tool.NONE -> {
                if (state.session == null) state.looseCard = null
                state.tool = Tool.NONE
            }
            state.tab == Tab.PLAY && state.showSetup -> state.showSetup = false
            state.tab == Tab.PLAY && state.pickingMode && state.session != null -> state.pickingMode = false
            else -> state.tab = Tab.HOME
        }
    }

    CrazyTheme(palette) {
        Box(Modifier.fillMaxSize().background(palette.bg)) {
            if (!state.ready) {
                Loading()
            } else {
                Scaffold(
                    containerColor = palette.bg,
                    bottomBar = { BottomNav(state) },
                ) { pad ->
                    Box(Modifier.fillMaxSize().padding(pad)) {
                        when (state.tab) {
                            Tab.HOME -> HomeScreen(state, dark) { askAge = true }
                            Tab.PLAY -> PlayScreen(state) { askAge = true }
                            Tab.REWARDS -> RewardsScreen(state)
                            Tab.SETTINGS -> SettingsScreen(state, onLanguage)
                        }
                    }
                }
            }
            ToastHost(state, Modifier.align(Alignment.BottomCenter).padding(bottom = 110.dp))
        }

        if (askAge) {
            AlertDialog(
                onDismissRequest = { askAge = false },
                title = { Text(stringResource(R.string.age_title)) },
                text = { Text(stringResource(R.string.age_body)) },
                confirmButton = {
                    TextButton(onClick = {
                        askAge = false
                        state.confirmAdult()
                        openMode(state, state.pendingAdult ?: Mode.COUPLES_18) {}
                    }) { Text(stringResource(R.string.age_yes)) }
                },
                dismissButton = { TextButton(onClick = { askAge = false }) { Text(stringResource(R.string.age_no)) } },
                containerColor = palette.surface,
            )
        }

        val loose = state.looseCard
        if (loose != null && state.tool == Tool.NONE) {
            Dialog(onDismissRequest = { state.looseCard = null }) {
                Column {
                    ChallengeCard(state, loose)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton(stringResource(R.string.skip), Modifier.weight(1f), Ic.skip) { state.completeLoose(false) }
                        PrimaryButton(stringResource(R.string.completed), Modifier.weight(1f), Ic.check) { state.completeLoose(true) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Loading() {
    val p = pal()
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.ic_logo), null, modifier = Modifier.size(120.dp))
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.loading), color = p.muted, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun BottomNav(state: AppState) {
    val p = pal()
    val items = listOf(
        Triple(Tab.HOME, R.string.tab_home, Ic.home),
        Triple(Tab.PLAY, R.string.tab_play, Ic.play),
        Triple(Tab.REWARDS, R.string.tab_rewards, Ic.trophy),
        Triple(Tab.SETTINGS, R.string.tab_settings, Ic.gear),
    )
    Column(Modifier.fillMaxWidth().background(p.surface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(p.outline))
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.forEach { (tab, label, icon) ->
                val on = state.tab == tab
                val text = stringResource(label)
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) p.navActive else p.surface)
                        .clickable {
                            if (tab == Tab.PLAY && state.tab == Tab.PLAY && state.tool != Tool.NONE) state.tool = Tool.NONE
                            state.tab = tab
                        }
                        .padding(vertical = 8.dp)
                        .semantics { contentDescription = text },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(icon, null, tint = p.text, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(3.dp))
                    com.crazycircle.truthordare.ui.FitText(text, MaterialTheme.typography.labelMedium, p.text)
                }
            }
        }
    }
}

@Composable
private fun ToastHost(state: AppState, modifier: Modifier) {
    val p = pal()
    val msg = state.toast
    var last by remember { mutableStateOf("") }
    if (msg != null) last = msg
    LaunchedEffect(msg) {
        if (msg != null) {
            delay(3500)
            if (state.toast == msg) state.toast = null
        }
    }
    AnimatedVisibility(msg != null, modifier = modifier, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
        Box(
            Modifier.padding(horizontal = 24.dp).clip(RoundedCornerShape(16.dp)).background(p.text)
                .clickable { state.toast = null }.padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Text(last, color = p.bg, style = MaterialTheme.typography.labelLarge)
        }
    }
}
