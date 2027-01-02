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
import com.crazycircle.truthordare.data.Session
import com.crazycircle.truthordare.data.Stat
import com.crazycircle.truthordare.data.Store
import com.crazycircle.truthordare.data.Streak
import com.crazycircle.truthordare.data.TurnOrder
import com.crazycircle.truthordare.util.Feedback
import com.crazycircle.truthordare.util.Sfx
import kotlin.random.Random

enum class Tab { HOME, PLAY, REWARDS, SETTINGS }
enum class Tool { NONE, PLAYERS }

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
    var timerSeconds by mutableIntStateOf(store.timerSeconds)
    var defaultLevel by mutableStateOf(Level.of(store.defaultLevel))
    var adultOk by mutableStateOf(store.adultOk)
    /** The 18+ deck someone tapped before confirming their age. */
    var pendingAdult by mutableStateOf<Mode?>(null)

    var streak by mutableStateOf(store.streak)
    var dailyDoneDay by mutableStateOf(store.dailyDoneDay)
    var stats by mutableStateOf(store.stats())
    var unlocked by mutableStateOf(store.unlocked)
    var favourites by mutableStateOf(store.favourites)
    var history by mutableStateOf(store.history)
    var customs by mutableStateOf(store.customs)
    var saved by mutableStateOf(store.sessions)
    var session by mutableStateOf(saved.firstOrNull { it.id == store.currentSessionId })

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
        catalog?.let { played = store.loadPlayed(it.size) }
    }

    /** Cards dealt in any game so far. Nothing repeats until a deck's pool for that level runs out. */
    private var played: LinkedHashSet<Int> = LinkedHashSet()

    private fun remember(c: Catalog, i: Int, type: CType, mode: Mode, level: Level, group: Boolean) {
        if (i in played) {
            // The pool ran out: start its cycle again, but keep everything else remembered.
            played.removeAll(c.candidates(type, mode, level, group).toSet())
        }
        played.remove(i)
        played.add(i)
        while (played.size > MAX_PLAYED) played.remove(played.first())
        store.savePlayed(c.size, played)
    }

    val today: Long get() = ContentRepo.today()

    // ---------- text ----------
    fun text(card: Card): String {
        val t = when {
            card.index >= 0 -> repo.text(card.index)
            card.kind == "custom" -> customs.firstOrNull { it.id == card.customId }?.text ?: ""
            card.kind == "wild" -> ctx.getString(wildRes(card.wild))
            else -> ""
        }
        if (!t.contains("{name}")) return t
        // Dares name the other player picked for this card; outside a game (history, favourites) say "your friend"
        val name = session?.player(card.other)?.name ?: ctx.getString(R.string.name_fallback)
        return t.replace("{name}", name)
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

    fun startGame(mode: Mode, level: Level, players: List<String>, order: TurnOrder) {
        val names = players.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { defaultNames() }
        if (names.size > 1) store.players = names
        store.order = order.id
        setLevel(level)   // remembered for Quick play; the setup screen is the only place to pick a level
        val s = Session.start(System.currentTimeMillis(), mode, level, names, order, rnd)
        saveSession(s)
        showSetup = false
        pickingMode = false
        tool = Tool.NONE
        tab = Tab.PLAY
        fx.play(Sfx.POP)
    }

    fun quickPlay() {
        startGame(Mode.CLASSIC, defaultLevel, store.players.ifEmpty { defaultNames() }, TurnOrder.of(store.order))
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

    /** Ends the game without saving it. No scores, no winner: everyone just had fun. */
    fun endGame() {
        session?.let { deleteSaved(it.id) }
        session = null
        store.currentSessionId = -1
        tool = Tool.NONE
        tab = Tab.HOME
        fx.play(Sfx.WHOOSH)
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
        saveSession(s.advance(rnd))
    }

    fun draw(kind: String, hidden: Boolean = false): Card? {
        val s = session
        val mode = s?.mode ?: Mode.CLASSIC
        val level = s?.level ?: defaultLevel
        // Two of the same in a row? Then this turn has to be the other one.
        val forced = s?.forcedPick()
        if (forced != null && forced != kind) {
            toast = ctx.getString(if (forced == "truth") R.string.forced_truth else R.string.forced_dare, s.currentPlayer)
            fx.buzz(40)
            return null
        }
        val group = s != null && !s.solo
        var card = makeCard(kind, mode, level, s?.seen?.toHashSet() ?: emptySet(), group = group) ?: return null
        if (s != null && group && card.index >= 0 && catalog?.needsName(card.index) == true) {
            val others = s.players.filter { it.id != s.current }
            if (others.isNotEmpty()) card = card.copy(other = others[rnd.nextInt(others.size)].id)
        }
        if (s != null) saveSession(s.chose(kind).withCard(card, hidden)) else looseCard = card
        fx.play(Sfx.POP)
        fx.buzz(12)
        return card
    }

    fun makeCard(kind: String, mode: Mode, level: Level, seen: Set<Int>, rapid: Boolean = false, group: Boolean = false): Card? {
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
        // Truth deals truths, Dare deals dares. Nothing else.
        val type = if (kind == "truth") CType.TRUTH else CType.DARE
        val recent = session?.seen?.takeLast(RECENT_FAMILIES)?.mapNotNull { c.family(it) }?.toSet() ?: emptySet()
        val i = c.pick(type, mode, level, seen + played, rnd, rapid, group = group, recentFamilies = recent)
        if (i < 0) {
            toast = ctx.getString(R.string.no_cards_level)
            return null
        }
        remember(c, i, type, mode, level, group)
        return Card(c.typeOf(i).code, i)
    }

    /**
     * Where the bottle should stop. At the start of a bottle turn the next player was already picked fairly
     * (one turn each per round, never twice in a row), so the bottle lands on them.
     */
    fun fairBottleIndex(): Int {
        val s = session ?: return -1
        if (s.needsSpin) return s.currentIndex
        val id = s.pickFair(rnd)
        return s.players.indexOfFirst { it.id == id }
    }

    /** Called when the turn's bottle spin stops. */
    fun spinDone() {
        val s = session ?: return
        bump(Stat.BOTTLE)
        saveSession(s.afterSpin())
        checkAchievements()
    }

    fun setTurn(i: Int) {
        val s = session ?: return
        s.players.getOrNull(i)?.let { saveSession(s.setCurrent(it.id)) }
    }

    fun rapidDone(count: Int) {
        setBest(Stat.RAPID_BEST, count)
        if (count > 0) markActive()
        session?.let { advance(it) }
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
        advance(session ?: s)
    }

    /** Skip is always there, for any card, no questions asked. A free pass from a wild card is used up first. */
    fun skip() {
        val s = session ?: return
        val card = s.card ?: return
        if (s.passes > 0) {
            advance(s.copy(passes = s.passes - 1))
            return
        }
        record(card, false)
        advance(s)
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
        markActive()
        fx.play(Sfx.DING)
        fx.buzz(25)
        checkAchievements()
    }

    // ---------- favourites, customs, history ----------
    fun isFavourite(card: Card) = card.key in favourites

    /** Touching dares carry a "Both say yes first" tag. */
    fun isContact(card: Card): Boolean =
        card.index >= 0 && (card.kind == "dare") && catalog?.isContact(card.index) == true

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
        streak = Streak(); dailyDoneDay = -1; stats = store.stats(); unlocked = emptySet()
        favourites = emptyList(); history = emptyList()
    }

    // ---------- settings ----------
    fun setSoundOn(v: Boolean) { sound = v; store.sound = v; fx.soundOn = v }
    fun setVibrationOn(v: Boolean) { vibration = v; store.vibration = v; fx.vibrationOn = v; if (v) fx.buzz(30) }
    fun setTheme(v: String) { themePref = v; store.theme = v }
    fun setTimer(v: Int) { timerSeconds = v; store.timerSeconds = v }
    fun setLevel(v: Level) { defaultLevel = v; store.defaultLevel = v.id }

    fun confirmAdult() { adultOk = true; store.adultOk = true }

    companion object {
        const val MAX_PLAYED = 12000
        const val RECENT_FAMILIES = 6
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
            Achievement.BOTTLE -> R.string.a_bottle; Achievement.CREATOR -> R.string.a_creator
        }

        fun modeName(m: Mode): Int = when (m) {
            Mode.CLASSIC -> R.string.mode_classic; Mode.KIDS -> R.string.mode_kids
            Mode.FAMILY -> R.string.mode_family; Mode.TEENS -> R.string.mode_teen
            Mode.FRIENDS -> R.string.mode_friends; Mode.FRIENDS_FUNNY -> R.string.mode_funny
            Mode.FRIENDS_18 -> R.string.mode_friends18; Mode.BEST_FRIENDS -> R.string.mode_bestfriends
            Mode.COLLEGE -> R.string.mode_college; Mode.HOSTEL -> R.string.mode_hostel
            Mode.COUPLES_ROMANTIC -> R.string.mode_couples; Mode.COUPLES_18 -> R.string.mode_couples18
            Mode.PARTY -> R.string.mode_party; Mode.CRAZY -> R.string.mode_crazy
            Mode.OFFICE -> R.string.mode_office; Mode.TRAVEL -> R.string.mode_travel
            Mode.CUSTOM -> R.string.mode_custom
        }

        fun levelName(l: Level): Int = when (l) {
            Level.EASY -> R.string.level_easy; Level.MEDIUM -> R.string.level_medium; Level.HARD -> R.string.level_hard
        }
    }
}
