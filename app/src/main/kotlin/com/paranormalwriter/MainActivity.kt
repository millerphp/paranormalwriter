package com.paranormalwriter

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.paranormalwriter.core.domain.CanvasRenderer
import com.paranormalwriter.core.domain.Capture
import com.paranormalwriter.core.domain.CaptureStore
import com.paranormalwriter.core.domain.Drawing
import com.paranormalwriter.core.domain.FrameBuffer
import com.paranormalwriter.core.domain.Mark
import com.paranormalwriter.core.domain.Session
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SessionStore
import com.paranormalwriter.core.domain.StrokeLogStore
import com.paranormalwriter.di.AppContainer
import com.paranormalwriter.di.PermissionStatuses
import com.paranormalwriter.feature.capture.toImageBitmap
import com.paranormalwriter.feature.hardening.AppPermission
import com.paranormalwriter.feature.hardening.FailureMessages
import com.paranormalwriter.feature.hardening.PermissionAction
import com.paranormalwriter.feature.hardening.PermissionUiPolicy
import com.paranormalwriter.feature.review.GalleryItem
import com.paranormalwriter.feature.review.ImageAvailability
import com.paranormalwriter.feature.review.MarkManager
import com.paranormalwriter.feature.review.ReviewModel
import com.paranormalwriter.feature.review.ReviewStateAssembler
import com.paranormalwriter.feature.review.SessionExporter
import com.paranormalwriter.feature.review.SessionShareLauncher
import com.paranormalwriter.feature.review.StrokeReplay
import com.paranormalwriter.feature.review.TimeBaseFormat
import com.paranormalwriter.feature.session.SessionServiceController
import com.paranormalwriter.ui.components.ActiveBanner
import com.paranormalwriter.ui.components.Eyebrow
import com.paranormalwriter.ui.components.PillBackButton
import com.paranormalwriter.ui.components.PrimaryOrbButton
import com.paranormalwriter.ui.components.ScreenTitle
import com.paranormalwriter.ui.components.SectionCard
import com.paranormalwriter.ui.components.SuiteBackground
import com.paranormalwriter.ui.theme.ParanormalWriterTheme
import com.paranormalwriter.ui.theme.SuiteColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Single-Activity host for the live Writer pipeline (M-final). Drives the
 * foreground `SessionService` via the [SessionServiceController] and observes the
 * pure [com.paranormalwriter.feature.session.SessionCoordinator] state; renders the
 * live Drawing, the past-Session list, and the Review screen. The runtime
 * permission flow is decided by the gated [PermissionUiPolicy] (M9) over the
 * statuses read by the thin [PermissionStatuses] adapter.
 */
class MainActivity : ComponentActivity() {

    private lateinit var container: AppContainer
    private lateinit var serviceController: SessionServiceController

    /** Re-derived after each permission result so the UI surfaces the latest decision. */
    private var onPermissionResult: () -> Unit = {}

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            // Remember each requested permission so a later denial reads as permanent.
            PermissionStatuses.required().forEach { PermissionStatuses.markRequested(this, it) }
            onPermissionResult()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        container = (application as ParanormalWriterApp).container
        serviceController = container.sessionServiceController
        setContent {
            ParanormalWriterTheme {
                var reviewing by remember { mutableStateOf<SessionId?>(null) }
                val target = reviewing
                if (target == null) {
                    HomeScreen(
                        title = container.appName,
                        bankSize = container.strokeBank.size,
                        coordinator = container.sessionCoordinator,
                        sessionStore = container.sessionStore,
                        strokeLogStore = container.strokeLogStore,
                        renderer = container.canvasRenderer,
                        onStart = ::requestThenStart,
                        onStop = serviceController::stop,
                        onReview = { reviewing = it },
                    )
                } else {
                    ReviewScreen(
                        title = container.appName,
                        sessionId = target,
                        assembler = container.reviewStateAssembler,
                        strokeLogStore = container.strokeLogStore,
                        captureStore = container.captureStore,
                        sessionStore = container.sessionStore,
                        renderer = container.canvasRenderer,
                        markManager = container.markManager,
                        exporter = container.sessionExporter,
                        shareLauncher = container.sessionShareLauncher,
                        onBack = { reviewing = null },
                    )
                }
            }
        }
    }

    /**
     * Decides the next permission step from the current statuses (gated
     * [PermissionUiPolicy]) and acts on it: proceed → start; request/rationale →
     * launch the system dialog; permanently denied → open app settings. The box
     * degrades gracefully (sensors-only) if the mic is denied — start proceeds.
     */
    private fun requestThenStart() {
        when (val action = PermissionUiPolicy.decide(PermissionStatuses.current(this))) {
            PermissionAction.Proceed -> serviceController.start()
            is PermissionAction.Request -> launchRequest(action.permissions)
            is PermissionAction.ShowRationale -> launchRequest(action.permissions)
            is PermissionAction.OpenSettings -> openAppSettings()
        }
    }

    private fun launchRequest(permissions: List<AppPermission>) {
        // After the result, decide again: if the mic ends up denied the box still
        // starts (degraded, sensors-only); only a permanent denial diverts to settings.
        onPermissionResult = {
            when (PermissionUiPolicy.decide(PermissionStatuses.current(this))) {
                is PermissionAction.OpenSettings -> openAppSettings()
                else -> serviceController.start()
            }
        }
        permissionLauncher.launch(permissions.map { PermissionStatuses.manifestName(it) }.toTypedArray())
    }

    private fun openAppSettings() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            },
        )
    }
}

/** Eyebrow shown above the suite title on the home screen. */
private const val HOME_EYEBROW = "SPIRIT WRITER"

/** Poll interval for refreshing the live in-progress Drawing view (no magic number). */
private const val LIVE_REFRESH_MS = 400L

/**
 * The live Session screen: Start/Stop the foreground Session, watch the latest
 * rendered Drawing grow, and browse past Sessions. The live view re-renders the
 * in-progress Drawing's persisted strokes via the [renderer]; all Session logic
 * lives behind the coordinator + the foreground service (DIP / ADR 007).
 */
@Composable
fun HomeScreen(
    title: String,
    bankSize: Int,
    coordinator: com.paranormalwriter.feature.session.SessionCoordinator,
    sessionStore: SessionStore,
    strokeLogStore: StrokeLogStore,
    renderer: CanvasRenderer,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onReview: (SessionId) -> Unit,
) {
    val running by coordinator.isRunning.collectAsState()
    val state by coordinator.state.collectAsState()
    val lastCapture by coordinator.lastCapture.collectAsState()

    var sessions by remember { mutableStateOf<List<Session>>(emptyList()) }
    var liveImage by remember { mutableStateOf<ImageBitmap?>(null) }

    // Reload the persisted Session list whenever a Session stops (M6): a newly
    // finalized Session appears, and the list survives app restarts.
    LaunchedEffect(running) {
        if (!running) sessions = sessionStore.list()
    }

    // While running, re-render the in-progress Drawing from its persisted strokes.
    LaunchedEffect(running) {
        while (running) {
            val active = sessionStore.list().firstOrNull { it.isActive }
            if (active != null) {
                val strokes = strokeLogStore.strokesOf(active.id, state.drawingIndex)
                if (strokes.isNotEmpty()) {
                    val fb = FrameBuffer(renderer.canvasSize)
                    renderer.render(Drawing(state.drawingIndex, strokes), fb)
                    liveImage = fb.toImageBitmap()
                }
            }
            delay(LIVE_REFRESH_MS)
        }
        if (!running) liveImage = null
    }

    SuiteBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(72.dp),
            )

            Eyebrow(HOME_EYEBROW)
            // The title contains the exact "Paranormal Writer" string the
            // instrumented test asserts on.
            ScreenTitle(title)
            Text(
                text = "%,d strokes available".format(bankSize),
                style = MaterialTheme.typography.labelMedium,
                color = SuiteColors.TextMuted,
            )

            if (running) {
                ActiveBanner(
                    title = "Live Session",
                    meta = "${state.capturesSaved} drawings · ${state.strokeCount} strokes",
                )
            }

            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (running) {
                    PrimaryOrbButton(label = "Stop Session", running = true, onClick = onStop)
                } else {
                    PrimaryOrbButton(label = "Start Session", running = false, onClick = onStart)
                }
            }

            SectionCard(label = "Live drawing") {
                val image = liveImage
                if (running && image != null) {
                    Image(
                        bitmap = image,
                        contentDescription = "Live drawing",
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .border(1.dp, SuiteColors.CardBorder, MaterialTheme.shapes.large),
                    )
                    Text(
                        text = "Drawing #${state.drawingIndex + 1} · ${state.strokeCount} strokes · " +
                            "activity ${"%.2f".format(state.activity.value)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SuiteColors.TextMuted,
                    )
                } else {
                    Text(
                        text = if (running) "Listening — the box is writing." else "Idle.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SuiteColors.TextMuted,
                    )
                }
                // Surface a Capture write failure explicitly (M9, no silent failure).
                lastCapture?.let { result ->
                    FailureMessages.forCapture(result)?.let { notice ->
                        FailureLine(notice.message, notice.action)
                    }
                }
            }

            SectionCard(label = "Past Sessions (${sessions.size})") {
                SessionList(sessions, onReview)
            }
        }
    }
}

private val SESSION_DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())

/** Persisted Sessions for Review browsing: date, duration, drawing count (M6/F-005). */
@Composable
private fun SessionList(sessions: List<Session>, onReview: (SessionId) -> Unit) {
    if (sessions.isEmpty()) {
        Text(
            text = "No past sessions yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = SuiteColors.TextFaint,
        )
        return
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        sessions.forEach { session ->
            Text(
                text = sessionSummary(session),
                style = MaterialTheme.typography.bodyLarge,
                color = SuiteColors.Text,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onReview(session.id) }
                    .padding(vertical = 8.dp),
            )
        }
    }
}

private fun sessionSummary(session: Session): String {
    val date = SESSION_DATE_FORMAT.format(session.startedAt)
    val durationText = session.endedAt?.let { end ->
        "${Duration.between(session.startedAt, end).seconds}s"
    } ?: "in progress"
    return "$date · $durationText · ${session.drawingCount} drawings"
}

/** A surfaced failure line (message + optional remediation action), M9. */
@Composable
private fun FailureLine(message: String, action: String?) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = message, style = MaterialTheme.typography.bodyMedium, color = SuiteColors.Danger)
        if (action != null) {
            Text(text = action, style = MaterialTheme.typography.labelMedium, color = SuiteColors.TextMuted)
        }
    }
}

/** Mint primary action button styled to the suite. */
@Composable
private fun SuitePrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SuiteColors.Mint,
            contentColor = SuiteColors.OnMint,
        ),
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

/** Translucent secondary action button styled to the suite. */
@Composable
private fun SuiteSecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, SuiteColors.Mint.copy(alpha = 0.3f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SuiteColors.Surface,
            contentColor = SuiteColors.Text,
        ),
    ) { Text(text) }
}

/**
 * Review screen (F-005): a gallery of the Session's Drawings (Captures) — each
 * shown from its saved PNG, falling back to a Stroke-Log re-render when the file
 * is missing/corrupt (the gated [ReviewStateAssembler] decides which); a
 * stroke-by-stroke replay scrubber for the selected Drawing; create/list/delete
 * Marks; and an Export/Share button. All decision logic lives in the gated
 * `:feature:review` classes; this composable only renders + wires.
 */
@Composable
fun ReviewScreen(
    title: String,
    sessionId: SessionId,
    assembler: ReviewStateAssembler,
    strokeLogStore: StrokeLogStore,
    captureStore: CaptureStore,
    sessionStore: SessionStore,
    renderer: CanvasRenderer,
    markManager: MarkManager,
    exporter: SessionExporter,
    shareLauncher: SessionShareLauncher,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var model by remember { mutableStateOf<ReviewModel?>(null) }
    var marks by remember { mutableStateOf<List<Mark>>(emptyList()) }
    var selectedDrawingIndex by remember { mutableStateOf<Int?>(null) }
    var scrub by remember { mutableFloatStateOf(1f) }
    var replayImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var replayStrokeCount by remember { mutableStateOf(0) }

    LaunchedEffect(sessionId) {
        val assembled = assembler.assemble(sessionId)
        model = assembled
        marks = assembled.marks.map { it.mark }
        assembled.gallery.firstOrNull()?.let { selectedDrawingIndex = it.capture.drawingIndex }
    }

    // Re-render the selected Drawing up to the scrub position (stroke-by-stroke
    // replay, F-005). Always re-renders from the Stroke Log so it works whether
    // or not the saved PNG is present.
    LaunchedEffect(selectedDrawingIndex, scrub) {
        val index = selectedDrawingIndex ?: return@LaunchedEffect
        val drawing = StrokeReplay.drawingAt(strokeLogStore.strokeLogOf(sessionId), index)
            ?: return@LaunchedEffect
        val total = drawing.strokes.size
        val count = (scrub * total).toInt().coerceIn(0, total)
        val sliced = StrokeReplay.strokesUpTo(drawing, count)
        val fb = FrameBuffer(renderer.canvasSize)
        renderer.render(sliced, fb)
        replayImage = fb.toImageBitmap()
        replayStrokeCount = count
    }

    val current = model
    SuiteBackground(detail = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PillBackButton(label = "Back", onClick = onBack)
            Eyebrow(title)
            ScreenTitle("Review")

            if (current == null) {
                Text("Loading…", color = SuiteColors.TextMuted)
                return@Column
            }
            if (!current.found) {
                Text("Session not found.", color = SuiteColors.TextMuted)
                return@Column
            }

            SectionCard(label = "Drawings (${current.gallery.size})") {
                if (current.isEmpty) {
                    Text(
                        "No drawings were captured in this session.",
                        color = SuiteColors.TextMuted,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                } else {
                    Gallery(
                        items = current.gallery,
                        strokeLogStore = strokeLogStore,
                        captureStore = captureStore,
                        renderer = renderer,
                        sessionId = sessionId,
                        selected = selectedDrawingIndex,
                        onSelect = { selectedDrawingIndex = it; scrub = 1f },
                    )
                }
            }

            if (selectedDrawingIndex != null && replayImage != null) {
                SectionCard(label = "Replay — drawing #${selectedDrawingIndex!! + 1}") {
                    Image(
                        bitmap = replayImage!!,
                        contentDescription = "Replay",
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .border(1.dp, SuiteColors.CardBorder, MaterialTheme.shapes.large),
                    )
                    Text(
                        text = "$replayStrokeCount strokes shown",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SuiteColors.TextMuted,
                    )
                    Slider(value = scrub, onValueChange = { scrub = it }, valueRange = 0f..1f)
                }
            }

            SectionCard(label = "Marks (${marks.size})") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SuitePrimaryButton(text = "Add Mark", onClick = {
                        scope.launch {
                            // Mark the start of the selected Drawing, else the origin.
                            val offset = current.gallery
                                .firstOrNull { it.capture.drawingIndex == selectedDrawingIndex }
                                ?.capture?.startOffset ?: kotlin.time.Duration.ZERO
                            markManager.createMark(sessionId, offset)
                            marks = markManager.marks(sessionId)
                        }
                    })
                    SuiteSecondaryButton(text = "Export / Share", onClick = {
                        scope.launch {
                            val export = exporter.assemble(
                                session = current.session!!,
                                captureLog = captureStore.captureLogOf(sessionId),
                                strokeLog = strokeLogStore.strokeLogOf(sessionId),
                                marks = marks,
                            )
                            shareLauncher.share(sessionId, export)
                        }
                    })
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    marks.forEach { mark ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = TimeBaseFormat.format(mark.offset) +
                                    (mark.note?.let { " — $it" } ?: ""),
                                style = MaterialTheme.typography.bodyLarge,
                                color = SuiteColors.Text,
                                modifier = Modifier.weight(1f),
                            )
                            SuiteSecondaryButton(text = "Delete", onClick = {
                                scope.launch {
                                    markManager.deleteMark(sessionId, mark.id)
                                    marks = markManager.marks(sessionId)
                                }
                            })
                        }
                    }
                }
            }
        }
    }
}

/** Horizontal gallery of the Session's Drawings; tap to select for replay (F-005). */
@Composable
private fun Gallery(
    items: List<GalleryItem>,
    strokeLogStore: StrokeLogStore,
    captureStore: CaptureStore,
    renderer: CanvasRenderer,
    sessionId: SessionId,
    selected: Int?,
    onSelect: (Int) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items) { item ->
            GalleryThumb(
                item = item,
                strokeLogStore = strokeLogStore,
                renderer = renderer,
                sessionId = sessionId,
                selected = item.capture.drawingIndex == selected,
                onSelect = { onSelect(item.capture.drawingIndex) },
            )
        }
    }
}

/**
 * One gallery thumbnail. Shows the saved PNG when AVAILABLE; otherwise re-renders
 * the Drawing from its Stroke Log segment (F-005 missing/corrupt fallback). The
 * availability decision was made by the gated assembler; the per-case notice is
 * surfaced via the gated [FailureMessages] (M9).
 */
@Composable
private fun GalleryThumb(
    item: GalleryItem,
    strokeLogStore: StrokeLogStore,
    renderer: CanvasRenderer,
    sessionId: SessionId,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    var thumb by remember(item.capture.id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(item.capture.id) {
        thumb = if (item.availability == ImageAvailability.AVAILABLE) {
            decodeImage(item.capture)
        } else {
            // Re-render from the Stroke Log when the saved image is unusable.
            StrokeReplay.drawingAt(strokeLogStore.strokeLogOf(sessionId), item.capture.drawingIndex)
                ?.let { drawing ->
                    val fb = FrameBuffer(renderer.canvasSize)
                    renderer.render(drawing, fb)
                    fb.toImageBitmap()
                }
        }
    }
    Column(
        modifier = Modifier
            .size(160.dp)
            .clickable(onClick = onSelect),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val border = if (selected) SuiteColors.Mint else SuiteColors.CardBorder
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .border(BorderStroke(if (selected) 2.dp else 1.dp, border), MaterialTheme.shapes.medium)
                .background(SuiteColors.SurfaceFaint, MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            val image = thumb
            if (image != null) {
                Image(bitmap = image, contentDescription = "Drawing ${item.capture.drawingIndex}")
            } else {
                Text("…", color = SuiteColors.TextFaint)
            }
        }
        FailureMessages.forImageAvailability(item.availability)?.let {
            Text(
                text = "re-rendered",
                style = MaterialTheme.typography.labelMedium,
                color = SuiteColors.TextFaint,
            )
        }
    }
}

/** Decodes a Capture's saved PNG to a Compose [ImageBitmap], or null on failure. */
private fun decodeImage(capture: Capture): ImageBitmap? {
    val bmp = android.graphics.BitmapFactory.decodeFile(capture.imageLocation) ?: return null
    return bmp.asImageBitmap()
}
