package com.crazycircle.truthordare.data

import kotlin.random.Random

/** Kinds of challenge stored in assets/content. Order matters: it is the ordinal used in [Catalog]. */
enum class CType(val code: String) {
    TRUTH("truth"), DARE("dare"), FUNNY("funny"), MINI("mini"), DAILY("daily");

    companion object {
        fun of(code: String): CType? = entries.firstOrNull { it.code == code }
    }
}

/** Audience tags, same bit order as tools/content/build_content.py ("KFTCHRLPXOVYZBMQ"). */
object Tag {
    const val K = 1          // kids
    const val F = 2          // family
    const val T = 4          // teens
    const val C = 8          // college
    const val H = 16         // hostel
    const val R = 32         // friends
    const val L = 64         // couples 18+
    const val P = 128        // party
    const val X = 256        // crazy
    const val O = 512        // office
    const val V = 1024       // travel
    const val Y = 2048       // friends funny
    const val Z = 4096       // friends 18+
    const val B = 8192       // best friends
    const val M = 16384      // couples romantic
    const val Q = 32768      // classic
    const val GEN = 44991    // every deck that isn't 18+ or couples
    const val ADULT = 44990  // same minus Kids (pool name from v1, it is not 18+)
    const val EIGHTEEN = L or Z
}

/**
 * A deck. [mask] is what the deck may draw from, [own] is its own letter (its hand-written cards carry only
 * that letter). [adult] decks sit behind the 18+ check. Ids stay stable so saved games from older versions load.
 */
enum class Mode(val id: String, val mask: Int, val own: Int, val adult: Boolean = false, val preferSpecial: Boolean = true) {
    CLASSIC("classic", Tag.Q, Tag.Q, preferSpecial = false),
    KIDS("kids", Tag.K, Tag.K, preferSpecial = false),
    FAMILY("family", Tag.F, Tag.F),
    TEENS("teen", Tag.T, Tag.T),
    FRIENDS("friends", Tag.R, Tag.R),
    FRIENDS_FUNNY("funny", Tag.Y, Tag.Y, preferSpecial = false),
    FRIENDS_18("friends18", Tag.Z or Tag.R, Tag.Z, adult = true),
    BEST_FRIENDS("bestfriends", Tag.B, Tag.B),
    COLLEGE("college", Tag.C, Tag.C),
    HOSTEL("hostel", Tag.H, Tag.H),
    COUPLES_ROMANTIC("couples", Tag.M, Tag.M),
    COUPLES_18("couples18", Tag.L or Tag.M, Tag.L, adult = true),
    PARTY("party", Tag.P, Tag.P),
    CRAZY("crazy", Tag.X, Tag.X, preferSpecial = false),
    OFFICE("office", Tag.O, Tag.O),
    TRAVEL("travel", Tag.V, Tag.V),
    CUSTOM("custom", Tag.GEN, 0, preferSpecial = false);

    companion object {
        /** The 16 decks shown to players, in menu order. */
        val decks: List<Mode> get() = entries.filter { it != CUSTOM }

        fun of(id: String?): Mode = entries.firstOrNull { it.id == id } ?: when (id) {
            "mystery" -> CLASSIC   // v1 had a Mystery mode; the Mystery Box tool covers it now
            else -> CLASSIC
        }
    }
}

enum class Level(val id: Int) {
    EASY(1), MEDIUM(2), HARD(3);

    companion object {
        fun of(id: Int): Level = entries.firstOrNull { it.id == id } ?: EASY
    }
}

/**
 * All challenges, as parallel arrays. Line i of meta.tsv describes line i of every language file.
 * Picking is pure so it can be unit-tested without Android.
 */
class Catalog(
    val types: ByteArray,
    val levels: ByteArray,
    val masks: IntArray,
    val flags: ByteArray,
    val keys: Array<String>,
) {
    val size: Int get() = types.size

    private val byType: Array<IntArray> = Array(CType.entries.size) { t ->
        (0 until types.size).filter { types[it].toInt() == t }.toIntArray()
    }

    private val keyIndex: HashMap<String, Int> by lazy {
        HashMap<String, Int>(keys.size * 2).also { m -> keys.forEachIndexed { i, k -> m[k] = i } }
    }

    fun ofType(t: CType): IntArray = byType[t.ordinal]
    fun typeOf(i: Int): CType = CType.entries[types[i].toInt()]
    fun indexOf(key: String): Int = keyIndex[key] ?: -1
    fun isFunny(i: Int) = flags[i].toInt() and 1 != 0
    fun isRapid(i: Int) = flags[i].toInt() and 2 != 0
    fun isHand(i: Int) = flags[i].toInt() and 4 != 0
    /** The dare names another player ({name}), so it only works in a group game. */
    fun needsName(i: Int) = flags[i].toInt() and 8 != 0
    /** Two people touch (hug, slow dance, kiss on the hand). The card shows "Both say yes first". */
    fun isContact(i: Int) = flags[i].toInt() and 16 != 0
    fun isAdultOnly(i: Int) = masks[i] and Tag.EIGHTEEN != 0
    fun isSpecial(i: Int) = masks[i] != Tag.GEN && masks[i] != Tag.ADULT

    /** Strict audience filter: a card fits a deck only if it carries one of the deck's letters. */
    fun fitsMode(i: Int, mode: Mode): Boolean = masks[i] and mode.mask != 0

    /** Template family of a composed card ("bt.0" for every "rate X out of 10"); hand-written cards have none. */
    fun family(i: Int): String? {
        val k = keys[i]
        if (k.startsWith("h.") || k.startsWith("bf.")) return null
        val cut = k.lastIndexOf('.')
        return if (cut > 0) k.substring(0, cut) else null
    }

    /** Every card a deck can deal for this type and level. */
    fun candidates(type: CType, mode: Mode, level: Level, group: Boolean): List<Int> =
        ofType(type).filter { fitsMode(it, mode) && levelMatches(levels[it].toInt(), level) && (group || !needsName(it)) }

    /**
     * Returns an index, or -1 if nothing fits. Avoids [seen] until every candidate has been seen, and avoids
     * template families in [recentFamilies] so the same kind of line doesn't come twice in a short run.
     */
    fun pick(
        type: CType,
        mode: Mode,
        level: Level,
        seen: Set<Int>,
        rnd: Random,
        rapidOnly: Boolean = false,
        group: Boolean = true,
        recentFamilies: Set<String> = emptySet(),
    ): Int {
        val effective = level
        // Strict: every card has exactly one level and a deck only ever deals cards of the level picked.
        // Dares that name another player are left out when there is nobody else to name.
        val base = ofType(type).filter {
            fitsMode(it, mode) && levelMatches(levels[it].toInt(), effective) && (!rapidOnly || isRapid(it)) &&
                (group || !needsName(it))
        }
        if (base.isEmpty()) return -1
        // The deck's own hand-written cards come first (about 7 draws in 10) until every one has been seen.
        if (!rapidOnly && mode.own != 0 && rnd.nextInt(100) < (if (mode.adult) 90 else 70)) {
            val own = base.filter { isHand(it) && masks[it] and mode.own != 0 && it !in seen }
            if (own.isNotEmpty()) return own[rnd.nextInt(own.size)]
        }
        var pool = base
        // 18+ decks also lean on their own 18+ cards after the hand-written ones, so they stay 18+ in feel
        if (mode.adult && rnd.nextInt(100) < 85) {
            pool = pool.filter { masks[it] and mode.own != 0 && it !in seen }.ifEmpty { pool }
        }
        if (mode.preferSpecial && rnd.nextInt(100) < 35) {
            pool = pool.filter { isSpecial(it) }.ifEmpty { pool }
        }
        if (mode == Mode.FRIENDS_FUNNY && rnd.nextInt(100) < 70) {
            pool = pool.filter { isFunny(it) }.ifEmpty { pool }
        }
        val fresh = pool.filter { it !in seen }
        val varied = fresh.filter { family(it).let { f -> f == null || f !in recentFamilies } }
        val from = varied.ifEmpty { fresh }.ifEmpty { pool }
        return from[rnd.nextInt(from.size)]
    }

    /** Today's daily challenge: the same line for everyone on the same date. */
    fun dailyIndex(dayNumber: Long): Int {
        val d = ofType(CType.DAILY)
        if (d.isEmpty()) return -1
        return d[Math.floorMod(dayNumber, d.size.toLong()).toInt()]
    }

    companion object {
        fun levelMatches(lvl: Int, level: Level) = lvl == level.id

        fun parse(lines: List<String>): Catalog {
            val rows = lines.filter { it.isNotBlank() }
            val n = rows.size
            val types = ByteArray(n)
            val levels = ByteArray(n)
            val masks = IntArray(n)
            val flags = ByteArray(n)
            val keys = Array(n) { "" }
            rows.forEachIndexed { i, line ->
                val p = line.split('\t')
                types[i] = (CType.of(p[0]) ?: error("bad type on line ${i + 1}")).ordinal.toByte()
                levels[i] = p[1].toInt().toByte()
                masks[i] = p[2].toInt()
                var f = 0
                if ('f' in p[3]) f = f or 1
                if ('r' in p[3]) f = f or 2
                if ('h' in p[3]) f = f or 4
                if ('n' in p[3]) f = f or 8
                if ('c' in p[3]) f = f or 16
                flags[i] = f.toByte()
                keys[i] = p[4]
            }
            return Catalog(types, levels, masks, flags, keys)
        }
    }
}

/** Local calendar day number (days since 1970-01-01 in the phone's time zone). */
fun dayNumber(millis: Long, offsetMillis: Int): Long = Math.floorDiv(millis + offsetMillis, 86_400_000L)
