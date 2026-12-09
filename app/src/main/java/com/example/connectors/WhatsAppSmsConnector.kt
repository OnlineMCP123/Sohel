package com.example.connectors

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Safe pre-filled messaging and dialer connector using standard Android Intents
 * (zero risky CALL_PHONE or SEND_SMS permissions required).
 */
class WhatsAppSmsConnector : JarvisConnector {

    override val id: String = "whatsapp_sms"
    override val name: String = "WhatsApp & SMS"
    override val description: String =
        "Open pre-filled WhatsApp messages, SMS composers, and the native phone dialer safely."
    override val category: ConnectorCategory = ConnectorCategory.COMMUNICATION

    override val actions: List<ConnectorAction> = listOf(
        ConnectorAction(
            name = "send_whatsapp",
            description = "Open WhatsApp with a pre-filled message",
            params = listOf(
                ActionParam("recipient", "string", "Contact name or phone number", required = false),
                ActionParam("message", "string", "Message content")
            )
        ),
        ConnectorAction(
            name = "dial_number",
            description = "Open the phone dialer with a number ready to call",
            params = listOf(ActionParam("phone", "string", "Phone number to dial"))
        ),
        ConnectorAction(
            name = "compose_sms",
            description = "Open SMS app with pre-filled recipient and message",
            params = listOf(
                ActionParam("recipient", "string", "Phone number", required = false),
                ActionParam("message", "string", "SMS text")
            )
        )
    )

    override suspend fun execute(
        action: String,
        params: Map<String, String>,
        context: Context
    ): ConnectorResult {
        return when (action) {
            "send_whatsapp" -> openWhatsAppComposer(
                recipient = params["recipient"].orEmpty().trim(),
                message = params["message"].orEmpty().trim(),
                context = context
            )
            "dial_number" -> openDialer(params["phone"].orEmpty().trim(), context)
            "compose_sms" -> openSmsComposer(
                recipient = params["recipient"].orEmpty().trim(),
                message = params["message"].orEmpty().trim(),
                context = context
            )
            else -> ConnectorResult(
                success = false,
                spokenEnglish = "Unknown communication action '$action', Sir."
            )
        }
    }

    private fun openWhatsAppComposer(
        recipient: String,
        message: String,
        context: Context
    ): ConnectorResult {
        val textBody = message.ifBlank { "Hello" }
        val digitsOnly = recipient.filter { it.isDigit() }

        // If a phone number was supplied, use wa.me deep link for direct pre-filled chat
        if (digitsOnly.length >= 7) {
            val encoded = Uri.encode(textBody)
            val uri = Uri.parse("https://wa.me/$digitsOnly?text=$encoded")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(intent)
                ConnectorResult(
                    success = true,
                    spokenEnglish = "Opening WhatsApp with your message prepared for $recipient, Sir.",
                    spokenHinglish = "Bilkul Sir, $recipient ke liye WhatsApp message ready kar diya hai.",
                    spokenHindi = "जी सर, $recipient के लिए व्हाट्सएप संदेश तैयार कर दिया है।"
                )
            }.getOrElse {
                ConnectorResult(
                    success = false,
                    spokenEnglish = "Unable to open WhatsApp on this device, Sir.",
                    spokenHinglish = "Sir, WhatsApp open nahi ho paya."
                )
            }
        }

        // Otherwise open WhatsApp pre-filled composer targeting WhatsApp package (safe zero-permission flow)
        val composed = if (recipient.isNotBlank()) textBody else textBody
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, composed)
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val launchedDirect = runCatching {
            context.startActivity(sendIntent)
            true
        }.getOrDefault(false)

        if (launchedDirect) {
            val targetSuffix = if (recipient.isNotBlank()) " for $recipient" else ""
            return ConnectorResult(
                success = true,
                spokenEnglish = "WhatsApp composer opened$targetSuffix with your message ready, Sir.",
                spokenHinglish = "Bilkul Sir, WhatsApp message ready hai. Bas $recipient select karke send kar dein.",
                spokenHindi = "जी सर, व्हाट्सएप संदेश तैयार है। कृपया $recipient चुनकर भेजें।"
            )
        }

        // Graceful fallback to chooser if WhatsApp is not installed
        val fallback = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, composed)
            },
            "Send message"
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        return runCatching {
            context.startActivity(fallback)
            ConnectorResult(
                success = true,
                spokenEnglish = "WhatsApp isn't installed, so I opened your share composer with the message ready, Sir.",
                spokenHinglish = "Sir, WhatsApp installed nahi mila, isliye share composer mein message ready kar diya hai.",
                spokenHindi = "सर, व्हाट्सएप इंस्टॉल नहीं मिला, इसलिए शेयर विकल्प में संदेश तैयार कर दिया है।"
            )
        }.getOrElse {
            ConnectorResult(
                success = false,
                spokenEnglish = "Unable to launch a messaging app, Sir."
            )
        }
    }

    private fun openDialer(phone: String, context: Context): ConnectorResult {
        val sanitized = phone.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$sanitized")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            val label = sanitized.ifBlank { "the dialer" }
            ConnectorResult(
                success = true,
                spokenEnglish = "Dialer opened with $label ready, Sir.",
                spokenHinglish = "Bilkul Sir, dialer mein $label ready kar diya hai.",
                spokenHindi = "जी सर, डायलर में $label तैयार कर दिया है।"
            )
        }.getOrElse {
            ConnectorResult(
                success = false,
                spokenEnglish = "Unable to open the phone dialer, Sir."
            )
        }
    }

    private fun openSmsComposer(
        recipient: String,
        message: String,
        context: Context
    ): ConnectorResult {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(recipient)}")).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ConnectorResult(
                success = true,
                spokenEnglish = "SMS composer is ready for your review, Sir.",
                spokenHinglish = "Bilkul Sir, SMS message type karke ready kar diya hai.",
                spokenHindi = "जी सर, एसएमएस संदेश तैयार कर दिया है।"
            )
        }.getOrElse {
            ConnectorResult(
                success = false,
                spokenEnglish = "No SMS messaging app was found on this device, Sir."
            )
        }
    }
}
