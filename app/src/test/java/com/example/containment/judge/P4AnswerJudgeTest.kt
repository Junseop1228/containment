package com.example.containment.judge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class P4AnswerJudgeTest {

    private val judge = P4AnswerJudge()

    @Test
    fun `normalize collapses whitespace, lowercases, keeps digits, removes punctuation`() {
        assertEquals("remember our days", judge.normalize("Remember, OUR days!"))
        assertEquals("remember our days", judge.normalize("  remember \t our   days\n"))
        assertEquals("day 1", judge.normalize("Day 1!"))
        assertEquals("", judge.normalize("  , ! ? .  "))
    }

    @Test
    fun `exact phrase returns Match with score 1 point 0`() {
        val result = judge.evaluate(listOf("remember our days"))
        assertTrue(result is P4AnswerResult.Match)
        val match = result as P4AnswerResult.Match
        assertEquals(1.0, match.score, 1e-9)
        assertEquals("remember our days", match.hypothesis)
    }

    @Test
    fun `different case and punctuation returns Match`() {
        val result = judge.evaluate(listOf("Remember, OUR days!"))
        assertTrue(result is P4AnswerResult.Match)
        val match = result as P4AnswerResult.Match
        assertEquals("Remember, OUR days!", match.hypothesis)
    }

    @Test
    fun `one letter STT error returns Match`() {
        val result = judge.evaluate(listOf("remember our dais"))
        assertTrue("Expected Match for minor STT error but got $result", result is P4AnswerResult.Match)
    }

    @Test
    fun `one letter STT error has exact score of 1 minus 1 over 17`() {
        val result = judge.evaluate(listOf("remember our dais"))
        assertTrue(result is P4AnswerResult.Match)
        val match = result as P4AnswerResult.Match
        val expectedScore = 1.0 - (1.0 / 17.0)
        assertEquals(expectedScore, match.score, 1e-9)
    }

    @Test
    fun `partial phrase returns Close or NoMatch but never Match`() {
        val rememberResult = judge.evaluate(listOf("remember"))
        assertFalse("Partial phrase 'remember' must not return Match, got $rememberResult", rememberResult is P4AnswerResult.Match)

        val rememberDaysResult = judge.evaluate(listOf("remember days"))
        assertTrue("Partial phrase 'remember days' should return Close but got $rememberDaysResult", rememberDaysResult is P4AnswerResult.Close)
        val close = rememberDaysResult as P4AnswerResult.Close
        assertTrue("Score ${close.score} should be in [0.65, 0.85)", close.score >= JudgeConfig.P4_CLOSE_THRESHOLD && close.score < JudgeConfig.P4_MATCH_THRESHOLD)

        val daysResult = judge.evaluate(listOf("days"))
        assertTrue("Partial phrase 'days' should return NoMatch but got $daysResult", daysResult is P4AnswerResult.NoMatch)
    }

    @Test
    fun `unrelated phrase returns NoMatch`() {
        val result = judge.evaluate(listOf("completely wrong answer text"))
        assertTrue("Expected NoMatch but got $result", result is P4AnswerResult.NoMatch)
    }

    @Test
    fun `hypotheses n-best list evaluates second item if it yields best match`() {
        val nBest = listOf("wrong phrase", "Remember, OUR days!", "another phrase")
        val result = judge.evaluate(nBest)
        assertTrue(result is P4AnswerResult.Match)
        val match = result as P4AnswerResult.Match
        assertEquals("Remember, OUR days!", match.hypothesis)
    }

    @Test
    fun `empty list and list of blank or punctuation strings returns Empty`() {
        assertEquals(P4AnswerResult.Empty, judge.evaluate(emptyList()))
        assertEquals(P4AnswerResult.Empty, judge.evaluate(listOf("   ", "!!", "\t\n")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid config with blank answer phrase throws IllegalArgumentException`() {
        P4AnswerConfig(answerPhrase = "   ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid config with close threshold greater than match threshold throws IllegalArgumentException`() {
        P4AnswerConfig(closeThreshold = 0.9, matchThreshold = 0.8)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid config with match threshold greater than 1 throws IllegalArgumentException`() {
        P4AnswerConfig(matchThreshold = 1.1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid config with close threshold zero or negative throws IllegalArgumentException`() {
        P4AnswerConfig(closeThreshold = 0.0)
    }

    @Test
    fun `custom answer phrase from config is used instead of default`() {
        val customConfig = P4AnswerConfig(answerPhrase = "secret code 42")
        val customJudge = P4AnswerJudge(customConfig)

        val defaultResult = judge.evaluate(listOf("secret code 42"))
        val customResult = customJudge.evaluate(listOf("secret code 42"))

        assertTrue(customResult is P4AnswerResult.Match)
        assertFalse(defaultResult is P4AnswerResult.Match)
    }

    @Test
    fun `evaluate is stateless and returns same result on consecutive calls`() {
        val input = listOf("remember our dais")
        val first = judge.evaluate(input)
        val second = judge.evaluate(input)
        assertEquals(first, second)
    }
}
