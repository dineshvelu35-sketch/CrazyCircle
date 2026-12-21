package com.crazycircle.truthordare

import com.crazycircle.truthordare.data.Achievement
import com.crazycircle.truthordare.data.Card
import com.crazycircle.truthordare.data.Codec
import com.crazycircle.truthordare.data.CustomChallenge
import com.crazycircle.truthordare.data.HistoryEntry
import com.crazycircle.truthordare.data.Level
import com.crazycircle.truthordare.data.Mode
import com.crazycircle.truthordare.data.Session
import com.crazycircle.truthordare.data.Stat
import com.crazycircle.truthordare.data.Streak
import com.crazycircle.truthordare.data.dayNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    @Test fun streakGrowsBreaksAndKeepsBest() {
        var s = Streak()
        s = s.onActivity(100); assertEquals(1, s.current)
        s = s.onActivity(100); assertEquals(1, s.current)
        s = s.onActivity(101); s = s.onActivity(102); assertEquals(3, s.current)
        assertEquals(3, s.shown(103)); assertEquals(0, s.shown(104))
        s = s.onActivity(110); assertEquals(1, s.current); assertEquals(3, s.best)
    }

    @Test fun dayNumberUsesLocalMidnight() {
        val ist = 19_800_000 // +05:30
        assertEquals(dayNumber(0, ist), 0L)
        assertEquals(dayNumber(86_400_000L - ist, ist), 1L)
        assertEquals(dayNumber(-1, 0), -1L)
    }

    @Test fun achievementsUnlockOnceAtTheirTarget() {
        val stats = mapOf(Stat.COMPLETED to 10, Stat.STREAK_BEST to 3, Stat.WHEEL to 9)
        val got = Achievement.newlyUnlocked(stats, emptySet()).map { it.id }.toSet()
        assertEquals(setOf("first", "ten", "streak3"), got)
        assertTrue(Achievement.newlyUnlocked(stats, got).isEmpty())
    }

    @Test fun turnsWrapAndReverse() {
        var s = Session(Mode.PARTY, Level.MEDIUM, listOf("A", "B", "C"))
        s = s.nextTurn().nextTurn().nextTurn()
        assertEquals("A", s.currentPlayer); assertEquals(2, s.round)
        s = s.copy(direction = -1).nextTurn()
        assertEquals("C", s.currentPlayer)
    }

    @Test fun sessionSurvivesSaveAndLoad() {
        val s = Session(Mode.KIDS, Level.HARD, listOf("Amma", "Kavin"), turn = 1, turnsTaken = 5, direction = -1, passes = 2,
            card = Card("dare", 42), revealed = false, seen = listOf(1, 2, 42))
        assertEquals(s, Codec.session(Codec.session(s)))
        assertNull(Codec.session("{broken"))
        assertNull(Codec.session(null))
    }

    @Test fun listsSurviveSaveAndLoad() {
        val h = listOf(HistoryEntry("i:5", "truth", true, 9L), HistoryEntry("w:3", "wild", false, 10L))
        assertEquals(h, Codec.history(Codec.history(h)))
        val c = listOf(CustomChallenge(1L, "dare", "Sing like a crow"), CustomChallenge(2L, "truth", "Best dosa in town?"))
        assertEquals(c, Codec.customs(Codec.customs(c)))
        assertEquals(emptyList<HistoryEntry>(), Codec.history("not json"))
    }

    @Test fun cardKeysAreStable() {
        assertEquals("i:7", Card("truth", 7).key)
        assertEquals("c:99", Card("custom", customId = 99).key)
        assertEquals("w:4", Card("wild", wild = 4).key)
    }
}
