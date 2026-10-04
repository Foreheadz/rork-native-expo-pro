package com.rork.foreheadz.ui.components

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaRouter
import android.view.Display
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.rounded

/**
 * True while the phone is casting or mirroring to a TV: Google Cast screen-cast, Miracast/Smart View,
 * or a wired display all show up as an extra presentation display or a live-video route.
 */
@Composable
fun rememberTvConnected(): Boolean {
    val context = LocalContext.current
    var connected by remember { mutableStateOf(isTvConnected(context)) }
    DisposableEffect(context) {
        val displays = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        @Suppress("DEPRECATION")
        val router = context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter
        val update = { connected = isTvConnected(context) }
        val displayListener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = update()
            override fun onDisplayRemoved(displayId: Int) = update()
            override fun onDisplayChanged(displayId: Int) = update()
        }
        @Suppress("DEPRECATION")
        val routeCallback = object : MediaRouter.SimpleCallback() {
            override fun onRouteSelected(router: MediaRouter?, type: Int, info: MediaRouter.RouteInfo?) = update()
            override fun onRouteUnselected(router: MediaRouter?, type: Int, info: MediaRouter.RouteInfo?) = update()
            override fun onRoutePresentationDisplayChanged(router: MediaRouter?, info: MediaRouter.RouteInfo?) = update()
        }
        displays?.registerDisplayListener(displayListener, null)
        router?.addCallback(MediaRouter.ROUTE_TYPE_LIVE_VIDEO, routeCallback)
        update()
        onDispose {
            displays?.unregisterDisplayListener(displayListener)
            router?.removeCallback(routeCallback)
        }
    }
    return connected
}

private fun isTvConnected(context: Context): Boolean {
    val displays = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    val hasPresentation = displays
        ?.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
        ?.any { it.displayId != Display.DEFAULT_DISPLAY } == true
    @Suppress("DEPRECATION")
    val router = context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter
    @Suppress("DEPRECATION")
    val liveRoute = router?.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_VIDEO)
    val routedToScreen = liveRoute?.presentationDisplay != null
    return hasPresentation || routedToScreen
}

/** Corner cast icon for Home: opens Google Cast / Smart View and shows an ON TV badge while connected. */
@Composable
fun TvCastButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val connected = rememberTvConnected()
    val tint by animateColorAsState(if (connected) Palette.Emerald else Color.White.copy(alpha = 0.8f), label = "castTint")
    val fill by animateColorAsState(
        if (connected) Palette.Emerald.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.07f),
        label = "castFill",
    )
    val stroke by animateColorAsState(
        if (connected) Palette.Emerald.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.12f),
        label = "castStroke",
    )

    LaunchedEffect(connected) { if (connected) Haptics.success() }

    Row(
        modifier
            .semantics { contentDescription = if (connected) "Connected to TV. Open cast settings" else "Play on TV" }
            .shadow(if (connected) 12.dp else 0.dp, CircleShape, ambientColor = Palette.Emerald, spotColor = Palette.Emerald)
            .background(fill, CircleShape)
            .border(1.dp, stroke, CircleShape)
            .pressable {
                Haptics.tap()
                openCastSettings(context)
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = connected,
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut(),
        ) {
            Text(
                "ON TV",
                style = rounded(11f, FontWeight.Black, 1.2f),
                color = Palette.Emerald,
                modifier = Modifier.padding(start = 14.dp),
            )
        }
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Icon(
                if (connected) Icons.Filled.CastConnected else Icons.Filled.Cast,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
