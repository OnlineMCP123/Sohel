package com.example.ai

import com.example.data.model.DetectedLanguage
import com.example.voice.WakeWordMatcher

data class NormalizedCommand(
    val raw: String,
    val cleaned: String,
    val lowercase: String,
    val detectedLanguage: DetectedLanguage
)

data class ParsedTime(
    val hour24: Int,
    val minute: Int
)

/**
 * Normalizes pure English, pure Devanagari Hindi, and code-switched Hinglish transcripts
 * before passing them into Quick Rules or the on-device Local LLM.
 */
object TrilingualNormalizer {

    private val hinglishMarkers = setOf(
        "kholo", "khol", "chalao", "chala", "jala", "jalao", "band", "karo", "kar", "karna",
        "baje", "subah", "shaam", "sham", "raat", "dopahar", "laga", "lagao", "laga do",
        "bhejo", "bhej", "dhoondo", "dhundo", "rasta", "dikhao", "batao", "bata",
        "yaad", "likho", "padho", "mera", "mere", "meri", "ka", "ki", "ke", "ko", "par",
        "pe", "mein", "me", "hai", "hain", "hoon", "hu", "pankha", "batti", "kitni",
        "kitna", "namaste", "shukriya", "dhanyavad", "bilkul", "abhi", "jaldi", "pahunch",
        "utha", "dena", "kya", "kaun", "kaise", "samay", "ghanta", "ghante"
    )

    private val numberWords = mapOf(
        "ek" to 1, "एक" to 1, "one" to 1,
        "do" to 2, "दो" to 2, "two" to 2,
        "teen" to 3, "तीन" to 3, "three" to 3,
        "chaar" to 4, "char" to 4, "चार" to 4, "four" to 4,
        "paanch" to 5, "panch" to 5, "पांच" to 5, "पाँच" to 5, "five" to 5,
        "chhe" to 6, "che" to 6, "chhah" to 6, "छह" to 6, "छ:" to 6, "six" to 6,
        "saat" to 7, "sat" to 7, "सात" to 7, "seven" to 7,
        "aath" to 8, "ath" to 8, "आठ" to 8, "eight" to 8,
        "nau" to 9, "नौ" to 9, "nine" to 9,
        "das" to 10, "दस" to 10, "ten" to 10,
        "gyarah" to 11, "ग्यारह" to 11, "eleven" to 11,
        "barah" to 12, "बारह" to 12, "twelve" to 12,
        "pandrah" to 15, "पंद्रह" to 15, "fifteen" to 15,
        "bees" to 20, "बीस" to 20, "twenty" to 20,
        "pachis" to 25, "पच्चीस" to 25, "twenty five" to 25,
        "tees" to 30, "तीस" to 30, "thirty" to 30,
        "paitalis" to 45, "पैंतालीस" to 45, "forty five" to 45,
        "saath" to 60, "साठ" to 60, "sixty" to 60
    )

    fun normalize(input: String): NormalizedCommand {
        val stripped = WakeWordMatcher.stripLeadingWakeWord(input)
        val asciiDigits = convertDevanagariDigits(stripped)
            .replace(Regex("\\s+"), " ")
            .trim()
        val lower = asciiDigits.lowercase()
        val lang = detectLanguage(asciiDigits, lower)
        return NormalizedCommand(
            raw = input.trim(),
            cleaned = asciiDigits,
            lowercase = lower,
            detectedLanguage = lang
        )
    }

    fun detectLanguage(cleaned: String, lower: String): DetectedLanguage {
        val devanagariCount = cleaned.count { it in '\u0900'..'\u097F' }
        val latinCount = cleaned.count { it in 'a'..'z' || it in 'A'..'Z' }

        if (devanagariCount >= 2 && latinCount < devanagariCount) {
            return DetectedLanguage.HINDI
        }
        if (devanagariCount >= 2 && latinCount >= 2) {
            return DetectedLanguage.HINGLISH
        }
        val tokens = lower.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }
        val hinglishHits = tokens.count { it in hinglishMarkers }
        return if (hinglishHits >= 1) DetectedLanguage.HINGLISH else DetectedLanguage.ENGLISH
    }

    fun convertDevanagariDigits(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch in '\u0966'..'\u096F') {
                sb.append(('0'.code + (ch.code - '\u0966'.code)).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Parses English, Hinglish, and Hindi time phrases like:
     * "subah 7 baje", "subah saat baje", "shaam 6:30 baje", "saadhe 7 baje", "7:15 am", "सुबह 7 बजे".
     */
    fun parseTimePhrase(text: String): ParsedTime? {
        val normalized = convertDevanagariDigits(text).lowercase()
        val isMorning = normalized.contains("subah") || normalized.contains("सुबह") ||
            normalized.contains("savere") || normalized.contains("morning") ||
            Regex("\\b(am|a\\.m\\.)\\b").containsMatchIn(normalized)
        val isEveningOrNight = normalized.contains("shaam") || normalized.contains("sham") ||
            normalized.contains("शाम") || normalized.contains("raat") ||
            normalized.contains("रात") || normalized.contains("evening") ||
            normalized.contains("night") || normalized.contains("afternoon") ||
            normalized.contains("dopahar") || normalized.contains("दोपहर") ||
            Regex("\\b(pm|p\\.m\\.)\\b").containsMatchIn(normalized)

        val isHalfPast = normalized.contains("saadhe") || normalized.contains("sadhe") ||
            normalized.contains("साढ़े") || normalized.contains("साढ़े")
        val isQuarterPast = normalized.contains("sawa") || normalized.contains("सवा")
        val isQuarterTo = normalized.contains("paune") || normalized.contains("पौने")

        // 1. Explicit HH:MM
        val colonMatch = Regex("(\\d{1,2})\\s*:\\s*(\\d{2})").find(normalized)
        var hour: Int? = null
        var minute = 0

        if (colonMatch != null) {
            hour = colonMatch.groupValues[1].toIntOrNull()
            minute = colonMatch.groupValues[2].toIntOrNull() ?: 0
        } else {
            // 2. Digit before "baje / बजे / am / pm / o'clock"
            val digitMatch = Regex("\\b(\\d{1,2})\\s*(baje|बजे|am|pm|a\\.m\\.|p\\.m\\.|o'clock)?\\b")
                .findAll(normalized)
                .firstOrNull { m ->
                    val h = m.groupValues[1].toIntOrNull() ?: -1
                    h in 0..23
                }
            if (digitMatch != null) {
                hour = digitMatch.groupValues[1].toIntOrNull()
            } else {
                // 3. Spoken Hindi/English number word
                val tokens = normalized.split(Regex("[\\s,]+"))
                for (tok in tokens) {
                    val v = numberWords[tok]
                    if (v != null && v in 1..12) {
                        hour = v
                        break
                    }
                }
            }
        }

        if (hour == null) return null

        if (isHalfPast && minute == 0) minute = 30
        if (isQuarterPast && minute == 0) minute = 15
        if (isQuarterTo && minute == 0) {
            hour = if (hour > 1) hour - 1 else 12
            minute = 45
        }

        var hour24 = hour
        if (isEveningOrNight && hour24 in 1..11) {
            hour24 += 12
        } else if (isMorning && hour24 == 12) {
            hour24 = 0
        }

        return ParsedTime(
            hour24 = hour24.coerceIn(0, 23),
            minute = minute.coerceIn(0, 59)
        )
    }

    /**
     * Parses duration in seconds from phrases like "10 minute", "das minute", "30 seconds", "1 ghanta".
     */
    fun parseDurationSeconds(text: String): Int? {
        val normalized = convertDevanagariDigits(text).lowercase()
        var totalSeconds = 0

        val hourMatch = Regex("(\\d+)\\s*(hour|hours|hr|hrs|ghanta|ghante|घंटा|घंटे)").find(normalized)
        if (hourMatch != null) {
            totalSeconds += (hourMatch.groupValues[1].toIntOrNull() ?: 0) * 3600
        }
        val minMatch = Regex("(\\d+)\\s*(minute|minutes|min|mins|मिनट)").find(normalized)
        if (minMatch != null) {
            totalSeconds += (minMatch.groupValues[1].toIntOrNull() ?: 0) * 60
        }
        val secMatch = Regex("(\\d+)\\s*(second|seconds|sec|secs|सेकंड)").find(normalized)
        if (secMatch != null) {
            totalSeconds += (secMatch.groupValues[1].toIntOrNull() ?: 0)
        }

        if (totalSeconds > 0) return totalSeconds

        // Word-based fallback (e.g., "paanch minute", "das second")
        val tokens = normalized.split(Regex("[\\s,]+"))
        for (i in tokens.indices) {
            val num = numberWords[tokens[i]] ?: continue
            val next = tokens.getOrNull(i + 1).orEmpty()
            when {
                next.startsWith("hour") || next.startsWith("ghant") || next.contains("घंट") ->
                    return num * 3600
                next.startsWith("min") || next.contains("मिनट") ->
                    return num * 60
                next.startsWith("sec") || next.contains("सेकंड") ->
                    return num
            }
        }
        return null
    }
}
