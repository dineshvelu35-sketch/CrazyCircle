package com.crazycircle.truthordare.data

/** Streak, points, achievements and the saved game. Pure Kotlin so it is unit-tested. */

data class Streak(val lastDay: Long = -1, val current: Int = 0, val best: Int = 0) {
    /** Call when the player finishes something today. */
    fun onActivity(today: Long): Streak {
        if (lastDay == today) return this
        val next = if (lastDay == today - 1) current + 1 else 1
        return Streak(today, next, maxOf(best, next))
    }

    /** What to show today: a streak breaks once a whole day passes without play. */
    fun shown(today: Long): Int = if (lastDay >= today - 1) current else 0
}

object Points {
    fun forCard(kind: String): Int = when (kind) {
        "truth" -> 10
        "dare" -> 15
        "funny" -> 15
        "mini" -> 20
        "daily" -> 25
        "custom" -> 10
        else -> 5
    }
}

/** Stat counters stored in prefs. */
object Stat {
    const val COMPLETED = "completed"
    const val SKIPPED = "skipped"
    const val TRUTHS = "truths"
    const val DARES = "dares"
    const val FUNNIES = "funnies"
    const val MINIS = "minis"
    const val WHEEL = "wheel"
    const val BOTTLE = "bottle"
    const val BOX = "box"
    const val RAPID_BEST = "rapid_best"
    const val CUSTOMS = "customs"
    const val DAILY = "daily"
    const val STREAK_BEST = "streak_best"
}

enum class Achievement(val id: String, val stat: String, val target: Int) {
    FIRST("first", Stat.COMPLETED, 1),
    TEN("ten", Stat.COMPLETED, 10),
    FIFTY("fifty", Stat.COMPLETED, 50),
    HUNDRED("hundred", Stat.COMPLETED, 100),
    LEGEND("legend", Stat.COMPLETED, 500),
    STREAK3("streak3", Stat.STREAK_BEST, 3),
    STREAK7("streak7", Stat.STREAK_BEST, 7),
    STREAK30("streak30", Stat.STREAK_BEST, 30),
    TRUTHS("truths", Stat.TRUTHS, 25),
    DARES("dares", Stat.DARES, 25),
    FUNNY("funny", Stat.FUNNIES, 25),
    MINI("mini", Stat.MINIS, 25),
    WHEEL("wheel", Stat.WHEEL, 10),
    BOTTLE("bottle", Stat.BOTTLE, 10),
    BOX("box", Stat.BOX, 10),
    RAPID("rapid", Stat.RAPID_BEST, 10),
    CREATOR("creator", Stat.CUSTOMS, 5),
    DAILY7("daily7", Stat.DAILY, 7);

    companion object {
        fun newlyUnlocked(stats: Map<String, Int>, unlocked: Set<String>): List<Achievement> =
            entries.filter { it.id !in unlocked && (stats[it.stat] ?: 0) >= it.target }
    }
}

/** A card on the table. index >= 0 is a catalog line; otherwise it is a custom challenge or a wild card. */
data class Card(
    val kind: String,          // truth, dare, funny, mini, daily, custom, wild
    val index: Int = -1,
    val customId: Long = 0,
    val wild: Int = 0,         // 1..12
) {
    val key: String
        get() = when {
            index >= 0 -> "i:$index"
            kind == "custom" -> "c:$customId"
            else -> "w:$wild"
        }
}

data class CustomChallenge(val id: Long, val kind: String, val text: String)

data class Session(
    val mode: Mode,
    val level: Level,
    val players: List<String>,
    val turn: Int = 0,
    val turnsTaken: Int = 0,
    val direction: Int = 1,
    val passes: Int = 0,
    val card: Card? = null,
    val revealed: Boolean = true,
    val seen: List<Int> = emptyList(),
) {
    val round: Int get() = if (players.isEmpty()) 1 else turnsTaken / players.size + 1
    val currentPlayer: String get() = players.getOrElse(turn) { players.firstOrNull() ?: "" }

    fun nextTurn(): Session {
        val n = players.size.coerceAtLeast(1)
        return copy(turn = Math.floorMod(turn + direction, n), turnsTaken = turnsTaken + 1, card = null, revealed = true)
    }

    fun withCard(c: Card, hidden: Boolean): Session {
        val s = if (c.index >= 0) (seen + c.index).takeLast(MAX_SEEN) else seen
        return copy(card = c, revealed = !hidden, seen = s)
    }

    companion object {
        const val MAX_SEEN = 3000
    }
}
