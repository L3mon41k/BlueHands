package com.lemon.bluehands

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.core.CameraFilter
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import java.util.concurrent.Executors
import kotlin.math.max

class MainActivity : ComponentActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var handOverlay: HandOverlayView
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private var handLandmarker: HandLandmarker? = null
    @Volatile private var lastFrameTime = 0L

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera()
        else finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION

        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
        }
        handOverlay = HandOverlayView(this)
        setContentView(FrameLayout(this).apply {
            addView(previewView, FrameLayout.LayoutParams(-1, -1))
            addView(handOverlay, FrameLayout.LayoutParams(-1, -1))
        })

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED) startCamera()
        else permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    private fun startCamera() {
        try {
            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath("hand_landmarker.task").build())
                .setNumHands(2)
                .setMinHandDetectionConfidence(0.55f)
                .setMinHandPresenceConfidence(0.55f)
                .setMinTrackingConfidence(0.5f)
                .build()
            handLandmarker = HandLandmarker.createFromOptions(this, options)
        } catch (e: Exception) {
            Log.e(TAG, "Could not initialize MediaPipe hand model", e)
            return
        }

        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val provider = providerFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()
            analysis.setAnalyzer(cameraExecutor) { proxy -> analyze(proxy) }

            val selector = ultraWideSelector()
            try {
                provider.unbindAll()
                val camera = provider.bindToLifecycle(this, selector, preview, analysis)
                Log.i(TAG, "Bound rear camera: ${Camera2CameraInfo.from(camera.cameraInfo).cameraId}")
            } catch (e: Exception) {
                Log.e(TAG, "Ultra-wide camera unavailable; trying default rear camera", e)
                try {
                    provider.unbindAll()
                    provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                } catch (fallback: Exception) {
                    Log.e(TAG, "Could not start rear camera", fallback)
                }
            }
        }, ContextCompat.getMainExecutor(this))
    }

    // CameraX exposes physical rear cameras separately on many phones. Choose the
    // rear camera with the shortest focal length (normally the ultra-wide module).
    private fun ultraWideSelector(): CameraSelector {
        val cameraManager = getSystemService(CAMERA_SERVICE) as CameraManager
        val filter = CameraFilter { cameraInfos: MutableList<CameraInfo> ->
            val rear = cameraInfos.filter {
                it.lensFacing == CameraSelector.LENS_FACING_BACK
            }
            rear.sortedBy { info ->
                try {
                    val id = Camera2CameraInfo.from(info).cameraId
                    cameraManager.getCameraCharacteristics(id)
                        .get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                        ?.minOrNull() ?: Float.MAX_VALUE
                } catch (_: Exception) {
                    Float.MAX_VALUE
                }
            }
        }
        return CameraSelector.Builder()
            .requireLensFacing(CameraSelector.LENS_FACING_BACK)
            .addCameraFilter(filter)
            .build()
    }

    private fun analyze(proxy: ImageProxy) {
        try {
            // Avoid spending CPU on frames that arrived while the previous frame was processed.
            val plane = proxy.planes[0]
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * proxy.width
            val paddedBitmap = Bitmap.createBitmap(
                proxy.width + rowPadding / pixelStride, proxy.height, Bitmap.Config.ARGB_8888
            )
            buffer.rewind()
            paddedBitmap.copyPixelsFromBuffer(buffer)
            val bitmap = Bitmap.createBitmap(paddedBitmap, 0, 0, proxy.width, proxy.height)
            paddedBitmap.recycle()

            val rotation = proxy.imageInfo.rotationDegrees
            val processing = ImageProcessingOptions.builder()
                .setRotationDegrees(rotation)
                .build()
            val result = handLandmarker?.detect(BitmapImageBuilder(bitmap).build(), processing)
            val rotatedWidth = if (rotation == 90 || rotation == 270) proxy.height else proxy.width
            val rotatedHeight = if (rotation == 90 || rotation == 270) proxy.width else proxy.height
            val hands = result?.landmarks()?.map { points ->
                points.map { p -> floatArrayOf(p.x(), p.y(), p.z()) }
            } ?: emptyList()
            runOnUiThread { handOverlay.setHands(hands, rotatedWidth, rotatedHeight) }
            bitmap.recycle()
        } catch (e: Exception) {
            Log.w(TAG, "Frame analysis failed", e)
        } finally {
            proxy.close()
        }
    }

    override fun onDestroy() {
        handLandmarker?.close()
        cameraExecutor.shutdown()
        super.onDestroy()
    }

    companion object { private const val TAG = "BlueHands" }
}
