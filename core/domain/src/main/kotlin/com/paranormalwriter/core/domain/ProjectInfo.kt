package com.paranormalwriter.core.domain

/**
 * Build-time project metadata shared across modules.
 *
 * Placeholder for milestone M0 — proves the pure `:core:domain` module compiles
 * and is exercised by tests at 100% coverage. The real domain data models and
 * contracts (see `/spec/interfaces/data-models.md`) land from M1 onward.
 */
object ProjectInfo {
    /** The canonical application name (GLOSSARY-aligned product name). */
    const val APP_NAME: String = "Paranormal Writer"

    /** The human-facing application name. */
    fun appName(): String = APP_NAME
}
