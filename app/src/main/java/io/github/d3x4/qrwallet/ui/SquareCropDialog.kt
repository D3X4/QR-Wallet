package io.github.d3x4.qrwallet.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.d3x4.qrwallet.qr.NormalizedCrop
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Lightweight in-house square crop dialog (draggable & resizable via corner handle).
 * Shared by both R5 ("My image" custom icon) and R6 (static Image QR).
 */
@Composable
fun SquareCropDialog(
    bitmap: Bitmap,
    title: String = "Crop square",
    onConfirm: (NormalizedCrop) -> Unit,
    onDismiss: () -> Unit
) {
    val imgRatio = remember(bitmap) { bitmap.width.toFloat() / bitmap.height.toFloat() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Drag inside to move · Drag bottom-right dot to resize",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(imgRatio.coerceIn(0.6f, 1.8f))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    val density = LocalDensity.current
                    val containerW = with(density) { maxWidth.toPx() }
                    val containerH = with(density) { maxHeight.toPx() }
                    val fitScale = min(containerW / bitmap.width, containerH / bitmap.height)
                    val dispW = bitmap.width * fitScale
                    val dispH = bitmap.height * fitScale
                    val dispLeft = (containerW - dispW) / 2f
                    val dispTop = (containerH - dispH) / 2f
                    val minSide = min(dispW, dispH) * 0.2f
                    val maxSide = min(dispW, dispH)

                    var cropSide by remember(dispW, dispH) { mutableFloatStateOf(maxSide * 0.8f) }
                    var cropX by remember(dispW, dispH) {
                        mutableFloatStateOf(dispLeft + (dispW - maxSide * 0.8f) / 2f)
                    }
                    var cropY by remember(dispW, dispH) {
                        mutableFloatStateOf(dispTop + (dispH - maxSide * 0.8f) / 2f)
                    }
                    var resizing by remember { mutableStateOf(false) }

                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(dispW, dispH) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        val handleX = cropX + cropSide
                                        val handleY = cropY + cropSide
                                        resizing = hypot(start.x - handleX, start.y - handleY) < 64f
                                    },
                                    onDrag = { change, drag ->
                                        change.consume()
                                        if (resizing) {
                                            val delta = max(drag.x, drag.y)
                                            val limitRight = (dispLeft + dispW) - cropX
                                            val limitBottom = (dispTop + dispH) - cropY
                                            val allowedMax = min(maxSide, min(limitRight, limitBottom))
                                            cropSide = (cropSide + delta).coerceIn(minSide, allowedMax)
                                        } else {
                                            cropX = (cropX + drag.x)
                                                .coerceIn(dispLeft, dispLeft + dispW - cropSide)
                                            cropY = (cropY + drag.y)
                                                .coerceIn(dispTop, dispTop + dispH - cropSide)
                                        }
                                    }
                                )
                            }
                    ) {
                        val scrim = Color.Black.copy(alpha = 0.52f)
                        // Dim regions outside the square crop rectangle
                        drawRect(scrim, Offset(0f, 0f), Size(size.width, cropY))
                        drawRect(scrim, Offset(0f, cropY + cropSide), Size(size.width, size.height - (cropY + cropSide)))
                        drawRect(scrim, Offset(0f, cropY), Size(cropX, cropSide))
                        drawRect(scrim, Offset(cropX + cropSide, cropY), Size(size.width - (cropX + cropSide), cropSide))

                        drawRect(
                            color = Color.White,
                            topLeft = Offset(cropX, cropY),
                            size = Size(cropSide, cropSide),
                            style = Stroke(width = 3f)
                        )
                        // Bottom-right resize handle
                        drawCircle(
                            color = Color(0xFF07D0F5),
                            radius = 16f,
                            center = Offset(cropX + cropSide, cropY + cropSide)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 16f,
                            center = Offset(cropX + cropSide, cropY + cropSide),
                            style = Stroke(width = 3f)
                        )
                    }

                    // Compute normalized square crop relative to source bitmap width
                    val normLeft = ((cropX - dispLeft) / dispW).coerceIn(0f, 1f)
                    val normTop = ((cropY - dispTop) / dispH).coerceIn(0f, 1f)
                    val normSize = (cropSide / min(dispW, dispH)).coerceIn(0.05f, 1f)
                    // Scale normSize relative to bitmap width (ImageStore uses square min(w,h) clamp)
                    val sideInBitmapPx = normSize * min(bitmap.width, bitmap.height)
                    val normWidthFrac = (sideInBitmapPx / bitmap.width).coerceIn(0.05f, 1f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(shape = RoundedCornerShape(24.dp), color = Color.Black.copy(alpha = 0.6f)) {
                            Row(modifier = Modifier.padding(horizontal = 4.dp)) {
                                TextButton(onClick = onDismiss) {
                                    Text("Cancel", color = Color.White)
                                }
                                Button(
                                    onClick = {
                                        onConfirm(NormalizedCrop(normLeft, normTop, normWidthFrac))
                                    }
                                ) {
                                    Text("Use crop")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
