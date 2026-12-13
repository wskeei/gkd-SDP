package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.share.BaseViewModel

class SnapshotVm : BaseViewModel() {
    val snapshotsState = DbSet.snapshotDao.query().attachLoad()
        .stateInit(emptyList())
}