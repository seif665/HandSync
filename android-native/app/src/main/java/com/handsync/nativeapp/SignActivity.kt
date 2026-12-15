package com.handsync.nativeapp

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mediapipe.framework.image.MediaImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.max

/**
 * Finger-spelling: hold a letter's finger pattern steady and it is added to the word.
 * The letter set comes from assets/signs.json.
 */
class SignActivity : ComponentActivity() {

    companion object {
        private const val MODEL_ASSET = "hand_landmarker.task"
        private const val BG = 0xFF101820.toInt()
        private const val MUTED = 0xFF9FB2C4.toInt()
        private const val HOLD_MS = 1200L
        private const val UI_UPDATE_MS = 120L
    }

    private lateinit var previewView: PreviewView
    private lateinit var letterView: TextView
    private lateinit var wordView: TextView
    private lateinit var statusView: TextView
    private lateinit var cameraButton: Button

    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null
    private var landmarker: HandLandmarker? = null
    private var cameraRunning = false
    private var lastTimestamp = 0L
    private var lastUiUpdate = 0L
    private val stabilizer = PatternStabilizer()
    private val buffer = WordBuffer()
    private val history by lazy { HistoryStore(this) }

    private var alphabet = SignAlphabet.Alphabet("none", "en", emptyList())
    private var currentLetter: String? = null
    private var heldSince = 0L
    private var committed = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera()
        else setStatus("Camera permission denied. Allow it in Settings, then reopen this section.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        alphabet = SignAlphabet.load(this)
        buildUi()
        setupTts()
        if (alphabet.letters.isEmpty()) {
            setStatus("No letter set found. Add letters to assets/signs.json.")
        } else {
            setStatus("${alphabet.letters.size} letters loaded (${alphabet.name}).")
        }
        if (hasCameraPermission()) startCamera() else permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    private fun setupTts() {
        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                val locale = try {
                    Locale(alphabet.locale)
                } catch (e: Exception) {
                    Locale.ENGLISH
                }
                val result = tts?.setLanguage(locale)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    setStatus("The phone has no voice for ${alphabet.locale}. The word still shows on screen.")
                }
            } else {
                setStatus("Text to speech is not available on this phone. The word still shows on screen.")
            }
        }
    }

    private fun buildUi() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(26))
            setBackgroundColor(BG)
        }
        val scroll = ScrollView(this).apply {
            addView(page)
            setBackgroundColor(BG)
        }
        setContentView(scroll)

        page.addView(TextView(this).apply {
            text = "HANDSYNC AI"
            textSize = 13f
            setTextColor(MUTED)
            letterSpacing = 0.12f
        })
        page.addView(TextView(this).apply {
            text = "Sign language assistant"
            textSize = 25f
            setTextColor(Color.WHITE)
            setPadding(0, dp(6), 0, dp(4))
        })
        page.addView(TextView(this).apply {
            text = "Hold a letter's finger pattern for a moment to add it."
            textSize = 13f
            setTextColor(MUTED)
            setPadding(0, 0, 0, dp(12))
        })

        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        page.addView(previewView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(240)
        ))

        letterView = TextView(this).apply {
            text = "—"
            textSize = 40f
            setTextColor(0xFF4BDCC5.toInt())
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(4))
        }
        page.addView(letterView)

        wordView = TextView(this).apply {
            text = ""
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                setColor(0xFF16232F.toInt())
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), 0xFF2A4157.toInt())
            }
            minHeight = dp(64)
        }
        page.addView(wordView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        statusView = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFB8E6E0.toInt())
            setPadding(0, dp(12), 0, dp(12))
        }
        page.addView(statusView)

        val edits = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        edits.addView(makeButton("Space") {
            buffer.space()
            renderWord()
        })
        edits.addView(makeButton("Delete") {
            buffer.backspace()
            renderWord()
        })
        edits.addView(makeButton("Clear") {
            buffer.clear()
            renderWord()
        })
        page.addView(edits)

        page.addView(makeButton("Speak the word") { speak() })
        cameraButton = makeButton("Stop camera") { toggleCamera() }
        page.addView(cameraButton)
        page.addView(makeButton("Back to sections") { finish() })
    }

    private fun makeButton(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 15f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        background = GradientDrawable().apply {
            setColor(0xFF1B2A3A.toInt())
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), 0xFF2A4157.toInt())
        }
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(
            0, dp(50), 1f
        ).apply { bottomMargin = dp(8); marginEnd = dp(6) }
    }

    private fun renderWord() {
        wordView.text = buffer.text()
        wordView.visibility = if (buffer.text().isEmpty()) View.INVISIBLE else View.VISIBLE
    }

    private fun speak() {
        val word = buffer.text()
        if (word.isBlank()) {
            setStatus("Nothing to speak yet.")
            return
        }
        if (ttsReady) {
            tts?.speak(word, TextToSpeech.QUEUE_FLUSH, null, "handsync-word")
            setStatus("Speaking: $word")
        } else {
            setStatus("No voice on this phone. The word is on screen: $word")
        }
    }

    private fun toggleCamera() {
        if (cameraRunning) stopCamera() else startCamera()
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun startCamera() {
        if (cameraRunning) return
        if (!hasCameraPermission()) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }
        cameraButton.isEnabled = false
        setStatus("Loading the hand model…")
        cameraExecutor.execute {
            try {
                if (landmarker == null) landmarker = createLandmarker()
                runOnUiThread { bindCamera() }
            } catch (e: Exception) {
                runOnUiThread {
                    cameraButton.isEnabled = true
                    setStatus("Could not load the hand model: ${e.message ?: "unknown error"}")
                }
            }
        }
    }

    private fun createLandmarker(): HandLandmarker {
        val base = BaseOptions.builder().setModelAssetPath(MODEL_ASSET).build()
        val options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(base)
            .setRunningMode(RunningMode.VIDEO)
            .setNumHands(1)
            .setMinHandDetectionConfidence(0.5f)
            .setMinHandPresenceConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .build()
        return HandLandmarker.createFromOptions(this, options)
    }

    private fun bindCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(cameraExecutor) { proxy ->
                    try {
                        val mediaImage = proxy.image
                            ?: throw IllegalStateException("Camera returned no image")
                        val mpImage = MediaImageBuilder(mediaImage).build()
                        try {
                            val timestamp = max(SystemClock.uptimeMillis(), lastTimestamp + 1)
                            lastTimestamp = timestamp
                            val imageOptions = ImageProcessingOptions.builder()
                                .setRotationDegrees(proxy.imageInfo.rotationDegrees)
                                .build()
                            val result = landmarker?.detectForVideo(mpImage, imageOptions, timestamp)
                            handleLandmarks(result?.landmarks()?.firstOrNull())
                        } finally {
                            mpImage.close()
                        }
                    } catch (e: Exception) {
                        stabilizer.reset()
                        runOnUiThread { setStatus("Frame processing error: ${e.message ?: "unknown"}") }
                    } finally {
                        proxy.close()
                    }
                }
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
                cameraRunning = true
                cameraButton.isEnabled = true
                cameraButton.text = "Stop camera"
                setStatus("Camera active. Hold a letter pattern steady.")
            } catch (e: Exception) {
                cameraButton.isEnabled = true
                setStatus("Could not start camera: ${e.message ?: "unknown error"}")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun handleLandmarks(landmarks: List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark>?) {
        if (landmarks == null || landmarks.size < 21) {
            stabilizer.reset()
            currentLetter = null
            heldSince = 0L
            committed = false
            return
        }
        val curls = HandAngles.curls(landmarks)
        val pattern = stabilizer.offer(FingerPattern.fromCurls(curls))
        if (!FingerPattern.isComplete(pattern)) {
            currentLetter = null
            heldSince = 0L
            committed = false
            return
        }
        val letter = SignAlphabet.letterFor(alphabet, pattern)
        val now = SystemClock.uptimeMillis()

        if (letter != currentLetter) {
            currentLetter = letter
            heldSince = now
            committed = false
        } else if (letter != null && !committed && now - heldSince >= HOLD_MS) {
            committed = true
            buffer.add(letter)
            history.record("letter:$letter", "Sign language")
            runOnUiThread {
                renderWord()
                setStatus("Added $letter")
            }
        }

        if (now - lastUiUpdate < UI_UPDATE_MS) return
        lastUiUpdate = now
        val shown = letter ?: "—"
        runOnUiThread { letterView.text = shown }
    }

    private fun stopCamera() {
        cameraProvider?.unbindAll()
        cameraRunning = false
        stabilizer.reset()
        currentLetter = null
        heldSince = 0L
        committed = false
        cameraButton.text = "Start camera"
        setStatus("Camera stopped.")
    }

    private fun setStatus(message: String) {
        if (::statusView.isInitialized) statusView.text = message
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onStop() {
        cameraProvider?.unbindAll()
        cameraRunning = false
        stabilizer.reset()
        super.onStop()
    }

    override fun onDestroy() {
        cameraProvider?.unbindAll()
        tts?.stop()
        tts?.shutdown()
        cameraExecutor.execute { landmarker?.close() }
        cameraExecutor.shutdown()
        super.onDestroy()
    }
}
