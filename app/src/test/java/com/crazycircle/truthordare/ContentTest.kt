package com.crazycircle.truthordare

import com.crazycircle.truthordare.data.CType
import com.crazycircle.truthordare.data.Catalog
import com.crazycircle.truthordare.data.Level
import com.crazycircle.truthordare.data.Mode
import com.crazycircle.truthordare.data.Tag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        // Only two kinds of card now: Truth deals truths, Dare deals dares.
        assertEquals(10450, cat.ofType(CType.TRUTH).size)
        assertEquals(15200, cat.ofType(CType.DARE).size)
        assertEquals(25650, cat.size)
        println("COUNTS truth=10450 dare=15200 total=${cat.size}")
    }

    @Test fun everyLanguageHasEveryLineAndNoDuplicates() {
        for ((lang, lines) in texts) {
            assertEquals("$lang line count", cat.size, lines.size)
            assertTrue("$lang has a blank line", lines.none { it.isBlank() })
            assertEquals("$lang has duplicates", lines.size, lines.toSet().size)
            // {name} is the one slot the app fills (another player's name); anything else is a leftover
            assertTrue("$lang has leftover placeholder", lines.map { it.replace("{name}", "") }.none { '{' in it || '}' in it })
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
            for (t in listOf(CType.TRUTH, CType.DARE)) {
                val i = cat.pick(t, Mode.KIDS, Level.HARD, emptySet(), rnd)
                assertTrue(i >= 0)
                assertTrue("kids got $i", cat.masks[i] and Tag.K != 0)
                assertEquals(0, cat.masks[i] and Tag.EIGHTEEN)
            }
        }
    }

    @Test fun eighteenPlusCardsCarryOneLetterAndNoOtherDeckDrawsThem() {
        for (i in 0 until cat.size) {
            val m = cat.masks[i]
            if (m and Tag.EIGHTEEN != 0) {
                assertEquals("18+ card $i leaks: mask $m", 0, m and Tag.EIGHTEEN.inv())
                assertTrue("18+ card $i is not a truth or dare", cat.typeOf(i) == CType.TRUTH || cat.typeOf(i) == CType.DARE)
            }
        }
        val rnd = Random(2)
        val safe = Mode.decks.filter { !it.adult }
        repeat(1500) {
            for (m in safe) for (t in listOf(CType.TRUTH, CType.DARE)) {
                val j = cat.pick(t, m, Level.entries[it % 3], emptySet(), rnd)
                assertEquals("$m got an 18+ card", 0, cat.masks[j] and Tag.EIGHTEEN)
            }
        }
    }

    @Test fun adultDecksStayInTheirLane() {
        val rnd = Random(7)
        repeat(1500) {
            val c = cat.pick(CType.DARE, Mode.COUPLES_18, Level.MEDIUM, emptySet(), rnd)
            assertTrue(cat.masks[c] and (Tag.L or Tag.M) != 0)
            val r = cat.pick(CType.TRUTH, Mode.COUPLES_ROMANTIC, Level.MEDIUM, emptySet(), rnd)
            assertTrue(cat.masks[r] and Tag.M != 0); assertEquals(0, cat.masks[r] and Tag.L)
            val f = cat.pick(CType.TRUTH, Mode.FRIENDS_18, Level.HARD, emptySet(), rnd)
            assertTrue(cat.masks[f] and (Tag.Z or Tag.R) != 0); assertEquals(0, cat.masks[f] and Tag.L)
        }
        assertTrue(Mode.FRIENDS_18.adult && Mode.COUPLES_18.adult)
        assertEquals(2, Mode.entries.count { it.adult })
    }

    @Test fun everyDeckHasItsOwnTwentyTruthsAndTwentyDares() {
        assertEquals(16, Mode.decks.size)
        for (m in Mode.decks) for (t in listOf(CType.TRUTH, CType.DARE)) {
            val own = cat.ofType(t).count { cat.isHand(it) && cat.masks[it] and m.own != 0 }
            assertTrue("$m $t hand-written: $own", own >= 20)
            for (lvl in Level.entries) {
                val atLevel = cat.ofType(t).count { cat.isHand(it) && cat.masks[it] and m.own != 0 && cat.levels[it].toInt() == lvl.id }
                if (m != Mode.TRAVEL || lvl != Level.MEDIUM) assertTrue("$m $t has no hand-written $lvl cards", atLevel > 0)
            }
        }
        val hand = (0 until cat.size).filter { cat.isHand(it) }
        assertTrue(hand.size >= 800)
        println("HAND-WRITTEN ${hand.size}")
    }

    @Test fun everyCardHasOneLevelAndDecksStayInIt() {
        val rnd = Random(11)
        for (m in Mode.decks) for (lvl in Level.entries) for (t in listOf(CType.TRUTH, CType.DARE)) {
            val want = lvl.id
            val has = cat.ofType(t).any { cat.fitsMode(it, m) && cat.levels[it].toInt() == want }
            if (!has) continue
            val seen = HashSet<Int>()
            repeat(60) {
                val i = cat.pick(t, m, lvl, seen, rnd)
                seen.add(i)
                assertEquals("$m $lvl $t gave a level ${cat.levels[i]} card", want, cat.levels[i].toInt())
            }
        }
    }

    @Test fun friends18ChallengingIsAllChallenging() {
        val rnd = Random(4)
        val seen = HashSet<Int>()
        var adult = 0
        repeat(40) {
            val i = cat.pick(if (it % 2 == 0) CType.TRUTH else CType.DARE, Mode.FRIENDS_18, Level.HARD, seen, rnd)
            seen.add(i)
            assertEquals(3, cat.levels[i].toInt())
            if (cat.masks[i] and Tag.Z != 0) adult++
        }
        assertTrue("only $adult of 40 were 18+ cards", adult >= 25)
    }

    @Test fun handWrittenCardsComeFirst() {
        for (m in Mode.decks) {
            val rnd = Random(m.ordinal)
            val seen = HashSet<Int>()
            var hand = 0
            repeat(20) {
                val i = cat.pick(CType.TRUTH, m, Level.EASY, seen, rnd)
                seen.add(i)
                if (cat.isHand(i) && cat.masks[i] and m.own != 0) hand++
            }
            assertTrue("$m only $hand of 20 first draws were its own cards", hand >= 6)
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
            assertEquals(3, cat.levels[j].toInt())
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

    @Test fun daresNameAnotherPlayerAndSoloNeverGetsThem() {
        val vague = Regex("(?<!like )\\b(someone|somebody|the person (on|to) your (left|right)|the person opposite|the person next to you|a volunteer|whoever)\\b",
            RegexOption.IGNORE_CASE)
        var named = 0
        for (i in cat.ofType(CType.DARE)) {
            val en = texts["en"]!![i]
            assertFalse("dare says someone: $en", vague.containsMatchIn(en))
            if (en.contains("{name}")) {
                named++
                assertTrue(cat.needsName(i))
                for (lang in listOf("ta", "te", "hi")) assertTrue("$lang lost {name}: $en", texts[lang]!![i].contains("{name}"))
            }
        }
        assertTrue("only $named named dares", named > 300)
        val rnd = Random(8)
        for (m in Mode.decks) repeat(200) {
            val i = cat.pick(CType.DARE, m, Level.entries[it % 3], emptySet(), rnd, group = false)
            if (i >= 0) assertFalse("$m solo got a named dare", cat.needsName(i))
        }
    }

    @Test fun nothingUnsafeInEnglish() {
        val bad = Regex("\\b(alcohol|beer|drunk|cigarette|naked|strip|sex|sexy|undress|knife|fire|slap|punch|stranger|prank call)\\b",
            RegexOption.IGNORE_CASE)
        val hits = texts["en"]!!.filter { bad.containsMatchIn(it) }
        assertTrue("unsafe: ${hits.take(5)}", hits.isEmpty())
        val kiss = Regex("\\bkiss", RegexOption.IGNORE_CASE)
        texts["en"]!!.forEachIndexed { i, line ->
            if (kiss.containsMatchIn(line)) assertTrue("kiss outside 18+: $line", cat.masks[i] and Tag.EIGHTEEN != 0)
        }
    }

    @Test fun noHedgingInsideCards() {
        // The house rule at setup covers consent and skipping, so cards speak plainly.
        val hedge = Regex("\\b(if (you're|they're|they are|you are) (comfortable|okay|ok|fine|up for it)|if they (agree|say yes)|" +
            "if you want to|if possible|only if|keep it (decent|sweet|clean)|nothing mean|you can skip|as long as you both agree|" +
            "is okay with it|or do two dares instead)\\b", RegexOption.IGNORE_CASE)
        val hits = texts["en"]!!.filter { hedge.containsMatchIn(it) }
        assertTrue("hedging: ${hits.take(5)}", hits.isEmpty())
    }

    @Test fun touchingDaresSayBothMustAgree() {
        val touch = Regex("\\b(hug|slow-dance|lap|shoulder rub|massage|tickl\\w*|hold hands|back to back|cheek to cheek)\\b",
            RegexOption.IGNORE_CASE)
        val en = texts["en"]!!
        var n = 0
        for (i in en.indices) {
            if (cat.isContact(i)) { n++; assertEquals("contact flag on a non-dare: ${en[i]}", CType.DARE, cat.typeOf(i)) }
            if (cat.typeOf(i) == CType.DARE && touch.containsMatchIn(en[i]))
                assertTrue("touching dare without the both-say-yes tag: ${en[i]}", cat.isContact(i))
        }
        assertTrue("contact cards: $n", n >= 40)
    }

    @Test fun challengingIsOnlyTheBoldStuff() {
        // Level 3 holds hand-written cards, the v1.4 bold pools and 18+ topic cards. Nothing mild like "sell a torch".
        val bold = listOf("h.", "bf.", "bt.", "bp.", "bc.", "br.", "bpr.", "ba.", "bh.")
        for (i in 0 until cat.size) {
            if (cat.levels[i].toInt() != 3) continue
            val k = cat.keys[i]
            assertTrue("mild card at Challenging: $k ${texts["en"]!![i]}",
                bold.any { k.startsWith(it) } || cat.masks[i] and Tag.EIGHTEEN != 0)
        }
        for (mode in Mode.entries.filter { it != Mode.CUSTOM }) {
            for (t in listOf(CType.TRUTH, CType.DARE)) {
                val n = cat.ofType(t).count { cat.fitsMode(it, mode) && cat.levels[it].toInt() == 3 }
                assertTrue("$mode has only $n Challenging $t", n >= 40)
            }
        }
    }

    @Test fun nothingRepeatsUntilThePoolRunsOut() {
        val rnd = Random(11)
        for ((mode, t) in listOf(Mode.CLASSIC to CType.TRUTH, Mode.TRAVEL to CType.DARE, Mode.FRIENDS_18 to CType.TRUTH)) {
            val pool = cat.candidates(t, mode, Level.MEDIUM, true)
            val played = LinkedHashSet<Int>()
            repeat(pool.size) {
                val i = cat.pick(t, mode, Level.MEDIUM, played, rnd, recentFamilies = emptySet())
                assertTrue("$mode $t repeated card $i after ${played.size} of ${pool.size}", played.add(i))
            }
            assertTrue("$mode $t pool only ${pool.size}", pool.size >= 150)
        }
    }

    @Test fun everyDeckGotItsNewCards() {
        for (m in Mode.decks) {
            val deck = m.name.lowercase()
            for (t in listOf("t", "d")) {
                val n = cat.keys.count { it.startsWith("h.$deck.$t") }
                assertTrue("$deck $t has only $n hand-written cards", n >= 270)
            }
        }
    }
}
