package com.handsync.nativeapp

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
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
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizer
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizerResult
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.max

/** Shows a target gesture, the user copies it, and the app says whether it matched. */
class LearningActivity : ComponentActivity() {

    companion object {
        private const val MODEL_ASSET = "gesture_recognizer.task"
        private const val BG = 0xFF101820.toInt()
        private const val MUTED = 0xFF9FB2C4.toInt()
        private const val UI_UPDATE_MS = 120L
        private val TARGETS = listOf("Open_Palm", "Closed_Fist", "Victory", "Thumb_Up")
    }

    private lateinit var previewView: PreviewView
    private lateinit var targetView: TextView
    private lateinit var feedbackView: TextView
    private lateinit var scoreView: TextView
    private lateinit var statusView: TextView
    private lateinit var cameraButton: Button

    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null
    private var recognizer: GestureRecognizer? = null
    private var cameraRunning = false
    private var lastTimestamp = 0L
    private var lastUiUpdate = 0L
    private val stabilizer = GestureStabilizer()
    private var targetIndex = 0
    private var correct = 0
    private var attempts = 0
    private var lastJudged: String = GestureLabels.NONE
    private var locked = false
    private val history by lazy { HistoryStore(this) }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera()
        else setStatus("Camera permission denied. Allow it in Settings, then reopen this section.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        showTarget()
        if (hasCameraPermission()) startCamera() else permissionLauncher.launch(Manifest.permission.CAMERA)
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
            text = "Learning mode"
            textSize = 25f
            setTextColor(Color.WHITE)
            setPadding(0, dp(6), 0, dp(12))
        })

        page.addView(TextView(this).apply {
            text = "MAKE THIS GESTURE"
            textSize = 11f
            setTextColor(MUTED)
            letterSpacing = 0.1f
        })
        targetView = TextView(this).apply {
            textSize = 34f
            setTextColor(0xFF4BDCC5.toInt())
            setPadding(0, dp(4), 0, dp(10))
        }
        page.addView(targetView)

        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        page.addView(previewView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(260)
        ))

        feedbackView = TextView(this).apply {
            text = "Waiting for the camera"
            textSize = 22f
            setTextColor(0xFFE9C46A.toInt())
            setPadding(0, dp(14), 0, dp(4))
        }
        page.addView(feedbackView)

        scoreView = TextView(this).apply {
            text = "0 correct out of 0 attempts"
            textSize = 14f
            setTextColor(MUTED)
            setPadding(0, 0, 0, dp(10))
        }
        page.addView(scoreView)

        statusView = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFB8E6E0.toInt())
            setPadding(0, 0, 0, dp(12))
        }
        page.addView(statusView)

        cameraButton = makeButton("Stop camera") { toggleCamera() }
        page.addView(cameraButton)
        page.addView(makeButton("Skip to next gesture") {
            targetIndex = (targetIndex + 1) % TARGETS.size
            lastJudged = GestureLabels.NONE
            showTarget()
            feedbackView.text = "Waiting for the new gesture"
        })
        page.addView(makeButton("Back to sections") { finish() })
    }

    private fun makeButton(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 16f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        background = GradientDrawable().apply {
            setColor(0xFF1B2A3A.toInt())
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), 0xFF2A4157.toInt())
        }
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(52)
        ).apply { bottomMargin = dp(10) }
    }

    private fun showTarget() {
        targetView.text = GestureLabels.friendlyName(TARGETS[targetIndex])
    }

    private fun updateScore() {
        scoreView.text = "$correct correct out of $attempts attempts"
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
        setStatus("Loading the gesture model…")
        cameraExecutor.execute {
            try {
                if (recognizer == null) recognizer = createRecognizer()
                runOnUiThread { bindCamera() }
            } catch (e: Exception) {
                runOnUiThread {
                    cameraButton.isEnabled = true
                    setStatus("Could not load the gesture model: ${e.message ?: "unknown error"}")
                }
            }
        }
    }

    private fun createRecognizer(): GestureRecognizer {
        val base = BaseOptions.builder().setModelAssetPath(MODEL_ASSET).build()
        val options = GestureRecognizer.GestureRecognizerOptions.builder()
            .setBaseOptions(base)
            .setRunningMode(RunningMode.VIDEO)
            .setNumHands(1)
            .setMinHandDetectionConfidence(0.5f)
            .setMinHandPresenceConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .build()
        return GestureRecognizer.createFromOptions(this, options)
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
                            handleResult(recognizer?.recognizeForVideo(mpImage, imageOptions, timestamp))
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
                setStatus("Camera active. Copy the gesture shown above.")
            } catch (e: Exception) {
                cameraButton.isEnabled = true
                setStatus("Could not start camera: ${e.message ?: "unknown error"}")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun handleResult(result: GestureRecognizerResult?) {
        val top = result?.gestures()?.firstOrNull()?.firstOrNull()
        val label = top?.categoryName()
        val score = top?.score() ?: 0f
        val stable = stabilizer.offer(label, score)
        val now = SystemClock.uptimeMillis()
        if (now - lastUiUpdate < UI_UPDATE_MS) return
        lastUiUpdate = now

        if (stable == GestureLabels.NONE) {
            lastJudged = GestureLabels.NONE
            return
        }
        if (stable == lastJudged) return
        lastJudged = stable
        judge(stable)
    }

    private fun judge(gesture: String) {
        if (locked) return
        attempts++
        val target = TARGETS[targetIndex]
        if (gesture == target) {
            correct++
            history.record(target, "Learning mode")
            feedbackView.text = "Correct"
            feedbackView.setTextColor(0xFF4BDCC5.toInt())
            locked = true
            targetIndex = (targetIndex + 1) % TARGETS.size
            scoreView.postDelayed({
                showTarget()
                feedbackView.text = "Next one"
                locked = false
                lastJudged = GestureLabels.NONE
            }, 1400)
        } else {
            feedbackView.text = "That is ${GestureLabels.friendlyName(gesture)}, not ${GestureLabels.friendlyName(target)}"
            feedbackView.setTextColor(0xFFE9C46A.toInt())
        }
        updateScore()
    }

    private fun stopCamera() {
        cameraProvider?.unbindAll()
        cameraRunning = false
        stabilizer.reset()
        lastJudged = GestureLabels.NONE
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
        cameraExecutor.execute { recognizer?.close() }
        cameraExecutor.shutdown()
        super.onDestroy()
    }
}
