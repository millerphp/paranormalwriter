package com.paranormalwriter.feature.hardening

/**
 * The runtime state of a single permission as observed by the thin Android
 * adapter (`:app`), independent of the framework APIs that produce it.
 *
 * The adapter derives this from `checkSelfPermission` +
 * `shouldShowRequestPermissionRationale`; ALL the decision logic of what to do
 * about it lives in [PermissionUiPolicy] so it is unit-testable to 100% (DIP).
 */
enum class PermissionStatus {
    /** Already granted — nothing to do. */
    GRANTED,

    /** Not yet requested (or "ask every time"); a plain request will show a dialog. */
    REQUESTABLE,

    /** Denied once; the OS will show our rationale before re-requesting. */
    DENIED_SHOW_RATIONALE,

    /** Permanently denied ("Don't ask again"); only app settings can re-enable it. */
    PERMANENTLY_DENIED,
}

/** The permissions the live Writer Session flow needs (F-001, ADR 007/008). */
enum class AppPermission {
    /** Microphone — feeds the Ambient Audio Signal Input entropy (ADR 008). */
    RECORD_AUDIO,

    /** Notifications — the mandatory foreground-service notification (API 33+). */
    POST_NOTIFICATIONS,
}

/**
 * What the UI should do next for the whole permission set, decided purely from
 * each permission's [PermissionStatus]. Drives a clean end-to-end flow:
 * request → rationale → settings-deep-link on permanent denial.
 */
sealed interface PermissionAction {

    /** All needed permissions are granted; proceed to start the Session. */
    data object Proceed : PermissionAction

    /**
     * Request these permissions directly (first-time / requestable). The adapter
     * launches the system permission dialog for [permissions].
     */
    data class Request(val permissions: List<AppPermission>) : PermissionAction

    /**
     * Show a rationale for [permissions] before re-requesting (the user denied
     * once). [message] explains why the box needs them.
     */
    data class ShowRationale(
        val permissions: List<AppPermission>,
        val message: String,
    ) : PermissionAction

    /**
     * One or more permissions are permanently denied: guide the user to app
     * settings ([message] explains, the adapter fires
     * `ACTION_APPLICATION_DETAILS_SETTINGS`). [blocked] lists the stuck permissions.
     */
    data class OpenSettings(
        val blocked: List<AppPermission>,
        val message: String,
    ) : PermissionAction
}

/**
 * Pure decision logic for the permissions UX (M9): given the current
 * [PermissionStatus] of each [AppPermission] the Session needs, decide the single
 * next [PermissionAction]. Microphone is the only *soft* requirement: without it
 * the box degrades to the sensors-only Signal set (and the uniform entropy
 * fallback when no Signal Inputs are available at all, ADR 002/009) — that degraded
 * state is surfaced to the caller via [degradedWithoutMic].
 *
 * Precedence (most blocking first): any permanently-denied → OpenSettings; else
 * any needing-rationale → ShowRationale; else any requestable → Request; else
 * Proceed. Gated to 100%.
 */
object PermissionUiPolicy {

    /** Rationale shown before re-requesting (named, not a magic string). */
    const val MIC_RATIONALE: String =
        "The microphone lets the box draw entropy from ambient sound while it " +
            "writes. Without it, the box uses only motion, magnetic and light " +
            "sensors (and a uniform random fallback if no sensors are available)."

    const val NOTIFICATIONS_RATIONALE: String =
        "Notifications show the ongoing-session indicator while the box runs in " +
            "the background."

    /** Guidance shown when a permission is permanently denied. */
    const val SETTINGS_GUIDANCE: String =
        "Some permissions are turned off. Open app settings to enable them, then " +
            "return to start a session."

    /** Surfaced degraded-state note when the Session runs without the microphone. */
    const val DEGRADED_WITHOUT_MIC: String =
        "No microphone access — the box draws strokes from the motion, magnetic " +
            "and light sensors only."

    /**
     * Decides the next [PermissionAction] from the [statuses] of each needed
     * permission. An empty map (nothing required on this OS version) → [PermissionAction.Proceed].
     */
    fun decide(statuses: Map<AppPermission, PermissionStatus>): PermissionAction {
        val blocked = statuses.filterValues { it == PermissionStatus.PERMANENTLY_DENIED }.keys.toList()
        if (blocked.isNotEmpty()) {
            return PermissionAction.OpenSettings(blocked, SETTINGS_GUIDANCE)
        }
        val rationale =
            statuses.filterValues { it == PermissionStatus.DENIED_SHOW_RATIONALE }.keys.toList()
        if (rationale.isNotEmpty()) {
            return PermissionAction.ShowRationale(rationale, rationaleFor(rationale))
        }
        val requestable =
            statuses.filterValues { it == PermissionStatus.REQUESTABLE }.keys.toList()
        if (requestable.isNotEmpty()) {
            return PermissionAction.Request(requestable)
        }
        return PermissionAction.Proceed
    }

    /**
     * True when the resolved [statuses] mean the Session will run *without* the
     * microphone (denied/permanently-denied), so the UI must surface the
     * degraded fallback ([DEGRADED_WITHOUT_MIC]). Notifications being off does
     * not degrade the box, only the indicator.
     */
    fun degradedWithoutMic(statuses: Map<AppPermission, PermissionStatus>): Boolean =
        when (statuses[AppPermission.RECORD_AUDIO]) {
            PermissionStatus.DENIED_SHOW_RATIONALE,
            PermissionStatus.PERMANENTLY_DENIED,
            -> true
            else -> false
        }

    /** Builds a combined rationale message for the [permissions] needing one. */
    private fun rationaleFor(permissions: List<AppPermission>): String =
        permissions.joinToString(separator = "\n\n") { permission ->
            when (permission) {
                AppPermission.RECORD_AUDIO -> MIC_RATIONALE
                AppPermission.POST_NOTIFICATIONS -> NOTIFICATIONS_RATIONALE
            }
        }
}
