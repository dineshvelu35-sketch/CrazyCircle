package com.crazycircle.truthordare.data

import kotlin.random.Random

/** Streak, achievements and the saved game. Pure Kotlin so it is unit-tested. */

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
    const val SOLO_BEST = "solo_best"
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
    BOTTLE("bottle", Stat.BOTTLE, 10),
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

/** One person at the table. Ids stay stable when names change or others leave. No scores: this is a party game. */
data class Player(
    val id: Int,
    val name: String,
    val turns: Int = 0,
    val lastPick: String = "",   // "truth" or "dare"
    val pickRun: Int = 0,        // how many times in a row they picked lastPick
)

/**
 * BOTTLE: the bottle is spun every turn and lands on someone fair. IN_ORDER: around the circle.
 * Ids are kept from v1 ("random" was the old shuffle) so saved games load.
 */
enum class TurnOrder(val id: String) {
    BOTTLE("random"), IN_ORDER("order");

    companion object {
        fun of(id: String?): TurnOrder = entries.firstOrNull { it.id == id } ?: BOTTLE
    }
}

/**
 * A game on one phone for 1 to 30 players. Pure Kotlin so turn picking is unit-tested.
 * Fairness: every player gets exactly one turn per round, and nobody gets two turns in a row.
 * With the bottle, each turn starts unspun; the bottle animation lands on [current], which was picked fairly.
 */
data class Session(
    val id: Long = 0,
    val mode: Mode,
    val level: Level,
    val players: List<Player>,
    val current: Int = players.firstOrNull()?.id ?: 0,
    val order: TurnOrder = TurnOrder.BOTTLE,
    val round: Int = 1,
    val playedThisRound: List<Int> = emptyList(),
    val direction: Int = 1,
    val passes: Int = 0,
    val card: Card? = null,
    val revealed: Boolean = true,
    val seen: List<Int> = emptyList(),
    val spun: Boolean = false,
    val updated: Long = 0,
) {
    val solo: Boolean get() = players.size <= 1
    val ids: List<Int> get() = players.map { it.id }
    fun player(id: Int): Player? = players.firstOrNull { it.id == id }
    val currentPlayerObj: Player? get() = player(current) ?: players.firstOrNull()
    val currentPlayer: String get() = currentPlayerObj?.name ?: ""
    val currentIndex: Int get() = players.indexOfFirst { it.id == current }.coerceAtLeast(0)

    /** True when the group still has to spin the bottle before this turn's card. */
    val needsSpin: Boolean get() = order == TurnOrder.BOTTLE && !solo && !spun && card == null

    fun withCard(c: Card, hidden: Boolean): Session {
        val s = if (c.index >= 0) (seen + c.index).takeLast(MAX_SEEN) else seen
        return copy(card = c, revealed = !hidden, seen = s, spun = true)
    }

    fun afterSpin(): Session = copy(spun = true)

    /**
     * Two truths (or two dares) in a row and the next pick must be the other one. Returns the pick the player
     * has to take this turn, or null if they can choose freely.
     */
    fun forcedPick(id: Int = current): String? {
        val p = player(id) ?: return null
        if (p.pickRun < MAX_SAME_PICK) return null
        return if (p.lastPick == "truth") "dare" else if (p.lastPick == "dare") "truth" else null
    }

    /** Records that the current player picked Truth or Dare. */
    fun chose(kind: String): Session {
        if (kind != "truth" && kind != "dare") return this
        return copy(players = players.map {
            when {
                it.id != current -> it
                it.lastPick == kind -> it.copy(pickRun = it.pickRun + 1)
                else -> it.copy(lastPick = kind, pickRun = 1)
            }
        })
    }

    /** Ends the current player's turn and picks who goes next. */
    fun advance(rnd: Random): Session {
        val all = this.ids
        if (all.isEmpty()) return this
        val me = current
        val counted = players.map { if (it.id == me) it.copy(turns = it.turns + 1) else it }
        var played = (playedThisRound + me).distinct().filter { it in all }
        var r = round
        if (all.all { it in played }) {
            r += 1
            played = emptyList()
        }
        val next = when {
            all.size == 1 -> all[0]
            order == TurnOrder.IN_ORDER -> all[Math.floorMod(currentIndex + direction, all.size)]
            else -> pickFair(rnd, played)
        }
        return copy(players = counted, current = next, round = r, playedThisRound = played, card = null,
            revealed = true, spun = false)
    }

    /** Someone who has not played this round and is not the current player. */
    fun pickFair(rnd: Random, played: List<Int> = playedThisRound): Int {
        val all = this.ids
        if (all.size <= 1) return all.firstOrNull() ?: current
        val pool = all.filter { it != current && it !in played }.ifEmpty { all.filter { it != current } }
        return pool[rnd.nextInt(pool.size)]
    }

    fun setCurrent(id: Int): Session = if (player(id) != null) copy(current = id) else this

    fun addPlayer(name: String): Session {
        if (players.size >= MAX_PLAYERS || name.isBlank()) return this
        val id = (players.maxOfOrNull { it.id } ?: 0) + 1
        return copy(players = players + Player(id, name.trim().take(MAX_NAME)))
    }

    fun renamePlayer(id: Int, name: String): Session =
        if (name.isBlank()) this
        else copy(players = players.map { if (it.id == id) it.copy(name = name.trim().take(MAX_NAME)) else it })

    fun removePlayer(id: Int): Session {
        if (players.size <= 1 || player(id) == null) return this
        val idx = players.indexOfFirst { it.id == id }
        val rest = players.filter { it.id != id }
        val nextCurrent = if (current == id) rest[idx % rest.size].id else current
        return copy(players = rest, current = nextCurrent, playedThisRound = playedThisRound.filter { it != id },
            card = if (current == id) null else card, spun = if (current == id) false else spun)
    }

    companion object {
        const val MAX_SEEN = 3000
        const val MAX_PLAYERS = 30
        const val MAX_NAME = 20
        const val MAX_SAME_PICK = 2

        fun start(id: Long, mode: Mode, level: Level, names: List<String>, order: TurnOrder, rnd: Random): Session {
            val players = names.map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_PLAYERS)
                .mapIndexed { i, n -> Player(i + 1, n.take(MAX_NAME)) }
            val first = if (order == TurnOrder.BOTTLE && players.size > 1) players[rnd.nextInt(players.size)].id
            else players.firstOrNull()?.id ?: 0
            return Session(id = id, mode = mode, level = level, players = players, current = first, order = order)
        }
    }
}
