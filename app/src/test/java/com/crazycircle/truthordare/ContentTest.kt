package com.crazycircle.truthordare

import com.crazycircle.truthordare.data.CType
import com.crazycircle.truthordare.data.Catalog
import com.crazycircle.truthordare.data.Level
import com.crazycircle.truthordare.data.Mode
import com.crazycircle.truthordare.data.Tag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import kotlin.random.Random

class ContentTest {
    companion object {
        private lateinit var cat: Catalog
        private val texts = HashMap<String, List<String>>()
        private fun dir() = listOf(File("src/main/assets/content"), File("app/src/main/assets/content")).first { it.exists() }

        @BeforeClass @JvmStatic fun load() {
            cat = Catalog.parse(File(dir(), "meta.tsv").readLines())
            for (l in listOf("en", "ta", "te", "hi")) texts[l] = File(dir(), "$l.txt").readLines(Charsets.UTF_8)
        }
    }

    @Test fun exactCounts() {
        assertEquals(5000, cat.ofType(CType.TRUTH).size)
        assertEquals(5000, cat.ofType(CType.DARE).size)
        assertEquals(2000, cat.ofType(CType.FUNNY).size)
        assertEquals(2000, cat.ofType(CType.MINI).size)
        assertEquals(3650, cat.ofType(CType.DAILY).size)
        println("COUNTS truth=5000 dare=5000 funny=2000 mini=2000 daily=3650 total=${cat.size}")
    }

    @Test fun everyLanguageHasEveryLineAndNoDuplicates() {
        for ((lang, lines) in texts) {
            assertEquals("$lang line count", cat.size, lines.size)
            assertTrue("$lang has a blank line", lines.none { it.isBlank() })
            assertEquals("$lang has duplicates", lines.size, lines.toSet().size)
            assertTrue("$lang has leftover placeholder", lines.none { '{' in it || '}' in it })
            assertTrue("$lang has an em dash", lines.none { '\u2014' in it })
        }
        assertEquals(cat.size, cat.keys.toSet().size)
    }

    @Test fun nonEnglishFilesAreReallyTranslated() {
        val en = texts["en"]!!
        for (l in listOf("ta", "te", "hi")) {
            val same = texts[l]!!.indices.count { texts[l]!![it] == en[it] }
            assertEquals("$l lines identical to English", 0, same)
        }
    }

    @Test fun kidsModeOnlyGetsKidSafeItems() {
        val rnd = Random(1)
        repeat(3000) {
            for (t in listOf(CType.TRUTH, CType.DARE, CType.FUNNY, CType.MINI)) {
                val i = cat.pick(t, Mode.KIDS, Level.HARD, emptySet(), rnd)
                assertTrue(i >= 0)
                assertTrue("kids got $i", cat.masks[i] and Tag.K != 0)
                assertTrue(cat.masks[i] and Tag.L == 0 || cat.masks[i] and Tag.K != 0)
            }
        }
    }

    @Test fun couplesStayInCouplesAndOthersNeverSeeCouplesOnly() {
        val rnd = Random(2)
        repeat(2000) {
            val i = cat.pick(CType.DARE, Mode.COUPLES, Level.EASY, emptySet(), rnd)
            assertTrue(cat.masks[i] and Tag.L != 0)
            for (m in Mode.entries.filter { it != Mode.COUPLES && it != Mode.CUSTOM }) {
                val j = cat.pick(CType.TRUTH, m, Level.MEDIUM, emptySet(), rnd)
                assertNotEquals("mode $m got a couples-only card", Tag.L, cat.masks[j])
            }
        }
    }

    @Test fun everyModeHasCardsOfEveryType() {
        val rnd = Random(3)
        for (m in Mode.entries.filter { it != Mode.CUSTOM }) for (t in listOf(CType.TRUTH, CType.DARE)) for (l in Level.entries) {
            assertTrue("$m $t $l empty", cat.pick(t, m, l, emptySet(), rnd) >= 0)
        }
    }

    @Test fun easyLevelGivesEasyCards() {
        val rnd = Random(4)
        repeat(1000) {
            val i = cat.pick(CType.TRUTH, Mode.CLASSIC, Level.EASY, emptySet(), rnd)
            assertEquals(1, cat.levels[i].toInt())
            val j = cat.pick(CType.DARE, Mode.PARTY, Level.HARD, emptySet(), rnd)
            assertTrue(cat.levels[j] >= 2)
        }
    }

    @Test fun noRepeatsUntilTheDeckRunsOut() {
        val rnd = Random(5)
        val seen = HashSet<Int>()
        repeat(800) {
            val i = cat.pick(CType.DARE, Mode.CLASSIC, Level.MEDIUM, seen, rnd)
            assertFalse("repeat at draw $it", i in seen)
            seen.add(i)
        }
    }

    @Test fun rapidFireUsesShortQuestions() {
        val rnd = Random(6)
        repeat(500) {
            val i = cat.pick(CType.TRUTH, Mode.FAMILY, Level.EASY, emptySet(), rnd, rapidOnly = true)
            assertTrue(cat.isRapid(i))
        }
    }

    @Test fun dailyIsTheSameForEveryoneAndCovers3650Days() {
        val days = (20000L until 23650L).map { cat.dailyIndex(it) }
        assertEquals(3650, days.toSet().size)
        assertEquals(cat.dailyIndex(20500), cat.dailyIndex(20500 + 3650))
        assertTrue(days.all { cat.typeOf(it) == CType.DAILY })
    }

    @Test fun nothingUnsafeInEnglish() {
        val bad = Regex("\\b(alcohol|beer|drunk|cigarette|kiss|naked|strip|sex|knife|fire|slap|punch|stranger|prank call|password)\\b",
            RegexOption.IGNORE_CASE)
        val hits = texts["en"]!!.filter { bad.containsMatchIn(it) }
        assertTrue("unsafe: ${hits.take(5)}", hits.isEmpty())
    }
}
