package com.example.connectors

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import com.example.data.local.JarvisRepository

/**
 * Private 100% on-device voice notes (Room SQLite) and Android Calendar event creator.
 */
class NotesReminderConnector(
    private val repository: JarvisRepository
) : JarvisConnector {

    override val id: String = "notes_reminder"
    override val name: String = "Notes & Reminders"
    override val description: String =
        "Save and read back private on-device voice notes and create Android Calendar events."
    override val category: ConnectorCategory = ConnectorCategory.PRODUCTIVITY

    override val actions: List<ConnectorAction> = listOf(
        ConnectorAction(
            name = "save_note",
            description = "Save a private local note strictly on this device",
            params = listOf(
                ActionParam("title", "string", "Short note title", required = false),
                ActionParam("content", "string", "Note text to remember")
            )
        ),
        ConnectorAction(
            name = "read_notes",
            description = "Read back your most recent private on-device notes"
        ),
        ConnectorAction(
            name = "create_calendar_event",
            description = "Open Android Calendar to save an event or reminder",
            params = listOf(
                ActionParam("title", "string", "Event title"),
                ActionParam("description", "string", "Optional details", required = false)
            )
        )
    )

    override suspend fun execute(
        action: String,
        params: Map<String, String>,
        context: Context
    ): ConnectorResult {
        return when (action) {
            "save_note" -> {
                val content = params["content"].orEmpty().trim()
                val title = params["title"].orEmpty().trim().ifBlank { "Private Voice Note" }
                if (content.isEmpty()) {
                    return ConnectorResult(
                        success = false,
                        spokenEnglish = "What would you like me to note down, Sir?",
                        spokenHinglish = "Sir, note mein kya likhna hai?"
                    )
                }
                repository.savePrivateNote(title, content)
                ConnectorResult(
                    success = true,
                    spokenEnglish = "Noted privately on this device, Sir: \"$content\".",
                    spokenHinglish = "Bilkul Sir, aapka private note device par save kar diya hai: \"$content\".",
                    spokenHindi = "जी सर, आपका निजी नोट इस डिवाइस पर सुरक्षित कर लिया है: \"$content\"।",
                    detail = title
                )
            }

            "read_notes" -> {
                val recent = repository.getRecentNotes(limit = 3)
                if (recent.isEmpty()) {
                    ConnectorResult(
                        success = true,
                        spokenEnglish = "You have no saved local notes yet, Sir.",
                        spokenHinglish = "Sir, abhi koi local note save nahi hai.",
                        spokenHindi = "सर, अभी कोई निजी नोट सेव नहीं है।"
                    )
                } else {
                    val summary = recent.mapIndexed { idx, note ->
                        "${idx + 1}. ${note.content}"
                    }.joinToString(" ")
                    ConnectorResult(
                        success = true,
                        spokenEnglish = "Here are your latest private notes, Sir: $summary",
                        spokenHinglish = "Sir, aapke recent private notes yeh hain: $summary",
                        spokenHindi = "सर, आपके हाल के निजी नोट्स यह हैं: $summary",
                        detail = "${recent.size} note(s)"
                    )
                }
            }

            "create_calendar_event" -> {
                val title = params["title"].orEmpty().trim().ifBlank { "JARVIS Reminder" }
                val description = params["description"].orEmpty().trim()
                val startMillis = System.currentTimeMillis() + 3600_000L
                val endMillis = startMillis + 3600_000L

                val intent = Intent(Intent.ACTION_INSERT).apply {
                    data = CalendarContract.Events.CONTENT_URI
                    putExtra(CalendarContract.Events.TITLE, title)
                    if (description.isNotBlank()) {
                        putExtra(CalendarContract.Events.DESCRIPTION, description)
                    }
                    putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
                    putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }

                runCatching {
                    context.startActivity(intent)
                    ConnectorResult(
                        success = true,
                        spokenEnglish = "Opening your calendar to schedule \"$title\", Sir.",
                        spokenHinglish = "Bilkul Sir, \"$title\" ke liye calendar event ready kar diya hai.",
                        spokenHindi = "जी सर, \"$title\" के लिए कैलेंडर इवेंट खोल दिया है।"
                    )
                }.getOrElse {
                    ConnectorResult(
                        success = false,
                        spokenEnglish = "No calendar application was found on this device, Sir."
                    )
                }
            }

            else -> ConnectorResult(
                success = false,
                spokenEnglish = "Unknown notes action '$action', Sir."
            )
        }
    }
}
