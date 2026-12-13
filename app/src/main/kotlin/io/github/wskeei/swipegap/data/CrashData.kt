package io.github.wskeei.swipegap.data

import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.util.crashFolder
import io.github.wskeei.swipegap.util.crashTempFolder
import io.github.wskeei.swipegap.util.format
import io.github.wskeei.swipegap.util.json

@Serializable
data class CrashData(
    val id: Long,
    val mtime: Long,
    val device: String,
    val androidVersionCode: Int,
    val androidVersionName: String,
    val versionCode: Int,
    val versionName: String,
    val name: String,
    val message: String?,
    val thread: String,
    val stackTrace: String,
) {
    val filename get() = "swipegap-crash-" + mtime.format("yyyyMMdd_HHmmss") + ".json"
    fun save() {
        val text = json.encodeToString(this)
        crashFolder.resolve(filename).writeText(text)
        crashTempFolder.resolve(filename).writeText(text)
    }

}
