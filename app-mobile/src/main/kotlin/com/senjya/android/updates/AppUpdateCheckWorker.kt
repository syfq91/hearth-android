package com.senjya.android.updates

import android.content.Context
import androidx.work.WorkerParameters
import com.senjya.android.core.api.AppUpdateVariant
import com.senjya.android.core.api.BaseAppUpdateCheckWorker
import com.senjya.android.core.api.setAppUpdateCheckEnabled

class AppUpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : BaseAppUpdateCheckWorker(appContext, params) {
    override val variant: AppUpdateVariant = AppUpdateVariant.MOBILE

    companion object {
        private const val WORK_NAME = "senjya_daily_update_check"

        fun setEnabled(
            context: Context,
            enabled: Boolean,
        ) = setAppUpdateCheckEnabled(context, enabled, AppUpdateCheckWorker::class.java, WORK_NAME)
    }
}
