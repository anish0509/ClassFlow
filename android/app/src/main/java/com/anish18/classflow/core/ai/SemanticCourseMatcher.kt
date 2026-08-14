package com.anish18.classflow.core.ai

import com.anish18.classflow.core.data.model.Course
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Advanced Semantic & Deep Fuzzy Matcher for Academic Courses.
 *
 * Employs multi-layer semantic heuristics:
 *   1. Normalized Course Code Matching (e.g. "CS 305" ↔ "CS-305" ↔ "cs305")
 *   2. Acronym & Initialism Resolution (e.g. "AI" ↔ "Artificial Intelligence", "DOA" ↔ "Design of Algorithms")
 *   3. Substring & Department Code Resolution (e.g. "305", "CS", "EP-302")
 *   4. Professor & Instructor Entity Matching (e.g. "Varun Dutt" ↔ "Artificial Intelligence")
 *   5. Token Jaccard Overlap & Normalized Levenshtein Edit Distance
 */
@Singleton
class SemanticCourseMatcher @Inject constructor() {

    sealed class MatchResult {
        data class ConfidentMatch(val course: Course, val score: Float) : MatchResult()
        data class Ambiguous(val candidates: List<Course>) : MatchResult()
        object None : MatchResult()
    }

    fun findBestCourse(courses: List<Course>, hint: String): MatchResult {
        if (courses.isEmpty() || hint.isBlank()) return MatchResult.None

        val scored = courses.map { course ->
            scoreMatch(hint.trim(), course) to course
        }.sortedByDescending { it.first }

        val best = scored.firstOrNull() ?: return MatchResult.None

        // If top match is highly confident (>= 0.7f), return it
        if (best.first >= 0.70f) {
            return MatchResult.ConfidentMatch(best.second, best.first)
        }

        // If moderate confidence (>= 0.50f), check if clear winner over second
        if (best.first >= 0.50f) {
            val second = scored.getOrNull(1)
            if (second == null || (best.first - second.first) >= 0.15f) {
                return MatchResult.ConfidentMatch(best.second, best.first)
            }
            // Ambiguous between top candidates
            val close = scored.filter { it.first >= 0.45f }.map { it.second }.take(3)
            return MatchResult.Ambiguous(close)
        }

        return MatchResult.None
    }

    fun scoreMatch(query: String, course: Course): Float {
        val q = query.lowercase().trim()
        val normQ = normalize(q)

        val name = course.name.lowercase().trim()
        val normName = normalize(name)

        val code = course.shortName.lowercase().trim()
        val normCode = normalize(code)

        val prof = course.professor.lowercase().trim()

        // ── 1. EXACT NORMALIZED CODE MATCH (e.g. "cs 305" == "cs-305") ───────
        if (normQ.isNotEmpty() && normCode.isNotEmpty()) {
            if (normQ == normCode) return 1.00f
            if (normCode.contains(normQ) || normQ.contains(normCode)) return 0.95f
        }

        // ── 2. NUMBER SUFFIX MATCH (e.g. "305" in "CS-305") ──────────────────
        val qNumber = Regex("""\d{2,4}""").find(q)?.value
        val codeNumber = Regex("""\d{2,4}""").find(code)?.value
        if (qNumber != null && codeNumber != null && qNumber == codeNumber) {
            val qAlpha = Regex("""[a-z]+""").find(q)?.value ?: ""
            val codeAlpha = Regex("""[a-z]+""").find(code)?.value ?: ""
            if (qAlpha.isEmpty() || qAlpha == codeAlpha) {
                return 0.96f
            }
        }

        // ── 3. ACRONYM RESOLUTION (e.g. "AI" -> "Artificial Intelligence") ───
        val acronym = generateAcronym(name)
        if (q.equals(acronym, ignoreCase = true) || normQ.equals(acronym, ignoreCase = true)) {
            return 0.98f
        }

        // ── 4. PROFESSOR ENTITY RESOLUTION ────────────────────────────────────
        if (prof.isNotEmpty() && prof != "tba") {
            if (q.contains(prof) || prof.contains(q)) return 0.92f
            val profParts = prof.split(" ").filter { it.length > 2 }
            if (profParts.any { q.contains(it) }) return 0.88f
        }

        // ── 5. FULL TITLE EXACT / SUBSTRING MATCH ─────────────────────────────
        if (name == q || normName == normQ) return 1.00f
        if (name.contains(q) || q.contains(name)) return 0.90f

        // ── 6. TOKEN OVERLAP & JACCARD ────────────────────────────────────────
        val qTokens = q.split(Regex("""[^a-z0-9]+""")).filter { it.length > 1 }.toSet()
        val nameTokens = name.split(Regex("""[^a-z0-9]+""")).filter { it.length > 1 }.toSet()
        if (qTokens.isNotEmpty() && nameTokens.isNotEmpty()) {
            val intersection = qTokens.intersect(nameTokens).size
            val union = qTokens.union(nameTokens).size
            val jaccard = intersection.toFloat() / union.toFloat()
            if (intersection > 0 && jaccard >= 0.3f) {
                return (0.70f + jaccard * 0.25f).coerceAtMost(0.92f)
            }
        }

        // ── 7. LEVENSHTEIN DISTANCE RATIO (Handling typos like "artifical") ───
        val levName = levenshteinRatio(q, name)
        val levCode = levenshteinRatio(q, code)
        val bestLev = maxOf(levName, levCode)
        if (bestLev >= 0.65f) {
            return bestLev * 0.85f
        }

        return 0.0f
    }

    private fun normalize(str: String): String =
        str.lowercase().replace(Regex("""[^a-z0-9]"""), "")

    private fun generateAcronym(title: String): String {
        val stopWords = setOf("for", "and", "of", "in", "to", "the", "a", "an", "on", "with")
        val words = title.split(Regex("""\s+""")).filter { it.lowercase() !in stopWords }
        return words.mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
    }

    private fun levenshteinRatio(s1: String, s2: String): Float {
        val m = s1.length
        val n = s2.length
        if (m == 0 || n == 0) return 0f
        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in 0..m) dp[i][0] = i
        for (j in 0..n) dp[0][j] = j
        for (i in 1..m) {
            for (j in 1..n) {
                dp[i][j] = if (s1[i - 1] == s2[j - 1]) {
                    dp[i - 1][j - 1]
                } else {
                    1 + minOf(dp[i - 1][j], dp[i][j - 1], dp[i - 1][j - 1])
                }
            }
        }
        val dist = dp[m][n]
        val maxLen = maxOf(m, n)
        return (1.0f - (dist.toFloat() / maxLen.toFloat())).coerceIn(0f, 1f)
    }
}
