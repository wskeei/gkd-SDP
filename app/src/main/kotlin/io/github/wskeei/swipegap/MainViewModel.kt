package io.github.wskeei.swipegap

import io.github.wskeei.swipegap.util.localizedCoreText

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.webkit.URLUtil
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.wskeei.swipegap.a11y.useA11yServiceEnabledFlow
import io.github.wskeei.swipegap.a11y.useEnabledA11yServicesFlow
import io.github.wskeei.swipegap.data.CrashData
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.SubsItem
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.permission.AuthReason
import io.github.wskeei.swipegap.permission.shizukuGrantedState
import io.github.wskeei.swipegap.service.A11yService
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.shizuku.uiAutomationFlow
import io.github.wskeei.swipegap.shizuku.updateBinderMutex
import io.github.wskeei.swipegap.store.createTextFlow
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.AdvancedPageRoute
import io.github.wskeei.swipegap.ui.AppOpsAllowRoute
import io.github.wskeei.swipegap.ui.CrashReportRoute
import io.github.wskeei.swipegap.ui.SnapshotPageRoute
import io.github.wskeei.swipegap.ui.component.AlertDialogOptions
import io.github.wskeei.swipegap.ui.component.InputSubsLinkOption
import io.github.wskeei.swipegap.ui.component.RuleGroupState
import io.github.wskeei.swipegap.ui.home.AppListRoute
import io.github.wskeei.swipegap.ui.home.BottomNavItem
import io.github.wskeei.swipegap.ui.home.HomeRoute
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.util.AutomatorModeOption
import io.github.wskeei.swipegap.util.BackupUtils
import io.github.wskeei.swipegap.util.DefaultSimpleLifeImpl
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.OnSimpleLife
import io.github.wskeei.swipegap.util.ThrottleTimer
import io.github.wskeei.swipegap.util.UpdateStatus
import io.github.wskeei.swipegap.util.appIconMapFlow
import io.github.wskeei.swipegap.util.clearCache
import io.github.wskeei.swipegap.util.client
import io.github.wskeei.swipegap.util.crashFolder
import io.github.wskeei.swipegap.util.crashTempFolder
import io.github.wskeei.swipegap.util.findOption
import io.github.wskeei.swipegap.util.json
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.openUri
import io.github.wskeei.swipegap.util.openWeChatScaner
import io.github.wskeei.swipegap.util.runMainPost
import io.github.wskeei.swipegap.util.stopCoroutine
import io.github.wskeei.swipegap.util.subsFolder
import io.github.wskeei.swipegap.util.subsItemsFlow
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateSubsMutex
import io.github.wskeei.swipegap.util.updateSubscription
import li.songe.loc.Loc
import rikka.shizuku.Shizuku
import java.nio.file.Files
import kotlin.reflect.jvm.jvmName
import kotlin.time.Duration.Companion.days

class MainViewModel : BaseViewModel(), OnSimpleLife by DefaultSimpleLifeImpl() {
    companion object {
        private var _instance: MainViewModel? = null
        val instance get() = _instance!!
        private var tempTermsAccepted = false
    }

    init {
        LogUtils.d("MainViewModel:init")
        _instance = this
        addCloseable {
            LogUtils.d("MainViewModel:close")
            if (_instance == this) { // 可能同时存在 2 个 MainViewModel 实例
                _instance = null
            }
        }
    }

    override val scope get() = viewModelScope

    val backStack: NavBackStack<NavKey> = NavBackStack(HomeRoute)
    val topRoute get() = backStack.last()

    private val backThrottleTimer = ThrottleTimer()

    fun popPage(@Loc loc: String = "") = runMainPost {
        if (backThrottleTimer.expired() && backStack.size > 1) {
            val old = backStack.last()
            backStack.removeAt(backStack.lastIndex)
            LogUtils.d("popPage", "$old -> ${backStack.last()}", loc = loc)
        }
    }

    fun navigatePage(
        navKey: NavKey,
        replaced: Boolean = false,
        @Loc loc: String = "",
    ) = runMainPost {
        if (navKey != backStack.last()) {
            val old = backStack.last()
            if (replaced) {
                backStack[backStack.lastIndex] = navKey
            } else {
                backStack.add(navKey)
            }
            LogUtils.d("navigatePage", "$old -> ${backStack.last()}", loc = loc)
        }
    }

    val dialogFlow = MutableStateFlow<AlertDialogOptions?>(null)
    val authReasonFlow = MutableStateFlow<AuthReason?>(null)

    val updateStatus = if (META.updateEnabled) UpdateStatus(viewModelScope) else null

    val shizukuErrorFlow = MutableStateFlow<Throwable?>(null)

    val inputSubsLinkOption = InputSubsLinkOption()

    val sheetSubsIdFlow = MutableStateFlow<Long?>(null)

    val appOrderListFlow = DbSet.actionLogDao.queryLatestUniqueAppIds().stateInit(emptyList())
    val appVisitOrderMapFlow = DbSet.appVisitLogDao.query().map {
        it.mapIndexed { i, appId -> appId to i }.toMap()
    }.debounce(500).stateInit(emptyMap())

    fun addOrModifySubs(
        url: String,
        oldItem: SubsItem? = null,
    ) = viewModelScope.launchTry(Dispatchers.IO) {
        if (updateSubsMutex.mutex.isLocked) return@launchTry
        updateSubsMutex.withStateLock {
            val subItems = subsItemsFlow.value
            val text = try {
                client.get(url).bodyAsText()
            } catch (e: Exception) {
                e.printStackTrace()
                LogUtils.d(e)
                toast(localizedCoreText(R.string.i18n_core_could_not_download_the_subscription_file_n, e.message).trimEnd())
                return@launchTry
            }
            val newSubsRaw = try {
                RawSubscription.parse(text)
            } catch (e: Exception) {
                e.printStackTrace()
                LogUtils.d(e)
                toast(localizedCoreText(R.string.i18n_core_could_not_read_the_subscription_file_n, e.message).trimEnd())
                return@launchTry
            }
            if (oldItem == null) {
                if (subItems.any { it.id == newSubsRaw.id }) {
                    toast(localizedCoreText(R.string.i18n_core_subscription_already_exists))
                    return@launchTry
                }
            } else {
                if (oldItem.id != newSubsRaw.id) {
                    toast(localizedCoreText(R.string.i18n_core_subscription_id_does_not_match))
                    return@launchTry
                }
            }
            if (newSubsRaw.id < 0) {
                toast(localizedCoreText(R.string.i18n_core_invalid_subscription_id_nnegative_ids_are_reserved_for_internal, newSubsRaw.id))
                return@launchTry
            }
            val newItem = oldItem?.copy(updateUrl = url) ?: SubsItem(
                id = newSubsRaw.id,
                updateUrl = url,
                order = if (subItems.isEmpty()) 1 else (subItems.maxBy { it.order }.order + 1)
            )
            updateSubscription(newSubsRaw)
            if (oldItem == null) {
                DbSet.subsItemDao.insert(newItem)
                toast(localizedCoreText(R.string.i18n_core_subscription_added))
            } else {
                DbSet.subsItemDao.update(newItem)
                toast(localizedCoreText(R.string.i18n_core_subscription_updated))
            }
        }
    }

    val ruleGroupState = RuleGroupState(this)

    val textFlow = MutableStateFlow<String?>(null)
    fun openUrl(url: String) {
        if (URLUtil.isNetworkUrl(url)) {
            textFlow.value = url
        } else {
            openUri(url)
        }
    }

    val tabFlow = MutableStateFlow(BottomNavItem.Control.key)
    val resetPageScrollEvent = MutableSharedFlow<BottomNavItem>()
    private var lastClickTabTime = 0L
    fun handleClickTab(navItem: BottomNavItem) {
        val t = System.currentTimeMillis()
        // double click
        if (navItem.key == tabFlow.value && t - lastClickTabTime < 500) {
            viewModelScope.launch { resetPageScrollEvent.emit(navItem) }
        }
        tabFlow.value = navItem.key
        lastClickTabTime = t
    }

    /** Resolve both historical subscription and self-control links to the same home destination. */
    fun openPauseTab() = runMainPost {
        tabFlow.value = BottomNavItem.SubsManage.key
        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    fun handleGkdUri(uri: Uri) {
        val notFoundToast = { toast(localizedCoreText(R.string.i18n_core_unknown_uri_n, uri)) }
        when (uri.host) {
            "page" -> when (uri.path) {
                "" -> {
                    val tab = uri.getQueryParameter("tab")?.toIntOrNull()
                    when {
                        tab == BottomNavItem.SubsManage.key -> openPauseTab()
                        tab == BottomNavItem.LEGACY_APP_LIST_KEY -> {
                            tabFlow.value = BottomNavItem.Settings.key
                            navigatePage(AppListRoute)
                        }

                        tab != null && BottomNavItem.allSubObjects.any { it.key == tab } -> {
                            tabFlow.value = tab
                        }
                    }
                }

                "/1" -> navigatePage(AdvancedPageRoute)
                "/2" -> navigatePage(SnapshotPageRoute)
                "/3" -> navigatePage(AppOpsAllowRoute)
                "/4" -> openPauseTab()
                else -> notFoundToast()
            }

            "invoke" -> when (uri.path) {
                "/1" -> openWeChatScaner()
                else -> notFoundToast()
            }

            else -> notFoundToast()
        }
    }

    fun handleIntent(intent: Intent) = viewModelScope.launchTry {
        LogUtils.d(intent)
        val uri = intent.data?.normalizeScheme()
        val source = intent.getStringExtra(activityNavSourceName)
        if (uri != null && (uri.scheme == "swipegap" || uri.scheme == "gkd")) {
            // Continue accepting previously issued shortcuts while using SwipeGap for new routes.
            handleGkdUri(uri)
        } else if (source == OpenFileActivity::class.jvmName && uri != null) {
            withContext(Dispatchers.IO) { BackupUtils.importBackUpData(uri) }
        }
    }

    val termsAcceptedFlow by lazy {
        if (tempTermsAccepted) {
            MutableStateFlow(true)
        } else {
            createTextFlow(
                key = "terms_accepted",
                decode = { it == "true" },
                encode = {
                    tempTermsAccepted = it
                    it.toString()
                },
                scope = viewModelScope,
            ).apply {
                tempTermsAccepted = value
            }
        }
    }

    fun switchEnableShizuku(value: Boolean) {
        if (updateBinderMutex.mutex.isLocked) {
            toast(localizedCoreText(R.string.i18n_core_connecting_please_wait))
            return
        }
        storeFlow.update { s -> s.copy(enableShizuku = value) }
    }

    fun requestShizuku() {
        if (shizukuContextFlow.value.ok) return
        if (updateBinderMutex.mutex.isLocked) {
            toast(localizedCoreText(R.string.i18n_core_connecting_please_wait))
            return
        }
        try {
            Shizuku.requestPermission(Activity.RESULT_OK)
        } catch (e: Throwable) {
            shizukuErrorFlow.value = e
        }
    }

    suspend fun guardShizukuContext() {
        if (shizukuContextFlow.value.ok) return
        if (!storeFlow.value.enableShizuku) {
            storeFlow.update { it.copy(enableShizuku = true) }
        }
        if (!shizukuGrantedState.updateAndGet()) {
            requestShizuku()
            stopCoroutine()
        }
        if (shizukuContextFlow.value.ok) return
        stopCoroutine()
    }

    private val a11yServicesFlow = useEnabledA11yServicesFlow()
    val a11yServiceEnabledFlow = useA11yServiceEnabledFlow(a11yServicesFlow)

    val automatorModeFlow = storeFlow.mapNew {
        AutomatorModeOption.objects.findOption(it.automatorMode)
    }

    fun updateAutomatorMode(option: AutomatorModeOption) {
        if (automatorModeFlow.value == option) return
        storeFlow.update { it.copy(automatorMode = option.value, enableAutomator = false) }
        A11yService.instance?.shutdown()
        uiAutomationFlow.value?.shutdown()
    }

    val showShareLogDlgFlow = MutableStateFlow(false)

    var tempCrashDataList = emptyList<CrashData>()

    init {
        // preload
        appIconMapFlow.value
        viewModelScope.launchTry(Dispatchers.IO) {
            val subsItems = DbSet.subsItemDao.queryAll()
            if (!subsItems.any { s -> s.id == LOCAL_SUBS_ID }) {
                if (!subsFolder.resolve("${LOCAL_SUBS_ID}.json").exists()) {
                    updateSubscription(
                        RawSubscription(
                            id = LOCAL_SUBS_ID,
                            name = "本地订阅",
                            version = 0
                        )
                    )
                }
                DbSet.subsItemDao.insert(
                    SubsItem(
                        id = LOCAL_SUBS_ID,
                        order = subsItems.minByOrNull { it.order }?.order ?: 0,
                    )
                )
            }
        }

        viewModelScope.launchTry(Dispatchers.IO) {
            // 每次进入删除缓存
            clearCache()
        }

        if (termsAcceptedFlow.value && updateStatus?.canRecheck == true) {
            updateStatus.checkUpdate()
        }

        viewModelScope.launchTry(Dispatchers.IO) {
            val list = (crashTempFolder.listFiles() ?: emptyArray()).mapNotNull {
                try {
                    json.decodeFromString<CrashData>(it.readText())
                } catch (e: Exception) {
                    LogUtils.d("解析崩溃日志失败: ${it.name}", e)
                    null
                }
            }.sortedBy { -it.mtime }
            crashTempFolder.deleteRecursively()
            val t = System.currentTimeMillis()
            crashFolder.listFiles()?.filter {
                val name = it.name
                !list.any { f -> name == f.filename }
            }?.forEach {
                val mtime = Files.getLastModifiedTime(it.toPath()).toMillis()
                if (t - mtime > 30.days.inWholeMilliseconds) {
                    it.delete()
                }
            }
            tempCrashDataList = list
            if (list.isNotEmpty()) {
                navigatePage(CrashReportRoute)
            }
        }

        // for OnSimpleLife
        onCreated()
        addCloseable { onDestroyed() }
    }
}
