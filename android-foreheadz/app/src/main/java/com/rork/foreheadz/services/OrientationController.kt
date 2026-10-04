package com.rork.foreheadz.services

import android.content.pm.ActivityInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Orientation rules for big-screen (TV mirroring) play. The app is portrait everywhere,
 * games may follow the sensor (respecting the user's auto-rotate setting), and the TV button
 * locks a game to landscape.
 */
object OrientationController {
    private val _isLandscapeLocked = MutableStateFlow(false)
    val isLandscapeLocked: StateFlow<Boolean> = _isLandscapeLocked.asStateFlow()

    fun enterGame() = apply()

    fun exitGame() {
        _isLandscapeLocked.value = false
        ActivityHolder.current?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    fun toggleLandscape() {
        _isLandscapeLocked.value = !_isLandscapeLocked.value
        apply()
    }

    private fun apply() {
        ActivityHolder.current?.requestedOrientation =
            if (_isLandscapeLocked.value) ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_FULL_USER
    }
}
