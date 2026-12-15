package com.handsync.nativeapp

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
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
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.max

/**
 * Recognises a member's finger pattern and shows their card.
 * The roster and the patterns live in assets/team.json.
 */
class TeamActivity : ComponentActivity() {

    companion object {
        private const val MODEL_ASSET = "hand_landmarker.task"
        private const val BG = 0xFF101820.toInt()
        private const val MUTED = 0xFF9FB2C4.toInt()
        private const val UI_UPDATE_MS = 120L
    }

    private lateinit var previewView: PreviewView
    private lateinit var nameView: TextView
    private lateinit var numberView: TextView
    private lateinit var photoView: ImageView
    private lateinit var statusView: TextView
    private lateinit var cameraButton: Button

    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null
    private var landmarker: HandLandmarker? = null
    private var cameraRunning = false
    private var lastTimestamp = 0L
    private var lastUiUpdate = 0L
    private val stabilizer = PatternStabilizer()
    private var roster: List<TeamMember> = emptyList()
    private var shownMember: TeamMember? = null
    private val history by lazy { HistoryStore(this) }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera()
        else setStatus("Camera permission denied. Allow it in Settings, then reopen this section.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        roster = TeamRoster.load(this)
        buildUi()
        if (roster.isEmpty()) {
            setStatus("No team list found. Add members to assets/team.json.")
        } else {
            setStatus("${roster.size} members loaded. Start the camera and show one pattern.")
        }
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
            text = "Team recognition"
            textSize = 25f
            setTextColor(Color.WHITE)
            setPadding(0, dp(6), 0, dp(4))
        })
        page.addView(TextView(this).apply {
            text = "Each member has a finger pattern. Show it and their card appears."
            textSize = 13f
            setTextColor(MUTED)
            setPadding(0, 0, 0, dp(14))
        })

        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        page.addView(previewView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(280)
        ))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                setColor(0xFF16232F.toInt())
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), 0xFF2A4157.toInt())
            }
        }
        photoView = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64))
            visibility = ImageView.GONE
        }
        card.addView(photoView)
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), 0, 0, 0)
        }
        nameView = TextView(this).apply {
            text = "No member yet"
            textSize = 22f
            setTextColor(0xFF4BDCC5.toInt())
        }
        numberView = TextView(this).apply {
            text = ""
            textSize = 14f
            setTextColor(0xFFE9C46A.toInt())
            setPadding(0, dp(2), 0, 0)
        }
        texts.addView(nameView)
        texts.addView(numberView)
        card.addView(texts)
        page.addView(card, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(16) })

        statusView = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFB8E6E0.toInt())
            setPadding(0, dp(14), 0, dp(14))
        }
        page.addView(statusView)

        cameraButton = makeButton("Stop camera") { toggleCamera() }
        page.addView(cameraButton)
        page.addView(makeButton("Back to sections") { finish() })

        page.addView(TextView(this).apply {
            text = "Patterns come from the same hand landmarks as the other sections. Nothing is uploaded."
            textSize = 12f
            setTextColor(MUTED)
            setPadding(0, dp(14), 0, 0)
        })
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
                setStatus("Camera active. Show one hand with the member's pattern.")
            } catch (e: Exception) {
                cameraButton.isEnabled = true
                setStatus("Could not start camera: ${e.message ?: "unknown error"}")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun handleLandmarks(landmarks: List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark>?) {
        if (landmarks == null || landmarks.size < 21) {
            stabilizer.reset()
            return
        }
        val curls = HandAngles.curls(landmarks)
        val pattern = stabilizer.offer(FingerPattern.fromCurls(curls))
        if (!FingerPattern.isComplete(pattern)) return
        val member = TeamRoster.match(roster, pattern)
        val now = SystemClock.uptimeMillis()
        if (now - lastUiUpdate < UI_UPDATE_MS) return
        lastUiUpdate = now
        runOnUiThread { showMember(member, pattern) }
    }

    private fun showMember(member: TeamMember?, pattern: String) {
        if (member == null) {
            if (shownMember != null) {
                shownMember = null
                nameView.text = "No member yet"
                numberView.text = ""
                photoView.visibility = ImageView.GONE
            }
            setStatus("Pattern $pattern does not match anyone on the list.")
            return
        }
        if (member.pattern == shownMember?.pattern) return
        shownMember = member
        history.record(member.name, "Team recognition")
        nameView.text = member.name
        numberView.text = if (member.number.isBlank()) "" else "Number ${member.number}"
        val bitmap = loadPhoto(member.photo)
        if (bitmap != null) {
            photoView.setImageBitmap(bitmap)
            photoView.visibility = ImageView.VISIBLE
        } else {
            photoView.visibility = ImageView.GONE
        }
        setStatus("Matched pattern ${member.pattern}.")
    }

    private fun loadPhoto(file: String?): Bitmap? {
        if (file.isNullOrBlank()) return null
        return try {
            assets.open("team/$file").use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            null
        }
    }

    private fun stopCamera() {
        cameraProvider?.unbindAll()
        cameraRunning = false
        stabilizer.reset()
        shownMember = null
        cameraButton.text = "Start camera"
        nameView.text = "No member yet"
        numberView.text = ""
        photoView.visibility = ImageView.GONE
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
        cameraExecutor.execute { landmarker?.close() }
        cameraExecutor.shutdown()
        super.onDestroy()
    }
}
