package com.rork.foreheadz.model

import androidx.compose.ui.graphics.Color
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.hex

/** Backdrop tint that reacts to streaks and time pressure. */
enum class BackgroundMood(val colors: List<Color>, val glow: Color) {
    Normal(listOf(Palette.Night, Palette.IndigoNight, Palette.NavyNight), Palette.Purple),
    Streak3(listOf(Palette.Night, Palette.IndigoNight, hex(0x1A1005)), Palette.Amber),
    Streak5(listOf(hex(0x0A1020), hex(0x1A1A05), hex(0x0D0A20)), hex(0xFACC15)),
    Streak7(listOf(hex(0x051A08), hex(0x0A2D10), hex(0x051A1A)), Palette.Emerald),
    Urgent(listOf(hex(0x1A0505), hex(0x2D0A0A), hex(0x1A0808)), Palette.Red);

    companion object {
        fun from(isUrgent: Boolean, streak: Int): BackgroundMood = when {
            isUrgent -> Urgent
            streak >= 7 -> Streak7
            streak >= 5 -> Streak5
            streak >= 3 -> Streak3
            else -> Normal
        }
    }
}
