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
    private fun game(n: Int, order: TurnOrder = TurnOrder.IN_ORDER, limit: Int = 0, seed: Int = 1) =
        Session.start(1L, Mode.PARTY, Level.MEDIUM, (1..n).map { "P$it" }, order, limit, Random(seed))

    /** Plays [turns] turns and returns who played each one, with the round it belonged to. */
    private fun play(s0: Session, turns: Int, rnd: Random): List<Pair<Int, Int>> {
        var s = s0
        val out = ArrayList<Pair<Int, Int>>()
        repeat(turns) {
            out.add(s.round to s.current)
            s = s.score(10, true).advance(rnd)
        }
        return out
    }

    @Test fun fairRandomForEveryGroupSize() {
        for (n in 2..30) {
            val rnd = Random(n)
            val seq = play(game(n, TurnOrder.RANDOM, seed = n), n * 40, rnd)
            seq.zipWithNext().forEach { (a, b) -> assertNotEquals("n=$n same player twice in a row", a.second, b.second) }
            seq.groupBy { it.first }.values.forEach { round ->
                assertEquals("n=$n each player once per round", (1..n).toSet(), round.map { it.second }.toSet())
                assertEquals(n, round.size)
            }
        }
        println("FAIRNESS checked for 2..30 players, 40 rounds each: no back-to-back turns, one turn each per round")
    }

    @Test fun randomOrderActuallyVaries() {
        val seq = play(game(6, TurnOrder.RANDOM), 60, Random(9)).map { it.second }
        val rounds = seq.chunked(6).map { it.joinToString() }.toSet()
        assertTrue("random order should not repeat every round", rounds.size > 3)
    }

    @Test fun inOrderGoesRoundTheCircleAndReverses() {
        var s = game(3)
        val rnd = Random(1)
        val who = ArrayList<Int>()
        repeat(6) { who.add(s.current); s = s.advance(rnd) }
        assertEquals(listOf(1, 2, 3, 1, 2, 3), who)
        assertEquals(3, s.round)
        s = s.copy(direction = -1).advance(rnd)
        assertEquals(3, s.current)
    }

    @Test fun soloKeepsTheSamePlayerAndCountsRounds() {
        var s = game(1)
        assertTrue(s.solo)
        repeat(5) { s = s.score(15, true).advance(Random(2)) }
        assertEquals(1, s.current); assertEquals(6, s.round); assertEquals(75, s.players[0].score)
    }

    @Test fun roundLimitEndsTheGame() {
        var s = game(3, limit = 2)
        repeat(5) { s = s.advance(Random(3)); assertFalse(s.finished) }
        s = s.advance(Random(3))
        assertTrue(s.finished); assertEquals(2, s.round)
    }

    @Test fun scoresRankingAndTies() {
        var s = game(3)
        s = s.score(10, true).advance(Random(1))      // P1 10
        s = s.score(15, true).advance(Random(1))      // P2 15
        s = s.score(0, false).advance(Random(1))      // P3 skipped
        assertEquals(listOf("P2", "P1", "P3"), s.ranking().map { it.name })
        assertEquals(listOf("P2"), s.winners().map { it.name })
        assertEquals(1, s.players[2].skipped)
        s = s.score(5, true)                          // P1 15, tie with P2
        assertEquals(setOf("P1", "P2"), s.winners().map { it.name }.toSet())
        assertNull(s.leader())
    }

    @Test fun addRenameAndRemovePlayers() {
        var s = game(2)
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
        val s = game(5, TurnOrder.RANDOM)
        val rnd = Random(4)
        repeat(500) { assertNotEquals(s.current, s.pickFair(rnd)) }
    }

    @Test fun rematchKeepsPlayersAndClearsScores() {
        val s = game(4).score(20, true).advance(Random(1)).copy(finished = true)
        val r = s.rematch(2L, Random(1))
        assertEquals(s.players.map { it.name }, r.players.map { it.name })
        assertTrue(r.players.all { it.score == 0 }); assertFalse(r.finished); assertEquals(1, r.round)
    }

    @Test fun multiplayerGameSurvivesSaveAndLoad() {
        val s = game(4, TurnOrder.RANDOM, limit = 5).score(15, true).advance(Random(5))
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

    @Test fun savedGamesKeepNewestFirstAndCap() {
        var list = emptyList<Session>()
        for (i in 1..10) list = Codec.upsert(list, game(2).copy(id = i.toLong()))
        assertEquals(8, list.size); assertEquals(10L, list.first().id)
        list = Codec.upsert(list, list.last().copy(round = 4))
        assertEquals(3L, list.first().id); assertEquals(8, list.size)
        assertEquals(list, Codec.sessions(Codec.sessions(list)))
    }
}
