package io.github.d3x4.qrwallet.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.github.d3x4.qrwallet.MainActivity
import io.github.d3x4.qrwallet.R

object ScannerWidgetKeys {
    const val EXTRA_OPEN_SCANNER = "extra_open_scanner"
}

/**
 * Instant one-tap home-screen widget that launches the built-in QR scanner directly.
 * Adapts cleanly across 1x1 icon tile, 2x1 wide pill, and larger square sizes.
 */
class QrScannerWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val size = LocalSize.current
            val minDim = min(size.width, size.height)
            val isWide = size.width >= 120.dp && size.width >= size.height * 1.35f
            val showLabel = size.height >= 92.dp
            val widePlate = (size.height - 14.dp).coerceIn(40.dp, 56.dp)
            val squarePlate = if (showLabel) {
                (minDim - 38.dp).coerceIn(50.dp, 72.dp)
            } else {
                (minDim - 12.dp).coerceIn(44.dp, 68.dp)
            }
            val scanIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                data = Uri.parse("qrwallet://scanner")
                putExtra(ScannerWidgetKeys.EXTRA_OPEN_SCANNER, true)
            }

            GlanceTheme {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .cornerRadius(22.dp)
                        .background(ColorProvider(Color(0xFF000000)))
                        .clickable(actionStartActivity(scanIntent))
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isWide) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .size(widePlate)
                                    .cornerRadius(14.dp)
                                    .background(ColorProvider(Color(0xFFFFC107))),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    provider = ImageProvider(R.drawable.ic_qr_scan),
                                    contentDescription = "Scan QR",
                                    colorFilter = ColorFilter.tint(ColorProvider(Color(0xFF1F1400))),
                                    modifier = GlanceModifier.size(widePlate * 0.64f)
                                )
                            }
                            Spacer(GlanceModifier.width(10.dp))
                            Column(horizontalAlignment = Alignment.Start) {
                                Text(
                                    text = "Scan QR",
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(Color.White),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "Tap to scan",
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(Color(0xFFB5C0C6)),
                                        fontSize = 10.sp
                                    )
                                )
                            }
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .size(squarePlate)
                                    .cornerRadius(16.dp)
                                    .background(ColorProvider(Color(0xFFFFC107))),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    provider = ImageProvider(R.drawable.ic_qr_scan),
                                    contentDescription = "Scan QR",
                                    colorFilter = ColorFilter.tint(ColorProvider(Color(0xFF1F1400))),
                                    modifier = GlanceModifier.size(squarePlate * 0.68f)
                                )
                            }
                            if (showLabel) {
                                Spacer(GlanceModifier.height(6.dp))
                                Text(
                                    text = "Scan QR",
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(Color.White),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class QrScannerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QrScannerWidget()
}
