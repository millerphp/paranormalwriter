package com.paranormalwriter.data.persistence

/**
 * Pure codec for persisting a `Map<Enum, Double>` — a Selected Stroke's placement /
 * readings or a Capture's readings (ADR 003) — as a single text column:
 * `KEY=value;KEY=value`. Lossless round-trip; gated to 100%. An empty map encodes
 * to the empty string.
 */
object MapCodec {

    fun <K : Enum<K>> encode(map: Map<K, Double>): String =
        map.entries.joinToString(";") { "${it.key.name}=${it.value}" }

    fun <K : Enum<K>> decode(encoded: String, keyOf: (String) -> K): Map<K, Double> {
        if (encoded.isEmpty()) return emptyMap()
        return encoded.split(";").associate { entry ->
            val separator = entry.indexOf('=')
            val key = keyOf(entry.substring(0, separator))
            val value = entry.substring(separator + 1).toDouble()
            key to value
        }
    }
}
