package com.rork.foreheadz.services

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Bridges "open the Daily Challenge" intents (noon reminder taps) to the nav graph.
 * Requests are remembered until the nav graph consumes them, so each tap opens
 * the challenge exactly once — even across activity recreation.
 */
object DailyLaunch {
    private val _requests = MutableStateFlow(0)
    val requests: StateFlow<Int> = _requests.asStateFlow()
    private var handled = 0

    fun requestOpen() {
        _requests.value += 1
    }

    /** True once per outstanding request. */
    @Synchronized
    fun consume(): Boolean {
        val current = _requests.value
        if (current <= handled) return false
        handled = current
        return true
    }
}
