package com.paranormalwriter.di

import android.content.res.AssetManager

/**
 * Thin asset adapter (ADR 010/015/016): reads the bundled Acknowledgement notice
 * texts so the pure [com.paranormalwriter.feature.hardening.AcknowledgementsFormatter]
 * can assemble the Acknowledgements screen content.
 *
 * The Writer ships no third-party data — its Stroke Bank is generated in-repo by
 * `:tools:strokebank-gen` (ADR 010/015) — so the notices credited here are the
 * Stroke Bank generation notice and the shared suite design notice. Both are
 * optional: a missing/unreadable asset degrades to an empty string, which the
 * formatter surfaces explicitly (no silent failure, CLAUDE.md).
 *
 * Framework glue only (asset I/O) — the formatting DECISIONS live in the gated
 * formatter.
 */
object AcknowledgementAssets {

    /** Path of the optional bundled Stroke Bank generation notice (ADR 010/015). */
    const val STROKE_BANK_NOTICE_PATH: String = "acknowledgements/STROKE_BANK_NOTICE.txt"

    /** Path of the optional bundled suite design notice (ADR 016). */
    const val SUITE_NOTICE_PATH: String = "acknowledgements/SUITE_NOTICE.txt"

    /** Reads the Stroke Bank notice text, or an empty string if it cannot be read. */
    fun readStrokeBankNotice(assets: AssetManager): String = read(assets, STROKE_BANK_NOTICE_PATH)

    /** Reads the suite design notice text, or an empty string if it cannot be read. */
    fun readSuiteNotice(assets: AssetManager): String = read(assets, SUITE_NOTICE_PATH)

    private fun read(assets: AssetManager, path: String): String =
        runCatching { assets.open(path).use { it.readBytes().toString(Charsets.UTF_8) } }
            .getOrDefault("")
}
