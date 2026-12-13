package io.github.wskeei.swipegap.service

class EventTileService : BaseTileService() {
    override val activeFlow = EventService.isRunning

    init {
        onTileClicked {
            if (EventService.isRunning.value) {
                EventService.stop()
            } else {
                EventService.start()
            }
        }
    }
}