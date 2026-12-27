package io.github.d3x4.qrwallet.update

import android.app.job.JobParameters
import android.app.job.JobService
import io.github.d3x4.qrwallet.data.UpdateFrequency
import io.github.d3x4.qrwallet.data.WalletRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Lightweight background update checker driven by Android's built-in JobScheduler. */
class UpdateJobService : JobService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        scope.launch {
            try {
                val repo = WalletRepository(applicationContext)
                val state = repo.getState()
                if (state.updateFrequency == UpdateFrequency.MANUAL) return@launch

                val now = System.currentTimeMillis()
                if (!state.updateFrequency.isDue(state.lastUpdateCheckAt, now)) return@launch

                val result = UpdateChecker.checkLatest()
                repo.updateState { it.copy(lastUpdateCheckAt = now) }

                if (result is UpdateChecker.CheckResult.UpdateAvailable) {
                    val release = result.release
                    if (release.version != state.lastNotifiedVersion) {
                        UpdateChecker.showUpdateNotification(applicationContext, release)
                        repo.updateState { it.copy(lastNotifiedVersion = release.version) }
                    }
                }
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        scope.cancel()
        return true
    }
}
