package com.gopaluh.assistant

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.Settings
import java.util.Locale

/** Safe Android command bridge using public system APIs and explicit user-facing intents. */
internal class DeviceCommandHandler(private val context: Context) {
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun handle(raw: String): String? {
        val text = raw.trim()
        val value = text.lowercase(Locale.ROOT)
        when {
            value in setOf("volume up", "increase volume", "சத்தத்தை கூட்டு", "வால்யூம் கூட்டு", "சத்தம் கூட்டு", "வால்யூமை கூட்டு") -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                return "சத்தத்தை அதிகரித்துவிட்டேன்."
            }
            value in setOf("volume down", "decrease volume", "சத்தத்தை குறை", "வால்யூம் குறை", "சத்தம் குறை", "வால்யூமை குறை") -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                return "சத்தத்தைக் குறைத்துவிட்டேன்."
            }
            value in setOf("mute", "mute volume", "மியூட்", "சத்தத்தை நிறுத்து", "சத்தத்தை அணை") -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                return "மியூட் செய்துவிட்டேன்."
            }
            value in setOf("unmute", "sound on", "மியூட் நீக்கு", "சத்தத்தை இயக்கு", "சத்தத்தை மீண்டும் இயக்கு") -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                return "சத்தத்தை மீண்டும் இயக்கிவிட்டேன்."
            }
            value in setOf("battery", "battery status", "பேட்டரி", "பேட்டரி நிலை", "பேட்டரி எவ்வளவு", "சார்ஜ் எவ்வளவு") -> {
                val battery = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                val percent = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                return "பேட்டரி $percent சதவீதம்${if (battery.isCharging) ", சார்ஜ் ஆகிக்கொண்டிருக்கிறது." else "."}"
            }
            value in setOf("wifi settings", "வைஃபை அமைப்புகள்", "வைஃபை திற", "வைபை திற") -> return launchSettings(Settings.ACTION_WIFI_SETTINGS, "Wi-Fi அமைப்புகளைத் திறக்கிறேன்.")
            value in setOf("bluetooth settings", "ப்ளூடூத் அமைப்புகள்", "ப்ளூடூத் திற", "புளூடூத் திற") -> return launchSettings(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth அமைப்புகளைத் திறக்கிறேன்.")
            value in setOf("sound settings", "ஒலி அமைப்புகள்", "சவுண்ட் அமைப்புகள்") -> return launchSettings(Settings.ACTION_SOUND_SETTINGS, "ஒலி அமைப்புகளைத் திறக்கிறேன்.")
            value in setOf("display settings", "திரை அமைப்புகள்", "டிஸ்ப்ளே அமைப்புகள்") -> return launchSettings(Settings.ACTION_DISPLAY_SETTINGS, "திரை அமைப்புகளைத் திறக்கிறேன்.")
        }

        val timerUnits = "seconds?|secs?|minutes?|mins?|hours?|hrs?|விநாடி(?:கள்)?|நொடி(?:கள்)?|நிமிடம்(?:கள்)?|மணி(?:நேரம்)?"
        val timer = Regex("""^(?:(?:set\s+)?timer|டைமர்)\s+(\d{1,5})\s*($timerUnits)$""", RegexOption.IGNORE_CASE).matchEntire(text)
            ?: Regex("""^(\d{1,5})\s*($timerUnits)\s+(?:timer|டைமர்)$""", RegexOption.IGNORE_CASE).matchEntire(text)
        if (timer != null) {
            val amount = timer.groupValues[1].toIntOrNull() ?: return "Timer நேரத்தைப் புரிந்துகொள்ள முடியவில்லை."
            val unit = timer.groupValues[2].lowercase(Locale.ROOT)
            val multiplier = when {
                unit.startsWith("h") || unit.startsWith("மணி") -> 3600
                unit.startsWith("m") || unit.startsWith("நிமிடம்") -> 60
                else -> 1
            }
            val seconds = amount.toLong() * multiplier
            if (seconds !in 1L..86400L) return "Timer 1 second முதல் 24 hours வரை இருக்க வேண்டும்."
            val intent = Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, seconds.toInt())
                .putExtra(AlarmClock.EXTRA_MESSAGE, "GOPALUH timer")
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            return launch(intent, "Timer தொடங்கிவிட்டது.")
        }

        val alarm = Regex("""^(?:(?:set\s+)?alarm|அலாரம்)\s+(\d{1,2}):(\d{2})\s*(am|pm)?$""", RegexOption.IGNORE_CASE).matchEntire(text)
        if (alarm != null) {
            var hour = alarm.groupValues[1].toIntOrNull() ?: return null
            val minute = alarm.groupValues[2].toIntOrNull() ?: return null
            val suffix = alarm.groupValues[3].lowercase(Locale.ROOT)
            if (minute !in 0..59 || hour !in 0..23) return "Alarm நேரம் சரியாக இல்லை."
            if (suffix == "am" || suffix == "pm") {
                if (hour !in 1..12) return "Alarm நேரம் சரியாக இல்லை."
                hour = (hour % 12) + if (suffix == "pm") 12 else 0
            }
            val intent = Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, minute)
                .putExtra(AlarmClock.EXTRA_MESSAGE, "GOPALUH alarm")
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            return launch(intent, "Alarm-ஐ Clock app-ல் அமைத்துவிட்டேன்.")
        }
        return null
    }

    private fun launchSettings(action: String, success: String): String = launch(Intent(action), success)

    private fun launch(intent: Intent, success: String): String {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            if (intent.resolveActivity(context.packageManager) == null) {
                "இந்த phone-ல் தேவையான system app கிடைக்கவில்லை."
            } else {
                context.startActivity(intent)
                success
            }
        } catch (_: Exception) {
            "இந்த command-ஐ Android அனுமதிக்கவில்லை."
        }
    }
}
