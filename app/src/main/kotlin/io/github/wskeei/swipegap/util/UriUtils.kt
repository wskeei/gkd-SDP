package io.github.wskeei.swipegap.util

import android.net.Uri
import io.github.wskeei.swipegap.app

object UriUtils {
    fun uri2Bytes(uri: Uri): ByteArray {
        app.contentResolver.openInputStream(uri)?.use {
            return it.readBytes()
        }
        return ByteArray(0)
    }
}