package com.paranormalwriter.feature.signals

import android.Manifest
import android.content.Context
import android.hardware.SensorManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.paranormalwriter.core.domain.SignalId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On-device verification of the framework adapters (excluded from the JaCoCo
 * gate). Tolerates devices missing the magnetometer/light sensors and degrades
 * explicitly per ADR 002.
 */
@RunWith(AndroidJUnit4::class)
class SignalsInstrumentedTest {

    @get:Rule
    val permissionRule: GrantPermissionRule =
        GrantPermissionRule.grant(Manifest.permission.RECORD_AUDIO)

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun record_audio_permission_is_granted_so_capture_is_active() {
        val scope = CoroutineScope(SupervisorJob())
        try {
            val capture = AndroidMicrophoneCapture(context, scope)
            assertTrue("RECORD_AUDIO granted → capture active", capture.isActive)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun microphone_capture_yields_at_least_one_frame() = runBlocking {
        val scope = CoroutineScope(SupervisorJob())
        try {
            val capture = AndroidMicrophoneCapture(context, scope)
            val frame = withTimeoutOrNull(CAPTURE_TIMEOUT_MS) {
                capture.audioFrames().first()
            }
            assertNotNull("expected at least one AudioFrame from the mic", frame)
            assertTrue(frame!!.pcm.isNotEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun sensors_emit_at_least_one_reading_when_present() = runBlocking {
        val sensorManager =
            context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val input = AndroidSensorInput(sensorManager)
        if (!input.isAvailable) {
            // No supported sensors on this device — degraded path is valid (ADR 002).
            return@runBlocking
        }
        val reading = withTimeoutOrNull(SENSOR_TIMEOUT_MS) {
            input.readings().first()
        }
        assertNotNull("expected at least one sensor reading", reading)
        assertTrue(reading!!.values.all { it in 0.0..<1.0 })
        assertTrue(reading.keys.all { it in input.provides })
    }

    @Test
    fun ambient_audio_input_fans_out_from_shared_capture() = runBlocking {
        val scope = CoroutineScope(SupervisorJob())
        try {
            val capture = AndroidMicrophoneCapture(context, scope)
            val ambient = AmbientAudioInput(capture, capture.sampleRateHz)
            assertTrue(ambient.isAvailable)
            val signals = withTimeoutOrNull(CAPTURE_TIMEOUT_MS) {
                ambient.readings().first()
            }
            assertNotNull("expected ambient feature reading", signals)
            assertTrue(signals!!.containsKey(SignalId.AUDIO_RMS))
            assertTrue(signals.containsKey(SignalId.AUDIO_SPECTRAL_CENTROID))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun provider_aggregates_available_inputs() = runBlocking {
        val scope = CoroutineScope(SupervisorJob())
        try {
            val sensorManager =
                context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val sensorInput = AndroidSensorInput(sensorManager)
            val capture = AndroidMicrophoneCapture(context, scope)
            val ambient = AmbientAudioInput(capture, capture.sampleRateHz)
            val provider = DefaultSignalSnapshotProvider(listOf(sensorInput, ambient))
            provider.start(scope)
            assertTrue("at least the mic should be a live signal", provider.hasLiveSignals)
            // Let the merged stream populate the latest map.
            withTimeoutOrNull(CAPTURE_TIMEOUT_MS) {
                merge(sensorInput.readings(), ambient.readings()).first()
            }
            val snapshot = provider.currentSnapshot()
            assertTrue(snapshot.signals.values.all { it in 0.0..<1.0 })
        } finally {
            scope.cancel()
        }
    }

    companion object {
        private const val CAPTURE_TIMEOUT_MS = 5_000L
        private const val SENSOR_TIMEOUT_MS = 5_000L
    }
}
