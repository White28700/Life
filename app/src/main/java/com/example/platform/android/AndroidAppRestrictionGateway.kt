package com.example.platform.android

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.example.domain.platform.AppRestrictionGateway

class AndroidAppRestrictionGateway(
    private val appContext: Context
) : AppRestrictionGateway {

    override fun openSleepFocusSettings(): Boolean {
        val primaryIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            appContext.startActivity(primaryIntent)
            true
        }.getOrElse {
            runCatching {
                val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(fallback)
                true
            }.getOrDefault(false)
        }
    }
}
