package com.crazycircle.truthordare.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** One history row. */
data class HistoryEntry(val cardKey: String, val kind: String, val done: Boolean, val time: Long)

/** JSON encoding kept separate from SharedPreferences so it can be unit-tested. */
object Codec {
    fun session(s: Session): String = JSONObject().apply {
        put("mode", s.mode.id)
        put("level", s.level.id)
        put("players", JSONArray(s.players))
        put("turn", s.turn)
        put("taken", s.turnsTaken)
        put("dir", s.direction)
        put("passes", s.passes)
        put("revealed", s.revealed)
        put("seen", JSONArray(s.seen))
        s.card?.let { put("card", card(it)) }
    }.toString()

    fun session(json: String?): Session? = try {
        if (json.isNullOrBlank()) null else {
            val o = JSONObject(json)
            val players = o.getJSONArray("players").let { a -> List(a.length()) { a.getString(it) } }
            val seen = o.optJSONArray("seen")?.let { a -> List(a.length()) { a.getInt(it) } } ?: emptyList()
            Session(
                mode = Mode.of(o.getString("mode")),
                level = Level.of(o.getInt("level")),
                players = players.ifEmpty { listOf("1", "2") },
                turn = o.optInt("turn"),
                turnsTaken = o.optInt("taken"),
                direction = if (o.optInt("dir", 1) < 0) -1 else 1,
                passes = o.optInt("passes"),
                card = o.optJSONObject("card")?.let { card(it) },
                revealed = o.optBoolean("revealed", true),
                seen = seen,
            )
        }
    } catch (e: Exception) {
        null // a damaged save must never crash the app
    }

    fun card(c: Card): JSONObject = JSONObject().apply {
        put("k", c.kind); put("i", c.index); put("c", c.customId); put("w", c.wild)
    }

    fun card(o: JSONObject): Card = Card(o.getString("k"), o.optInt("i", -1), o.optLong("c"), o.optInt("w"))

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
    var reminder: Boolean
        get() = prefs.getBoolean("reminder", false)
        set(v) = prefs.edit().putBoolean("reminder", v).apply()
    var reminderHour: Int
        get() = prefs.getInt("reminder_hour", 19)
        set(v) = prefs.edit().putInt("reminder_hour", v).apply()
    var timerSeconds: Int
        get() = prefs.getInt("timer", 30)
        set(v) = prefs.edit().putInt("timer", v).apply()
    var defaultLevel: Int
        get() = prefs.getInt("level", 1)
        set(v) = prefs.edit().putInt("level", v).apply()
    var adultOk: Boolean
        get() = prefs.getBoolean("adult_ok", false)
        set(v) = prefs.edit().putBoolean("adult_ok", v).apply()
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
        Stat.BOTTLE, Stat.BOX, Stat.RAPID_BEST, Stat.CUSTOMS, Stat.DAILY,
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

    var session: Session?
        get() = Codec.session(prefs.getString("session", null))
        set(v) {
            if (v == null) prefs.edit().remove("session").apply()
            else prefs.edit().putString("session", Codec.session(v)).apply()
        }

    fun resetProgress() {
        val keep = listOf("theme", "lang", "sound", "vibration", "reminder", "reminder_hour", "timer", "level",
            "adult_ok", "players", "customs")
        val e = prefs.edit()
        prefs.all.keys.filter { it !in keep }.forEach { e.remove(it) }
        e.apply()
    }
}
