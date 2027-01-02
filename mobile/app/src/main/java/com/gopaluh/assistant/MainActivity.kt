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
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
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

    private lateinit var voiceOrb: TextView
    private lateinit var voiceStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val voices = tts?.voices.orEmpty()
                val maleTamil = voices.firstOrNull { v ->
                    v.locale.language == "ta" && listOf("male", "man", "masculine").any { v.name.contains(it, true) }
                }
                val tamilVoice = maleTamil ?: voices.firstOrNull { it.locale.language == "ta" }
                if (tamilVoice != null) tts?.voice = tamilVoice else tts?.language = Locale("ta", "IN")
                tts?.setSpeechRate(0.94f)
                tts?.setPitch(0.88f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        runOnUiThread { voiceStatus.text = "கோபால் பேசுகிறார்..." }
                    }
                    override fun onDone(utteranceId: String?) {
                        runOnUiThread { voiceStatus.text = "கோபால் தயாராக இருக்கிறேன்" }
                    }
                    @Deprecated("Deprecated in Android API")
                    override fun onError(utteranceId: String?) {
                        runOnUiThread { voiceStatus.text = "கோபால் தயாராக இருக்கிறேன்" }
                    }
                })
            }
        }

        window.statusBarColor = android.graphics.Color.rgb(3, 8, 18)
        window.navigationBarColor = android.graphics.Color.rgb(7, 20, 38)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = 0

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(16), dp(22), dp(14))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF030812.toInt(), 0xFF071426.toInt(), 0xFF09284B.toInt())
            )
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brandStack = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brandStack.addView(TextView(this).apply {
            text = "GOPALUH"
            textSize = 23f
            letterSpacing = 0.22f
            setTextColor(0xFFEAF7FF.toInt())
            setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL))
        })
        brandStack.addView(TextView(this).apply {
            text = "○  Standalone"
            textSize = 12f
            letterSpacing = 0.04f
            setTextColor(0xFF9AB9D3.toInt())
            setPadding(1, dp(3), 0, 0)
        })
        header.addView(brandStack, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(topIcon("◉", "Profile") {
            android.app.AlertDialog.Builder(this)
                .setTitle("GOPALUH")
                .setMessage("உங்கள் தமிழ் AI உதவியாளர்\n\nசொல்லுங்க Owner!")
                .setPositiveButton("OK", null).show()
        })
        header.addView(topIcon("▤", "Chat") {
            android.app.AlertDialog.Builder(this)
                .setTitle("Main chat")
                .setMessage(transcript.text.ifBlank { "Your chats show up here." })
                .setPositiveButton("Close", null)
                .setNeutralButton("Clear") { _, _ ->
                    transcript.text = "வணக்கம்! நான் கோபால்.\nமைக் பொத்தானை அழுத்திப் பேசுங்கள்."
                }.show()
        })
        header.addView(topIcon("☷", "Settings") { showApiSettings() })
        root.addView(header, LinearLayout.LayoutParams(-1, dp(58)))

        val visualStage = FrameLayout(this)
        visualStage.addView(OrbArtworkView(), FrameLayout.LayoutParams(-1, -1))
        voiceOrb = TextView(this).apply {
            text = "G"
            textSize = 26f
            gravity = Gravity.CENTER
            setTextColor(0xFFEAF7FF.toInt())
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(0xFF06243A.toInt())
                setStroke(dp(2), 0xFF28B8FF.toInt())
            }
            elevation = dp(10).toFloat()
        }
        val coreSize = dp(66)
        visualStage.addView(voiceOrb, FrameLayout.LayoutParams(coreSize, coreSize, Gravity.CENTER))
        android.animation.ObjectAnimator.ofFloat(voiceOrb, "alpha", 0.48f, 1f).apply {
            duration = 900
            repeatCount = android.animation.ValueAnimator.INFINITE
            repeatMode = android.animation.ValueAnimator.REVERSE
            start()
        }
        root.addView(visualStage, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            topMargin = dp(4)
            bottomMargin = dp(2)
        })

        voiceStatus = TextView(this).apply {
            text = "பேச மையத்தைத் தொடுங்கள்"
            textSize = 14f
            gravity = Gravity.CENTER
            letterSpacing = 0.015f
            setTextColor(0xFF9AB9D3.toInt())
            setPadding(0, dp(2), 0, dp(8))
            setOnClickListener { requestMic() }
        }
        root.addView(voiceStatus, LinearLayout.LayoutParams(-1, -2))
        root.addView(TextView(this).apply {
            text = "வணக்கம் Owner"
            textSize = 34f
            gravity = Gravity.CENTER
            letterSpacing = -0.025f
            setTextColor(0xFFEAF7FF.toInt())
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
            setPadding(0, 0, 0, dp(12))
        }, LinearLayout.LayoutParams(-1, -2))

        val chipScroll = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            setPadding(0, dp(3), dp(16), dp(10))
        }
        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        listOf("அறிவைத் தேடு", "ஒரு செய்தி எழுது", "இன்றைய செய்திகள்", "என் போனை கட்டுப்படுத்து").forEach { label ->
            chipRow.addView(suggestionChip(label) {
                message.setText(label)
                sendMessage()
            }, LinearLayout.LayoutParams(-2, dp(48)).apply { marginEnd = dp(10) })
        }
        chipScroll.addView(chipRow)
        root.addView(chipScroll, LinearLayout.LayoutParams(-1, dp(62)))

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(7), dp(7), dp(7))
            background = rounded(0xFF0B1B30.toInt(), 0xFF173B5C.toInt(), dp(30).toFloat(), dp(1))
        }
        composer.addView(smallComposerIcon("▧", "Camera") {
            val camera = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
            if (camera.resolveActivity(packageManager) != null) startActivity(camera)
            else toast("Camera app is unavailable.")
        })
        composer.addView(smallComposerIcon("⊙", "Quick actions") {
            android.app.AlertDialog.Builder(this)
                .setTitle("கோபாலிடம் சொல்லுங்கள்")
                .setItems(arrayOf("ஒரு app திற", "ஒருவருக்கு call செய்", "Timer அமை", "Battery status")) { _, which ->
                    val prompts = listOf("WhatsApp திற", "Call contact name", "timer 5 minutes", "battery status")
                    message.setText(prompts[which])
                    sendMessage()
                }.show()
        })
        message = EditText(this).apply {
            hint = "கோபாலிடம் கேளுங்கள்"
            textSize = 14f
            setSingleLine(true)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND
            setTextColor(0xFFEAF7FF.toInt())
            setHintTextColor(0xFF9AB9D3.toInt())
            setPadding(dp(5), 0, dp(4), 0)
            background = null
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND) {
                    sendMessage()
                    true
                } else false
            }
        }
        composer.addView(message, LinearLayout.LayoutParams(0, dp(56), 1f))
        val mic = TextView(this).apply {
            text = "●"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(0xFFEAF7FF.toInt())
            contentDescription = "Speak to GOPALUH"
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF168DFF.toInt(), 0xFF0756C8.toInt())
            ).apply { shape = android.graphics.drawable.GradientDrawable.OVAL }
            elevation = dp(5).toFloat()
            setOnClickListener { requestMic() }
        }
        composer.addView(mic, LinearLayout.LayoutParams(dp(58), dp(58)))
        root.addView(composer, LinearLayout.LayoutParams(-1, dp(74)).apply {
            topMargin = dp(4)
            bottomMargin = dp(4)
        })

        transcript = TextView(this).apply {
            text = "வணக்கம்! நான் கோபால்.\nமைக் பொத்தானை அழுத்திப் பேசுங்கள்."
            textSize = 15f
            setTextColor(0xFFEAF7FF.toInt())
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val transcriptScroll = ScrollView(this).apply {
            isFillViewport = true
            background = rounded(0xAA071426.toInt(), 0xFF173B5C.toInt(), dp(18).toFloat(), dp(1))
            addView(transcript, FrameLayout.LayoutParams(-1, -2))
        }
        val composerIndex = root.indexOfChild(composer)
        root.removeView(composer)
        root.addView(transcriptScroll, composerIndex, LinearLayout.LayoutParams(-1, dp(104)).apply {
            topMargin = dp(4)
            bottomMargin = dp(4)
        })
        root.addView(composer)

        setContentView(root)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(fill: Int, stroke: Int, radius: Float, strokeWidth: Int) =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radius
            setStroke(strokeWidth, stroke)
        }

    private fun topIcon(glyph: String, label: String, action: () -> Unit) = TextView(this).apply {
        text = glyph
        textSize = 23f
        gravity = Gravity.CENTER
        setTextColor(0xFFEAF7FF.toInt())
        contentDescription = label
        background = rounded(0x22168DFF, 0x443B9BD6, dp(18).toFloat(), dp(1))
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(dp(42), dp(46)).apply { marginStart = dp(4) }
    }

    private fun suggestionChip(label: String, action: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 12f
        gravity = Gravity.CENTER
        setPadding(dp(17), 0, dp(17), 0)
        setTextColor(0xFFEAF7FF.toInt())
        background = rounded(0x22168DFF, 0xFF20547A.toInt(), dp(26).toFloat(), dp(1))
        setOnClickListener { action() }
    }

    private fun smallComposerIcon(glyph: String, label: String, action: () -> Unit) = TextView(this).apply {
        text = glyph
        textSize = 21f
        gravity = Gravity.CENTER
        setTextColor(0xFF9AB9D3.toInt())
        contentDescription = label
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(dp(39), dp(48))
    }

    private inner class OrbArtworkView : android.view.View(this@MainActivity) {
        private val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        private val random = java.util.Random(27)
        private var pulse = 0f
        private val nodes = List(74) {
            Triple(0.29f + random.nextFloat() * 0.42f, 0.29f + random.nextFloat() * 0.42f, 0.45f + random.nextFloat() * 1.6f)
        }

        override fun onDraw(canvas: android.graphics.Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val density = resources.displayMetrics.density
            val radius = minOf(width, height) * 0.43f
            pulse = (pulse + 0.075f) % (Math.PI.toFloat() * 2f)
            val glow = (0.55f + 0.45f * kotlin.math.sin(pulse)).coerceIn(0.1f, 1f)
            p.style = android.graphics.Paint.Style.STROKE
            p.color = android.graphics.Color.argb((70 + glow * 100).toInt(), 30, 166, 255)
            p.strokeWidth = 1.8f * density
            canvas.drawCircle(cx, cy, radius * 0.82f, p)
            p.strokeWidth = 1.1f * density
            p.strokeCap = android.graphics.Paint.Cap.ROUND
            for (i in 0 until 100) {
                val a = Math.PI * 2.0 * i / 100.0
                val r1 = radius * 0.88f
                val r2 = radius * if (i % 5 == 0) 0.96f else 0.92f
                p.color = if (i % 5 == 0) 0xAA28B8FF.toInt() else 0x5528B8FF
                canvas.drawLine(
                    cx + kotlin.math.cos(a).toFloat() * r1,
                    cy + kotlin.math.sin(a).toFloat() * r1,
                    cx + kotlin.math.cos(a).toFloat() * r2,
                    cy + kotlin.math.sin(a).toFloat() * r2, p
                )
            }

            val blob = radius * 0.48f
            p.style = android.graphics.Paint.Style.FILL
            p.shader = android.graphics.RadialGradient(
                cx - blob * 0.18f, cy - blob * 0.22f, blob * 1.3f,
                intArrayOf(0xAA27B8FF.toInt(), 0x553080FF, 0x00071826),
                floatArrayOf(0f, 0.55f, 1f), android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, blob * 1.28f, p)
            p.shader = null

            val points = nodes.map { n -> Pair(cx + (n.first - 0.5f) * blob * 2.0f, cy + (n.second - 0.5f) * blob * 2.0f) }
            p.style = android.graphics.Paint.Style.STROKE
            p.strokeWidth = 0.65f * density
            p.color = (0x3388EEFF * glow).toInt()
            for (i in points.indices) {
                for (j in i + 1 until points.size) {
                    val dx = points[i].first - points[j].first
                    val dy = points[i].second - points[j].second
                    if (dx * dx + dy * dy < blob * blob * 0.105f) {
                        canvas.drawLine(points[i].first, points[i].second, points[j].first, points[j].second, p)
                    }
                }
            }
            p.style = android.graphics.Paint.Style.FILL
            points.forEachIndexed { index, point ->
                p.color = if (index % 7 == 0 && glow > 0.72f) 0xFFFFFFFF.toInt() else 0xCC28B8FF.toInt()
                canvas.drawCircle(point.first, point.second, nodes[index].third * density, p)
            }
            p.color = (0xAA28B8FF * glow).toInt()
            p.style = android.graphics.Paint.Style.STROKE
            p.strokeWidth = 1.2f * density
            canvas.drawCircle(cx, cy, blob * 0.72f, p)
            postInvalidateDelayed(80)
        }
    }

    private fun showApiSettings() {
        endpoint = field("GOPALUH backend HTTPS URL").apply { setText(prefs.getString("endpoint", "")) }
        token = field("API bearer token (if enabled)").apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(SecureTokenStore.read(this@MainActivity))
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8, 4, 8, 0)
            addView(endpoint, lp(-1, -2, 0, 4, 0, 8))
            addView(token, lp(-1, -2, 0, 0, 0, 8))
            addView(buttonRow(button("Save API") { saveApi() }, button("Health") { checkHealth() }))
            addView(button("Notification access") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) })
        }
        android.app.AlertDialog.Builder(this).setTitle("GOPALUH settings").setView(panel).setNegativeButton("Close", null).show()
    }

    private fun field(hintText: String) = EditText(this).apply {
        hint = hintText
        setHintTextColor(0xFF9AB9D3.toInt())
        setTextColor(0xFFEAF7FF.toInt())
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(0xFF0B1B30.toInt()); cornerRadius = dp(14).toFloat(); setStroke(dp(1), 0xFF173B5C.toInt())
        }
        setPadding(12, 8, 12, 8)
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        maxLines = 2
        textSize = 12f
        setTextColor(0xFFEAF7FF.toInt())
        setPadding(6, 4, 6, 4)
        minWidth = 0
        minHeight = 48
        backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF0D3558.toInt())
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
            if (speak) {
                voiceStatus.text = "கோபால் பேசுகிறார்..."
                voiceOrb.text = "♪"
                worker.execute {
                    try {
                        val wav = api().speak(text)
                        val audioFile = java.io.File(cacheDir, "gopaluh-male-voice.wav")
                        audioFile.writeBytes(wav)
                        runOnUiThread {
                            try {
                                val player = android.media.MediaPlayer()
                                player.setDataSource(audioFile.absolutePath)
                                player.setOnCompletionListener { it.release(); voiceStatus.text = "கோபால் தயாராக இருக்கிறேன்"; voiceOrb.text = "G" }
                                player.setOnErrorListener { mp, _, _ -> mp.release(); fallbackLocalSpeech(text); true }
                                player.setOnPreparedListener { it.start() }
                                player.prepareAsync()
                            } catch (_: Exception) { fallbackLocalSpeech(text) }
                        }
                    } catch (_: Exception) {
                        runOnUiThread { fallbackLocalSpeech(text) }
                    }
                }
            }
            transcript.post { (transcript.parent as? ScrollView)?.fullScroll(ScrollView.FOCUS_DOWN) }
        }
    }

    private fun fallbackLocalSpeech(text: String) {
        voiceStatus.text = "கோபால் பேசுகிறார்..."
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "gopaluh-local-fallback")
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
                override fun onReadyForSpeech(params: Bundle?) { voiceStatus.text = "கேட்கிறேன்... பேசுங்கள்"; voiceOrb.text = "●"; toast("கேட்கிறேன்...") }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    voiceStatus.text = "கோபால் தயாராக இருக்கிறேன்"
                    voiceOrb.text = "G"
                    toast("Voice recognition error: $error")
                }
                override fun onResults(results: Bundle?) {
                    voiceStatus.text = "செயலாக்குகிறேன்..."
                    voiceOrb.text = "…"
                    val said = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                    if (said.isBlank()) {
                        voiceStatus.text = "கோபால் தயாராக இருக்கிறேன்"
                        voiceOrb.text = "G"
                        return
                    }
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
        val readable = items.lines().filter { it.isNotBlank() }.joinToString("\n\n") { line ->
            val parts = line.split("|", limit = 4)
            if (parts.size == 4) "${parts[2]}\n${parts[3]}\nApp: ${parts[1]}" else line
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
