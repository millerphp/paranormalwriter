package com.paranormalwriter.feature.session

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On-device verification of the foreground [SessionService] + live Writer loop
 * (ADR 007, F-001). Excluded from the JaCoCo gate. Starts the service as
 * foreground, waits for the coordinator to accumulate at least one Selected Stroke
 * via the deterministic test wiring ([SessionTestApp]), then stops it cleanly. It
 * does NOT assert true screen-off survival (not reliably testable in
 * instrumentation), only that the service runs the live loop and stops cleanly.
 */
@RunWith(AndroidJUnit4::class)
class SessionServiceInstrumentedTest {

    @get:Rule
    val permissionRule: GrantPermissionRule =
        GrantPermissionRule.grant(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.POST_NOTIFICATIONS,
        )

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val host: SessionServiceHost
        get() = ApplicationProvider.getApplicationContext<Application>() as SessionServiceHost

    @Test
    fun service_starts_runs_the_loop_and_stops() = runBlocking {
        context.startForegroundService(SessionService.startIntent(context))
        try {
            val coordinator = host.sessionCoordinator
            val ran = withTimeoutOrNull(START_TIMEOUT_MS) {
                while (!coordinator.isRunning.value) delay(POLL_MS)
                true
            }
            assertTrue("expected the foreground service to start the live loop", ran == true)

            val sawStroke = withTimeoutOrNull(STROKE_TIMEOUT_MS) {
                while (coordinator.state.value.strokeCount == 0 &&
                    coordinator.state.value.capturesSaved == 0
                ) {
                    delay(POLL_MS)
                }
                true
            }
            assertTrue("expected at least one Selected Stroke", sawStroke == true)
        } finally {
            context.startService(SessionService.stopIntent(context))
            val stopped = withTimeoutOrNull(STOP_TIMEOUT_MS) {
                while (host.sessionCoordinator.isRunning.value) delay(POLL_MS)
                true
            }
            assertTrue("expected the service to stop the live loop", stopped == true)
        }
    }

    companion object {
        private const val START_TIMEOUT_MS = 5_000L
        private const val STROKE_TIMEOUT_MS = 10_000L
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val POLL_MS = 50L
    }
}
