package com.paranormalwriter.feature.session

import android.content.Context

/**
 * Supplies a [SessionCoordinator] and the live-loop [kotlinx.coroutines.CoroutineScope]
 * to the [SessionService] (DIP). The composition root implements this so the
 * service holds no concrete dependencies of its own — keeping all wiring in
 * `:app` (ADR 013) and the service a thin Android lifecycle adapter (ADR 007).
 *
 * The host [android.app.Application] must implement this interface; the service
 * casts `application` to it.
 */
interface SessionServiceHost {

    /** The single coordinator that drives the live Session loop. */
    val sessionCoordinator: SessionCoordinator

    /** The scope the coordinator's loop runs on (process- or session-scoped). */
    val sessionScope: kotlinx.coroutines.CoroutineScope
}

/**
 * THIN UI-facing controller for the foreground [SessionService] (ADR 007).
 * EXCLUDED from the JaCoCo gate — it only dispatches start/stop Intents to the
 * Android framework. Start/stop only (no pause/resume, F-001); start uses
 * `startForegroundService` so the OS lets the service promote itself.
 */
class SessionServiceController(private val context: Context) {

    /** Starts (or no-ops if already running) the live Session as a foreground service. */
    fun start() {
        context.startForegroundService(SessionService.startIntent(context))
    }

    /** Stops the live Session and tears the foreground service down. */
    fun stop() {
        context.startService(SessionService.stopIntent(context))
    }
}
