package com.paranormalwriter.feature.review

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.paranormalwriter.core.domain.SessionId
import java.io.File

/**
 * Thin Android adapter that writes the assembled [SessionExport] text + JSON to a
 * shareable cache dir and launches the system share sheet via a [FileProvider]
 * (F-005): `ACTION_SEND_MULTIPLE` carrying the text summary, the JSON, and the
 * Drawing PNGs; `ACTION_SEND` for a text-and-JSON-only bundle (no Captures).
 *
 * EXCLUDED from the JaCoCo gate — it is pure Android framework glue (file I/O,
 * `FileProvider` URI grants, `Intent` chooser) that Robolectric does not credit.
 * All naming/MIME/format DECISIONS live in the gated [ExportArtifacts] /
 * [SessionExporter]. Exercised by the on-device Review UI test asserting a share
 * Intent is launched.
 *
 * @param context the Activity/Application context the chooser is started from.
 * @param authority the `FileProvider` authority declared in the app manifest.
 */
class SessionShareLauncher(
    private val context: Context,
    private val authority: String,
) {

    /**
     * Writes [export] to the share cache and launches the chooser for [session].
     * Returns the launched [Intent] (the chooser) so callers/tests can verify it.
     * Throws if no app can receive the share or storage cannot be written — the
     * failure is surfaced, never silent (F-005).
     */
    fun share(session: SessionId, export: SessionExport): Intent {
        val shareDir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
        val textUri = writeAndExpose(shareDir, ExportArtifacts.textFileName(session), export.summaryText)
        val jsonUri = writeAndExpose(shareDir, ExportArtifacts.jsonFileName(session), export.bundleJson)

        val streams = ArrayList<Uri>().apply {
            add(textUri)
            add(jsonUri)
            export.imageLocations.forEach { add(exposeExisting(File(it))) }
        }

        val sendIntent = if (export.hasImages) {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = ExportArtifacts.shareMime(hasImages = true)
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, streams)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = ExportArtifacts.shareMime(hasImages = false)
                putExtra(Intent.EXTRA_STREAM, textUri)
                putExtra(Intent.EXTRA_TEXT, export.summaryText)
            }
        }
        sendIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

        val chooser = Intent.createChooser(sendIntent, CHOOSER_TITLE).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
        return chooser
    }

    private fun writeAndExpose(dir: File, name: String, content: String): Uri {
        val file = File(dir, name)
        file.writeText(content)
        return exposeExisting(file)
    }

    private fun exposeExisting(file: File): Uri =
        FileProvider.getUriForFile(context, authority, file)

    companion object {
        /** Cache subdirectory holding the share artifacts. */
        const val SHARE_DIR: String = "exports"

        /** Title of the system share chooser. */
        const val CHOOSER_TITLE: String = "Share Session"
    }
}
