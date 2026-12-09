package com.example

import com.example.ai.BalancedJsonExtractor
import com.example.ai.QuickRuleMatch
import com.example.ai.TrilingualNormalizer
import com.example.ai.TrilingualQuickRulesRouter
import com.example.data.local.CustomWebhookEntity
import com.example.data.model.DetectedLanguage
import com.example.data.model.ReplyStyle
import com.example.voice.WakeWordMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JarvisCoreLogicTest {

    @Test
    fun wakeWordMatchesEnglishAndHindiVariantsWithoutHey() {
        val en = WakeWordMatcher.detect("Jarvis, YouTube par Arijit Singh chalao")
        assertTrue(en.matched)
        assertEquals("YouTube par Arijit Singh chalao", en.trailingCommand)

        val hi = WakeWordMatcher.detect("जार्विस टॉर्च जला दो")
        assertTrue(hi.matched)
        assertEquals("टॉर्च जला दो", hi.trailingCommand)
    }

    @Test
    fun normalizerParsesHinglishAndDevanagariTimes() {
        val t1 = TrilingualNormalizer.parseTimePhrase("subah saat baje ka alarm laga do")
        assertNotNull(t1)
        assertEquals(7, t1!!.hour24)
        assertEquals(0, t1.minute)

        val t2 = TrilingualNormalizer.parseTimePhrase("shaam 6:30 baje alarm")
        assertNotNull(t2)
        assertEquals(18, t2!!.hour24)
        assertEquals(30, t2.minute)

        val t3 = TrilingualNormalizer.parseTimePhrase("सुबह ७ बजे")
        assertNotNull(t3)
        assertEquals(7, t3!!.hour24)
    }

    @Test
    fun quickRulesRouteTrilingualCommandsAndCustomWebhooks() {
        val enabled = setOf("phone_system", "whatsapp_sms", "web_media", "notes_reminder", "webhook_42")
        val webhook = CustomWebhookEntity(
            id = 42,
            name = "PC Sleep",
            description = "Sleep workstation",
            endpointUrl = "http://192.168.1.50:8080/sleep",
            httpMethod = "POST",
            triggerKeywords = "computer band karo, pc sleep"
        )

        val torchCmd = TrilingualNormalizer.normalize("Jarvis, टॉर्च जला दो")
        assertEquals(DetectedLanguage.HINDI, torchCmd.detectedLanguage)
        val torchMatch = TrilingualQuickRulesRouter.route(torchCmd, enabled, listOf(webhook), ReplyStyle.CLASSIC_BRITISH)
        assertTrue(torchMatch is QuickRuleMatch.ToolAction)
        assertEquals("toggle_flashlight", (torchMatch as QuickRuleMatch.ToolAction).action)
        assertEquals("on", torchMatch.params["state"])

        val waCmd = TrilingualNormalizer.normalize("Jarvis, Rahul ko WhatsApp kar ki 10 minute mein pahunch raha hoon")
        assertEquals(DetectedLanguage.HINGLISH, waCmd.detectedLanguage)
        val waMatch = TrilingualQuickRulesRouter.route(waCmd, enabled, listOf(webhook), ReplyStyle.HINGLISH_JARVIS)
        assertTrue(waMatch is QuickRuleMatch.ToolAction)
        assertEquals("send_whatsapp", (waMatch as QuickRuleMatch.ToolAction).action)
        assertEquals("Rahul", waMatch.params["recipient"])

        val hookCmd = TrilingualNormalizer.normalize("Jarvis computer band karo")
        val hookMatch = TrilingualQuickRulesRouter.route(hookCmd, enabled, listOf(webhook), ReplyStyle.CLASSIC_BRITISH)
        assertTrue(hookMatch is QuickRuleMatch.ToolAction)
        assertEquals("webhook_42", (hookMatch as QuickRuleMatch.ToolAction).connectorId)
    }

    @Test
    fun balancedJsonExtractorExtractsNestedWrappedObject() {
        val llmRaw = """
            Sure, here is the JSON action:
            ```json
            {"connector":"phone_system","action":"set_alarm","params":{"hour":7,"minute":0},"reply":"Right away, Sir."}
            ```
        """.trimIndent()
        val extracted = BalancedJsonExtractor.extractJsonBlock(llmRaw)
        assertNotNull(extracted)
        assertTrue(extracted!!.startsWith("{\"connector\":\"phone_system\""))
        assertTrue(extracted.contains("\"hour\":7"))
        assertTrue(extracted.endsWith("}"))
    }
}
