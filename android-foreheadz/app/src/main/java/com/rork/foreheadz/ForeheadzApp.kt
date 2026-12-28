package com.rork.foreheadz

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.rork.foreheadz.services.AdsService
import com.rork.foreheadz.services.CelebrityCatalog
import com.rork.foreheadz.services.CustomForeheadStore
import com.rork.foreheadz.services.DailyChallengeService
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.OfferCenter
import com.rork.foreheadz.services.PortraitService
import com.rork.foreheadz.services.RotationStore
import com.rork.foreheadz.services.ScoreStore
import com.rork.foreheadz.services.SneakPeekPolicy
import com.rork.foreheadz.services.SoundEngine
import com.rork.foreheadz.services.StoreService
import com.rork.foreheadz.services.TvDisplayMonitor
import com.rork.foreheadz.services.WorldBoardService

class ForeheadzApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Haptics.init(this)
        ScoreStore.init(this)
        RotationStore.init(this)
        CelebrityCatalog.init(this)
        PortraitService.init(this)
        CustomForeheadStore.init(this)
        SneakPeekPolicy.init(this)
        OfferCenter.init(this)
        SoundEngine.init(this)
        StoreService.start(this)
        TvDisplayMonitor.init(this)
        WorldBoardService.init(this)
        DailyChallengeService.init(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                DailyChallengeService.CHANNEL_ID,
                "Daily Challenge",
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }
}
