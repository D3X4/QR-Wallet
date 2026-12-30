package io.github.d3x4.qrwallet.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import io.github.d3x4.qrwallet.R
import io.github.d3x4.qrwallet.data.ScanHistoryEntry
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

/**
 * 100% self-contained, zero-GC in-app QR scanner built on camera2 + ZXing core.
 * Uses reusable YUV buffers, ROI center-crop decoding, tap-to-focus, and alternating
 * GlobalHistogram / Hybrid / inverted passes for fast, smooth detection.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrScannerScreen(
    scanHistory: List<ScanHistoryEntry>,
    saveScanHistory: Boolean,
    onToggleSaveHistory: (Boolean) -> Unit,
    onResult: (String) -> Unit,
    onDeleteHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onPickImage: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showHistory by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var pendingDeleteHistoryId by remember { mutableStateOf<String?>(null) }
    var copiedHistoryId by remember { mutableStateOf<String?>(null) }
    val overlayOpen = showHistory || confirmClearHistory || pendingDeleteHistoryId != null
    LaunchedEffect(showHistory) {
        if (!showHistory) copiedHistoryId = null
    }
    LaunchedEffect(copiedHistoryId) {
        if (copiedHistoryId != null) {
            kotlinx.coroutines.delay(2_000L)
            copiedHistoryId = null
        }
    }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequested by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission && !permissionRequested) {
            permissionRequested = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (hasPermission) {
            CameraPreviewScanner(
                paused = overlayOpen,
                onDecoded = onResult,
                onPickImage = onPickImage,
                onOpenHistory = { showHistory = true },
                onBack = onBack
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_qr_scan),
                    contentDescription = null,
                    tint = Color(0xFF06D0F2),
                    modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Camera permission needed",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "QR Wallet scans QR codes directly inside the app without using any external scanner or Play Services.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(24.dp))
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("Allow camera")
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onPickImage) {
                    Text("Scan from image", color = Color.White)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { showHistory = true }) {
                    Icon(painterResource(R.drawable.ic_schedule), null, Modifier.size(18.dp), tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("Scan history", color = Color.White)
                }
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(onClick = onBack) { Text("Back") }
            }
        }
    }

    if (showHistory) {
        ModalBottomSheet(onDismissRequest = { showHistory = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Scan history",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (scanHistory.isNotEmpty()) {
                        TextButton(onClick = { confirmClearHistory = true }) {
                            Text("Clear all", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Save scan history",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Stored locally on this device only",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = saveScanHistory,
                        onCheckedChange = onToggleSaveHistory
                    )
                }
                if (scanHistory.isEmpty()) {
                    Text(
                        text = "Scanned QR codes will appear here for quick access.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(360.dp)
                    ) {
                        items(scanHistory, key = { it.id }) { entry ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    QrTypeIcon(
                                        type = entry.type,
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${entry.type.label} · ${formatRelativeTime(entry.scannedAt)} · ${entry.raw}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val isCopied = copiedHistoryId == entry.id
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(entry.raw))
                                            copiedHistoryId = entry.id
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        if (isCopied) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = "Copied",
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        } else {
                                            Icon(
                                                painterResource(R.drawable.ic_copy),
                                                contentDescription = "Copy",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            showHistory = false
                                            onResult(entry.raw)
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            painterResource(R.drawable.ic_open_in_new),
                                            contentDescription = "Add QR",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteHistoryId = entry.id },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteHistoryId?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingDeleteHistoryId = null },
            title = { Text("Delete item?") },
            text = { Text("Are you sure you want to delete this item?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteHistoryId = null
                        onDeleteHistory(id)
                    }
                ) {
                    Text("Yes", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteHistoryId = null }) { Text("No") }
            }
        )
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear scan history?") },
            text = { Text("Are you sure you want to delete all scan history items?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearHistory = false
                        onClearHistory()
                    }
                ) {
                    Text("Yes", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) { Text("No") }
            }
        )
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun CameraPreviewScanner(
    paused: Boolean,
    onDecoded: (String) -> Unit,
    onPickImage: () -> Unit,
    onOpenHistory: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val sweep by rememberInfiniteTransition(label = "scan_line").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sweep"
    )

    val controller = remember {
        Camera2QrController(
            context = context,
            onDecoded = { text ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onDecoded(text)
            },
            onFlashAvailable = { hasFlash = it },
            onError = { cameraError = it }
        )
    }

    LaunchedEffect(paused) {
        controller.setPaused(paused)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> controller.resume()
                Lifecycle.Event.ON_PAUSE -> controller.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { controller.triggerRefocus() }
            }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx -> TextureView(ctx).also { tv -> controller.attachTextureView(tv) } }
        )

        // Viewfinder reticle overlay with animated scan sweep
        Canvas(modifier = Modifier.fillMaxSize()) {
            val boxSide = size.minDimension * 0.66f
            val left = (size.width - boxSide) / 2f
            val top = (size.height - boxSide) / 2f
            val right = left + boxSide
            val bottom = top + boxSide
            val corner = 24.dp.toPx()
            val hole = Path().apply {
                addRoundRect(RoundRect(Rect(left, top, right, bottom), CornerRadius(corner, corner)))
            }
            clipPath(hole, clipOp = ClipOp.Difference) {
                drawRect(Color.Black.copy(alpha = 0.54f))
            }

            // Smooth horizontal scan beam inside the viewfinder
            val accent = Color(0xFF06D0F2)
            val lineY = top + corner + (boxSide - corner * 2) * sweep
            drawLine(
                color = accent.copy(alpha = 0.72f),
                start = Offset(left + 16.dp.toPx(), lineY),
                end = Offset(right - 16.dp.toPx(), lineY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )

            val strokeWidth = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round).width
            val seg = 34.dp.toPx()
            drawLine(accent, Offset(left, top + seg), Offset(left, top + corner), strokeWidth, StrokeCap.Round)
            drawLine(accent, Offset(left + corner, top), Offset(left + seg, top), strokeWidth, StrokeCap.Round)
            drawLine(accent, Offset(right - seg, top), Offset(right - corner, top), strokeWidth, StrokeCap.Round)
            drawLine(accent, Offset(right, top + corner), Offset(right, top + seg), strokeWidth, StrokeCap.Round)
            drawLine(accent, Offset(left, bottom - seg), Offset(left, bottom - corner), strokeWidth, StrokeCap.Round)
            drawLine(accent, Offset(left + corner, bottom), Offset(left + seg, bottom), strokeWidth, StrokeCap.Round)
            drawLine(accent, Offset(right - seg, bottom), Offset(right - corner, bottom), strokeWidth, StrokeCap.Round)
            drawLine(accent, Offset(right, bottom - corner), Offset(right, bottom - seg), strokeWidth, StrokeCap.Round)
        }

        // Top controls bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                }
            }
            Text(
                text = "Scan any QR code",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                    IconButton(onClick = onOpenHistory) {
                        Icon(
                            painter = painterResource(R.drawable.ic_schedule),
                            contentDescription = "Scan history",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (hasFlash) {
                    Surface(
                        shape = CircleShape,
                        color = if (torchEnabled) Color(0xFF06D0F2) else Color.Black.copy(alpha = 0.45f)
                    ) {
                        IconButton(
                            onClick = {
                                torchEnabled = !torchEnabled
                                controller.setTorch(torchEnabled)
                            }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_flash),
                                contentDescription = if (torchEnabled) "Turn flash off" else "Turn flash on",
                                tint = if (torchEnabled) Color(0xFF06303B) else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
            color = Color.Black.copy(alpha = 0.56f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = cameraError ?: "Point at any QR · Tap anywhere to refocus",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (cameraError != null) Color(0xFFFFB4AB) else Color.White.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center
                )
                FilledTonalButton(onClick = onPickImage) {
                    Icon(painterResource(R.drawable.ic_image), null, Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Scan from image")
                }
            }
        }
    }
}

private class Camera2QrController(
    private val context: Context,
    private val onDecoded: (String) -> Unit,
    private val onFlashAvailable: (Boolean) -> Unit,
    private val onError: (String) -> Unit
) : TextureView.SurfaceTextureListener {

    private var textureView: TextureView? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var previewRequestBuilder: CaptureRequest.Builder? = null
    private var previewSize: Size = Size(1280, 720)
    private var sensorOrientation: Int = 90
    private var torchOn: Boolean = false
    private var active: Boolean = false

    private var thread: HandlerThread? = null
    private var handler: Handler? = null

    private val delivered = AtomicBoolean(false)
    private val decoding = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)
    private var lastFrameMs = 0L
    private var frameCount = 0

    fun setPaused(isPaused: Boolean) {
        paused.set(isPaused)
    }

    // Reusable buffers eliminate per-frame allocations and GC jitter
    private var rawYBuf = ByteArray(0)
    private var rowTmpBuf = ByteArray(0)
    private var rotatedBuf = ByteArray(0)

    private val reader = QRCodeReader()
    private val hints = mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.CHARACTER_SET to "UTF-8"
    )

    fun attachTextureView(tv: TextureView) {
        textureView = tv
        tv.surfaceTextureListener = this
        if (tv.isAvailable) openCamera()
    }

    fun resume() {
        active = true
        delivered.set(false)
        if (textureView?.isAvailable == true && cameraDevice == null) openCamera()
    }

    fun stop() {
        active = false
        closeCamera()
    }

    fun release() {
        active = false
        closeCamera()
        textureView?.surfaceTextureListener = null
        textureView = null
    }

    fun setTorch(enabled: Boolean) {
        torchOn = enabled
        val builder = previewRequestBuilder ?: return
        val session = captureSession ?: return
        val h = handler ?: return
        runCatching {
            builder.set(
                CaptureRequest.FLASH_MODE,
                if (enabled) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF
            )
            session.setRepeatingRequest(builder.build(), null, h)
        }
    }

    fun triggerRefocus() {
        val builder = previewRequestBuilder ?: return
        val session = captureSession ?: return
        val h = handler ?: return
        runCatching {
            builder.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_CANCEL)
            session.capture(builder.build(), null, h)
            builder.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_START)
            session.capture(builder.build(), null, h)
            builder.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_IDLE)
            session.setRepeatingRequest(builder.build(), null, h)
        }
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        if (active) openCamera()
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        textureView?.let { configureTransform(it, width, height) }
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        closeCamera()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    @SuppressLint("MissingPermission")
    private fun openCamera() {
        if (cameraDevice != null) return
        val mgr = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = mgr.cameraIdList.firstOrNull { id ->
            mgr.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_BACK
        } ?: mgr.cameraIdList.firstOrNull() ?: run {
            onError("No camera found on this device")
            return
        }

        val chars = mgr.getCameraCharacteristics(cameraId)
        sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
        onFlashAvailable(chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true)

        val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        previewSize = chooseBestSize(map?.getOutputSizes(SurfaceTexture::class.java), 1280, 720)
        // Compact ~640x480 YUV feed keeps live ZXing decoding snappy and cool
        val analyzeSize = chooseBestSize(map?.getOutputSizes(ImageFormat.YUV_420_888), 720, 540)

        startThread()
        imageReader = ImageReader.newInstance(analyzeSize.width, analyzeSize.height, ImageFormat.YUV_420_888, 2).apply {
            setOnImageAvailableListener({ ir -> analyzeLatestFrame(ir) }, handler)
        }

        runCatching {
            mgr.openCamera(
                cameraId,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        cameraDevice = camera
                        createSession(camera)
                    }
                    override fun onDisconnected(camera: CameraDevice) {
                        camera.close(); cameraDevice = null
                    }
                    override fun onError(camera: CameraDevice, error: Int) {
                        camera.close(); cameraDevice = null
                        onError("Could not start camera (error $error)")
                    }
                },
                handler
            )
        }.onFailure { onError(it.message ?: "Could not open camera") }
    }

    private fun createSession(camera: CameraDevice) {
        val tv = textureView ?: return
        val st = tv.surfaceTexture ?: return
        st.setDefaultBufferSize(previewSize.width, previewSize.height)
        tv.post { configureTransform(tv, tv.width, tv.height) }

        val previewSurface = Surface(st)
        val irSurface = imageReader?.surface ?: return
        val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
            addTarget(previewSurface)
            addTarget(irSurface)
            set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            if (torchOn) set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH)
        }
        previewRequestBuilder = builder

        runCatching {
            @Suppress("DEPRECATION")
            camera.createCaptureSession(
                listOf(previewSurface, irSurface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice == null) return
                        captureSession = session
                        runCatching { session.setRepeatingRequest(builder.build(), null, handler) }
                    }
                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        onError("Camera preview failed to start")
                    }
                },
                handler
            )
        }.onFailure { onError(it.message ?: "Camera session failed") }
    }

    private fun analyzeLatestFrame(ir: ImageReader) {
        val image = ir.acquireLatestImage() ?: return
        if (paused.get() || delivered.get() || !decoding.compareAndSet(false, true)) {
            image.close()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastFrameMs < 45L) {
            decoding.set(false)
            image.close()
            return
        }
        lastFrameMs = now

        val w: Int
        val h: Int
        try {
            w = image.width
            h = image.height
            val plane = image.planes[0]
            val buf = plane.buffer
            val rowStride = plane.rowStride
            val pixelStride = plane.pixelStride

            val total = w * h
            if (rawYBuf.size != total) rawYBuf = ByteArray(total)
            if (rowTmpBuf.size < rowStride) rowTmpBuf = ByteArray(rowStride)
            if (rotatedBuf.size != total) rotatedBuf = ByteArray(total)

            for (y in 0 until h) {
                val len = minOf(rowStride, buf.remaining())
                if (pixelStride == 1) {
                    buf.get(rawYBuf, y * w, minOf(w, len))
                    if (len > w) buf.position(buf.position() + (len - w))
                } else {
                    buf.get(rowTmpBuf, 0, len)
                    for (x in 0 until w) rawYBuf[y * w + x] = rowTmpBuf[x * pixelStride]
                }
            }
        } finally {
            // Release camera buffer immediately before running ZXing
            image.close()
        }

        try {
            val (rw, rh) = rotateIntoReusable(rawYBuf, rotatedBuf, w, h, sensorOrientation)
            val tick = frameCount++
            val useFullFrame = (tick % 3 == 2)
            val cropLeft: Int
            val cropTop: Int
            val cropW: Int
            val cropH: Int
            if (useFullFrame) {
                cropLeft = 0; cropTop = 0; cropW = rw; cropH = rh
            } else {
                val side = (minOf(rw, rh) * 0.72f).toInt()
                cropLeft = (rw - side) / 2
                cropTop = (rh - side) / 2
                cropW = side
                cropH = side
            }

            val base = PlanarYUVLuminanceSource(rotatedBuf, rw, rh, cropLeft, cropTop, cropW, cropH, false)
            val src = if (tick % 4 == 3) base.invert() else base
            val binary = if (tick % 2 == 0) {
                BinaryBitmap(GlobalHistogramBinarizer(src))
            } else {
                BinaryBitmap(HybridBinarizer(src))
            }

            val decoded = runCatching { reader.decode(binary, hints).text }
                .getOrNull().also { reader.reset() }

            if (!decoded.isNullOrBlank() && delivered.compareAndSet(false, true)) {
                stop()
                textureView?.post { onDecoded(decoded) }
            }
        } finally {
            decoding.set(false)
        }
    }

    private fun rotateIntoReusable(src: ByteArray, dst: ByteArray, w: Int, h: Int, degrees: Int): Pair<Int, Int> {
        return when ((degrees + 360) % 360) {
            90 -> {
                for (y in 0 until h) for (x in 0 until w) dst[x * h + (h - 1 - y)] = src[y * w + x]
                h to w
            }
            180 -> {
                val last = src.size - 1
                for (i in src.indices) dst[last - i] = src[i]
                w to h
            }
            270 -> {
                for (y in 0 until h) for (x in 0 until w) dst[(w - 1 - x) * h + y] = src[y * w + x]
                h to w
            }
            else -> {
                System.arraycopy(src, 0, dst, 0, src.size)
                w to h
            }
        }
    }

    private fun configureTransform(tv: TextureView, viewW: Int, viewH: Int) {
        if (viewW == 0 || viewH == 0) return
        val swapped = sensorOrientation == 90 || sensorOrientation == 270
        val bufW = (if (swapped) previewSize.height else previewSize.width).toFloat()
        val bufH = (if (swapped) previewSize.width else previewSize.height).toFloat()
        val viewRatio = viewW.toFloat() / viewH.toFloat()
        val bufRatio = bufW / bufH
        val scaleX = if (bufRatio > viewRatio) bufRatio / viewRatio else 1f
        val scaleY = if (bufRatio > viewRatio) 1f else viewRatio / bufRatio
        tv.setTransform(Matrix().apply { setScale(scaleX, scaleY, viewW / 2f, viewH / 2f) })
    }

    private fun chooseBestSize(choices: Array<Size>?, targetW: Int, targetH: Int): Size {
        if (choices.isNullOrEmpty()) return Size(targetW, targetH)
        return choices.minByOrNull { abs(it.width * it.height - targetW * targetH) } ?: choices.first()
    }

    private fun startThread() {
        if (thread != null) return
        thread = HandlerThread("QrScannerCam").also { it.start() }
        handler = Handler(thread!!.looper)
    }

    private fun closeCamera() {
        runCatching { captureSession?.close() }; captureSession = null
        runCatching { cameraDevice?.close() }; cameraDevice = null
        runCatching { imageReader?.close() }; imageReader = null
        previewRequestBuilder = null
        runCatching { thread?.quitSafely() }; thread = null; handler = null
    }
}

private fun formatRelativeTime(timestampMs: Long): String {
    val diffMs = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    return when {
        mins < 1L -> "Just now"
        mins < 60L -> "${mins}m ago"
        mins < 1_440L -> "${mins / 60L}h ago"
        else -> "${mins / 1_440L}d ago"
    }
}
