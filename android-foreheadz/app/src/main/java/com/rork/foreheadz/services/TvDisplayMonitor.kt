package com.rork.foreheadz.services

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaRouter
import android.os.Handler
import android.os.Looper
import android.view.Display
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * App-wide watcher for a TV: Google Cast screen-cast, Smart View / Miracast and wired displays all
 * appear as an extra presentation display or a live-video route. Drives TV mode (landscape + awake).
 */
object TvDisplayMonitor {
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _deviceName = MutableStateFlow<String?>(null)
    /** Receiver name when the system exposes it (e.g. "Living Room TV"). */
    val deviceName: StateFlow<String?> = _deviceName.asStateFlow()

    private val _connectCount = MutableStateFlow(0)
    /** Increments on every new connection; drives the "Switched to TV mode" toast. */
    val connectCount: StateFlow<Int> = _connectCount.asStateFlow()

    private var displays: DisplayManager? = null
    @Suppress("DEPRECATION")
    private var router: MediaRouter? = null

    fun init(context: Context) {
        val app = context.applicationContext
        displays = app.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        @Suppress("DEPRECATION")
        router = app.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter

        val main = Handler(Looper.getMainLooper())
        displays?.registerDisplayListener(object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = refresh()
            override fun onDisplayRemoved(displayId: Int) = refresh()
            override fun onDisplayChanged(displayId: Int) = refresh()
        }, main)
        @Suppress("DEPRECATION")
        router?.addCallback(MediaRouter.ROUTE_TYPE_LIVE_VIDEO, object : MediaRouter.SimpleCallback() {
            override fun onRouteSelected(router: MediaRouter?, type: Int, info: MediaRouter.RouteInfo?) = refresh()
            override fun onRouteUnselected(router: MediaRouter?, type: Int, info: MediaRouter.RouteInfo?) = refresh()
            override fun onRouteChanged(router: MediaRouter?, info: MediaRouter.RouteInfo?) = refresh()
            override fun onRoutePresentationDisplayChanged(router: MediaRouter?, info: MediaRouter.RouteInfo?) = refresh()
        })
        refresh()
    }

    fun refresh() {
        val externalDisplay = displays
            ?.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            ?.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
        @Suppress("DEPRECATION")
        val liveRoute = router?.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_VIDEO)
        val routeDisplay = liveRoute?.presentationDisplay
        // Some casting methods (e.g. Google Cast screen cast) mirror onto a virtual display
        // that is not in the presentation category, so any extra display counts too.
        val anyExtraDisplay = displays
            ?.getDisplays()
            ?.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
        val connected = externalDisplay != null || routeDisplay != null || anyExtraDisplay != null

        _deviceName.value = if (connected) {
            liveRoute?.takeIf { routeDisplay != null }?.name?.toString()
                ?: externalDisplay?.name ?: anyExtraDisplay?.name
        } else null

        if (connected == _isConnected.value) return
        _isConnected.value = connected
        if (connected) _connectCount.value += 1
        OrientationController.setTvConnected(connected)
        ActivityHolder.current?.let { applyKeepAwake(it, connected) }
    }

    /** Keeps the phone (and so the mirrored TV) awake on every screen while connected. */
    fun applyKeepAwake(activity: android.app.Activity, on: Boolean = _isConnected.value) {
        val flag = android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (on) activity.window.addFlags(flag) else activity.window.clearFlags(flag)
    }
}
