package io.github.wskeei.swipegap.service

class ActivityTileService : BaseTileService() {
    override val activeFlow = ActivityService.isRunning

    init {
        onTileClicked {
            if (ActivityService.isRunning.value) {
                ActivityService.stop()
            } else {
                ActivityService.start()
            }
        }
    }
}
