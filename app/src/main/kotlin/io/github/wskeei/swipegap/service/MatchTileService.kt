package io.github.wskeei.swipegap.service

import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.store.switchStoreEnableMatch
import io.github.wskeei.swipegap.util.mapState

class MatchTileService : BaseTileService() {
    override val activeFlow = storeFlow.mapState(scope) { it.enableMatch }

    init {
        onTileClicked { switchStoreEnableMatch() }
    }
}