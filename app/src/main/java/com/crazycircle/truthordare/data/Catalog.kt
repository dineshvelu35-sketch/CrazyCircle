package com.crazycircle.truthordare.data

import kotlin.random.Random

/** Kinds of challenge stored in assets/content. Order matters: it is the ordinal used in [Catalog]. */
enum class CType(val code: String) {
    TRUTH("truth"), DARE("dare"), FUNNY("funny"), MINI("mini"), DAILY("daily");

    companion object {
        fun of(code: String): CType? = entries.firstOrNull { it.code == code }
    }
}

/** Audience tags, same bit order as tools/content/build_content.py. */
object Tag {
    const val K = 1        // kids
    const val F = 2        // family
    const val T = 4        // teen
    const val C = 8        // college
    const val H = 16       // hostel
    const val R = 32       // friends
    const val L = 64       // couples 18+
    const val P = 128      // party
    const val X = 256      // crazy
    const val O = 512      // office
    const val V = 1024     // travel
    const val GEN = 1983   // everyone except couples
    const val ADULT = 1982 // everyone except kids and couples
}

enum class Mode(val id: String, val bit: Int, val preferSpecial: Boolean) {
    CLASSIC("classic", 0, false),
    FUNNY("funny", 0, false),
    KIDS("kids", Tag.K, false),
    FAMILY("family", Tag.F, true),
    TEEN("teen", Tag.T, true),
    COLLEGE("college", Tag.C, true),
    HOSTEL("hostel", Tag.H, true),
    FRIENDS("friends", Tag.R, true),
    COUPLES("couples", Tag.L, false),
    PARTY("party", Tag.P, true),
    CRAZY("crazy", Tag.X, false),
    OFFICE("office", Tag.O, true),
    MYSTERY("mystery", 0, false),
    TRAVEL("travel", Tag.V, true),
    CUSTOM("custom", 0, false);

    companion object {
        fun of(id: String?): Mode = entries.firstOrNull { it.id == id } ?: CLASSIC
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
    fun isSpecial(i: Int) = masks[i] != Tag.GEN && masks[i] != Tag.ADULT

    fun fitsMode(i: Int, mode: Mode): Boolean {
        val m = masks[i]
        return when (mode) {
            Mode.COUPLES -> m and Tag.L != 0
            Mode.CLASSIC, Mode.FUNNY, Mode.MYSTERY, Mode.CUSTOM -> m and Tag.GEN != 0
            else -> m and mode.bit != 0
        }
    }

    /** Returns an index, or -1 if nothing fits. Avoids [seen] until every candidate has been seen. */
    fun pick(
        type: CType,
        mode: Mode,
        level: Level,
        seen: Set<Int>,
        rnd: Random,
        rapidOnly: Boolean = false,
    ): Int {
        val base = ofType(type).filter { fitsMode(it, mode) && (!rapidOnly || isRapid(it)) }
        if (base.isEmpty()) return -1
        val effective = if (mode == Mode.CRAZY && level == Level.EASY) Level.MEDIUM else level
        var pool = base.filter { levelMatches(levels[it].toInt(), effective) }.ifEmpty { base }
        val preferred = when (effective) { Level.EASY -> 1; Level.MEDIUM -> 2; Level.HARD -> 3 }
        if (effective != Level.EASY && rnd.nextInt(100) < 60) {
            pool = pool.filter { levels[it].toInt() == preferred }.ifEmpty { pool }
        }
        if (mode.preferSpecial && rnd.nextInt(100) < 35) {
            pool = pool.filter { isSpecial(it) }.ifEmpty { pool }
        }
        if (mode == Mode.FUNNY && rnd.nextInt(100) < 70) {
            pool = pool.filter { isFunny(it) }.ifEmpty { pool }
        }
        val fresh = pool.filter { it !in seen }
        val from = fresh.ifEmpty { pool }
        return from[rnd.nextInt(from.size)]
    }

    /** Today's daily challenge: the same line for everyone on the same date. */
    fun dailyIndex(dayNumber: Long): Int {
        val d = ofType(CType.DAILY)
        if (d.isEmpty()) return -1
        return d[Math.floorMod(dayNumber, d.size.toLong()).toInt()]
    }

    companion object {
        fun levelMatches(lvl: Int, level: Level) = when (level) {
            Level.EASY -> lvl == 1
            Level.MEDIUM -> lvl <= 2
            Level.HARD -> lvl >= 2
        }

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
                flags[i] = f.toByte()
                keys[i] = p[4]
            }
            return Catalog(types, levels, masks, flags, keys)
        }
    }
}

/** Local calendar day number (days since 1970-01-01 in the phone's time zone). */
fun dayNumber(millis: Long, offsetMillis: Int): Long = Math.floorDiv(millis + offsetMillis, 86_400_000L)
