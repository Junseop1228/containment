package com.example.containment.judge

import org.apache.commons.text.similarity.LevenshteinDistance
import java.util.Locale

/**
 * Configuration parameters for P4 voice restoration answer judge.
 *
 * @property answerPhrase The expected answer phrase.
 * @property matchThreshold Minimum normalized Levenshtein similarity score required for [P4AnswerResult.Match].
 * @property closeThreshold Minimum normalized Levenshtein similarity score required for [P4AnswerResult.Close].
 */
data class P4AnswerConfig(
    val answerPhrase: String = JudgeConfig.P4_ANSWER_PHRASE,
    val matchThreshold: Double = JudgeConfig.P4_MATCH_THRESHOLD,
    val closeThreshold: Double = JudgeConfig.P4_CLOSE_THRESHOLD
) {
    val normalizedAnswerPhrase: String = P4AnswerJudge.normalize(answerPhrase)

    init {
        require(normalizedAnswerPhrase.isNotBlank()) {
            "answerPhrase must not be blank after normalization: '$answerPhrase'"
        }
        require(closeThreshold > 0.0 && closeThreshold <= matchThreshold && matchThreshold <= 1.0) {
            "Thresholds must satisfy 0.0 < closeThreshold ($closeThreshold) <= matchThreshold ($matchThreshold) <= 1.0"
        }
    }
}

/**
 * Sealed representation of the result of evaluating STT hypothesis strings.
 */
sealed interface P4AnswerResult {
    /** Best hypothesis match score is >= matchThreshold. */
    data class Match(val score: Double, val hypothesis: String) : P4AnswerResult

    /** Best hypothesis match score is >= closeThreshold but < matchThreshold. The UI displays "almost". */
    data class Close(val score: Double, val hypothesis: String) : P4AnswerResult

    /** Best hypothesis match score is < closeThreshold. */
    data class NoMatch(val score: Double, val hypothesis: String) : P4AnswerResult

    /** The input list was empty or all hypotheses were blank/non-alphanumeric. */
    data object Empty : P4AnswerResult
}

/**
 * Pure Kotlin judge for P4 voice restoration answer matching.
 *
 * Evaluates an offline STT n-best hypothesis list against a normalized answer phrase
 * using normalized Levenshtein similarity score (1 - distance / maxLen).
 *
 * Spec: docs/spec/c-sensor-judge.md DEC-04
 */
class P4AnswerJudge(val config: P4AnswerConfig = P4AnswerConfig()) {

    private val levenshtein = LevenshteinDistance.getDefaultInstance()

    /**
     * Normalizes an input string:
     * - Lowercases with Locale.ROOT.
     * - Replaces every character that is not a letter, digit, or whitespace with a space.
     * - Collapses runs of whitespace into one space, then trims.
     */
    fun normalize(text: String): String = Companion.normalize(text)

    /**
     * Evaluates a list of STT hypothesis strings (best first) against the configured answer phrase.
     *
     * Every hypothesis in the n-best list is scored, and the best-scoring hypothesis is returned.
     * When two hypotheses yield the same highest score, the earlier one in the list is retained.
     */
    fun evaluate(hypotheses: List<String>): P4AnswerResult {
        var bestScore: Double? = null
        var bestHypothesis: String? = null

        val target = config.normalizedAnswerPhrase

        for (hyp in hypotheses) {
            val norm = normalize(hyp)
            if (norm.isBlank()) continue

            val maxLen = maxOf(norm.length, target.length)
            val score = if (maxLen == 0) {
                1.0
            } else {
                val distance = levenshtein.apply(norm, target)
                1.0 - (distance.toDouble() / maxLen.toDouble())
            }

            if (bestScore == null || score > bestScore) {
                bestScore = score
                bestHypothesis = hyp
            }
        }

        if (bestScore == null || bestHypothesis == null) {
            return P4AnswerResult.Empty
        }

        return when {
            bestScore >= config.matchThreshold -> P4AnswerResult.Match(bestScore, bestHypothesis)
            bestScore >= config.closeThreshold -> P4AnswerResult.Close(bestScore, bestHypothesis)
            else -> P4AnswerResult.NoMatch(bestScore, bestHypothesis)
        }
    }

    companion object {
        fun normalize(text: String): String {
            val lower = text.lowercase(Locale.ROOT)
            val sb = StringBuilder(lower.length)
            for (i in 0 until lower.length) {
                val ch = lower[i]
                if (ch.isLetter() || ch.isDigit() || ch.isWhitespace()) {
                    sb.append(ch)
                } else {
                    sb.append(' ')
                }
            }
            return sb.toString().split("\\s+".toRegex()).filter { it.isNotEmpty() }.joinToString(" ")
        }
    }
}
