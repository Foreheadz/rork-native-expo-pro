package com.rork.foreheadz

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rork.foreheadz.services.ActivityHolder
import com.rork.foreheadz.services.DailyDeepLink
import com.rork.foreheadz.services.DailyReminder
import com.rork.foreheadz.services.OrientationController
import com.rork.foreheadz.services.TvDisplayMonitor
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
        OrientationController.reapply()
        handleIntent(intent)
        setContent {
            AppTheme {
                AppNavigation()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Notification taps land here and become Daily navigation requests. */
    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(DailyReminder.OPEN_DAILY_EXTRA, false) == true) {
            intent.removeExtra(DailyReminder.OPEN_DAILY_EXTRA)
            DailyDeepLink.request()
        }
    }

    override fun onResume() {
        super.onResume()
        ActivityHolder.set(this)
        TvDisplayMonitor.refresh()
        TvDisplayMonitor.applyKeepAwake(this)
        OrientationController.reapply()
    }

    override fun onDestroy() {
        ActivityHolder.clear(this)
        super.onDestroy()
    }
}
