package com.rork.foreheadz.services

import android.content.pm.ActivityInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Orientation rules for big-screen (TV) play:
 * - TV connected: games start landscape (the TV button can still unlock them); setup and
 *   typing screens stay portrait so names are easy to type.
 * - No TV: portrait everywhere, games follow the sensor, and the TV button locks a game to landscape.
 */
object OrientationController {
    private val _isLandscapeLocked = MutableStateFlow(false)
    val isLandscapeLocked: StateFlow<Boolean> = _isLandscapeLocked.asStateFlow()

    private var inGame = false
    private var tvConnected = false

    fun enterGame() {
        inGame = true
        _isLandscapeLocked.value = tvConnected
        apply()
    }

    fun exitGame() {
        inGame = false
        _isLandscapeLocked.value = false
        apply()
    }

    fun toggleLandscape() {
        _isLandscapeLocked.value = !_isLandscapeLocked.value
        apply()
    }

    fun setTvConnected(connected: Boolean) {
        tvConnected = connected
        _isLandscapeLocked.value = connected && inGame
        apply()
    }

    /** Re-applies the current rule, e.g. when the activity resumes. */
    fun reapply() = apply()

    private fun apply() {
        ActivityHolder.current?.requestedOrientation = when {
            // Plain LANDSCAPE, not USER_LANDSCAPE: the _USER_ forms follow the phone's
            // auto-rotate setting and stay portrait when rotation is locked, which is
            // exactly when a mirrored TV needs the forced turn.
            _isLandscapeLocked.value -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            inGame -> ActivityInfo.SCREEN_ORIENTATION_FULL_USER
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
}
