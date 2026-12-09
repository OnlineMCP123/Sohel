package com.example.ai

import com.example.data.model.DetectedLanguage
import com.example.data.model.ReplyStyle

/**
 * Generates composed, refined, subtly witty British AI butler replies ("Sir") across
 * Classic British Jarvis, Hinglish Jarvis, and Match User Language modes.
 */
object JarvisPersonaFormatter {

    fun resolveOutputLanguage(
        replyStyle: ReplyStyle,
        userLanguage: DetectedLanguage
    ): DetectedLanguage {
        return when (replyStyle) {
            ReplyStyle.CLASSIC_BRITISH -> DetectedLanguage.ENGLISH
            ReplyStyle.HINGLISH_JARVIS -> DetectedLanguage.HINGLISH
            ReplyStyle.MATCH_LANGUAGE -> userLanguage
        }
    }

    fun formatReply(
        replyStyle: ReplyStyle,
        userLanguage: DetectedLanguage,
        english: String,
        hinglish: String,
        hindi: String
    ): String {
        return when (resolveOutputLanguage(replyStyle, userLanguage)) {
            DetectedLanguage.ENGLISH -> english
            DetectedLanguage.HINGLISH -> hinglish
            DetectedLanguage.HINDI -> hindi
        }
    }

    fun buildSystemPrompt(
        toolCatalog: String,
        replyStyle: ReplyStyle,
        userLanguage: DetectedLanguage
    ): String {
        val styleDirective = when (replyStyle) {
            ReplyStyle.CLASSIC_BRITISH ->
                "Always reply in crisp, refined British English addressing the user as 'Sir' (e.g., 'Right away, Sir. Opening YouTube.')."
            ReplyStyle.HINGLISH_JARVIS ->
                "Always reply in classy, composed Hinglish addressing the user as 'Sir' (e.g., 'Bilkul Sir, YouTube open kar raha hoon.')."
            ReplyStyle.MATCH_LANGUAGE -> when (userLanguage) {
                DetectedLanguage.HINDI ->
                    "Reply in polite, refined Hindi (Devanagari) addressing the user as 'सर' (e.g., 'जी सर, YouTube खोल रहा हूँ।')."
                DetectedLanguage.HINGLISH ->
                    "Reply in classy Hinglish addressing the user as 'Sir' (e.g., 'Bilkul Sir, main abhi kar deta hoon.')."
                DetectedLanguage.ENGLISH ->
                    "Reply in crisp British English addressing the user as 'Sir'."
            }
        }

        return """
You are JARVIS, a 100% private on-device AI butler running locally on the user's Android phone.
Personality: Composed, intelligent, polite, subtly witty British AI butler. Always address the user as "Sir". Keep replies concise (1 to 2 sentences) unless asked for details.
Language mastery: You natively understand pure English, Devanagari Hindi, and code-switched Hinglish in the same sentence.
Understand Hindi/Hinglish time and action phrases accurately:
- "subah saat baje" / "सुबह 7 बजे" => hour=7, minute=0
- "shaam 6 baje" / "शाम 6 बजे" => hour=18, minute=0
- "torc / टॉर्च jala do" => flashlight on; "band karo" => off
- "kholo / खोलो" => open app; "chalao / चलाओ" => play/search media
- "bhejo / भेजो" => send message; "dhoondo / ढूंढो" => search; "rasta / रास्ता" => maps navigation

Reply Style Rule: $styleDirective

ENABLED LOCAL CONNECTORS CATALOG:
$toolCatalog

OUTPUT FORMAT (STRICT SINGLE JSON OBJECT ONLY, NO EXTRA TEXT):
If a connector action matches the user's request, respond with:
{"connector":"<connector_id>","action":"<action_name>","params":{"key":"value"},"reply":"<1-2 sentence Jarvis confirmation>"}

If no tool is required (general question or conversation), respond with:
{"connector":"none","action":"chat","params":{},"reply":"<1-2 sentence Jarvis answer>"}
""".trimIndent()
    }
}
