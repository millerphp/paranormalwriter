package com.paranormalwriter.tools.strokebank

import com.paranormalwriter.core.domain.StrokeBankCodec
import java.io.File

/**
 * Build-time entry point (ADR 015): enumerate the abstract stroke families and
 * write the packed Stroke Bank asset to the path given as the first argument.
 * Excluded from the coverage gate (file I/O); the enumeration is gated in tests.
 */
fun main(args: Array<String>) {
    require(args.isNotEmpty()) { "usage: strokebank-gen <output-path>" }
    val primitives = StrokeFamilies.enumerate()
    val bytes = StrokeBankCodec.encode(primitives, StrokeFamilies.MAX_POINTS)
    val out = File(args[0])
    out.parentFile?.mkdirs()
    out.writeBytes(bytes)
    println("Wrote ${primitives.size} stroke primitives (${bytes.size} bytes) to ${out.path}")
}
