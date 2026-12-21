package com.crazycircle.truthordare.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.crazycircle.truthordare.R
import com.crazycircle.truthordare.data.Achievement
import com.crazycircle.truthordare.data.CType
import com.crazycircle.truthordare.data.Card
import com.crazycircle.truthordare.data.Catalog
import com.crazycircle.truthordare.data.Codec
import com.crazycircle.truthordare.data.ContentRepo
import com.crazycircle.truthordare.data.CustomChallenge
import com.crazycircle.truthordare.data.HistoryEntry
import com.crazycircle.truthordare.data.Level
import com.crazycircle.truthordare.data.Mode
import com.crazycircle.truthordare.data.Points
import com.crazycircle.truthordare.data.Session
import com.crazycircle.truthordare.data.Stat
import com.crazycircle.truthordare.data.Store
import com.crazycircle.truthordare.data.Streak
import com.crazycircle.truthordare.data.TurnOrder
import com.crazycircle.truthordare.util.Feedback
import com.crazycircle.truthordare.util.Sfx
import kotlin.random.Random

enum class Tab { HOME, PLAY, REWARDS, SETTINGS }
enum class Tool { NONE, WHEEL, BOTTLE, BOX, RAPID, WILD, MINI, SCORES }

/** Everything the screens read, as Compose state, plus the actions that change it. */
class AppState(private val ctx: Context, val store: Store, val repo: ContentRepo, val fx: Feedback) {
    private val rnd = Random(System.nanoTime())

    var ready by mutableStateOf(false)
    var catalog: Catalog? = null
        private set

    var tab by mutableStateOf(Tab.HOME)
    var tool by mutableStateOf(Tool.NONE)
    var showSetup by mutableStateOf(false)
    var pickingMode by mutableStateOf(false)
    var setupMode by mutableStateOf(Mode.CLASSIC)
    var toast by mutableStateOf<String?>(null)

    var themePref by mutableStateOf(store.theme)
    var langPref by mutableStateOf(store.lang)
    var sound by mutableStateOf(store.sound)
    var vibration by mutableStateOf(store.vibration)
    var reminder by mutableStateOf(store.reminder)
    var reminderHour by mutableIntStateOf(store.reminderHour)
    var timerSeconds by mutableIntStateOf(store.timerSeconds)
    var defaultLevel by mutableStateOf(Level.of(store.defaultLevel))
    var adultOk by mutableStateOf(store.adultOk)

    var points by mutableIntStateOf(store.points)
    var streak by mutableStateOf(store.streak)
    var dailyDoneDay by mutableStateOf(store.dailyDoneDay)
    var stats by mutableStateOf(store.stats())
    var unlocked by mutableStateOf(store.unlocked)
    var favourites by mutableStateOf(store.favourites)
    var history by mutableStateOf(store.history)
    var customs by mutableStateOf(store.customs)
    var saved by mutableStateOf(store.sessions)
    var session by mutableStateOf(saved.firstOrNull { it.id == store.currentSessionId })
    /** Set when a solo game ends with a new best score, for the results screen. */
    var newBest by mutableStateOf(false)

    /** A card shown outside a game (daily surprise, favourites, wheel results without a game). */
    var looseCard by mutableStateOf<Card?>(null)

    init {
        fx.soundOn = sound
        fx.vibrationOn = vibration
    }

    /** Runs on a background thread. */
    fun loadContent() {
        repo.load(ContentRepo.contentLang(langPref))
        catalog = repo.catalog
    }

    val today: Long get() = ContentRepo.today()

    // ---------- text ----------
    fun text(card: Card): String = when {
        card.index >= 0 -> repo.text(card.index)
        card.kind == "custom" -> customs.firstOrNull { it.id == card.customId }?.text ?: ""
        card.kind == "wild" -> ctx.getString(wildRes(card.wild))
        else -> ""
    }

    fun textForKey(key: String): String = cardForKey(key)?.let { text(it) } ?: ""

    fun cardForKey(key: String): Card? {
        val parts = key.split(":")
        if (parts.size != 2) return null
        return when (parts[0]) {
            "i" -> parts[1].toIntOrNull()?.let { i ->
                val c = catalog ?: return null
                if (i in 0 until c.size) Card(c.typeOf(i).code, i) else null
            }
            "c" -> parts[1].toLongOrNull()?.let { id ->
                customs.firstOrNull { it.id == id }?.let { Card("custom", customId = it.id) }
            }
            "w" -> parts[1].toIntOrNull()?.let { Card("wild", wild = it.coerceIn(1, 12)) }
            else -> null
        }
    }

    fun kindLabel(kind: String): Int = when (kind) {
        "truth" -> R.string.type_truth
        "dare" -> R.string.type_dare
        "funny" -> R.string.type_funny
        "mini" -> R.string.type_mini
        "daily" -> R.string.type_daily
        "custom" -> R.string.type_custom
        else -> R.string.type_wild
    }

    fun dailyCard(): Card? {
        val c = catalog ?: return null
        val i = c.dailyIndex(today)
        return if (i >= 0) Card("daily", i) else null
    }

    // ---------- game ----------
    fun defaultNames(): List<String> =
        listOf(ctx.getString(R.string.player_default, 1), ctx.getString(R.string.player_default, 2))

    fun startGame(mode: Mode, level: Level, players: List<String>, order: TurnOrder, rounds: Int) {
        val names = players.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { defaultNames() }
        if (names.size > 1) store.players = names
        store.order = order.id
        store.rounds = rounds
        val s = Session.start(System.currentTimeMillis(), mode, level, names, order, rounds, rnd)
        saveSession(s)
        showSetup = false
        pickingMode = false
        tool = Tool.NONE
        tab = Tab.PLAY
        newBest = false
        fx.play(Sfx.POP)
    }

    fun quickPlay() {
        startGame(Mode.CLASSIC, defaultLevel, store.players.ifEmpty { defaultNames() }, TurnOrder.of(store.order), store.rounds)
    }

    /** Leaves the game but keeps it in Saved games. */
    fun saveAndExit() {
        session = null
        store.currentSessionId = -1
        tool = Tool.NONE
        pickingMode = true
    }

    fun resume(id: Long) {
        val s = saved.firstOrNull { it.id == id } ?: return
        session = s
        store.currentSessionId = s.id
        tab = Tab.PLAY
        tool = Tool.NONE
        showSetup = false
        pickingMode = false
        fx.play(Sfx.POP)
    }

    fun deleteSaved(id: Long) {
        saved = saved.filterNot { it.id == id }
        store.sessions = saved
        if (session?.id == id) { session = null; store.currentSessionId = -1 }
    }

    fun finishGame() {
        val s = session ?: return
        saveSession(s.copy(finished = true, card = null, revealed = true))
        onFinished(s)
    }

    private fun onFinished(s: Session) {
        newBest = false
        if (s.solo) {
            val score = s.players.firstOrNull()?.score ?: 0
            if (score > 0 && score > store.stat(Stat.SOLO_BEST)) {
                newBest = true
                store.setStat(Stat.SOLO_BEST, score)
                stats = store.stats()
            }
        }
        fx.play(Sfx.FANFARE)
        fx.buzz(80)
    }

    /** Closes the results screen; a finished game is not kept in Saved games. */
    fun leaveResults() {
        session?.let { deleteSaved(it.id) }
        session = null
        store.currentSessionId = -1
        tab = Tab.HOME
    }

    fun rematch() {
        val s = session ?: return
        deleteSaved(s.id)
        saveSession(s.rematch(System.currentTimeMillis(), rnd))
        newBest = false
        fx.play(Sfx.POP)
    }

    fun addPlayer(name: String) {
        val s = session ?: return
        if (s.players.size >= Session.MAX_PLAYERS) { toast = ctx.getString(R.string.max_players); return }
        saveSession(s.addPlayer(name))
    }

    fun renamePlayer(id: Int, name: String) { session?.let { saveSession(it.renamePlayer(id, name)) } }

    fun removePlayer(id: Int) {
        val s = session ?: return
        if (s.players.size <= 1) { toast = ctx.getString(R.string.need_one); return }
        saveSession(s.removePlayer(id))
    }

    fun setOrder(order: TurnOrder) {
        store.order = order.id
        session?.let { saveSession(it.copy(order = order)) }
    }

    private fun saveSession(s: Session?) {
        if (s == null) {
            session = null
            store.currentSessionId = -1
            return
        }
        val stamped = s.copy(updated = System.currentTimeMillis())
        session = stamped
        saved = Codec.upsert(saved, stamped)
        store.sessions = saved
        store.currentSessionId = stamped.id
    }

    private fun advance(s: Session) {
        val next = s.advance(rnd)
        saveSession(next)
        if (next.finished && !s.finished) onFinished(next)
    }

    fun draw(kind: String, hidden: Boolean = false): Card? {
        val s = session
        val mode = s?.mode ?: Mode.CLASSIC
        val level = s?.level ?: defaultLevel
        val card = makeCard(kind, mode, level, s?.seen?.toHashSet() ?: emptySet()) ?: return null
        if (s != null) saveSession(s.withCard(card, hidden || mode == Mode.MYSTERY)) else looseCard = card
        fx.play(Sfx.POP)
        fx.buzz(12)
        return card
    }

    fun makeCard(kind: String, mode: Mode, level: Level, seen: Set<Int>, rapid: Boolean = false): Card? {
        if (mode == Mode.CUSTOM || kind == "custom") {
            val pool = customs.filter { kind == "custom" || kind == "any" || it.kind == kind }.ifEmpty { customs }
            if (pool.isEmpty()) {
                toast = ctx.getString(R.string.custom_empty_play)
                return null
            }
            return Card("custom", customId = pool[rnd.nextInt(pool.size)].id)
        }
        if (kind == "wild") return Card("wild", wild = rnd.nextInt(1, 13))
        val c = catalog ?: return null
        val type = when (kind) {
            "truth" -> CType.TRUTH
            "dare" -> if (mode == Mode.FUNNY && rnd.nextInt(100) < 60) CType.FUNNY else CType.DARE
            "funny" -> CType.FUNNY
            "mini" -> CType.MINI
            else -> listOf(CType.TRUTH, CType.DARE, CType.FUNNY, CType.MINI)[rnd.nextInt(4)]
        }
        val i = c.pick(type, mode, level, seen, rnd, rapid)
        if (i < 0) return null
        return Card(c.typeOf(i).code, i)
    }

    /** Bottle: lands on someone fair (not the current player, not anyone who already played this round). */
    fun fairBottleIndex(): Int {
        val s = session ?: return -1
        val id = s.pickFair(rnd)
        return s.players.indexOfFirst { it.id == id }
    }

    fun setTurn(i: Int) {
        val s = session ?: return
        s.players.getOrNull(i)?.let { saveSession(s.setCurrent(it.id)) }
    }

    fun rapidDone(count: Int) {
        setBest(Stat.RAPID_BEST, count)
        if (count > 0) {
            points += count * 5
            store.points = points
            markActive()
        }
        session?.let { advance(it.score(count * 5, count > 0)) }
    }

    fun reveal() {
        session?.let { saveSession(it.copy(revealed = true)) }
        fx.play(Sfx.POP)
    }

    fun complete() {
        val s = session ?: return
        val card = s.card ?: return
        record(card, true)
        if (card.kind == "wild") applyWild(card.wild)
        val now = session ?: s
        advance(now.score(Points.forCard(card.kind), true))
    }

    fun skip(usePass: Boolean = false) {
        val s = session ?: return
        val card = s.card ?: return
        if (usePass && s.passes > 0) {
            advance(s.copy(passes = s.passes - 1))
            return
        }
        record(card, false)
        advance(s.score(0, false))
    }

    private fun applyWild(w: Int) {
        val s = session ?: return
        when (w) {
            3 -> saveSession(s.copy(passes = s.passes + 1))
            11 -> {
                saveSession(s.copy(direction = -s.direction))
                toast = ctx.getString(R.string.reverse_on)
            }
        }
    }

    /** Loose cards (daily surprise, favourites, tools outside a game) are recorded the same way. */
    fun completeLoose(done: Boolean) {
        val card = looseCard ?: return
        record(card, done)
        looseCard = null
    }

    private fun record(card: Card, done: Boolean) {
        val entry = HistoryEntry(card.key, card.kind, done, System.currentTimeMillis())
        history = (listOf(entry) + history).take(300)
        store.history = history
        if (done) {
            bump(Stat.COMPLETED)
            when (card.kind) {
                "truth" -> bump(Stat.TRUTHS)
                "dare" -> bump(Stat.DARES)
                "funny" -> bump(Stat.FUNNIES)
                "mini" -> bump(Stat.MINIS)
            }
            points += Points.forCard(card.kind)
            store.points = points
            markActive()
            fx.play(Sfx.DING)
            fx.buzz(25)
        } else {
            bump(Stat.SKIPPED)
            fx.play(Sfx.TICK)
        }
        checkAchievements()
    }

    private fun markActive() {
        streak = streak.onActivity(today)
        store.streak = streak
    }

    fun bump(stat: String, by: Int = 1) {
        store.setStat(stat, store.stat(stat) + by)
        stats = store.stats()
    }

    fun setBest(stat: String, value: Int) {
        if (value > store.stat(stat)) {
            store.setStat(stat, value)
            stats = store.stats()
        }
        checkAchievements()
    }

    fun checkAchievements() {
        stats = store.stats()
        val fresh = Achievement.newlyUnlocked(stats, unlocked)
        if (fresh.isNotEmpty()) {
            unlocked = unlocked + fresh.map { it.id }
            store.unlocked = unlocked
            toast = ctx.getString(R.string.unlocked_toast, ctx.getString(achievementTitle(fresh.first())))
            fx.play(Sfx.FANFARE)
            fx.buzz(60)
        }
    }

    fun completeDaily() {
        if (dailyDoneDay == today) return
        dailyDoneDay = today
        store.dailyDoneDay = today
        dailyCard()?.let { c ->
            history = (listOf(HistoryEntry(c.key, "daily", true, System.currentTimeMillis())) + history).take(300)
            store.history = history
        }
        bump(Stat.DAILY)
        bump(Stat.COMPLETED)
        points += Points.forCard("daily")
        store.points = points
        markActive()
        fx.play(Sfx.DING)
        fx.buzz(25)
        checkAchievements()
    }

    // ---------- favourites, customs, history ----------
    fun isFavourite(card: Card) = card.key in favourites

    fun toggleFavourite(card: Card) {
        favourites = if (isFavourite(card)) favourites - card.key else listOf(card.key) + favourites
        store.favourites = favourites
        if (isFavourite(card)) toast = ctx.getString(R.string.favourite_saved)
        fx.play(Sfx.TICK)
    }

    fun removeFavourite(key: String) {
        favourites = favourites - key
        store.favourites = favourites
    }

    fun addCustom(kind: String, text: String) {
        val t = text.trim().replace(Regex("\\s+"), " ")
        if (t.isEmpty()) return
        customs = customs + CustomChallenge(System.currentTimeMillis(), kind, t.take(240))
        store.customs = customs
        bump(Stat.CUSTOMS)
        checkAchievements()
    }

    fun deleteCustom(id: Long) {
        customs = customs.filterNot { it.id == id }
        store.customs = customs
        removeFavourite("c:$id")
    }

    fun clearHistory() {
        history = emptyList()
        store.history = history
    }

    fun resetProgress() {
        store.resetProgress()
        points = 0; streak = Streak(); dailyDoneDay = -1; stats = store.stats(); unlocked = emptySet()
        favourites = emptyList(); history = emptyList()
    }

    // ---------- settings ----------
    fun setSoundOn(v: Boolean) { sound = v; store.sound = v; fx.soundOn = v }
    fun setVibrationOn(v: Boolean) { vibration = v; store.vibration = v; fx.vibrationOn = v; if (v) fx.buzz(30) }
    fun setTheme(v: String) { themePref = v; store.theme = v }
    fun setTimer(v: Int) { timerSeconds = v; store.timerSeconds = v }
    fun setLevel(v: Level) { defaultLevel = v; store.defaultLevel = v.id }
    fun setReminderOn(on: Boolean) {
        reminder = on
        store.reminder = on
        com.crazycircle.truthordare.notify.Reminder.schedule(ctx)
    }

    fun changeReminderHour(h: Int) {
        reminderHour = h
        store.reminderHour = h
        com.crazycircle.truthordare.notify.Reminder.schedule(ctx)
    }

    fun confirmAdult() { adultOk = true; store.adultOk = true }

    companion object {
        fun wildRes(w: Int): Int = when (w) {
            1 -> R.string.wild_1; 2 -> R.string.wild_2; 3 -> R.string.wild_3; 4 -> R.string.wild_4
            5 -> R.string.wild_5; 6 -> R.string.wild_6; 7 -> R.string.wild_7; 8 -> R.string.wild_8
            9 -> R.string.wild_9; 10 -> R.string.wild_10; 11 -> R.string.wild_11; else -> R.string.wild_12
        }

        fun achievementTitle(a: Achievement): Int = when (a) {
            Achievement.FIRST -> R.string.a_first; Achievement.TEN -> R.string.a_ten
            Achievement.FIFTY -> R.string.a_fifty; Achievement.HUNDRED -> R.string.a_hundred
            Achievement.LEGEND -> R.string.a_legend; Achievement.STREAK3 -> R.string.a_streak3
            Achievement.STREAK7 -> R.string.a_streak7; Achievement.STREAK30 -> R.string.a_streak30
            Achievement.TRUTHS -> R.string.a_truths; Achievement.DARES -> R.string.a_dares
            Achievement.FUNNY -> R.string.a_funny; Achievement.MINI -> R.string.a_mini
            Achievement.WHEEL -> R.string.a_wheel; Achievement.BOTTLE -> R.string.a_bottle
            Achievement.BOX -> R.string.a_box; Achievement.RAPID -> R.string.a_rapid
            Achievement.CREATOR -> R.string.a_creator; Achievement.DAILY7 -> R.string.a_daily7
        }

        fun achievementDesc(a: Achievement): Int = when (a) {
            Achievement.FIRST -> R.string.a_first_d; Achievement.TEN -> R.string.a_ten_d
            Achievement.FIFTY -> R.string.a_fifty_d; Achievement.HUNDRED -> R.string.a_hundred_d
            Achievement.LEGEND -> R.string.a_legend_d; Achievement.STREAK3 -> R.string.a_streak3_d
            Achievement.STREAK7 -> R.string.a_streak7_d; Achievement.STREAK30 -> R.string.a_streak30_d
            Achievement.TRUTHS -> R.string.a_truths_d; Achievement.DARES -> R.string.a_dares_d
            Achievement.FUNNY -> R.string.a_funny_d; Achievement.MINI -> R.string.a_mini_d
            Achievement.WHEEL -> R.string.a_wheel_d; Achievement.BOTTLE -> R.string.a_bottle_d
            Achievement.BOX -> R.string.a_box_d; Achievement.RAPID -> R.string.a_rapid_d
            Achievement.CREATOR -> R.string.a_creator_d; Achievement.DAILY7 -> R.string.a_daily7_d
        }

        fun modeName(m: Mode): Int = when (m) {
            Mode.CLASSIC -> R.string.mode_classic; Mode.FUNNY -> R.string.mode_funny; Mode.KIDS -> R.string.mode_kids
            Mode.FAMILY -> R.string.mode_family; Mode.TEEN -> R.string.mode_teen; Mode.COLLEGE -> R.string.mode_college
            Mode.HOSTEL -> R.string.mode_hostel; Mode.FRIENDS -> R.string.mode_friends; Mode.COUPLES -> R.string.mode_couples
            Mode.PARTY -> R.string.mode_party; Mode.CRAZY -> R.string.mode_crazy; Mode.OFFICE -> R.string.mode_office
            Mode.MYSTERY -> R.string.mode_mystery; Mode.TRAVEL -> R.string.mode_travel; Mode.CUSTOM -> R.string.mode_custom
        }

        fun modeDesc(m: Mode): Int = when (m) {
            Mode.CLASSIC -> R.string.desc_classic; Mode.FUNNY -> R.string.desc_funny; Mode.KIDS -> R.string.desc_kids
            Mode.FAMILY -> R.string.desc_family; Mode.TEEN -> R.string.desc_teen; Mode.COLLEGE -> R.string.desc_college
            Mode.HOSTEL -> R.string.desc_hostel; Mode.FRIENDS -> R.string.desc_friends; Mode.COUPLES -> R.string.desc_couples
            Mode.PARTY -> R.string.desc_party; Mode.CRAZY -> R.string.desc_crazy; Mode.OFFICE -> R.string.desc_office
            Mode.MYSTERY -> R.string.desc_mystery; Mode.TRAVEL -> R.string.desc_travel; Mode.CUSTOM -> R.string.desc_custom
        }

        fun levelName(l: Level): Int = when (l) {
            Level.EASY -> R.string.level_easy; Level.MEDIUM -> R.string.level_medium; Level.HARD -> R.string.level_hard
        }
    }
}
