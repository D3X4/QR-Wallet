package io.github.d3x4.qrwallet

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import io.github.d3x4.qrwallet.ui.QrWalletApp
import io.github.d3x4.qrwallet.ui.QrWalletViewModel
import io.github.d3x4.qrwallet.ui.theme.QrWalletTheme
import io.github.d3x4.qrwallet.update.UpdateChecker
import io.github.d3x4.qrwallet.widget.QrWidgetKeys
import io.github.d3x4.qrwallet.widget.ScannerWidgetKeys

class MainActivity : ComponentActivity() {

    private val viewModel: QrWalletViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLink(intent)

        setContent {
            val state by viewModel.uiState.collectAsState()
            QrWalletTheme(mode = state.appTheme) {
                QrWalletApp(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(UpdateChecker.EXTRA_OPEN_UPDATE, false)) {
            intent.removeExtra(UpdateChecker.EXTRA_OPEN_UPDATE)
            viewModel.checkForUpdates(manual = true, openDialogIfAvailable = true)
            return
        }
        if (intent.getBooleanExtra(ScannerWidgetKeys.EXTRA_OPEN_SCANNER, false)) {
            intent.removeExtra(ScannerWidgetKeys.EXTRA_OPEN_SCANNER)
            viewModel.openScanner()
            return
        }
        val qrId = intent.getStringExtra(QrWidgetKeys.EXTRA_QR_ID) ?: return
        val amount = intent.getStringExtra(QrWidgetKeys.EXTRA_AMOUNT)
        viewModel.openQrById(qrId, amount)
        intent.removeExtra(QrWidgetKeys.EXTRA_QR_ID)
        intent.removeExtra(QrWidgetKeys.EXTRA_AMOUNT)
    }
}
