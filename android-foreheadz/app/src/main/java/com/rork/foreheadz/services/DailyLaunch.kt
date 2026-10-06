package com.rork.foreheadz.services

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Bridges "open the Daily Challenge" intents (noon reminder taps) to the nav graph. */
object DailyLaunch {
    private val _requests = MutableStateFlow(0)
    val requests: StateFlow<Int> = _requests.asStateFlow()

    fun requestOpen() {
        _requests.value += 1
    }
}
