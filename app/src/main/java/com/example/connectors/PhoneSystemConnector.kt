package com.example.connectors

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.Settings
import java.util.Locale

class PhoneSystemConnector : JarvisConnector {

    override val id: String = "phone_system"
    override val name: String = "Phone System"
    override val description: String =
        "Launch installed apps, set alarms & timers, toggle flashlight, read battery, and open system settings."
    override val category: ConnectorCategory = ConnectorCategory.SYSTEM

    override val actions: List<ConnectorAction> = listOf(
        ConnectorAction(
            name = "open_app",
            description = "Launch an installed app by name",
            params = listOf(ActionParam("app_name", "string", "App name e.g. YouTube, Camera"))
        ),
        ConnectorAction(
            name = "set_alarm",
            description = "Set a device alarm",
            params = listOf(
                ActionParam("hour", "int", "24-hour value (0-23)"),
                ActionParam("minute", "int", "Minute value (0-59)"),
                ActionParam("label", "string", "Alarm label", required = false)
            )
        ),
        ConnectorAction(
            name = "set_timer",
            description = "Start a countdown timer",
            params = listOf(
                ActionParam("seconds", "int", "Duration in seconds"),
                ActionParam("label", "string", "Timer label", required = false)
            )
        ),
        ConnectorAction(
            name = "toggle_flashlight",
            description = "Turn camera flashlight on, off, or toggle",
            params = listOf(ActionParam("state", "string", "on, off, or toggle"))
        ),
        ConnectorAction(
            name = "battery_status",
            description = "Report current battery level and charging state"
        ),
        ConnectorAction(
            name = "open_settings",
            description = "Open Wi-Fi, Bluetooth, or Sound settings",
            params = listOf(ActionParam("panel", "string", "wifi, bluetooth, or sound"))
        )
    )

    private var torchCurrentlyOn = false

    override suspend fun execute(
        action: String,
        params: Map<String, String>,
        context: Context
    ): ConnectorResult {
        return when (action) {
            "open_app" -> openInstalledApp(params["app_name"].orEmpty(), context)
            "set_alarm" -> setAlarm(params, context)
            "set_timer" -> setTimer(params, context)
            "toggle_flashlight" -> toggleFlashlight(params["state"] ?: "toggle", context)
            "battery_status" -> readBatteryStatus(context)
            "open_settings" -> openSystemSettings(params["panel"] ?: "wifi", context)
            else -> ConnectorResult(
                success = false,
                spokenEnglish = "I don't recognize the system action '$action', Sir.",
                spokenHinglish = "Sir, system action '$action' samajh nahi aaya.",
                spokenHindi = "सर, सिस्टम कमांड '$action' पहचाना नहीं गया।"
            )
        }
    }

    private fun openInstalledApp(rawName: String, context: Context): ConnectorResult {
        val query = rawName.trim()
        if (query.isEmpty()) {
            return ConnectorResult(
                success = false,
                spokenEnglish = "Please specify which application you would like to open, Sir.",
                spokenHinglish = "Kaunsa app kholna hai, Sir? Naam batayein.",
                spokenHindi = "सर, कृपया बताएं कि कौन सा ऐप खोलना है।"
            )
        }

        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(mainIntent, 0)
        val normalizedQuery = query.lowercase(Locale.ROOT)

        val matched = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
            label == normalizedQuery
        } ?: apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
            val pkg = info.activityInfo.packageName.lowercase(Locale.ROOT)
            label.contains(normalizedQuery) || normalizedQuery.contains(label) || pkg.contains(normalizedQuery)
        }

        if (matched == null) {
            return ConnectorResult(
                success = false,
                spokenEnglish = "I couldn't locate an installed app named $query, Sir.",
                spokenHinglish = "Sir, $query naam ka koi app phone mein nahi mila.",
                spokenHindi = "सर, इस फोन में $query नाम का ऐप नहीं मिला।"
            )
        }

        val launchIntent = pm.getLaunchIntentForPackage(matched.activityInfo.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val resolvedLabel = matched.loadLabel(pm).toString()

        return if (launchIntent != null) {
            context.startActivity(launchIntent)
            ConnectorResult(
                success = true,
                spokenEnglish = "Right away, Sir. Opening $resolvedLabel.",
                spokenHinglish = "Bilkul Sir, $resolvedLabel open kar raha hoon.",
                spokenHindi = "जी सर, $resolvedLabel खोल रहा हूँ।",
                detail = matched.activityInfo.packageName
            )
        } else {
            ConnectorResult(
                success = false,
                spokenEnglish = "I found $resolvedLabel, but Android didn't permit launching it directly, Sir.",
                spokenHinglish = "Sir, $resolvedLabel mila par directly launch nahi ho paya.",
                spokenHindi = "सर, $resolvedLabel मिल गया लेकिन सीधे खुल नहीं सका।"
            )
        }
    }

    private fun setAlarm(params: Map<String, String>, context: Context): ConnectorResult {
        val hour = params["hour"]?.toIntOrNull()?.coerceIn(0, 23) ?: 7
        val minute = params["minute"]?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val label = params["label"]?.ifBlank { "JARVIS Alarm" } ?: "JARVIS Alarm"

        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val formatted = formatTime12Hour(hour, minute)
        return runCatching {
            context.startActivity(intent)
            ConnectorResult(
                success = true,
                spokenEnglish = "Alarm configured for $formatted, Sir.",
                spokenHinglish = "Bilkul Sir, $formatted ka alarm set kar diya hai.",
                spokenHindi = "जी सर, $formatted का अलार्म सेट कर दिया है।",
                detail = "$hour:${minute.toString().padStart(2, '0')}"
            )
        }.getOrElse {
            ConnectorResult(
                success = false,
                spokenEnglish = "No compatible clock app was available to set the alarm, Sir.",
                spokenHinglish = "Sir, alarm set karne ke liye clock app available nahi hai.",
                spokenHindi = "सर, अलार्म सेट करने के लिए क्लॉक ऐप उपलब्ध नहीं है।"
            )
        }
    }

    private fun setTimer(params: Map<String, String>, context: Context): ConnectorResult {
        val seconds = params["seconds"]?.toIntOrNull()?.coerceAtLeast(1) ?: 300
        val label = params["label"]?.ifBlank { "JARVIS Timer" } ?: "JARVIS Timer"

        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val humanDuration = when {
            seconds >= 3600 -> "${seconds / 3600} hour(s)"
            seconds >= 60 -> "${seconds / 60} minute(s)"
            else -> "$seconds seconds"
        }

        return runCatching {
            context.startActivity(intent)
            ConnectorResult(
                success = true,
                spokenEnglish = "Timer set for $humanDuration, Sir.",
                spokenHinglish = "Ji Sir, $humanDuration ka timer start kar raha hoon.",
                spokenHindi = "जी सर, $humanDuration का टाइमर शुरू कर दिया है।",
                detail = "${seconds}s"
            )
        }.getOrElse {
            ConnectorResult(
                success = false,
                spokenEnglish = "Unable to open the device timer app, Sir.",
                spokenHinglish = "Sir, phone ka timer app launch nahi ho paya.",
                spokenHindi = "सर, फोन का टाइमर ऐप खुल नहीं सका।"
            )
        }
    }

    private fun toggleFlashlight(state: String, context: Context): ConnectorResult {
        val targetOn = when (state.lowercase(Locale.ROOT)) {
            "on", "true", "1" -> true
            "off", "false", "0" -> false
            else -> !torchCurrentlyOn
        }

        return runCatching {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }

            if (cameraId == null) {
                return ConnectorResult(
                    success = false,
                    spokenEnglish = "This device does not report a hardware flashlight, Sir.",
                    spokenHinglish = "Sir, is device par flashlight hardware available nahi hai.",
                    spokenHindi = "सर, इस डिवाइस पर फ्लैशलाइट उपलब्ध नहीं है।"
                )
            }

            cameraManager.setTorchMode(cameraId, targetOn)
            torchCurrentlyOn = targetOn

            if (targetOn) {
                ConnectorResult(
                    success = true,
                    spokenEnglish = "Torch illuminated, Sir.",
                    spokenHinglish = "Bilkul Sir, torch jala di hai.",
                    spokenHindi = "जी सर, टॉर्च जला दी है।",
                    detail = "TORCH_ON"
                )
            } else {
                ConnectorResult(
                    success = true,
                    spokenEnglish = "Flashlight disengaged, Sir.",
                    spokenHinglish = "Ji Sir, torch band kar di hai.",
                    spokenHindi = "जी सर, टॉर्च बंद कर दी है।",
                    detail = "TORCH_OFF"
                )
            }
        }.getOrElse { err ->
            ConnectorResult(
                success = false,
                spokenEnglish = "I couldn't access the flashlight hardware, Sir.",
                spokenHinglish = "Sir, flashlight control nahi ho paya (${err.message ?: "unavailable"}).",
                spokenHindi = "सर, फ्लैशलाइट नियंत्रित नहीं हो सकी।"
            )
        }
    }

    private fun readBatteryStatus(context: Context): ConnectorResult {
        val batteryIntent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val enState = if (isCharging) "and currently charging" else "and running on battery"
        val hiState = if (isCharging) "aur abhi charge ho rahi hai" else "aur battery par chal rahi hai"
        val devState = if (isCharging) "और अभी चार्ज हो रही है" else "और बैटरी पर चल रही है"

        return ConnectorResult(
            success = true,
            spokenEnglish = "Battery is at $pct percent $enState, Sir.",
            spokenHinglish = "Battery $pct percent par hai $hiState, Sir.",
            spokenHindi = "सर, बैटरी $pct प्रतिशत है $devState।",
            detail = "$pct% (${if (isCharging) "Charging" else "Discharging"})"
        )
    }

    private fun openSystemSettings(panel: String, context: Context): ConnectorResult {
        val (action, label) = when (panel.lowercase(Locale.ROOT)) {
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS to "Bluetooth settings"
            "sound", "volume" -> Settings.ACTION_SOUND_SETTINGS to "Sound settings"
            else -> Settings.ACTION_WIFI_SETTINGS to "Wi-Fi settings"
        }
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return runCatching {
            context.startActivity(intent)
            ConnectorResult(
                success = true,
                spokenEnglish = "Opening $label now, Sir.",
                spokenHinglish = "Bilkul Sir, $label open kar raha hoon.",
                spokenHindi = "जी सर, $label खोल रहा हूँ।"
            )
        }.getOrElse {
            ConnectorResult(
                success = false,
                spokenEnglish = "Unable to open $label on this device, Sir.",
                spokenHinglish = "Sir, $label nahi khul paayi.",
                spokenHindi = "सर, $label खोली नहीं जा सकी।"
            )
        }
    }

    private fun formatTime12Hour(hour24: Int, minute: Int): String {
        val period = if (hour24 >= 12) "PM" else "AM"
        val h12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return "$h12:${minute.toString().padStart(2, '0')} $period"
    }
}
