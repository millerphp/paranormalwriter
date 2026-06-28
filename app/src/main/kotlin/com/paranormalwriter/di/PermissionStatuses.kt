package com.paranormalwriter.di

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.paranormalwriter.feature.hardening.AppPermission
import com.paranormalwriter.feature.hardening.PermissionStatus

/**
 * Thin Android adapter (M9) that reads the current [PermissionStatus] of each
 * [AppPermission] the live Session needs, so the gated
 * [com.paranormalwriter.feature.hardening.PermissionUiPolicy] can decide the UI.
 *
 * Framework glue only: `checkSelfPermission` +
 * `shouldShowRequestPermissionRationale` mapped to the pure status enum. The
 * permanent-denial case (denied with no rationale flag, after a first request)
 * is tracked via [markRequested] so a never-requested permission reads as
 * REQUESTABLE rather than PERMANENTLY_DENIED.
 */
object PermissionStatuses {

    /** Android manifest permission string for an [AppPermission]. */
    fun manifestName(permission: AppPermission): String = when (permission) {
        AppPermission.RECORD_AUDIO -> Manifest.permission.RECORD_AUDIO
        AppPermission.POST_NOTIFICATIONS -> Manifest.permission.POST_NOTIFICATIONS
    }

    /** The permissions required on this OS version (POST_NOTIFICATIONS only on 33+). */
    fun required(): List<AppPermission> = buildList {
        add(AppPermission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(AppPermission.POST_NOTIFICATIONS)
        }
    }

    /** Records that [permission] has been requested at least once (for denial disambiguation). */
    fun markRequested(context: Context, permission: AppPermission) {
        prefs(context).edit().putBoolean(key(permission), true).apply()
    }

    private fun wasRequested(context: Context, permission: AppPermission): Boolean =
        prefs(context).getBoolean(key(permission), false)

    /** The current [PermissionStatus] of every required permission. */
    fun current(activity: Activity): Map<AppPermission, PermissionStatus> =
        required().associateWith { statusOf(activity, it) }

    private fun statusOf(activity: Activity, permission: AppPermission): PermissionStatus {
        val name = manifestName(permission)
        val granted = ContextCompat.checkSelfPermission(activity, name) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) return PermissionStatus.GRANTED
        if (ActivityCompat.shouldShowRequestPermissionRationale(activity, name)) {
            return PermissionStatus.DENIED_SHOW_RATIONALE
        }
        // No rationale + already requested once → permanently denied; else first-time.
        return if (wasRequested(activity, permission)) {
            PermissionStatus.PERMANENTLY_DENIED
        } else {
            PermissionStatus.REQUESTABLE
        }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun key(permission: AppPermission): String = KEY_PREFIX + permission.name

    private const val PREFS = "pw_permissions"
    private const val KEY_PREFIX = "requested_"
}
