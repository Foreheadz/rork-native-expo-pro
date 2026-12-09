package com.rork.foreheadz.model

import androidx.compose.ui.graphics.Color
import com.rork.foreheadz.ui.theme.hex

/** Single-player game modes, same rules as iOS. */
enum class GameMode(
    val raw: String,
    val label: String,
    val emoji: String,
    val subtitle: String,
    val colors: List<Color>,
    /** Seconds per celebrity (or starting clock for Beat the Clock). */
    val roundTime: Int,
) {
    Infinite("infinite", "Infinite", "∞", "3 lives, play forever", listOf(hex(0x06B6D4), hex(0x3B82F6)), 10),
    BeatTheClock("beat_the_clock", "Beat the Clock", "⏱️", "Race the clock, don't die", listOf(hex(0xF43F5E), hex(0xDC2626)), 30),
    Gauntlet("gauntlet", "Gauntlet", "⚔️", "30 celebs, no hints, 3 lives", listOf(hex(0xF97316), hex(0xF59E0B)), 8);

    val maxRounds: Int? get() = if (this == Gauntlet) 30 else null
    val usesLives: Boolean get() = this != BeatTheClock
    val urgentThreshold: Int get() = if (this == BeatTheClock) 8 else 3
    val hapticThreshold: Int get() = if (this == BeatTheClock) 10 else 3
    /** Only these solo modes deal a "sneak peek" round from an unowned pack;
     *  the Daily is one shared puzzle and Gauntlet/Head to Head shouldn't pitch. */
    val allowsSneakPeeks: Boolean get() = this == Infinite || this == BeatTheClock

    companion object {
        fun fromRaw(raw: String): GameMode = entries.firstOrNull { it.raw == raw } ?: Infinite
    }
}
