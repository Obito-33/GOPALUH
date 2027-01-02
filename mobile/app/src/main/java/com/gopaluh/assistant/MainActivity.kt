package com.gopaluh.assistant

import android.Manifest
import android.content.Intent
import android.provider.ContactsContract
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var transcript: TextView
    private lateinit var message: EditText
    private lateinit var endpoint: EditText
    private lateinit var token: EditText
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var pendingContactCall: String? = null
    private val prefs by lazy { getSharedPreferences("gopaluh_settings", MODE_PRIVATE) }

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listenOnce() else toast("Microphone permission is required for voice input.")
    }
    private val contactPicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == RESULT_OK && uri != null) {
            val number = contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
            if (!number.isNullOrBlank()) dialNumber(number) else toast("Selected contact has no phone number.")
        }
    }
    private val contactsPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val name = pendingContactCall
        pendingContactCall = null
        if (granted && !name.isNullOrBlank()) dialContact(name)
        else if (!granted) toast("Contacts permission is required for voice contact lookup.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale("ta", "IN")
        }
        window.statusBarColor = 0xFF0B1020.toInt()
        window.navigationBarColor = 0xFF0B1020.toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 22, 18, 14)
            setBackgroundColor(0xFF0B1020.toInt())
        }
        val heading = TextView(this).apply {
            text = "GOPALUH\nஉங்கள் தமிழ் AI உதவியாளர்"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(0xFF9CCBFF.toInt())
            setPadding(0, 0, 0, 12)
        }
        transcript = TextView(this).apply {
            text = "கோபால் தயாராக இருக்கிறேன்.\nமைக் அழுத்திப் பேசுங்கள்."
            textSize = 16f
            setTextColor(0xFFF3F6FC.toInt())
            setPadding(14, 16, 14, 16)
        }
        val scroll = ScrollView(this).apply {
            addView(transcript)
            setBackgroundColor(0xFF182238.toInt())
        }
        message = field("செய்தி எழுதுங்கள்...")
        endpoint = field("GOPALUH backend HTTPS URL").apply { setText(prefs.getString("endpoint", "")) }
        token = field("API bearer token (if enabled)").apply { inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD; setText(SecureTokenStore.read(this@MainActivity)) }
        root.addView(heading)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(message, lp(-1, -2, 0, 10, 0, 6))
        root.addView(buttonRow(button("Send") { sendMessage() }, button("🎙 Speak") { requestMic() }))
        val connectionHint = TextView(this).apply {
            text = "AI Chat பயன்படுத்த backend HTTPS URL மற்றும் token அமைத்து Save API அழுத்துங்கள்."
            textSize = 12f
            setTextColor(0xFFB9C8DD.toInt())
            setPadding(4, 8, 4, 4)
        }
        root.addView(connectionHint)
        root.addView(endpoint, lp(-1, -2, 0, 4, 0, 4))
        root.addView(token, lp(-1, -2, 0, 0, 0, 4))
        root.addView(buttonRow(
            button("Save API") { saveApi() },
            button("Health") { checkHealth() },
            button("Notifications") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        ))
        root.addView(buttonRow(
            button("Open app") { askAppName() },
            button("Call contact") { contactPicker.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) }
        ), lp(-1, -2, 0, 6, 0, 0))
        root.addView(buttonRow(
            button("Read alerts") { showNotifications() },
            button("Settings") { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        ), lp(-1, -2, 0, 4, 0, 0))
        setContentView(root)
    }

    private fun field(hintText: String) = EditText(this).apply {
        hint = hintText
        setHintTextColor(0xFF93A0B4.toInt())
        setTextColor(0xFFFFFFFF.toInt())
        setBackgroundColor(0xFF202C43.toInt())
        setPadding(12, 8, 12, 8)
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        maxLines = 2
        textSize = 12f
        setTextColor(0xFFF7FAFF.toInt())
        setPadding(6, 4, 6, 4)
        minWidth = 0
        minHeight = 48
        backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF315B91.toInt())
        setOnClickListener { action() }
    }

    private fun buttonRow(vararg buttons: Button) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        buttons.forEach { addView(it, LinearLayout.LayoutParams(0, 48, 1f).apply { marginEnd = 4 }) }
    }

    private fun lp(w: Int, h: Int, l: Int, t: Int, r: Int, b: Int) =
        LinearLayout.LayoutParams(w, h).apply { setMargins(l, t, r, b) }

    private fun append(who: String, text: String, speak: Boolean = false) {
        runOnUiThread {
            transcript.append("\n\n$who: $text")
            if (speak) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "gopaluh-answer")
        }
    }

    private fun api(): GopaluhApi {
        val url = prefs.getString("endpoint", "").orEmpty()
        require(url.isNotBlank()) { "Enter and save your GOPALUH backend HTTPS URL first." }
        return GopaluhApi(url, SecureTokenStore.read(this))
    }

    private fun saveApi() {
        val url = endpoint.text.toString().trim().trimEnd('/')
        if (url.isBlank() || !url.startsWith("https://")) {
            toast("Use an HTTPS URL. Plain HTTP is allowed only for localhost.")
            return
        }
        try {
            SecureTokenStore.write(this, token.text.toString())
            prefs.edit().putString("endpoint", url).apply()
            toast("API settings saved securely.")
        } catch (e: Exception) { toast("Secure token storage failed: ${e.message}") }
    }

    private fun sendMessage() {
        val text = message.text.toString().trim()
        if (text.isBlank()) return
        message.setText("")
        append("நீங்கள்", text)
        worker.execute {
            try { append("கோபால்", api().chat(text), true) }
            catch (e: Exception) { append("GOPALUH", e.message ?: "Connection failed") }
        }
    }

    private fun checkHealth() {
        worker.execute {
            try { append("API", api().health()) }
            catch (e: Exception) { append("API", e.message ?: "Health check failed") }
        }
    }

    private fun requestMic() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) listenOnce()
        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun listenOnce() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("Speech recognition is unavailable on this phone.")
            return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { sr ->
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { toast("கேட்கிறேன்...") }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) { toast("Voice recognition error: $error") }
                override fun onResults(results: Bundle?) {
                    val said = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                    if (said.isBlank()) return
                    val lower = said.lowercase(Locale.ROOT)
                    val wake = listOf("கோபால்", "கோபாலா", "கோபாலு", "gopal", "gopala", "gopalu")
                    if (wake.any { lower == it }) {
                        append("கோபால்", "சொல்லுங்க Owner!", true)
                        return
                    }
                    val prefix = wake.firstOrNull { lower.startsWith("$it ") }
                    val query = if (prefix == null) said else said.drop(prefix.length).trim()
                    if (query.isNotBlank()) handleSpokenCommand(query)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ta-IN")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ta-IN")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            sr.startListening(intent)
        }
    }

    private fun handleSpokenCommand(command: String) {
        val lower = command.lowercase(Locale.ROOT).trim()
        val openPrefix = listOf("open ", "திற ", "ஓபன் ")
        val callPrefix = listOf("call ", "அழை ", "கால் ")
        val open = openPrefix.firstOrNull { lower.startsWith(it) }
        val appName = when {
            open != null -> command.drop(open.length).trim()
            lower.endsWith(" திற") -> command.dropLast(" திற".length).trim()
            lower.endsWith(" திறந்து வை") -> command.dropLast(" திறந்து வை".length).trim()
            lower.endsWith(" open") -> command.dropLast(" open".length).trim()
            else -> ""
        }.removeSuffix("-ஐ").removeSuffix("ஐ").trim()
        if (appName.isNotBlank()) {
            openApp(appName)
            return
        }
        val call = callPrefix.firstOrNull { lower.startsWith(it) }
        if (call != null) {
            val name = command.drop(call.length).trim()
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                dialContact(name)
            } else {
                pendingContactCall = name
                contactsPermission.launch(Manifest.permission.READ_CONTACTS)
            }
            return
        }
        if (lower == "settings" || lower == "அமைப்புகள்" || lower == "அமைப்புகளை திற" || lower == "செட்டிங்ஸ் திற") {
            startActivity(Intent(Settings.ACTION_SETTINGS))
            return
        }
        val deviceReply = DeviceCommandHandler(this).handle(command)
        if (deviceReply != null) {
            append("கோபால்", deviceReply, true)
            return
        }
        message.setText(command)
        sendMessage()
    }

    private fun dialContact(name: String) {
        val uri = Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(name))
        val number = contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        if (number.isNullOrBlank()) toast("Contact not found: $name") else dialNumber(number)
    }

    private fun dialNumber(number: String) {
        startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))))
    }

    private fun askAppName() {
        val name = EditText(this).apply { hint = "Exact app name, e.g. WhatsApp" }
        android.app.AlertDialog.Builder(this).setTitle("Open app").setView(name)
            .setPositiveButton("Open") { _, _ -> openApp(name.text.toString()) }
            .setNegativeButton("Cancel", null).show()
    }

    private fun openApp(name: String) {
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val match = pm.queryIntentActivities(launcher, 0).firstOrNull {
            it.loadLabel(pm).toString().equals(name.trim(), ignoreCase = true)
        }
        val launch = match?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
        if (launch == null) toast("App not found: $name") else startActivity(launch)
    }

    private fun showNotifications() {
        val items = getSharedPreferences("gopaluh_notifications", MODE_PRIVATE)
            .getString("items", "").orEmpty()
        val readable = items.lines().filter { it.isNotBlank() }.joinToString("\\n\\n") { line ->
            val parts = line.split("|", limit = 4)
            if (parts.size == 4) "${parts[2]}\\n${parts[3]}\\nApp: ${parts[1]}" else line
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Recent notifications")
            .setMessage(readable.ifBlank { "No notifications stored yet. Enable GOPALUH in Android Notification Access settings." })
            .setPositiveButton("OK", null).show()
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        recognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        worker.shutdownNow()
        super.onDestroy()
    }
}
