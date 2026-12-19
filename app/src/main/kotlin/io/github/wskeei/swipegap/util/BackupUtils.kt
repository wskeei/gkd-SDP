package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.data.AppConfig
import io.github.wskeei.swipegap.data.CategoryConfig
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.data.SubsItem
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.a11yScopeAppListFlow
import io.github.wskeei.swipegap.store.actionCountFlow
import io.github.wskeei.swipegap.store.blockA11yAppListFlow
import io.github.wskeei.swipegap.store.blockMatchAppListFlow
import io.github.wskeei.swipegap.store.storeFlow
import java.io.File

@Serializable
private data class DbData(
    val subsItems: List<SubsItem>?,
    val subsConfigs: List<SubsConfig>?,
    val categoryConfigs: List<CategoryConfig>?,
    val appConfigs: List<AppConfig>?,
)

object BackupUtils {
    private val backupStoreFlowList
        get() = listOf(
            storeFlow,
            actionCountFlow,
            blockMatchAppListFlow,
            blockA11yAppListFlow,
            a11yScopeAppListFlow,
        )

    suspend fun exportBackUpData(): File {
        val tempDir = createGkdTempDir()
        tempDir.resolve("store").run {
            mkdir()
            backupStoreFlowList.forEach { storeFlow ->
                resolve(storeFlow.filename).writeText(storeFlow.encodeSelf())
            }
        }
        tempDir.resolve("db.json").writeText(
            json.encodeToString(
                DbData(
                    subsItems = DbSet.subsItemDao.queryAll(),
                    subsConfigs = DbSet.subsConfigDao.queryAll(),
                    categoryConfigs = DbSet.categoryConfigDao.queryAll(),
                    appConfigs = DbSet.appConfigDao.queryAll(),
                )
            )
        )
        tempDir.resolve("subscription").run {
            mkdir()
            subsMapFlow.value.values.forEach { subs ->
                resolve("${subs.id}.json").writeText(json.encodeToString(subs))
            }
        }
        val file = sharedDir.resolve("swipegap-backup-${System.currentTimeMillis()}.zip")
        ZipUtils.zipFiles(tempDir.listFiles()!!.filterNotNull(), file)
        tempDir.deleteRecursively()
        return file
    }

    suspend fun importBackUpData(uri: Uri) {
        toast(localizedCoreText(R.string.i18n_core_importing_backup))
        val tempDir = createGkdTempDir()
        val zipFile = tempDir.resolve("file.zip").apply {
            writeBytes(UriUtils.uri2Bytes(uri))
        }
        val unzipDir = tempDir.resolve("unzip")
        try {
            ZipUtils.unzipFile(zipFile, unzipDir)
            zipFile.delete()
        } catch (e: Exception) {
            LogUtils.d("importBackUpData.unzipFile", e)
            toast(localizedCoreText(R.string.i18n_core_could_not_extract_the_backup_the_file_is_not_valid))
            tempDir.deleteRecursively()
            return
        }
        backupStoreFlowList.forEach { storeFlow ->
            val file = unzipDir.resolve("store/${storeFlow.filename}")
            if (file.exists() && file.isFile) {
                try {
                    storeFlow.updateByDecode(file.readText())
                } catch (e: Exception) {
                    LogUtils.d("importBackUpData.updateByDecode", storeFlow.filename, e)
                }
            }
        }
        val dbFile = unzipDir.resolve("db.json")
        if (dbFile.exists() && dbFile.isFile) {
            val dbData = withContext(Dispatchers.Default) {
                json.decodeFromString<DbData>(dbFile.readText())
            }
            if (!dbData.subsItems.isNullOrEmpty()) {
                DbSet.subsItemDao.insertOrIgnore(*dbData.subsItems.toTypedArray())
            }
            if (!dbData.subsConfigs.isNullOrEmpty()) {
                DbSet.subsConfigDao.insertOrIgnore(*dbData.subsConfigs.toTypedArray())
            }
            if (!dbData.categoryConfigs.isNullOrEmpty()) {
                DbSet.categoryConfigDao.insertOrIgnore(*dbData.categoryConfigs.toTypedArray())
            }
            if (!dbData.appConfigs.isNullOrEmpty()) {
                DbSet.appConfigDao.insertOrIgnore(*dbData.appConfigs.toTypedArray())
            }
        }
        val subsDir = unzipDir.resolve("subscription")
        if (subsDir.exists() && subsDir.isDirectory) {
            (subsDir.listFiles {
                it.isFile && it.name.endsWith(".json")
            } ?: emptyArray()).filterNotNull().forEach { file ->
                try {
                    val subs = withContext(Dispatchers.Default) {
                        json.decodeFromString<RawSubscription>(file.readText())
                    }
                    updateSubscription(subs)
                } catch (e: Exception) {
                    LogUtils.d("importBackUpData.saveSubs", file.name, e)
                }
            }
        }
        toast(localizedCoreText(R.string.i18n_core_import_complete))
        tempDir.deleteRecursively()
        delay(1000)
        checkSubsUpdate(false)
    }
}