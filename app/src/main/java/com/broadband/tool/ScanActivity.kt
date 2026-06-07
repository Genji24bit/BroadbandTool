package com.broadband.tool

import android.Manifest
import android.animation.ValueAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Bundle
import android.util.Size
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import com.broadband.tool.data.DeviceInfo
import com.broadband.tool.databinding.ActivityScanBinding
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

class ScanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityScanBinding
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var isFlashlightOn = false
    private var isScanning = false
    private val analyzerExecutor = Executors.newSingleThreadExecutor()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startCamera()
        } else {
            Toast.makeText(this, "需要相机权限才能扫描二维码", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityScanBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        startScanAnimation()
        setupFlashlight()

        binding.btnManualInput.setOnClickListener {
            showManualInputDialog()
        }

        // 请求相机权限
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener { finish() }
    }

    private fun startScanAnimation() {
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2500
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = LinearInterpolator()
            addUpdateListener { animation ->
                try {
                    val progress = animation.animatedFraction
                    val maxTop = binding.scanFrame.height.toFloat()
                    binding.scanLine.translationY = maxTop * progress
                } catch (_: Exception) {}
            }
        }
        animator.start()
    }

    private fun setupFlashlight() {
        binding.btnFlashlight.setOnClickListener {
            toggleFlashlight()
        }
    }

    private fun toggleFlashlight() {
        try {
            val cameraControl = camera?.cameraControl
            if (cameraControl != null) {
                val newState = !isFlashlightOn
                cameraControl.enableTorch(newState)
                isFlashlightOn = newState
                updateFlashlightIcon()
            } else {
                // 备用方式：直接使用CameraManager
                toggleFlashlightLegacy()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "闪光灯不可用", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleFlashlightLegacy() {
        try {
            val cameraManager = getSystemService(CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList[0]
            val newState = !isFlashlightOn
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                cameraManager.setTorchMode(cameraId, newState)
            }
            isFlashlightOn = newState
            updateFlashlightIcon()
        } catch (e: Exception) {
            Toast.makeText(this, "闪光灯控制失败", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateFlashlightIcon() {
        binding.btnFlashlight.setIconResource(
            if (isFlashlightOn) R.drawable.ic_flashlight_on
            else R.drawable.ic_flashlight_off
        )
        binding.btnFlashlight.backgroundTintList = ContextCompat.getColorStateList(
            this,
            if (isFlashlightOn) R.color.warning else R.color.scrim
        )
    }

    private fun startCamera() {
        try {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
            cameraProviderFuture.addListener({
                cameraProvider = cameraProviderFuture.get()
                bindCamera()
            }, ContextCompat.getMainExecutor(this))
        } catch (e: Exception) {
            Toast.makeText(this, "相机启动失败", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun bindCamera() {
        val provider = cameraProvider ?: return

        val preview = Preview.Builder()
            .build()
            .also { it.setSurfaceProvider(binding.previewView.surfaceProvider) }

        val imageAnalysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .also { it.setAnalyzer(analyzerExecutor, ::analyzeImage) }

        val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

        try {
            provider.unbindAll()
            camera = provider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis)
        } catch (e: Exception) {
            Toast.makeText(this, "相机启动失败: ${e.message}", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun analyzeImage(imageProxy: ImageProxy) {
        if (isScanning) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        @android.annotation.SuppressLint("UnsafeOptInUsageError")
        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

        val scanner = BarcodeScanning.getClient()
        scanner.process(inputImage)
            .addOnSuccessListener { barcodes ->
                try {
                    for (barcode in barcodes) {
                        if (barcode.format == Barcode.FORMAT_QR_CODE) {
                            val rawValue = barcode.rawValue
                            if (!rawValue.isNullOrBlank()) {
                                isScanning = true
                                // 关闭闪光灯
                                try { camera?.cameraControl?.enableTorch(false) } catch (_: Exception) {}
                                handleQrCode(rawValue)
                                break
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
            .addOnFailureListener {
                imageProxy.close()
            }
    }

    private fun handleQrCode(rawData: String) {
        runOnUiThread {
            try {
                val deviceInfo = DeviceInfo.fromQrCode(rawData)
                val intent = Intent(this, DeviceInfoActivity::class.java).apply {
                    putExtra("device_info", deviceInfo)
                }
                startActivity(intent)
                // 延迟重置扫描状态
                binding.previewView.postDelayed({ isScanning = false }, 1500)
            } catch (e: Exception) {
                Toast.makeText(this, "数据解析失败", Toast.LENGTH_SHORT).show()
                isScanning = false
            }
        }
    }

    private fun showManualInputDialog() {
        val input = android.widget.EditText(this).apply {
            hint = "粘贴或输入二维码内容"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                    android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            maxLines = 5
            setTextColor(ContextCompat.getColor(this@ScanActivity, R.color.text_primary))
        }

        AlertDialog.Builder(this)
            .setTitle("手动输入")
            .setMessage("请粘贴光猫零配置二维码的文本内容")
            .setView(input)
            .setPositiveButton("解析") { _, _ ->
                val text = input.text.toString().trim()
                if (text.isNotBlank()) {
                    try {
                        val deviceInfo = DeviceInfo.fromQrCode(text)
                        val intent = Intent(this, DeviceInfoActivity::class.java).apply {
                            putExtra("device_info", deviceInfo)
                        }
                        startActivity(intent)
                    } catch (e: Exception) {
                        Toast.makeText(this, "解析失败", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(this, "请输入二维码内容", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    override fun onPause() {
        super.onPause()
        // 离开页面时关闭闪光灯
        try {
            if (isFlashlightOn) {
                camera?.cameraControl?.enableTorch(false)
                isFlashlightOn = false
            }
        } catch (_: Exception) {}
    }

    override fun onDestroy() {
        try {
            cameraProvider?.unbindAll()
        } catch (_: Exception) {}
        analyzerExecutor.shutdown()
        super.onDestroy()
    }
}
