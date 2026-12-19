package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

import android.content.Intent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsChannel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.store.createAnyFlow
import io.github.wskeei.swipegap.store.storeFlow
import java.io.File
import java.security.MessageDigest
import kotlin.time.Duration.Companion.days

private var lastCheckTime = 0L

class UpdateStatus(val scope: CoroutineScope) {
    private val checkUpdatingMutex = MutexState()
    val checkUpdatingFlow
        get() = checkUpdatingMutex.state
    private val newVersionFlow = MutableStateFlow<NewVersion?>(null)
    private val downloadStatusFlow = MutableStateFlow<LoadStatus<File>?>(null)
    private var downloadJob: Job? = null

    private val ignoreVersionListFlow by lazy {
        createAnyFlow(
            key = "ignore_version_list",
            default = { emptySet<Int>() },
            scope = scope,
        )
    }
    private var lastManual = false

    val canRecheck get() = System.currentTimeMillis() - lastCheckTime > 1.days.inWholeMilliseconds

    fun checkUpdate(manual: Boolean = false) = scope.launchTry(Dispatchers.IO, silent = !manual) {
        lastManual = manual
        checkUpdatingMutex.whenUnLock {
            lastCheckTime = System.currentTimeMillis()
            if (!NetworkUtils.isAvailable()) {
                error(localizedCoreText(R.string.i18n_core_network_unavailable))
            }
            val beta = storeFlow.value.updateChannel == UpdateChannelOption.Beta.value
            val newVersion = GitHubReleaseUpdateSource.fetchLatest(client, beta)
            if (newVersion == null || !GitHubReleaseUpdateSource.isNewer(newVersion, META.versionCode)) {
                if (manual) toast(localizedCoreText(R.string.i18n_core_no_updates))
                return@launchTry
            }
            if (!manual && ignoreVersionListFlow.value.contains(newVersion.versionCode)) return@launchTry
            newVersionFlow.value = newVersion
        }
    }.let { }

    private fun startDownload(newVersion: NewVersion) {
        if (downloadStatusFlow.value is LoadStatus.Loading) return
        downloadStatusFlow.value = LoadStatus.Loading(0f)
        GitHubReleaseUpdateSource.validateDownloadUrl(newVersion.downloadUrl, newVersion.releaseTag)
        val apkFile = sharedDir.resolve("swipegap-v${newVersion.versionName}.apk").apply {
            if (exists()) {
                delete()
            }
        }
        val partialFile = sharedDir.resolve(".${apkFile.name}.part").apply {
            if (exists()) {
                delete()
            }
        }
        downloadJob = scope.launch(Dispatchers.IO) {
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                var bytesReceived = 0L
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                val channel = client.get(newVersion.downloadUrl) {
                }.also { response ->
                    require(response.status.value in 200..299) {
                        localizedCoreText(R.string.i18n_core_download_request_failed_http, response.status.value)
                    }
                }.bodyAsChannel()
                try {
                    partialFile.outputStream().use { output ->
                        while (!channel.isClosedForRead) {
                            val count = channel.readAvailable(buffer, 0, buffer.size)
                            if (count == -1) break
                            if (count == 0) continue
                            require(bytesReceived + count <= newVersion.fileSize) {
                                localizedCoreText(R.string.i18n_core_download_exceeds_the_size_declared_in_the_manifest)
                            }
                            output.write(buffer, 0, count)
                            digest.update(buffer, 0, count)
                            bytesReceived += count
                            if (downloadStatusFlow.value is LoadStatus.Loading) {
                                downloadStatusFlow.value = LoadStatus.Loading(
                                    (bytesReceived.toDouble() / newVersion.fileSize).toFloat().coerceIn(0f, 1f)
                                )
                            }
                        }
                    }
                } finally {
                    channel.cancel(null)
                }
                require(bytesReceived == newVersion.fileSize) {
                    localizedCoreText(R.string.i18n_core_download_size_mismatch, bytesReceived, newVersion.fileSize)
                }
                val actualSha256 = digest.digest().joinToString("") { byte -> "%02x".format(byte) }
                require(actualSha256.equals(newVersion.sha256, ignoreCase = true)) {
                    localizedCoreText(R.string.i18n_core_download_sha_256_verification_failed)
                }
                check(partialFile.renameTo(apkFile)) {
                    localizedCoreText(R.string.i18n_core_could_not_save_the_download)
                }
                if (downloadStatusFlow.value is LoadStatus.Loading) {
                    downloadStatusFlow.value = LoadStatus.Success(apkFile)
                }
            } catch (e: Exception) {
                if (downloadStatusFlow.value is LoadStatus.Loading) {
                    downloadStatusFlow.value = LoadStatus.Failure(e)
                }
            } finally {
                if (partialFile.exists()) {
                    partialFile.delete()
                }
                downloadJob = null
            }
        }
    }

    @Composable
    fun UpgradeDialog() {
        newVersionFlow.collectAsState().value?.let { newVersionVal ->
            val language = LocalConfiguration.current.locales[0].language
            val text = remember(newVersionVal, language) {
                "v${META.versionName} -> v${newVersionVal.versionName}\n\n${newVersionVal.notesFor(language, META.versionCode)}".trimEnd()
            }
            LiquidGlassAlertDialog(
                title = {
                    Text(text = localizedCoreText(R.string.i18n_core_new_version))
                },
                text = {
                    Text(
                        text = text,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 400.dp)
                            .verticalScroll(rememberScrollState())
                    )
                },
                onDismissRequest = { },
                confirmButton = {
                    TextButton(onClick = {
                        newVersionFlow.value = null
                        startDownload(newVersionVal)
                    }) {
                        Text(text = localizedCoreText(R.string.i18n_core_download_update))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { newVersionFlow.value = null }) {
                        Text(text = localizedCoreText(R.string.i18n_core_cancel))
                    }
                    if (!lastManual) {
                        TextButton(onClick = {
                            newVersionFlow.value = null
                            ignoreVersionListFlow.update {
                                it + newVersionVal.versionCode
                            }
                            toast(localizedCoreText(R.string.i18n_core_version_ignored))
                        }) {
                            Text(text = localizedCoreText(R.string.i18n_core_ignore))
                        }
                    }
                },
            )
        }

        downloadStatusFlow.collectAsState().value?.let { downloadStatusVal ->
            when (downloadStatusVal) {
                is LoadStatus.Loading -> {
                    LiquidGlassAlertDialog(
                        title = { Text(text = localizedCoreText(R.string.i18n_core_downloading)) },
                        text = {
                            LinearProgressIndicator(
                                progress = { downloadStatusVal.progress },
                            )
                        },
                        onDismissRequest = {},
                        confirmButton = {
                            TextButton(onClick = {
                                downloadStatusFlow.value = LoadStatus.Failure(
                                    Exception(localizedCoreText(R.string.i18n_core_stop_download))
                                )
                                downloadJob?.cancel()
                            }) {
                                Text(text = localizedCoreText(R.string.i18n_core_stop_download))
                            }
                        },
                    )
                }

                is LoadStatus.Failure -> {
                    LiquidGlassAlertDialog(
                        title = { Text(text = localizedCoreText(R.string.i18n_core_download_failed)) },
                        text = {
                            Text(text = downloadStatusVal.exception.let {
                                it.message ?: it.toString()
                            })
                        },
                        onDismissRequest = { downloadStatusFlow.value = null },
                        confirmButton = {
                            TextButton(onClick = {
                                downloadStatusFlow.value = null
                            }) {
                                Text(text = localizedCoreText(R.string.i18n_core_close))
                            }
                        },
                    )
                }

                is LoadStatus.Success -> {
                    LiquidGlassAlertDialog(
                        title = { Text(text = localizedCoreText(R.string.i18n_core_download_complete)) },
                        text = {
                            Text(text = localizedCoreText(R.string.i18n_core_ready_to_install_the_new_version))
                        },
                        onDismissRequest = {},
                        dismissButton = {
                            TextButton(onClick = {
                                downloadStatusFlow.value = null
                            }) {
                                Text(text = localizedCoreText(R.string.i18n_core_close))
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = throttle {
                                installApk(downloadStatusVal.result)
                            }) {
                                Text(text = localizedCoreText(R.string.i18n_core_install))
                            }
                        })
                }
            }
        }
    }
}


private fun installApk(file: File) {
    val uri = FileProvider.getUriForFile(
        app,
        "${app.packageName}.provider",
        file
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        setDataAndType(uri, "application/vnd.android.package-archive")
    }
    app.tryStartActivity(intent)
}
