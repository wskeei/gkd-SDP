package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.MainViewModel
import io.github.wskeei.swipegap.ui.share.BaseViewModel

class CrashReportVm : BaseViewModel() {
    val crashDataList = MainViewModel.instance.run {
        val v = tempCrashDataList
        tempCrashDataList = emptyList()
        v
    }
}