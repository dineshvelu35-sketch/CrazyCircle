package com.crazycircle.truthordare.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** One history row. */
data class HistoryEntry(val cardKey: String, val kind: String, val done: Boolean, val time: Long)

/** JSON encoding kept separate from SharedPreferences so it can be unit-tested. */
object Codec {
    fun session(s: Session): String = sessionObj(s).toString()

    fun sessionObj(s: Session): JSONObject = JSONObject().apply {
        put("v", 3)
        put("id", s.id)
        put("mode", s.mode.id)
        put("level", s.level.id)
        put("players", JSONArray().apply {
            s.players.forEach {
                put(JSONObject().put("id", it.id).put("n", it.name).put("t", it.turns).put("lp", it.lastPick).put("lr", it.pickRun))
            }
        })
        put("cur", s.current)
        put("order", s.order.id)
        put("round", s.round)
        put("played", JSONArray(s.playedThisRound))
        put("dir", s.direction)
        put("passes", s.passes)
        put("revealed", s.revealed)
        put("seen", JSONArray(s.seen))
        put("spun", s.spun)
        put("at", s.updated)
        s.card?.let { put("card", card(it)) }
    }

    fun session(json: String?): Session? = try {
        if (json.isNullOrBlank()) null else session(JSONObject(json))
    } catch (e: Exception) {
        null // a damaged save must never crash the app
    }

    fun session(o: JSONObject): Session? = try {
        val arr = o.getJSONArray("players")
        val players = List(arr.length()) { i ->
            val v = arr.get(i)
            if (v is JSONObject) Player(v.getInt("id"), v.getString("n"), v.optInt("t"), v.optString("lp"), v.optInt("lr"))
            else Player(i + 1, v.toString()) // version 1 saved plain names
        }.ifEmpty { listOf(Player(1, "1")) }
        val seen = o.optJSONArray("seen")?.let { a -> List(a.length()) { a.getInt(it) } } ?: emptyList()
        val played = o.optJSONArray("played")?.let { a -> List(a.length()) { a.getInt(it) } } ?: emptyList()
        val cur = if (o.has("cur")) o.getInt("cur") else players.getOrNull(o.optInt("turn"))?.id ?: players[0].id
        Session(
            id = o.optLong("id"),
            mode = Mode.of(o.getString("mode")),
            level = Level.of(o.getInt("level")),
            players = players,
            current = if (players.any { it.id == cur }) cur else players[0].id,
            order = TurnOrder.of(o.optString("order")),
            round = o.optInt("round", 1).coerceAtLeast(1),
            playedThisRound = played,
            direction = if (o.optInt("dir", 1) < 0) -1 else 1,
            passes = o.optInt("passes"),
            card = o.optJSONObject("card")?.let { card(it) },
            revealed = o.optBoolean("revealed", true),
            seen = seen,
            spun = o.optBoolean("spun"),
            updated = o.optLong("at"),
        )
    } catch (e: Exception) {
        null
    }

    fun sessions(list: List<Session>): String = JSONArray().apply { list.forEach { put(sessionObj(it)) } }.toString()

    fun sessions(json: String?): List<Session> = try {
        val a = JSONArray(json ?: "[]")
        // v2 kept finished games for the results screen; there are no results any more, so drop them
        (0 until a.length()).mapNotNull { a.optJSONObject(it)?.takeIf { o -> !o.optBoolean("fin") }?.let { o -> session(o) } }
    } catch (e: Exception) {
        emptyList()
    }

    /** Puts [s] first in the saved list, replacing any older copy of the same game, keeping at most [max]. */
    fun upsert(list: List<Session>, s: Session, max: Int = 8): List<Session> =
        (listOf(s) + list.filter { it.id != s.id }).take(max)

    fun card(c: Card): JSONObject = JSONObject().apply {
        put("k", c.kind); put("i", c.index); put("c", c.customId); put("w", c.wild); put("o", c.other)
    }

    fun card(o: JSONObject): Card = Card(o.getString("k"), o.optInt("i", -1), o.optLong("c"), o.optInt("w"), o.optInt("o"))

    fun history(list: List<HistoryEntry>): String = JSONArray().apply {
        list.forEach { put(JSONObject().put("k", it.cardKey).put("t", it.kind).put("d", it.done).put("at", it.time)) }
    }.toString()

    fun history(json: String?): List<HistoryEntry> = try {
        val a = JSONArray(json ?: "[]")
        List(a.length()) { i ->
            val o = a.getJSONObject(i)
            HistoryEntry(o.getString("k"), o.optString("t"), o.optBoolean("d"), o.optLong("at"))
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun customs(list: List<CustomChallenge>): String = JSONArray().apply {
        list.forEach { put(JSONObject().put("id", it.id).put("k", it.kind).put("x", it.text)) }
    }.toString()

    fun customs(json: String?): List<CustomChallenge> = try {
        val a = JSONArray(json ?: "[]")
        List(a.length()) { i ->
            val o = a.getJSONObject(i)
            CustomChallenge(o.getLong("id"), o.optString("k", "truth"), o.getString("x"))
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun stringList(json: String?): List<String> = try {
        val a = JSONArray(json ?: "[]")
        List(a.length()) { a.getString(it) }
    } catch (e: Exception) {
        emptyList()
    }

    fun stringList(list: List<String>): String = JSONArray(list).toString()
}

/** All local data. Nothing leaves the phone. */
class Store(ctx: Context) {
    val prefs: SharedPreferences = ctx.getSharedPreferences("crazycircle", Context.MODE_PRIVATE)

    // settings
    var theme: String
        get() = prefs.getString("theme", "system") ?: "system"
        set(v) = prefs.edit().putString("theme", v).apply()
    var lang: String
        get() = prefs.getString("lang", "system") ?: "system"
        set(v) { prefs.edit().putString("lang", v).commit() } // commit: the activity restarts right after
    var sound: Boolean
        get() = prefs.getBoolean("sound", true)
        set(v) = prefs.edit().putBoolean("sound", v).apply()
    var vibration: Boolean
        get() = prefs.getBoolean("vibration", true)
        set(v) = prefs.edit().putBoolean("vibration", v).apply()
    var timerSeconds: Int
        get() = prefs.getInt("timer", 30)
        set(v) = prefs.edit().putInt("timer", v).apply()
    var defaultLevel: Int
        get() = prefs.getInt("level", 1)
        set(v) = prefs.edit().putInt("level", v).apply()
    var adultOk: Boolean
        get() = prefs.getBoolean("adult_ok", false)
        set(v) = prefs.edit().putBoolean("adult_ok", v).apply()
    /** Turn order for new games. New key in 1.1.0 so everyone starts with the bottle; "random" = TurnOrder.BOTTLE. */
    var order: String
        get() = prefs.getString("turn_order", "random") ?: "random"
        set(v) = prefs.edit().putString("turn_order", v).apply()
    var rounds: Int
        get() = prefs.getInt("rounds", 0)
        set(v) = prefs.edit().putInt("rounds", v).apply()
    var players: List<String>
        get() = Codec.stringList(prefs.getString("players", null))
        set(v) = prefs.edit().putString("players", Codec.stringList(v)).apply()

    // progress
    var points: Int
        get() = prefs.getInt("points", 0)
        set(v) = prefs.edit().putInt("points", v).apply()
    var streak: Streak
        get() = Streak(prefs.getLong("streak_last", -1), prefs.getInt("streak_cur", 0), prefs.getInt("streak_best", 0))
        set(v) = prefs.edit().putLong("streak_last", v.lastDay).putInt("streak_cur", v.current)
            .putInt("streak_best", v.best).apply()
    var dailyDoneDay: Long
        get() = prefs.getLong("daily_done_day", -1)
        set(v) = prefs.edit().putLong("daily_done_day", v).apply()

    fun stat(name: String): Int = prefs.getInt("stat_$name", 0)
    fun setStat(name: String, v: Int) = prefs.edit().putInt("stat_$name", v).apply()
    fun stats(): Map<String, Int> = listOf(
        Stat.COMPLETED, Stat.SKIPPED, Stat.TRUTHS, Stat.DARES, Stat.FUNNIES, Stat.MINIS, Stat.WHEEL,
        Stat.BOTTLE, Stat.BOX, Stat.RAPID_BEST, Stat.CUSTOMS, Stat.DAILY, Stat.SOLO_BEST,
    ).associateWith { stat(it) } + (Stat.STREAK_BEST to streak.best)

    var unlocked: Set<String>
        get() = prefs.getStringSet("unlocked", emptySet())?.toSet() ?: emptySet()
        set(v) = prefs.edit().putStringSet("unlocked", v).apply()

    var favourites: List<String>
        get() = Codec.stringList(prefs.getString("favs", null))
        set(v) = prefs.edit().putString("favs", Codec.stringList(v)).apply()

    var history: List<HistoryEntry>
        get() = Codec.history(prefs.getString("history", null))
        set(v) = prefs.edit().putString("history", Codec.history(v.take(300))).apply()

    var customs: List<CustomChallenge>
        get() = Codec.customs(prefs.getString("customs", null))
        set(v) = prefs.edit().putString("customs", Codec.customs(v)).apply()

    /** Saved games, newest first. A version 1 single save is moved in on first read. */
    var sessions: List<Session>
        get() {
            val list = Codec.sessions(prefs.getString("sessions", null))
            val old = prefs.getString("session", null)
            if (old != null) {
                val migrated = Codec.session(old)?.let { Codec.upsert(list, it.copy(id = 1L)) } ?: list
                prefs.edit().remove("session").putString("sessions", Codec.sessions(migrated)).apply()
                return migrated
            }
            return list
        }
        set(v) = prefs.edit().putString("sessions", Codec.sessions(v)).apply()

    var currentSessionId: Long
        get() = prefs.getLong("current_session", -1)
        set(v) = prefs.edit().putLong("current_session", v).apply()

    /**
     * Cards already played, across every game, so a new game doesn't start with the same cards again.
     * Stored as indices with the catalog size they belong to; a new content build starts a fresh history.
     */
    fun loadPlayed(catalogSize: Int): LinkedHashSet<Int> {
        if (prefs.getInt("played_sig", -1) != catalogSize) return LinkedHashSet()
        val raw = prefs.getString("played", "") ?: ""
        return raw.split(',').mapNotNullTo(LinkedHashSet()) { it.toIntOrNull() }
    }

    fun savePlayed(catalogSize: Int, played: Collection<Int>) {
        prefs.edit().putInt("played_sig", catalogSize).putString("played", played.joinToString(",")).apply()
    }

    fun resetProgress() {
        val keep = listOf("theme", "lang", "sound", "vibration", "timer", "level",
            "adult_ok", "players", "customs", "turn_order", "sessions", "current_session")
        val e = prefs.edit()
        prefs.all.keys.filter { it !in keep }.forEach { e.remove(it) }
        e.apply()
    }
}
