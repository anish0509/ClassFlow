package com.anish18.classflow.core.ai

import com.anish18.classflow.core.data.model.Course
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Advanced Semantic & Deep Fuzzy Matcher for Academic Courses.
 *
 * Employs multi-layer semantic heuristics:
 *   1. Normalized Course Code Matching (e.g. "CS 305" ↔ "CS-305" ↔ "cs305")
 *   2. Course Number Suffix Matching (e.g. "305" in "CS-305")
 *   3. Acronym & Initialism Resolution (min length 2, e.g. "AI" ↔ "Artificial Intelligence")
 *   4. Professor & Instructor Entity Matching (strips Dr./Prof. titles, word-boundary token checks)
 *   5. Unicode Token Jaccard Overlap & Bounded Levenshtein Edit Distance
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
        val second = scored.getOrNull(1)

        // Exact code/title match wins clearly if separated from runner-up
        if (best.first >= 0.99f && (second == null || best.first - second.first >= 0.02f)) {
            return MatchResult.ConfidentMatch(best.second, best.first)
        }

        // Require clear margin over second candidate whenever multiple courses match meaningfully
        if (best.first >= 0.50f) {
            val margin = if (second == null) 1.0f else (best.first - second.first)
            val minGap = if (best.first >= 0.85f) 0.08f else 0.15f
            if (margin >= minGap) {
                return MatchResult.ConfidentMatch(best.second, best.first)
            }
            val close = scored
                .filter { it.first >= 0.45f && (best.first - it.first) < minGap }
                .map { it.second }
                .take(3)
            if (close.size > 1) {
                return MatchResult.Ambiguous(close)
            }
            return MatchResult.ConfidentMatch(best.second, best.first)
        }

        return MatchResult.None
    }

    fun scoreMatch(query: String, course: Course): Float {
        val q = query.lowercase(Locale.ROOT).trim()
        if (q.isEmpty()) return 0.0f
        val normQ = normalize(q)

        val name = course.name.lowercase(Locale.ROOT).trim()
        val normName = normalize(name)

        val code = course.shortName.lowercase(Locale.ROOT).trim()
        val normCode = normalize(code)

        val profRaw = course.professor.lowercase(Locale.ROOT).trim()

        // ── 1. EXACT NORMALIZED CODE MATCH (e.g. "cs 305" == "cs-305") ───────
        if (normQ.isNotEmpty() && normCode.isNotEmpty()) {
            if (normQ == normCode) return 1.00f
            if (q.length >= 3 && (containsWordBoundary(code, q) || containsWordBoundary(q, code))) {
                return 0.90f
            }
        }

        // ── 2. NUMBER SUFFIX MATCH (e.g. "305" in "CS-305") ──────────────────
        val qNumberMatch = COURSE_NUMBER_REGEX.find(q)
        val codeNumberMatch = COURSE_NUMBER_REGEX.find(code)
        if (qNumberMatch != null && codeNumberMatch != null && qNumberMatch.value == codeNumberMatch.value) {
            val qAlpha = ALPHA_PREFIX_REGEX.find(q)?.value.orEmpty()
            val codeAlpha = ALPHA_PREFIX_REGEX.find(code)?.value.orEmpty()
            val isPureNumberQuery = q.matches(PURE_NUMBER_REGEX)
            if (isPureNumberQuery || (qAlpha.isNotEmpty() && qAlpha == codeAlpha)) {
                return 0.96f
            }
        }

        // ── 3. ACRONYM RESOLUTION (require length >= 2 to prevent single-char false hits) ──
        val acronym = generateAcronym(name)
        if (acronym.length >= 2 && (q.equals(acronym, ignoreCase = true) || normQ.equals(acronym, ignoreCase = true))) {
            return 0.98f
        }

        // ── 4. PROFESSOR ENTITY RESOLUTION (strip titles, enforce word boundaries & length >= 3) ──
        if (profRaw.isNotEmpty() && profRaw != "tba" && profRaw != "instructor tba") {
            val profClean = stripHonorifics(profRaw)
            if (profClean.length >= 3 && q.length >= 3) {
                if (profClean == q || containsWordBoundary(q, profClean) || containsWordBoundary(profClean, q)) {
                    return 0.92f
                }
                val profParts = profClean.split(TOKEN_SPLIT_REGEX).filter { it.length >= 3 && it !in HONORIFICS }
                if (profParts.any { part -> containsWordBoundary(q, part) }) {
                    return 0.88f
                }
            }
        }

        // ── 5. FULL TITLE EXACT / WORD-BOUNDARY SUBSTRING MATCH ──────────────
        if (name == q || (normName.isNotEmpty() && normName == normQ)) return 1.00f
        if (q.length >= 3 && name.length >= 3 &&
            (containsWordBoundary(name, q) || containsWordBoundary(q, name))
        ) {
            return 0.88f
        }

        // ── 6. UNICODE TOKEN OVERLAP & JACCARD ───────────────────────────────
        val qTokens = q.split(TOKEN_SPLIT_REGEX).filter { it.length > 1 }.toSet()
        val nameTokens = name.split(TOKEN_SPLIT_REGEX).filter { it.length > 1 }.toSet()
        if (qTokens.isNotEmpty() && nameTokens.isNotEmpty()) {
            val intersection = qTokens.intersect(nameTokens).size
            val union = qTokens.union(nameTokens).size
            val jaccard = intersection.toFloat() / union.toFloat()
            if (intersection > 0 && jaccard >= 0.3f) {
                return (0.70f + jaccard * 0.25f).coerceAtMost(0.92f)
            }
        }

        // ── 7. BOUNDED LEVENSHTEIN DISTANCE RATIO (handles typos safely) ─────
        if (q.length >= 3) {
            val levName = levenshteinRatio(q, name)
            val levCode = if (code.length >= 3) levenshteinRatio(q, code) else 0f
            val bestLev = maxOf(levName, levCode)
            if (bestLev >= 0.65f) {
                return bestLev * 0.85f
            }
        }

        return 0.0f
    }

    private fun normalize(str: String): String =
        str.lowercase(Locale.ROOT).replace(NON_ALNUM_UNICODE_REGEX, "")

    private fun stripHonorifics(prof: String): String =
        prof.split(TOKEN_SPLIT_REGEX)
            .filter { it.isNotBlank() && it !in HONORIFICS }
            .joinToString(" ")
            .trim()

    private fun containsWordBoundary(haystack: String, needle: String): Boolean {
        if (needle.length < 3 || haystack.isEmpty()) return false
        val pattern = Regex("""(?<![\p{L}\p{N}])${Regex.escape(needle)}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        return pattern.containsMatchIn(haystack)
    }

    private fun generateAcronym(title: String): String {
        val words = title.split(WHITESPACE_REGEX)
            .filter { it.isNotBlank() && it.lowercase(Locale.ROOT) !in STOP_WORDS }
        return words.mapNotNull { w ->
            w.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()
        }.joinToString("")
    }

    private fun levenshteinRatio(s1: String, s2: String): Float {
        val m = s1.length
        val n = s2.length
        if (m == 0 || n == 0) return 0f
        if (m > MAX_LEVENSHTEIN_LEN || n > MAX_LEVENSHTEIN_LEN) return 0f
        val maxLen = maxOf(m, n)
        // Early exit: impossible to reach >= 0.65f if length difference alone exceeds 35%
        if (abs(m - n).toFloat() / maxLen.toFloat() > 0.35f) return 0f

        var prev = IntArray(n + 1) { it }
        var curr = IntArray(n + 1)
        for (i in 1..m) {
            curr[0] = i
            for (j in 1..n) {
                curr[j] = if (s1[i - 1] == s2[j - 1]) {
                    prev[j - 1]
                } else {
                    1 + minOf(prev[j], curr[j - 1], prev[j - 1])
                }
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        val dist = prev[n]
        return (1.0f - (dist.toFloat() / maxLen.toFloat())).coerceIn(0f, 1f)
    }

    companion object {
        private const val MAX_LEVENSHTEIN_LEN = 80
        private val TOKEN_SPLIT_REGEX = Regex("""[^\p{L}\p{N}]+""")
        private val NON_ALNUM_UNICODE_REGEX = Regex("""[^\p{L}\p{N}]""")
        private val WHITESPACE_REGEX = Regex("""\s+""")
        private val COURSE_NUMBER_REGEX = Regex("""\b\d{2,4}\b|\d{2,4}""")
        private val ALPHA_PREFIX_REGEX = Regex("""[\p{L}]+""")
        private val PURE_NUMBER_REGEX = Regex("""^\d{2,4}$""")
        private val STOP_WORDS = setOf("for", "and", "of", "in", "to", "the", "a", "an", "on", "with", "&")
        private val HONORIFICS = setOf("dr", "prof", "professor", "mr", "mrs", "ms", "sir", "madam", "maam", "instructor", "doctor")
    }
}
