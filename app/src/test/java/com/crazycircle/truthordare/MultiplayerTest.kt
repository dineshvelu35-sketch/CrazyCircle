package com.crazycircle.truthordare

import com.crazycircle.truthordare.data.Codec
import com.crazycircle.truthordare.data.Level
import com.crazycircle.truthordare.data.Mode
import com.crazycircle.truthordare.data.Session
import com.crazycircle.truthordare.data.Card
import com.crazycircle.truthordare.data.TurnOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MultiplayerTest {
    private fun game(n: Int, order: TurnOrder = TurnOrder.BOTTLE, seed: Int = 1) =
        Session.start(1L, Mode.PARTY, Level.MEDIUM, (1..n).map { "P$it" }, order, Random(seed))

    /** Plays [turns] turns and returns who played each one, with the round it belonged to. */
    private fun play(s0: Session, turns: Int, rnd: Random): List<Pair<Int, Int>> {
        var s = s0
        val out = ArrayList<Pair<Int, Int>>()
        repeat(turns) {
            if (s.needsSpin) s = s.afterSpin()       // the bottle lands on s.current
            out.add(s.round to s.current)
            s = s.withCard(Card("truth", it), hidden = false).advance(rnd)
        }
        return out
    }

    @Test fun fairRandomForEveryGroupSize() {
        for (n in 2..30) {
            val rnd = Random(n)
            val seq = play(game(n, TurnOrder.BOTTLE, seed = n), n * 40, rnd)
            seq.zipWithNext().forEach { (a, b) -> assertNotEquals("n=$n same player twice in a row", a.second, b.second) }
            seq.groupBy { it.first }.values.forEach { round ->
                assertEquals("n=$n each player once per round", (1..n).toSet(), round.map { it.second }.toSet())
                assertEquals(n, round.size)
            }
        }
        println("FAIRNESS checked for 2..30 players, 40 rounds each: no back-to-back turns, one turn each per round")
    }

    @Test fun randomOrderActuallyVaries() {
        val seq = play(game(6, TurnOrder.BOTTLE), 60, Random(9)).map { it.second }
        val rounds = seq.chunked(6).map { it.joinToString() }.toSet()
        assertTrue("random order should not repeat every round", rounds.size > 3)
    }

    @Test fun theWheelSpinsEveryTurnAndStaysFair() {
        var s = game(4, TurnOrder.WHEEL, seed = 9)
        val rnd = Random(9)
        val who = ArrayList<Int>()
        repeat(12) {
            assertTrue("every wheel turn starts with a spin", s.needsSpin)
            s = s.afterSpin()
            who.add(s.current)
            s = s.withCard(Card("truth", it), hidden = false).advance(rnd)
        }
        for (r in 0 until 3) assertEquals(setOf(1, 2, 3, 4), who.subList(r * 4, r * 4 + 4).toSet())
        assertTrue(who.zipWithNext().none { (a, b) -> a == b })
        assertEquals(TurnOrder.WHEEL, TurnOrder.of("order"))   // old "Round the circle" games load as the wheel
    }

    @Test fun soloKeepsTheSamePlayerAndNeverSpins() {
        var s = game(1, TurnOrder.BOTTLE)
        assertTrue(s.solo); assertFalse(s.needsSpin)
        repeat(5) { s = s.advance(Random(2)) }
        assertEquals(1, s.current); assertEquals(6, s.round); assertEquals(5, s.players[0].turns)
    }

    @Test fun bottleTurnStartsUnspunAndTheGameNeverEnds() {
        var s = game(4, TurnOrder.BOTTLE)
        assertTrue("first turn needs the bottle", s.needsSpin)
        s = s.afterSpin()
        assertFalse(s.needsSpin)
        s = s.withCard(Card("dare", 7), hidden = false).advance(Random(1))
        assertTrue("every new turn needs the bottle again", s.needsSpin)
        assertNull(s.card)
        repeat(200) { s = s.afterSpin().advance(Random(it)) }   // no round limit, no finish, no winner
        assertTrue(s.round > 40)
        val o = game(3, TurnOrder.WHEEL)
        assertTrue("the wheel spins too", o.needsSpin)
    }

    @Test fun twoOfTheSameInARowForcesTheOther() {
        var s = game(2, TurnOrder.WHEEL)
        val p1 = s.current
        assertNull(s.forcedPick())
        s = s.chose("dare").advance(Random(1))          // P1 dare
        s = s.chose("truth").advance(Random(1))         // P2 truth
        assertEquals(p1, s.current); assertNull(s.forcedPick())
        s = s.chose("dare").advance(Random(1))          // P1 dare again (2 in a row)
        s = s.advance(Random(1))
        assertEquals(p1, s.current)
        assertEquals("truth", s.forcedPick())           // third time must be a truth
        s = s.chose("truth")
        assertNull(s.forcedPick())                      // run resets
        val other = s.players.first { it.id != p1 }.id
        assertNull(s.forcedPick(other))
        // survives save and load
        var t = game(3, TurnOrder.WHEEL).chose("truth").chose("truth")
        t = Codec.session(Codec.session(t))!!
        assertEquals("dare", t.forcedPick())
    }

    @Test fun drawingACardCountsAsSpun() {
        val s = game(3, TurnOrder.BOTTLE).withCard(Card("truth", 3), hidden = true)
        assertFalse(s.needsSpin); assertFalse(s.revealed)
    }

    @Test fun addRenameAndRemovePlayers() {
        var s = game(2).setCurrent(1)
        s = s.addPlayer("Amma").renamePlayer(1, "Kavin")
        assertEquals(listOf("Kavin", "P2", "Amma"), s.players.map { it.name })
        s = s.removePlayer(1)                         // current player leaves: next in line takes the turn
        assertEquals(2, s.current)
        s = s.removePlayer(2).removePlayer(3)
        assertEquals(1, s.players.size)               // never below one player
        var big = game(29).addPlayer("X").addPlayer("Y")
        assertEquals(30, big.players.size)
        assertEquals(30, big.players.map { it.id }.toSet().size)
    }

    @Test fun fairPickNeverChoosesTheCurrentPlayer() {
        val s = game(5, TurnOrder.BOTTLE)
        val rnd = Random(4)
        repeat(500) { assertNotEquals(s.current, s.pickFair(rnd)) }
    }

    @Test fun removingTheCurrentPlayerMidSpinPassesTheTurnOn() {
        var s = game(3, TurnOrder.BOTTLE).afterSpin()
        val me = s.current
        s = s.removePlayer(me)
        assertTrue(s.player(me) == null); assertTrue(s.needsSpin)
    }

    @Test fun multiplayerGameSurvivesSaveAndLoad() {
        val s = game(4, TurnOrder.BOTTLE).afterSpin().advance(Random(5)).afterSpin()
            .copy(card = Card("dare", 42), revealed = false, seen = listOf(1, 42), passes = 1, updated = 99L)
        assertEquals(s, Codec.session(Codec.session(s)))
        assertNull(Codec.session("{broken"))
    }

    @Test fun oldSingleGameSavesStillLoad() {
        val v1 = """{"mode":"kids","level":3,"players":["Amma","Kavin"],"turn":1,"taken":5,"dir":-1,"passes":2,
            |"revealed":false,"seen":[1,2],"card":{"k":"dare","i":42,"c":0,"w":0}}""".trimMargin()
        val s = Codec.session(v1)!!
        assertEquals(listOf("Amma", "Kavin"), s.players.map { it.name })
        assertEquals("Kavin", s.currentPlayer)
        assertEquals(Mode.KIDS, s.mode); assertEquals(-1, s.direction); assertEquals(42, s.card?.index)
    }

    @Test fun version2SavesLoadAndFinishedOnesAreDropped() {
        val v2 = """[{"v":2,"id":5,"mode":"couples","level":2,"players":[{"id":1,"n":"Anu","s":40,"d":3,"k":1,"t":4},
            |{"id":2,"n":"Ravi","s":10,"d":1,"k":0,"t":3}],"cur":2,"order":"random","round":4,"played":[1],"limit":5,
            |"fin":false},{"v":2,"id":6,"mode":"mystery","level":1,"players":["A","B"],"fin":true}]""".trimMargin()
        val list = Codec.sessions(v2)
        assertEquals(1, list.size)
        val s = list[0]
        assertEquals(Mode.COUPLES_ROMANTIC, s.mode); assertEquals(TurnOrder.BOTTLE, s.order)
        assertEquals(listOf("Anu", "Ravi"), s.players.map { it.name }); assertEquals(4, s.players[0].turns)
        assertEquals("Ravi", s.currentPlayer)
        assertEquals(Mode.CLASSIC, Mode.of("mystery")); assertEquals(Mode.FRIENDS_FUNNY, Mode.of("funny"))
        assertEquals(Mode.TEENS, Mode.of("teen"))
    }

    @Test fun savedGamesKeepNewestFirstAndCap() {
        var list = emptyList<Session>()
        for (i in 1..10) list = Codec.upsert(list, game(2).copy(id = i.toLong()))
        assertEquals(8, list.size); assertEquals(10L, list.first().id)
        list = Codec.upsert(list, list.last().copy(round = 4))
        assertEquals(3L, list.first().id); assertEquals(8, list.size)
        assertEquals(list, Codec.sessions(Codec.sessions(list)))
    }
}
