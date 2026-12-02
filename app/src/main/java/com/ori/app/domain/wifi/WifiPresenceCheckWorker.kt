package com.ori.app.domain.wifi

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ori.app.OriApplication

class WifiPresenceCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? OriApplication ?: return Result.success()
        app.container.wifiPresenceManager.evaluateCurrentPresence(
            source = ReturnTriggerSource.BACKGROUND_WORKER
        )
        return Result.success()
    }
}
