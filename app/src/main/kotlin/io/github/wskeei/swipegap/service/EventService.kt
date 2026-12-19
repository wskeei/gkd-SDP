package io.github.wskeei.swipegap.service

import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.R
import android.view.accessibility.AccessibilityEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.A11yEventLog
import io.github.wskeei.swipegap.data.toA11yEventLog
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.notif.StopServiceReceiver
import io.github.wskeei.swipegap.notif.eventNotif
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.shizuku.uiAutomationFlow
import io.github.wskeei.swipegap.ui.EventLogCard
import io.github.wskeei.swipegap.ui.component.LocalNumberCharWidth
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.isAtBottom
import io.github.wskeei.swipegap.ui.component.measureNumberTextWidth
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.startForegroundServiceByClass
import io.github.wskeei.swipegap.util.stopServiceByClass

class EventService : OverlayWindowService(positionKey = "event") {

    val eventLogs = mutableStateListOf<A11yEventLog>()
    private var tempEventId = 0
    private var firstToBottom = false

    @Composable
    override fun ComposeContent() {
        val bgColor = MaterialTheme.colorScheme.surface
        CompositionLocalProvider(
            LocalContentColor provides contentColorFor(bgColor),
        ) {
            val listState = rememberLazyListState()
            LaunchedEffect(eventLogs.isEmpty()) { listState.scrollToItem(0) }
            val isAtBottom by listState.isAtBottom()
            val subScope = rememberCoroutineScope()
            SideEffect {
                val latestId = eventLogs.lastOrNull()?.id ?: 0
                if (tempEventId != latestId) {
                    tempEventId = latestId
                    if (isAtBottom) {
                        subScope.launch { listState.scrollToItem(eventLogs.lastIndex) }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .background(bgColor.copy(alpha = 0.9f))
                    .width(256.dp)
                    .padding(4.dp)
            ) {
                ClosableTitle(
                    title = if (A11yService.isRunning.collectAsState().value || uiAutomationFlow.collectAsState().value != null) app.getString(R.string.i18n_overlay_event_service) else app.getString(R.string.i18n_overlay_event_service_permission_required)
                )
                val textStyle = MaterialTheme.typography.labelSmall
                val numCharWidth = measureNumberTextWidth(textStyle)
                CompositionLocalProvider(
                    LocalTextStyle provides textStyle,
                    LocalNumberCharWidth provides numCharWidth,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(eventLogs, { it.id }) {
                                EventLogCard(
                                    eventLog = it,
                                    modifier = Modifier.padding(horizontal = 2.dp)
                                )
                            }
                            item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                                Spacer(modifier = Modifier.height(2.dp))
                            }
                        }
                        if (eventLogs.isNotEmpty() && !isAtBottom) {
                            if (!firstToBottom) {
                                firstToBottom = true
                                SideEffect {
                                    subScope.launch { listState.scrollToItem(eventLogs.lastIndex) }
                                }
                            }
                            var count by remember { mutableIntStateOf(-1) }
                            LaunchedEffect(eventLogs.last().id) { count++ }
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .width(IntrinsicSize.Min),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (count > 0) {
                                    Text(text = "+$count")
                                }
                                PerfIconButton(
                                    imageVector = PerfIcon.ArrowDownward,
                                    onClick = {
                                        subScope.launch {
                                            listState.scrollToItem(eventLogs.lastIndex)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val tempEventListFlow = MutableStateFlow(emptyList<A11yEventLog>()).apply {
        appScope.launch {
            while (scope.isActive) {
                delay(1000)
                val list = getAndUpdate { emptyList() }
                if (list.isNotEmpty()) {
                    DbSet.a11yEventLogDao.insert(list)
                }
            }
        }
    }

    init {
        logAutoId = 0
        instance = this
        onDestroyed {
            instance = null
            logAutoId = 0
        }
        scope.launch {
            logAutoId = (DbSet.a11yEventLogDao.maxId() ?: 0).coerceAtLeast(1)
        }

        useLogLifecycle()
        useAliveFlow(isRunning)
        useAliveToast(app.getString(R.string.i18n_overlay_event_service))
        StopServiceReceiver.autoRegister()
        onCreated { eventNotif.notifyService() }
    }

    companion object {
        private var instance: EventService? = null
        private var logAutoId = 0

        fun logEvent(event: AccessibilityEvent) {
            val service = instance ?: return
            if (event.packageName == META.appId) return
            if (logAutoId == 0) return
            logAutoId++
            val eventLog = event.toA11yEventLog(logAutoId)
            service.eventLogs.add(eventLog)
            service.tempEventListFlow.update { it + eventLog }
            if (service.eventLogs.size >= 256) {
                service.eventLogs.removeRange(0, 64)
            }
            if (eventLog.id % 100 == 0) {
                appScope.launchTry { DbSet.a11yEventLogDao.deleteKeepLatest() }
            }
        }

        val isRunning = MutableStateFlow(false)
        fun start() {
            if (!canDrawOverlaysState.checkOrToast()) return
            startForegroundServiceByClass(EventService::class)
        }

        fun stop() = stopServiceByClass(EventService::class)
    }
}
