package com.tapocdev.packpulse.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Locale
import kotlinx.serialization.json.Json

@Entity(tableName = "medication_ai_summaries")
data class MedicationAiSummary(
    @PrimaryKey
    val medicationKey: String,
    val displayName: String,
    val shortSummary: String,
    val detailedSummary: String,
    val sourcesJson: String = "[]",
    val updatedAtEpochMs: Long
) {
    fun sources(): List<String> {
        if (sourcesJson.isBlank()) return emptyList()
        return try {
            json.decodeFromString<List<String>>(sourcesJson)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun shortSummaryWordCount(): Int = countWords(shortSummary)

    companion object {
        const val MAX_SHORT_SUMMARY_WORDS = 99

        private val json = Json { ignoreUnknownKeys = true }
        private val parentheticalRegex = Regex("""\s*\([^)]*\)""")
        private val trailingStrengthRegex = Regex(
            """\s+\d+(?:\.\d+)?\s*(?:mg|mcg|g|ml|iu|%|tab|tabs|tablet|tablets|cap|caps|capsule|capsules|chew|chews|chewable|chewables)\b.*$""",
            RegexOption.IGNORE_CASE
        )
        private val multiSpaceRegex = Regex("""\s+""")

        fun normalizeKey(medicationName: String): String {
            val cleaned = medicationName
                .trim()
                .replace(parentheticalRegex, "")
                .replace(trailingStrengthRegex, "")
                .replace(multiSpaceRegex, " ")
                .trim()
                .lowercase(Locale.US)
            return cleaned
        }

        fun encodeSources(sources: List<String>): String {
            val cleaned = sources.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            return json.encodeToString(cleaned)
        }

        fun countWords(text: String): Int =
            text.trim().split(Regex("""\s+""")).count { it.isNotBlank() }

        fun enforceShortSummaryWordLimit(
            text: String,
            maxWords: Int = MAX_SHORT_SUMMARY_WORDS
        ): String {
            val trimmed = text.trim().replace(Regex("""\s+"""), " ")
            if (trimmed.isEmpty()) return ""
            val words = trimmed.split(" ")
            if (words.size <= maxWords) return trimmed
            val truncated = words.take(maxWords).joinToString(" ").trimEnd(',', ';', ':')
            return if (truncated.endsWith(".") || truncated.endsWith("!") || truncated.endsWith("?")) {
                truncated
            } else {
                "$truncated..."
            }
        }
    }
}
