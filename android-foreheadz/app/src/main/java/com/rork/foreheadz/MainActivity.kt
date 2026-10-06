package com.rork.foreheadz

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rork.foreheadz.services.ActivityHolder
import com.rork.foreheadz.services.DailyLaunch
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
        // Tapping the noon Daily reminder relaunches the app straight into the challenge.
        if (intent?.getBooleanExtra("open_daily", false) == true) {
            DailyLaunch.requestOpen()
        }
        OrientationController.reapply()
        setContent {
            AppTheme {
                AppNavigation()
            }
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
