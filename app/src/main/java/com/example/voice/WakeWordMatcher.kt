package com.example.voice

/**
 * Matches the single wake word "Jarvis" (no "Hey" prefix required), including
 * Indian English, British English, and Devanagari Hindi pronunciation variants.
 */
object WakeWordMatcher {

    private val wakeVariants = listOf(
        "jarvis",
        "jarvish",
        "jarves",
        "jarvas",
        "jarwis",
        "jarbis",
        "jervis",
        "jervish",
        "jaarvis",
        "charvis",
        "जार्विस",
        "जारविस",
        "जर्विस",
        "जरविस",
        "जाविश",
        "जार्विश",
        "जार्बिस"
    )

    data class WakeMatch(
        val matched: Boolean,
        val trailingCommand: String = ""
    )

    fun detect(transcript: String): WakeMatch {
        if (transcript.isBlank()) return WakeMatch(false)
        val trimmed = transcript.trim()
        val lower = trimmed.lowercase()

        for (variant in wakeVariants) {
            val index = lower.indexOf(variant)
            if (index >= 0) {
                val after = trimmed.substring(index + variant.length)
                    .trimStart(',', '.', ':', ';', '!', '?', '-', ' ', '।')
                    .trim()
                return WakeMatch(matched = true, trailingCommand = after)
            }
        }
        return WakeMatch(false)
    }

    fun stripLeadingWakeWord(transcript: String): String {
        val match = detect(transcript)
        return if (match.matched && match.trailingCommand.isNotBlank()) {
            match.trailingCommand
        } else {
            transcript.trim()
        }
    }
}
