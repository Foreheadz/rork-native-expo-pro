package com.rork.foreheadz

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rork.foreheadz.services.ActivityHolder
import com.rork.foreheadz.services.AdsService
import com.rork.foreheadz.services.DailyLaunch
import com.rork.foreheadz.services.OrientationController
import com.rork.foreheadz.services.TvDisplayMonitor
import com.rork.foreheadz.services.WorldBoardService
import com.rork.foreheadz.ui.navigation.AppNavigation
import com.rork.foreheadz.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        ActivityHolder.set(this)
        // Ads init needs an Activity for the GDPR consent form, so it lives here,
        // not in ForeheadzApp (initialize is idempotent).
        AdsService.initialize(this)
        // Tapping the noon Daily reminder relaunches the app straight into the challenge.
        if (savedInstanceState == null) handleDailyIntent(intent)
        OrientationController.reapply()
        setContent {
            AppTheme {
                AppNavigation()
            }
        }
    }

    /** Reminder taps while the app is already running arrive here (singleTop). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDailyIntent(intent)
    }

    private fun handleDailyIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_DAILY, false) != true) return
        // Strip the flag so a later recreation never re-opens the challenge.
        intent.removeExtra(EXTRA_OPEN_DAILY)
        DailyLaunch.requestOpen()
    }

    companion object {
        const val EXTRA_OPEN_DAILY = "open_daily"
    }

    override fun onResume() {
        super.onResume()
        ActivityHolder.set(this)
        TvDisplayMonitor.refresh()
        TvDisplayMonitor.applyKeepAwake(this)
        OrientationController.reapply()
        // Send any Daily scores saved while offline.
        WorldBoardService.flushAsync()
    }

    override fun onDestroy() {
        ActivityHolder.clear(this)
        super.onDestroy()
    }
}
