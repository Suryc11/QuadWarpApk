package com.example.quadwarp

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min

class MainActivity : AppCompatActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var overlay: QuadOverlayView
    private lateinit var resultView: android.widget.ImageView
    private lateinit var status: TextView
    private lateinit var flipButton: Button
    private lateinit var cameraExecutor: ExecutorService
    private val handler = Handler(Looper.getMainLooper())
    private var flipHorizontal = false
    private var brightness = 0
    private var contrast = 100
    private var saturation = 100
    private var latestWarped: Bitmap? = null
    private var processing = false

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera() else status.text = "Camera permission denied. Enable it in Android Settings."
        }

    private val refreshWarp = object : Runnable {
        override fun run() {
            if (overlay.points.size == 4) updateWarp()
            handler.postDelayed(this, 250L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraExecutor = Executors.newSingleThreadExecutor()
        buildInterface()
        overlay.onPointsChanged = {
            status.text = if (overlay.points.size == 4) "Four corners selected — adjusting live." else
                "Select ${4 - overlay.points.size} more corner(s)."
            updateWarp()
        }
        handler.post(refreshWarp)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun buildInterface() {
        val dark = Color.rgb(17, 19, 23)
        val panel = Color.rgb(29, 34, 43)
        val white = Color.rgb(238, 241, 246)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
            setBackgroundColor(dark)
            setTag(R.id.resetTag, mutableListOf<SeekBar>())
        }
        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)

        val heading = TextView(this).apply {
            text = "QUAD WARP"
            textSize = 20f
            setTextColor(white)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        root.addView(heading)

        status = TextView(this).apply {
            text = "Starting camera…"
            textSize = 13f
            setTextColor(Color.LTGRAY)
            setPadding(0, 0, 0, dp(8))
        }
        root.addView(status)

        val previewFrame = android.widget.FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }
        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        overlay = QuadOverlayView(this)
        previewFrame.addView(previewView, android.widget.FrameLayout.LayoutParams(-1, -1))
        previewFrame.addView(overlay, android.widget.FrameLayout.LayoutParams(-1, -1))
        root.addView(previewFrame, LinearLayout.LayoutParams(-1, dp(300)).apply { bottomMargin = dp(10) })

        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        flipButton = Button(this).apply {
            text = "Flip H: OFF"
            setOnClickListener {
                flipHorizontal = !flipHorizontal
                flipButton.text = "Flip H: " + if (flipHorizontal) "ON" else "OFF"
                previewView.scaleX = if (flipHorizontal) -1f else 1f
                overlay.scaleX = if (flipHorizontal) -1f else 1f
                overlay.clearPoints()
            }
        }
        controls.addView(flipButton, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(Button(this).apply {
            text = "Reset points"
            setOnClickListener { overlay.clearPoints(); resultView.setImageDrawable(null); latestWarped = null }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(controls)

        root.addView(TextView(this).apply {
            text = "WARPED OUTPUT"
            setTextColor(white)
            textSize = 14f
            setPadding(0, dp(10), 0, dp(6))
        })
        resultView = android.widget.ImageView(this).apply {
            setBackgroundColor(Color.BLACK)
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        }
        root.addView(resultView, LinearLayout.LayoutParams(-1, dp(220)).apply { bottomMargin = dp(8) })

        addSlider(root, "Brightness", -80, 80, 0) { brightness = it; updateWarp() }
        addSlider(root, "Contrast", 0, 250, 100) { contrast = it; updateWarp() }
        addSlider(root, "Saturation", 0, 250, 100) { saturation = it; updateWarp() }

        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bottom.addView(Button(this).apply {
            text = "Reset adjustments"
            setOnClickListener {
                brightness = 0; contrast = 100; saturation = 100
                (root.getTag(R.id.resetTag) as? List<SeekBar>)?.forEachIndexed { i, bar ->
                    bar.progress = listOf(80, 100, 100)[i]
                }
                updateWarp()
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        bottom.addView(Button(this).apply {
            text = "Save PNG"
            setOnClickListener { saveImage() }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(bottom)
    }

    private fun addSlider(parent: LinearLayout, title: String, minValue: Int, maxValue: Int, initial: Int, changed: (Int) -> Unit) {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(5), dp(8), dp(5))
            setBackgroundColor(Color.rgb(29, 34, 43))
        }
        val label = TextView(this).apply {
            text = "$title: $initial"
            setTextColor(Color.WHITE)
            textSize = 13f
        }
        val bar = SeekBar(this).apply {
            max = maxValue - minValue
            progress = initial - minValue
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = progress + minValue
                    label.text = "$title: $value" + if (title == "Contrast" || title == "Saturation") "%" else ""
                    changed(value)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        wrapper.addView(label)
        wrapper.addView(bar)
        parent.addView(wrapper, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) })
        @Suppress("UNCHECKED_CAST")
        val bars = parent.getTag(R.id.resetTag) as? MutableList<SeekBar>
        bars?.add(bar)
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview)
                status.text = "Camera ready. Tap four corners on the preview; drag dots to fine-tune."
            } catch (e: Exception) {
                status.text = "Could not start camera: ${e.localizedMessage}"
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun updateWarp() {
        if (!::previewView.isInitialized || overlay.points.size != 4 || processing) return
        val source = previewView.bitmap ?: return
        if (source.width < 2 || source.height < 2 || overlay.width < 2 || overlay.height < 2) return
        processing = true
        cameraExecutor.execute {
            try {
                val input = if (flipHorizontal) flipBitmap(source) else source
                val scaleX = input.width.toFloat() / overlay.width
                val scaleY = input.height.toFloat() / overlay.height
                val pts = overlay.points.map {
                    val x = if (flipHorizontal) overlay.width - it.x else it.x
                    floatArrayOf(x * scaleX, it.y * scaleY)
                }
                val ordered = orderPoints(pts)
                val outW = 960
                val outH = 540
                val src = floatArrayOf(
                    ordered[0][0], ordered[0][1], ordered[1][0], ordered[1][1],
                    ordered[2][0], ordered[2][1], ordered[3][0], ordered[3][1]
                )
                val dst = floatArrayOf(0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat())
                val matrix = Matrix()
                if (!matrix.setPolyToPoly(src, 0, dst, 0, 4)) return@execute
                val warped = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(warped)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = makeColorFilter()
                }
                canvas.drawBitmap(input, matrix, paint)
                runOnUiThread {
                    latestWarped = warped
                    resultView.setImageBitmap(warped)
                }
            } catch (_: Exception) {
                // Invalid or temporarily unavailable preview frame; the next refresh retries.
            } finally {
                processing = false
            }
        }
    }

    private fun makeColorFilter(): ColorMatrixColorFilter {
        val contrastScale = contrast / 100f
        val brightnessOffset = brightness.toFloat()
        val saturationMatrix = ColorMatrix().apply { setSaturation(saturation / 100f) }
        val adjust = ColorMatrix(floatArrayOf(
            contrastScale, 0f, 0f, 0f, brightnessOffset,
            0f, contrastScale, 0f, 0f, brightnessOffset,
            0f, 0f, contrastScale, 0f, brightnessOffset,
            0f, 0f, 0f, 1f, 0f
        ))
        saturationMatrix.postConcat(adjust)
        return ColorMatrixColorFilter(saturationMatrix)
    }

    private fun flipBitmap(bitmap: Bitmap): Bitmap {
        val matrix = Matrix().apply { preScale(-1f, 1f) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun orderPoints(points: List<FloatArray>): List<FloatArray> {
        val sums = points.map { it[0] + it[1] }
        val diffs = points.map { it[1] - it[0] }
        val tl = points[sums.indices.minByOrNull { sums[it] }!!]
        val br = points[sums.indices.maxByOrNull { sums[it] }!!]
        val tr = points[diffs.indices.minByOrNull { diffs[it] }!!]
        val bl = points[diffs.indices.maxByOrNull { diffs[it] }!!]
        return listOf(tl, tr, br, bl)
    }

    private fun saveImage() {
        val bitmap = latestWarped
        if (bitmap == null) {
            Toast.makeText(this, "Select four points first.", Toast.LENGTH_SHORT).show()
            return
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "quad_warp_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/QuadWarp")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        var uri: Uri? = null
        try {
            uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri == null) throw IllegalStateException("Could not create image file")
            contentResolver.openOutputStream(uri)?.use {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IllegalStateException("PNG encoding failed")
            } ?: throw IllegalStateException("Could not open image output")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
            Toast.makeText(this, "Saved in Pictures/QuadWarp", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            uri?.let { contentResolver.delete(it, null, null) }
            Toast.makeText(this, "Save failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        handler.removeCallbacks(refreshWarp)
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
        super.onDestroy()
    }
}
