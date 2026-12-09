package com.example.connectors

import android.content.Context
import android.content.Intent
import android.net.Uri

class WebSearchMediaConnector : JarvisConnector {

    override val id: String = "web_media"
    override val name: String = "Web Search & Media"
    override val description: String =
        "Search Google, play/search YouTube, launch Google Maps navigation, and open URLs."
    override val category: ConnectorCategory = ConnectorCategory.MEDIA_WEB

    override val actions: List<ConnectorAction> = listOf(
        ConnectorAction(
            name = "search_google",
            description = "Open a Google search query in the browser",
            params = listOf(ActionParam("query", "string", "Search keywords"))
        ),
        ConnectorAction(
            name = "play_youtube",
            description = "Search and play a video or song on YouTube",
            params = listOf(ActionParam("query", "string", "Song, artist, or video title"))
        ),
        ConnectorAction(
            name = "navigate_maps",
            description = "Start turn-by-turn navigation in Google Maps",
            params = listOf(ActionParam("destination", "string", "Place name or address"))
        ),
        ConnectorAction(
            name = "open_url",
            description = "Open a website URL in the browser",
            params = listOf(ActionParam("url", "string", "Website URL"))
        )
    )

    override suspend fun execute(
        action: String,
        params: Map<String, String>,
        context: Context
    ): ConnectorResult {
        return when (action) {
            "search_google" -> searchGoogle(params["query"].orEmpty(), context)
            "play_youtube" -> playYouTube(params["query"].orEmpty(), context)
            "navigate_maps" -> navigateMaps(params["destination"].orEmpty(), context)
            "open_url" -> openUrl(params["url"].orEmpty(), context)
            else -> ConnectorResult(
                success = false,
                spokenEnglish = "Unknown web or media action '$action', Sir."
            )
        }
    }

    private fun searchGoogle(query: String, context: Context): ConnectorResult {
        val q = query.trim()
        if (q.isEmpty()) {
            return ConnectorResult(
                success = false,
                spokenEnglish = "What would you like me to search for, Sir?",
                spokenHinglish = "Sir, kya search karna hai?"
            )
        }
        val uri = Uri.parse("https://www.google.com/search?q=${Uri.encode(q)}")
        return launchViewIntent(
            uri = uri,
            context = context,
            english = "Searching Google for $q, Sir.",
            hinglish = "Bilkul Sir, Google par $q search kar raha hoon.",
            hindi = "जी सर, गूगल पर $q खोज रहा हूँ।"
        )
    }

    private fun playYouTube(query: String, context: Context): ConnectorResult {
        val q = query.trim()
        val uri = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(q)}")

        val ytIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.youtube")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedApp = runCatching {
            context.startActivity(ytIntent)
            true
        }.getOrDefault(false)

        if (launchedApp) {
            return ConnectorResult(
                success = true,
                spokenEnglish = "Right away, Sir. Pulling up $q on YouTube.",
                spokenHinglish = "Bilkul Sir, YouTube par $q chala raha hoon.",
                spokenHindi = "जी सर, यूट्यूब पर $q चला रहा हूँ।"
            )
        }

        return launchViewIntent(
            uri = uri,
            context = context,
            english = "Opening YouTube results for $q, Sir.",
            hinglish = "Bilkul Sir, YouTube par $q open kar raha hoon.",
            hindi = "जी सर, यूट्यूब पर $q खोल रहा हूँ।"
        )
    }

    private fun navigateMaps(destination: String, context: Context): ConnectorResult {
        val dest = destination.trim().ifBlank { "Home" }
        val navIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("google.navigation:q=${Uri.encode(dest)}")
        ).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val launchedMaps = runCatching {
            context.startActivity(navIntent)
            true
        }.getOrDefault(false)

        if (launchedMaps) {
            return ConnectorResult(
                success = true,
                spokenEnglish = "Plotting navigation route to $dest, Sir.",
                spokenHinglish = "Bilkul Sir, $dest ka rasta Google Maps par start kar raha hoon.",
                spokenHindi = "जी सर, $dest के लिए गूगल मैप्स नेविगेशन शुरू कर रहा हूँ।"
            )
        }

        val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(dest)}")
        return launchViewIntent(
            uri = webUri,
            context = context,
            english = "Opening directions to $dest, Sir.",
            hinglish = "Bilkul Sir, $dest ka rasta dikha raha hoon.",
            hindi = "जी सर, $dest का रास्ता दिखा रहा हूँ।"
        )
    }

    private fun openUrl(rawUrl: String, context: Context): ConnectorResult {
        val trimmed = rawUrl.trim()
        val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return launchViewIntent(
            uri = Uri.parse(normalized),
            context = context,
            english = "Opening $trimmed in your browser, Sir.",
            hinglish = "Bilkul Sir, $trimmed open kar raha hoon.",
            hindi = "जी सर, $trimmed ब्राउज़र में खोल रहा हूँ।"
        )
    }

    private fun launchViewIntent(
        uri: Uri,
        context: Context,
        english: String,
        hinglish: String,
        hindi: String
    ): ConnectorResult {
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ConnectorResult(
                success = true,
                spokenEnglish = english,
                spokenHinglish = hinglish,
                spokenHindi = hindi,
                detail = uri.toString()
            )
        }.getOrElse {
            ConnectorResult(
                success = false,
                spokenEnglish = "No browser or media app was available to open that request, Sir.",
                spokenHinglish = "Sir, is request ko open karne ke liye koi app available nahi hai."
            )
        }
    }
}
