package com.paranormalwriter.core.domain

/** Identifies an environmental Signal (GLOSSARY: Signal; ADR 016). */
enum class SignalId {
    ACCELEROMETER_MAGNITUDE,
    MAGNETOMETER_MAGNITUDE, // EMF proxy
    LIGHT,
    AUDIO_RMS,
    AUDIO_SPECTRAL_CENTROID,
}
