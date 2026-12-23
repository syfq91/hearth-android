package com.hearth.android.core.model

import java.io.File

/**
 * `file:///` URI for a local file that Media3 and Coil accept regardless of
 * the path length. [File.toURI] emits a single slash for some paths.
 */
fun File.toFileUriString(): String {
    val raw = toURI().toString()
    return if (raw.startsWith("file:///")) raw else raw.replaceFirst("file:/", "file:///")
}
