package com.example.ai

import com.example.data.local.CustomWebhookEntity
import com.example.data.model.DetectedLanguage
import com.example.data.model.ReplyStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class QuickRuleMatch {
    data class ToolAction(
        val connectorId: String,
        val action: String,
        val params: Map<String, String>
    ) : QuickRuleMatch()

    data class DirectReply(val replyText: String) : QuickRuleMatch()
}

/**
 * Instant zero-latency Trilingual Offline Quick Rules Router matching pure English,
 * Romanized Hinglish, Devanagari Hindi keywords, and custom webhook voice triggers.
 */
object TrilingualQuickRulesRouter {

    fun route(
        cmd: NormalizedCommand,
        enabledConnectorIds: Set<String>,
        customWebhooks: List<CustomWebhookEntity>,
        replyStyle: ReplyStyle
    ): QuickRuleMatch? {
        val text = cmd.cleaned
        val lower = cmd.lowercase

        // 1. Custom Dynamic Webhook Voice Triggers (English / Hinglish / Hindi)
        for (webhook in customWebhooks) {
            if (!webhook.enabled) continue
            val webhookConnectorId = "webhook_${webhook.id}"
            if (webhookConnectorId !in enabledConnectorIds) continue
            val triggers = webhook.triggerKeywords
                .split(",", ";", "\n")
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
            if (triggers.any { kw -> lower.contains(kw) || text.contains(kw, ignoreCase = true) }) {
                return QuickRuleMatch.ToolAction(
                    connectorId = webhookConnectorId,
                    action = "trigger_webhook",
                    params = mapOf("command" to text)
                )
            }
        }

        // 2. Flashlight / Torch
        if ("phone_system" in enabledConnectorIds && containsAny(
                lower, text,
                "flashlight", "torch", "flash light", "टॉर्च", "फ्लैशलाइट", "टार्च"
            )
        ) {
            val turnOff = containsAny(lower, text, "off", "band", "बंद", "close", "disable", "bujha")
            val turnOn = containsAny(lower, text, "on", "jala", "jalao", "जला", "start", "chalu", "enable")
            val state = when {
                turnOff -> "off"
                turnOn -> "on"
                else -> "toggle"
            }
            return QuickRuleMatch.ToolAction(
                connectorId = "phone_system",
                action = "toggle_flashlight",
                params = mapOf("state" to state)
            )
        }

        // 3. Battery Status
        if ("phone_system" in enabledConnectorIds && containsAny(
                lower, text,
                "battery", "बैटरी", "charging", "charge kitna", "charge kitni"
            )
        ) {
            return QuickRuleMatch.ToolAction(
                connectorId = "phone_system",
                action = "battery_status",
                params = emptyMap()
            )
        }

        // 4. Alarm
        if ("phone_system" in enabledConnectorIds && containsAny(
                lower, text,
                "alarm", "अलार्म", "utha dena", "जगा देना"
            )
        ) {
            val parsedTime = TrilingualNormalizer.parseTimePhrase(text)
            val params = mutableMapOf<String, String>()
            if (parsedTime != null) {
                params["hour"] = parsedTime.hour24.toString()
                params["minute"] = parsedTime.minute.toString()
            } else {
                params["hour"] = "7"
                params["minute"] = "0"
            }
            params["label"] = "JARVIS Alarm"
            return QuickRuleMatch.ToolAction(
                connectorId = "phone_system",
                action = "set_alarm",
                params = params
            )
        }

        // 5. Timer
        if ("phone_system" in enabledConnectorIds && containsAny(
                lower, text,
                "timer", "टाइमर", "countdown"
            )
        ) {
            val seconds = TrilingualNormalizer.parseDurationSeconds(text) ?: 300
            return QuickRuleMatch.ToolAction(
                connectorId = "phone_system",
                action = "set_timer",
                params = mapOf("seconds" to seconds.toString(), "label" to "JARVIS Timer")
            )
        }

        // 6. WhatsApp Message (e.g. "Rahul ko WhatsApp kar ki 10 minute mein pahunch raha hoon")
        if ("whatsapp_sms" in enabledConnectorIds && containsAny(
                lower, text,
                "whatsapp", "व्हाट्सएप", "व्हाट्सऐप", "watsapp"
            )
        ) {
            val (recipient, message) = extractWhatsAppFields(text)
            return QuickRuleMatch.ToolAction(
                connectorId = "whatsapp_sms",
                action = "send_whatsapp",
                params = mapOf("recipient" to recipient, "message" to message)
            )
        }

        // 7. SMS Composer
        if ("whatsapp_sms" in enabledConnectorIds && containsAny(
                lower, text,
                "sms", "text message", "message bhejo", "मैसेज भेजो"
            )
        ) {
            val (recipient, message) = extractSmsFields(text)
            return QuickRuleMatch.ToolAction(
                connectorId = "whatsapp_sms",
                action = "compose_sms",
                params = mapOf("recipient" to recipient, "message" to message)
            )
        }

        // 8. Dial Phone Number
        if ("whatsapp_sms" in enabledConnectorIds && containsAny(
                lower, text,
                "call ", "dial ", "phone lagao", "कॉल करो", "कॉल लगाओ"
            )
        ) {
            val digits = Regex("[+]?[0-9][0-9\\s-]{5,}").find(text)?.value?.replace(" ", "").orEmpty()
            val target = digits.ifBlank {
                text.replace(Regex("(?i)(call|dial|phone lagao|ko|karo|कॉल|लगाओ|करो)"), "").trim()
            }
            return QuickRuleMatch.ToolAction(
                connectorId = "whatsapp_sms",
                action = "dial_number",
                params = mapOf("phone" to target)
            )
        }

        // 9. YouTube Search / Play
        if ("web_media" in enabledConnectorIds && containsAny(
                lower, text,
                "youtube", "यूट्यूब", "song chalao", "gana chalao", "गाना चलाओ", "play song"
            )
        ) {
            val query = text
                .replace(Regex("(?i)(youtube|यूट्यूब|par|pe|per|mein|me|open|kholo|खोलो|play|chalao|चलाओ|karo|song|gana|गाना|ka|ki|ke|search|video)"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            return if (query.isNotEmpty()) {
                QuickRuleMatch.ToolAction(
                    connectorId = "web_media",
                    action = "play_youtube",
                    params = mapOf("query" to query)
                )
            } else {
                QuickRuleMatch.ToolAction(
                    connectorId = "phone_system",
                    action = "open_app",
                    params = mapOf("app_name" to "YouTube")
                )
            }
        }

        // 10. Google Maps Navigation
        if ("web_media" in enabledConnectorIds && containsAny(
                lower, text,
                "maps", "navigate", "navigation", "directions", "rasta", "रास्ता", "route to", "मैप्स"
            )
        ) {
            val dest = text
                .replace(Regex("(?i)(google maps|maps|मैप्स|navigate to|navigate|navigation|directions to|directions|rasta|रास्ता|dikhao|batao|ka|ki|ke|par|pe|start|open|route to|route|to)"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            return QuickRuleMatch.ToolAction(
                connectorId = "web_media",
                action = "navigate_maps",
                params = mapOf("destination" to dest.ifBlank { "nearest cafe" })
            )
        }

        // 11. Notes & Calendar Reminders
        if ("notes_reminder" in enabledConnectorIds && containsAny(
                lower, text,
                "read note", "my notes", "mere note", "notes padho", "notes sunao", "नोट पढ़ो", "नोट दिखाओ"
            )
        ) {
            return QuickRuleMatch.ToolAction(
                connectorId = "notes_reminder",
                action = "read_notes",
                params = emptyMap()
            )
        }

        if ("notes_reminder" in enabledConnectorIds && containsAny(
                lower, text,
                "calendar", "event", "meeting", "appointment", "कैलेंडर"
            )
        ) {
            val title = text
                .replace(Regex("(?i)(create|add|schedule|set|calendar|event|meeting|on|in|for|कैलेंडर|इवेंट)"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "JARVIS Event" }
            return QuickRuleMatch.ToolAction(
                connectorId = "notes_reminder",
                action = "create_calendar_event",
                params = mapOf("title" to title)
            )
        }

        if ("notes_reminder" in enabledConnectorIds && containsAny(
                lower, text,
                "note", "नोट", "yaad rakhna", "yaad dilana", "लिख लो", "याद रखना"
            )
        ) {
            val content = text
                .replace(Regex("(?i)(take a note|save note|save a note|add note|note likho|note karo|note|नोट|yaad rakhna|yaad dilana|ki|that|लिख लो|याद रखना)"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { text }
            return QuickRuleMatch.ToolAction(
                connectorId = "notes_reminder",
                action = "save_note",
                params = mapOf("title" to "Voice Note", "content" to content)
            )
        }

        // 12. Smart Home (Local Home Assistant)
        if ("smart_home" in enabledConnectorIds && containsAny(
                lower, text,
                "light", "lights", "lamp", "batti", "बत्ती", "fan", "pankha", "पंखा",
                "ac ", "air conditioner", "switch", "scene", "bedroom", "living room"
            )
        ) {
            val turnOff = containsAny(lower, text, "off", "band", "बंद", "close")
            val domain = when {
                containsAny(lower, text, "fan", "pankha", "पंखा") -> "fan"
                containsAny(lower, text, "ac ", "air conditioner") -> "climate"
                containsAny(lower, text, "scene") -> "scene"
                containsAny(lower, text, "switch") -> "switch"
                else -> "light"
            }
            val entityName = text
                .replace(Regex("(?i)(turn|switch|on|off|karo|kar do|band|chalu|jala|jalao|please|the|ki|ka|बंद|जला|चलाओ)"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "living_room_$domain" }
            return QuickRuleMatch.ToolAction(
                connectorId = "smart_home",
                action = if (domain == "scene") "activate_scene" else "control_device",
                params = mapOf(
                    "domain" to domain,
                    "entity_name" to entityName,
                    "state" to if (turnOff) "off" else "on"
                )
            )
        }

        // 13. System Settings (Wi-Fi / Bluetooth / Sound)
        if ("phone_system" in enabledConnectorIds && containsAny(
                lower, text,
                "wi-fi", "wifi", "वाईफाई", "bluetooth", "ब्लूटूथ", "sound settings", "volume settings"
            )
        ) {
            val panel = when {
                containsAny(lower, text, "bluetooth", "ब्लूटूथ") -> "bluetooth"
                containsAny(lower, text, "sound", "volume") -> "sound"
                else -> "wifi"
            }
            return QuickRuleMatch.ToolAction(
                connectorId = "phone_system",
                action = "open_settings",
                params = mapOf("panel" to panel)
            )
        }

        // 14. Web Search / Open URL
        if ("web_media" in enabledConnectorIds) {
            val urlMatch = Regex("(https?://\\S+|\\b[a-z0-9-]+\\.(com|in|org|net|io|dev)\\b)").find(lower)
            if (urlMatch != null && !lower.contains("youtube")) {
                return QuickRuleMatch.ToolAction(
                    connectorId = "web_media",
                    action = "open_url",
                    params = mapOf("url" to urlMatch.value)
                )
            }
            if (containsAny(lower, text, "search", "google", "dhoondo", "dhundo", "ढूंढो", "खोजो")) {
                val query = text
                    .replace(Regex("(?i)(google par|google pe|google|search for|search|dhoondo|dhundo|ढूंढो|खोजो|karo|ke baare mein)"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                if (query.isNotEmpty()) {
                    return QuickRuleMatch.ToolAction(
                        connectorId = "web_media",
                        action = "search_google",
                        params = mapOf("query" to query)
                    )
                }
            }
        }

        // 15. Launch Installed App ("open Spotify", "Camera kholo", "यूट्यूब खोलो")
        if ("phone_system" in enabledConnectorIds && containsAny(
                lower, text,
                "open ", "launch ", "start ", "kholo", "khol do", "खोलो", "खोल दो", "chalu karo"
            )
        ) {
            val appName = text
                .replace(Regex("(?i)(open|launch|start|app|kholo|khol do|khol|खोलो|खोल दो|chalu karo|karo|please)"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (appName.isNotEmpty()) {
                return QuickRuleMatch.ToolAction(
                    connectorId = "phone_system",
                    action = "open_app",
                    params = mapOf("app_name" to appName)
                )
            }
        }

        // 16. Instant Offline Time / Date / Identity / Greeting Persona Responses
        return matchPersonaChitChat(cmd, replyStyle)
    }

    private fun matchPersonaChitChat(
        cmd: NormalizedCommand,
        replyStyle: ReplyStyle
    ): QuickRuleMatch.DirectReply? {
        val lower = cmd.lowercase
        val text = cmd.cleaned

        if (containsAny(lower, text, "time", "samay", "kitne baje", "समय", "टाइम")) {
            val now = SimpleDateFormat("h:mm a", Locale.UK).format(Date())
            return QuickRuleMatch.DirectReply(
                JarvisPersonaFormatter.formatReply(
                    replyStyle = replyStyle,
                    userLanguage = cmd.detectedLanguage,
                    english = "It is currently $now, Sir.",
                    hinglish = "Abhi $now baj rahe hain, Sir.",
                    hindi = "सर, अभी समय $now है।"
                )
            )
        }

        if (containsAny(lower, text, "date", "aaj kaun sa din", "tarikh", "तारीख")) {
            val today = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.UK).format(Date())
            return QuickRuleMatch.DirectReply(
                JarvisPersonaFormatter.formatReply(
                    replyStyle = replyStyle,
                    userLanguage = cmd.detectedLanguage,
                    english = "Today is $today, Sir.",
                    hinglish = "Aaj $today hai, Sir.",
                    hindi = "सर, आज $today है।"
                )
            )
        }

        if (containsAny(lower, text, "who are you", "introduce yourself", "tum kaun ho", "आप कौन हैं", "तुम कौन हो")) {
            return QuickRuleMatch.DirectReply(
                JarvisPersonaFormatter.formatReply(
                    replyStyle = replyStyle,
                    userLanguage = cmd.detectedLanguage,
                    english = "I am JARVIS, your private on-device AI butler, Sir. Every word you speak stays strictly on this phone.",
                    hinglish = "Main JARVIS hoon, Sir — aapka 100 percent local on-device AI butler. Aapka koi bhi data cloud par nahi jata.",
                    hindi = "मैं जार्विस हूँ सर, आपका निजी ऑन-डिवाइस एआई सहायक। आपका सारा डेटा पूरी तरह आपके फोन पर ही सुरक्षित रहता है।"
                )
            )
        }

        if (containsAny(lower, text, "thank you", "thanks", "shukriya", "dhanyavad", "शुक्रिया", "धन्यवाद")) {
            return QuickRuleMatch.DirectReply(
                JarvisPersonaFormatter.formatReply(
                    replyStyle = replyStyle,
                    userLanguage = cmd.detectedLanguage,
                    english = "Always a pleasure, Sir. Do let me know if you need anything else.",
                    hinglish = "My pleasure, Sir. Koi aur kaam ho toh zaroor bataiye.",
                    hindi = "यह मेरा सौभाग्य है, सर। कोई और सहायता चाहिए तो अवश्य बताएं।"
                )
            )
        }

        if (containsAny(lower, text, "hello", "hi ", "hey", "namaste", "namaskar", "नमस्ते", "good morning", "good evening") ||
            lower == "hi" || lower == "jarvis"
        ) {
            return QuickRuleMatch.DirectReply(
                JarvisPersonaFormatter.formatReply(
                    replyStyle = replyStyle,
                    userLanguage = cmd.detectedLanguage,
                    english = "At your service, Sir. All local systems are online and standing by.",
                    hinglish = "Namaste Sir, JARVIS online hai. Batayein aaj kya madad karun?",
                    hindi = "नमस्ते सर, जार्विस आपकी सेवा में तैयार है। बताइए मैं क्या सहायता करूँ?"
                )
            )
        }

        return null
    }

    private fun extractWhatsAppFields(text: String): Pair<String, String> {
        // Pattern 1: "Rahul ko WhatsApp kar ki 10 minute mein pahunch raha hoon"
        val hinglishMatch = Regex(
            "(?i)^(.+?)\\s+ko\\s+(?:whatsapp|व्हाट्सएप)\\s*(?:karo|kar|bhejo|message|msg)?\\s*(?:ki|that)?\\s*(.*)$"
        ).find(text)
        if (hinglishMatch != null) {
            return hinglishMatch.groupValues[1].trim() to hinglishMatch.groupValues[2].trim()
        }

        // Pattern 2: "Send WhatsApp to Rahul saying I am on my way"
        val englishMatch = Regex(
            "(?i)(?:send\\s+)?whatsapp\\s+(?:message\\s+)?(?:to\\s+)?([^:,]+?)(?:\\s+(?:saying|that|message|:)\\s+(.+))?$"
        ).find(text)
        if (englishMatch != null) {
            return englishMatch.groupValues[1].trim() to englishMatch.groupValues[2].trim()
        }

        val cleaned = text.replace(Regex("(?i)(whatsapp|व्हाट्सएप|send|bhejo|karo|kar)"), "").trim()
        return "" to cleaned
    }

    private fun extractSmsFields(text: String): Pair<String, String> {
        val digits = Regex("[+]?[0-9]{7,15}").find(text)?.value.orEmpty()
        val msg = text
            .replace(digits, "")
            .replace(Regex("(?i)(send|compose|sms|text message|message|bhejo|to|ko|saying|ki|मैसेज|भेजो)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return digits to msg
    }

    private fun containsAny(lower: String, raw: String, vararg keywords: String): Boolean {
        return keywords.any { kw -> lower.contains(kw) || raw.contains(kw, ignoreCase = true) }
    }
}
