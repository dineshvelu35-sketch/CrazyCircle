package com.crazycircle.truthordare.data

import kotlin.random.Random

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

/** One person at the table. Ids stay stable when names change or others leave. */
data class Player(
    val id: Int,
    val name: String,
    val score: Int = 0,
    val done: Int = 0,
    val skipped: Int = 0,
    val turns: Int = 0,
)

enum class TurnOrder(val id: String) {
    IN_ORDER("order"), RANDOM("random");

    companion object {
        fun of(id: String?): TurnOrder = entries.firstOrNull { it.id == id } ?: IN_ORDER
    }
}

/**
 * A game on one phone for 1 to 30 players. Pure Kotlin: turn picking, scores and winners are unit-tested.
 * Fairness: every player gets exactly one turn per round, and nobody gets two turns in a row.
 */
data class Session(
    val id: Long = 0,
    val mode: Mode,
    val level: Level,
    val players: List<Player>,
    val current: Int = players.firstOrNull()?.id ?: 0,
    val order: TurnOrder = TurnOrder.IN_ORDER,
    val round: Int = 1,
    val playedThisRound: List<Int> = emptyList(),
    val roundLimit: Int = 0,
    val direction: Int = 1,
    val passes: Int = 0,
    val card: Card? = null,
    val revealed: Boolean = true,
    val seen: List<Int> = emptyList(),
    val finished: Boolean = false,
    val updated: Long = 0,
) {
    val solo: Boolean get() = players.size <= 1
    val ids: List<Int> get() = players.map { it.id }
    fun player(id: Int): Player? = players.firstOrNull { it.id == id }
    val currentPlayerObj: Player? get() = player(current) ?: players.firstOrNull()
    val currentPlayer: String get() = currentPlayerObj?.name ?: ""
    val currentIndex: Int get() = players.indexOfFirst { it.id == current }.coerceAtLeast(0)

    /** Players by score (ties: more done, then fewer skipped, then seat order). */
    fun ranking(): List<Player> = players.withIndex().sortedWith(
        compareByDescending<IndexedValue<Player>> { it.value.score }
            .thenByDescending { it.value.done }
            .thenBy { it.value.skipped }
            .thenBy { it.index }
    ).map { it.value }

    fun winners(): List<Player> {
        val top = players.maxOfOrNull { it.score } ?: return emptyList()
        return players.filter { it.score == top }
    }

    fun leader(): Player? = winners().takeIf { it.size == 1 && it[0].score > 0 }?.first()

    fun withCard(c: Card, hidden: Boolean): Session {
        val s = if (c.index >= 0) (seen + c.index).takeLast(MAX_SEEN) else seen
        return copy(card = c, revealed = !hidden, seen = s)
    }

    /** Records the current player's result for this turn. */
    fun score(points: Int, done: Boolean): Session = copy(players = players.map {
        if (it.id != current) it else it.copy(
            score = it.score + if (done) points else 0,
            done = it.done + if (done) 1 else 0,
            skipped = it.skipped + if (done) 0 else 1,
            turns = it.turns + 1,
        )
    })

    fun addPoints(playerId: Int, points: Int): Session =
        copy(players = players.map { if (it.id == playerId) it.copy(score = it.score + points) else it })

    /** Moves to the next player. Ends the game when the round limit is passed. */
    fun advance(rnd: Random): Session {
        val all = this.ids
        if (all.isEmpty()) return this
        var played = (playedThisRound + current).distinct().filter { it in all }
        var r = round
        if (all.all { it in played }) {
            r += 1
            played = emptyList()
        }
        if (roundLimit in 1 until r) {
            return copy(round = roundLimit, playedThisRound = all, finished = true, card = null, revealed = true)
        }
        val next = when {
            all.size == 1 -> all[0]
            order == TurnOrder.IN_ORDER -> all[Math.floorMod(currentIndex + direction, all.size)]
            else -> pickFair(rnd, played)
        }
        return copy(current = next, round = r, playedThisRound = played, card = null, revealed = true)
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
            card = if (current == id) null else card)
    }

    /** Same players and settings, scores back to zero. */
    fun rematch(newId: Long, rnd: Random): Session = start(newId, mode, level, players.map { it.name }, order, roundLimit, rnd)

    companion object {
        const val MAX_SEEN = 3000
        const val MAX_PLAYERS = 30
        const val MAX_NAME = 20

        fun start(
            id: Long, mode: Mode, level: Level, names: List<String>, order: TurnOrder, roundLimit: Int, rnd: Random,
        ): Session {
            val players = names.map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_PLAYERS)
                .mapIndexed { i, n -> Player(i + 1, n.take(MAX_NAME)) }
            val first = if (order == TurnOrder.RANDOM && players.size > 1) players[rnd.nextInt(players.size)].id
            else players.firstOrNull()?.id ?: 0
            return Session(id = id, mode = mode, level = level, players = players, current = first, order = order,
                roundLimit = roundLimit)
        }
    }
}
