package com.paranormalwriter.di

import android.content.Context
import android.hardware.SensorManager
import com.paranormalwriter.core.composition.DefaultCanvasRenderer
import com.paranormalwriter.core.domain.CanvasRenderer
import com.paranormalwriter.core.domain.CaptureStore
import com.paranormalwriter.core.domain.CaptureWriter
import com.paranormalwriter.core.domain.DrawingPreset
import com.paranormalwriter.core.domain.EntropySource
import com.paranormalwriter.core.domain.MicrophoneCapture
import com.paranormalwriter.core.domain.ProjectInfo
import com.paranormalwriter.core.domain.SessionStore
import com.paranormalwriter.core.domain.SignalInput
import com.paranormalwriter.core.domain.SignalSnapshotProvider
import com.paranormalwriter.core.domain.StrokeBank
import com.paranormalwriter.core.domain.StrokeLogStore
import com.paranormalwriter.core.selection.SecureRandomEntropySource
import com.paranormalwriter.data.persistence.RoomStores
import com.paranormalwriter.data.presets.DefaultDrawingPreset
import com.paranormalwriter.data.strokebank.AssetStrokeBank
import com.paranormalwriter.feature.capture.AndroidCaptureWriter
import com.paranormalwriter.feature.hardening.Acknowledgements
import com.paranormalwriter.feature.hardening.AcknowledgementsFormatter
import com.paranormalwriter.feature.review.ImageProbe
import com.paranormalwriter.feature.review.MarkManager
import com.paranormalwriter.feature.review.ReviewStateAssembler
import com.paranormalwriter.feature.review.SessionExporter
import com.paranormalwriter.feature.review.SessionShareLauncher
import com.paranormalwriter.feature.session.SessionCoordinator
import com.paranormalwriter.feature.session.SessionRecovery
import com.paranormalwriter.feature.session.SessionServiceController
import com.paranormalwriter.feature.signals.AmbientAudioInput
import com.paranormalwriter.feature.signals.AndroidMicrophoneCapture
import com.paranormalwriter.feature.signals.AndroidSensorInput
import com.paranormalwriter.feature.signals.DefaultSignalSnapshotProvider
import kotlinx.coroutines.CoroutineScope
import java.io.File
import java.time.Instant

/**
 * Composition root (ADR 013 — manual dependency injection).
 *
 * Constructs the full object graph and injects concrete implementations of the
 * `/spec/interfaces` contracts. This is the single place allowed to reference
 * concrete implementations; everything else depends on `:core:domain`
 * abstractions (DIP).
 *
 * The graph wires the whole live pipeline (PLAN.md): the live [SignalSnapshotProvider]
 * (sensors + shared mic capture, ADR 008), the Room-backed stores (ADR 014), the
 * [CaptureWriter] (renders + encodes a completed Drawing to a PNG, F-004), the
 * [SessionCoordinator] hosted by the foreground `SessionService` (ADR 007), the
 * Review assembly + Marks + export/share (F-005), and the M9 hardening content.
 *
 * @param context any context; the application context is used throughout.
 * @param scope the app-/session-scoped scope the shared mic capture + live loop run on.
 */
class AppContainer(
    context: Context,
    scope: CoroutineScope,
) {

    private val appContext: Context = context.applicationContext

    /** Title shown on the home screen. */
    val appName: String = ProjectInfo.appName()

    /** The bundled, indexed Stroke Bank loaded from assets (ADR 010/015). */
    val strokeBank: StrokeBank = AssetStrokeBank.load(appContext.assets)

    /** The single read-only Default Drawing Preset (ADR 006). */
    val preset: DrawingPreset = DefaultDrawingPreset

    /** Pure Canvas Renderer over the bank + preset (ADR 005). */
    val canvasRenderer: CanvasRenderer = DefaultCanvasRenderer(strokeBank, preset)

    /** Production entropy source for dither/jitter/fallback (ADR 002/009). */
    val entropy: EntropySource = SecureRandomEntropySource()

    /** The single shared microphone capture, fanned to the Ambient Audio input (ADR 008). */
    val microphoneCapture: MicrophoneCapture =
        AndroidMicrophoneCapture(appContext, scope)

    /** The device-sensor Signal Input (accelerometer/magnetometer/light). */
    private val sensorInput: SignalInput = AndroidSensorInput(
        appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager,
    )

    /** The Ambient Audio Signal Input consuming the shared capture (ADR 008). */
    private val ambientAudioInput: SignalInput = AmbientAudioInput(
        capture = microphoneCapture,
        sampleRateHz = AndroidMicrophoneCapture.DEFAULT_SAMPLE_RATE_HZ,
    )

    /** Aggregates the live Signal Inputs into the current Snapshot + Activity Level (ADR 002/004). */
    val signalSnapshotProvider: DefaultSignalSnapshotProvider =
        DefaultSignalSnapshotProvider(listOf(sensorInput, ambientAudioInput))

    /** The Room-backed persistence (ADR 014); exposes only the domain contracts. */
    private val roomStores: RoomStores = RoomStores(appContext)

    /** Persists Session metadata + Marks (ADR 003 / ADR 014). */
    val sessionStore: SessionStore = roomStores.sessionStore

    /** Persists the live Stroke Log (ADR 003 / ADR 014). */
    val strokeLogStore: StrokeLogStore = roomStores.strokeLogStore

    /** Persists completed Captures (ADR 003 / ADR 014). */
    val captureStore: CaptureStore = roomStores.captureStore

    /** The directory Capture PNGs live in, under the app's private files dir (ADR 014). */
    private val capturesDir: File = File(appContext.filesDir, CAPTURES_DIR)

    /**
     * Renders + encodes a completed Drawing to a lossless PNG under [capturesDir]
     * (F-004 / ADR 008). The image files live in the app's private files dir; only
     * the locator is persisted (ADR 014).
     */
    val captureWriter: CaptureWriter = AndroidCaptureWriter(
        baseDir = capturesDir,
        renderer = canvasRenderer,
    )

    /**
     * Coordinates one live Session loop (F-001/F-002/F-004, ADR 002/004/007/008):
     * paces stroke generation, samples the live Snapshot/Activity, pulls Selected
     * Strokes, logs them, completes Drawings on an Activity Lull, writes Captures,
     * and finalizes the Session on stop. Hosted by the foreground `SessionService`;
     * its state is exposed for the live canvas view.
     */
    val sessionCoordinator: SessionCoordinator = SessionCoordinator(
        snapshotProvider = signalSnapshotProvider,
        preset = preset,
        bank = strokeBank,
        entropy = entropy,
        captureWriter = captureWriter,
        sessionStore = sessionStore,
        strokeLogStore = strokeLogStore,
        captureStore = captureStore,
        now = { Instant.now() },
    )

    /** THIN UI-facing controller that dispatches start/stop Intents to the service (ADR 007). */
    val sessionServiceController: SessionServiceController =
        SessionServiceController(appContext)

    /**
     * F-001 crash/OS-kill recovery: finalizes any Session left un-ended by a
     * previous killed process at its last activity. Run once at startup off the
     * main thread (see [recoverSessions]).
     */
    private val sessionRecovery: SessionRecovery = SessionRecovery(
        sessionStore = sessionStore,
        strokeLogStore = strokeLogStore,
        captureStore = captureStore,
    )

    /**
     * Locates/validates a Capture's saved PNG (F-005). A thin framework adapter
     * behind the [ImageProbe] contract; the Review *state* decision is the pure
     * [reviewStateAssembler].
     */
    val imageProbe: ImageProbe = FileImageProbe()

    /** Review-time Mark create/list/delete logic (F-005), pure over [sessionStore]. */
    val markManager: MarkManager = MarkManager(sessionStore)

    /** Assembles the immutable Review model incl. missing/corrupt-image state (F-005). */
    val reviewStateAssembler: ReviewStateAssembler =
        ReviewStateAssembler(sessionStore, captureStore, imageProbe)

    /** Deterministic export assembly: human-readable text + JSON + image locators (F-005). */
    val sessionExporter: SessionExporter = SessionExporter()

    /** The FileProvider authority declared in the app manifest (no magic string). */
    private val fileProviderAuthority: String = appContext.packageName + FILE_PROVIDER_SUFFIX

    /** Writes the export bundle and launches the FileProvider share sheet (F-005). */
    val sessionShareLauncher: SessionShareLauncher =
        SessionShareLauncher(appContext, fileProviderAuthority)

    /**
     * The Acknowledgements screen content (ADR 010/015/016 release obligations).
     * The Writer ships no third-party data (its Stroke Bank is generated in-repo),
     * so the credited sources are the procedurally-generated Stroke Bank and the
     * shared suite design; the optional notice texts are read from bundled assets
     * by the thin [AcknowledgementAssets] adapter (degrading to an explicit
     * "unavailable" body in the gated formatter).
     */
    val acknowledgements: Acknowledgements =
        AcknowledgementsFormatter.assemble(
            strokeBankNoticeText = AcknowledgementAssets.readStrokeBankNotice(appContext.assets),
            suiteNoticeText = AcknowledgementAssets.readSuiteNotice(appContext.assets),
        )

    /** Begins collecting signals on [scope]; called once the screen is ready. */
    fun startSignals(scope: CoroutineScope) {
        signalSnapshotProvider.start(scope)
    }

    /**
     * Finalizes any orphaned (un-ended) Session at its last activity (F-001).
     * Called once at startup, off the main thread.
     */
    suspend fun recoverSessions(): List<String> = sessionRecovery.recover()

    companion object {
        /** Private files subdirectory holding Capture PNGs (ADR 014). */
        const val CAPTURES_DIR: String = "captures"

        /** Suffix appended to the package name for the export FileProvider authority. */
        const val FILE_PROVIDER_SUFFIX: String = ".fileprovider"
    }
}
