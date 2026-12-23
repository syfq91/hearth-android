package com.hearth.android.core.model

import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Reads this stream into memory up to [maxBytes]. Returns null when the
 * stream contains more than [maxBytes], so server-supplied payloads cannot
 * force an unbounded allocation.
 */
fun InputStream.readBytesBounded(maxBytes: Long): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    var total = 0L
    while (true) {
        val read = read(buffer)
        if (read == -1) break
        total += read
        if (total > maxBytes) return null
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}
