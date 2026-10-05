package com.rork.foreheadz.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SportsKabaddi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.ScoreStore
import com.rork.foreheadz.ui.components.ArcadeButton
import com.rork.foreheadz.ui.components.ArcadeStyle
import com.rork.foreheadz.ui.components.FloatingLogo
import com.rork.foreheadz.ui.components.homeLogoSize
import com.rork.foreheadz.ui.components.pressable
import com.rork.foreheadz.ui.components.StreamToTvRow
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded

@Composable
fun TeamSetupScreen(onBack: () -> Unit, onPlay: (String, String, Int) -> Unit) {
    var team1 by rememberSaveable { mutableStateOf(ScoreStore.team1.value) }
    var team2 by rememberSaveable { mutableStateOf(ScoreStore.team2.value) }
    var rounds by rememberSaveable { mutableIntStateOf(5) }
    var focused by remember { mutableStateOf<Int?>(null) }
    var vsSpin by remember { mutableIntStateOf(0) }
    val focus = LocalFocusManager.current
    val secondField = remember { FocusRequester() }
    val bothReady = team1.isNotBlank() && team2.isNotBlank()

    val spin by animateFloatAsState(vsSpin * 360f, spring(dampingRatio = 0.6f, stiffness = 160f), label = "vs")
    val vsColor by animateColorAsState(if (focused == null) Color.White.copy(alpha = 0.3f) else hex(0xF97316), label = "vsColor")

    fun changeFocus(index: Int, isFocused: Boolean) {
        val old = focused
        if (isFocused) {
            if (old != null && old != index) vsSpin++
            focused = index
        } else if (old == index) {
            focused = null
        }
    }

    fun start() {
        if (!bothReady) return
        val t1 = team1.trim()
        val t2 = team2.trim()
        ScoreStore.setTeams(t1, t2)
        focus.clearFocus()
        Haptics.thump()
        onPlay(t1, t2, rounds)
    }

    ScreenScaffold(onBack) {
        FloatingLogo(size = homeLogoSize(), glow = Palette.Coral, modifier = Modifier.padding(bottom = 2.dp))
        Text(
            "HEAD TO HEAD",
            style = display(40f).copy(brush = Brush.horizontalGradient(listOf(hex(0xF472B6), hex(0xFDBA74), hex(0xF87171)))),
            maxLines = 1,
        )
        Text(
            "Each team gets 30 seconds per round",
            style = rounded(14f, FontWeight.Medium),
            color = Color.White.copy(alpha = 0.5f),
            modifier = Modifier.padding(top = 6.dp),
        )

        SectionLabel("SELECT ROUNDS", Modifier.padding(top = 26.dp, bottom = 12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(3, 5, 10).forEach { count ->
                val selected = rounds == count
                val shape = RoundedCornerShape(14.dp)
                Box(
                    Modifier
                        .width(76.dp)
                        .height(50.dp)
                        .pressable {
                            Haptics.tap()
                            rounds = count
                        }
                        .then(if (selected) Modifier.shadow(14.dp, shape, ambientColor = Palette.Coral, spotColor = Palette.Coral) else Modifier)
                        .background(
                            if (selected) Brush.horizontalGradient(listOf(Palette.TeamPink, hex(0xF97316))) else SolidColor(Color.White.copy(alpha = 0.1f)),
                            shape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$count", style = rounded(17f, FontWeight.Black), color = if (selected) Color.White else Color.White.copy(alpha = 0.6f))
                }
            }
        }

        Column(Modifier.padding(top = 26.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TeamField(
                index = 1,
                value = team1,
                onValueChange = { team1 = it.take(24) },
                tint = Palette.Purple,
                isFocused = focused == 1,
                onFocusChange = { changeFocus(1, it) },
                imeAction = ImeAction.Next,
                onAction = { secondField.requestFocus() },
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).height(1.dp).background(Color.White.copy(alpha = 0.1f)))
                Text("VS", style = rounded(15f, FontWeight.Black), color = vsColor, modifier = Modifier.graphicsLayer { rotationZ = spin })
                Box(Modifier.weight(1f).height(1.dp).background(Color.White.copy(alpha = 0.1f)))
            }
            TeamField(
                index = 2,
                value = team2,
                onValueChange = { team2 = it.take(24) },
                tint = Palette.TeamPink,
                isFocused = focused == 2,
                onFocusChange = { changeFocus(2, it) },
                imeAction = ImeAction.Go,
                onAction = { start() },
                focusRequester = secondField,
            )
        }

        Spacer(Modifier.height(26.dp))
        ArcadeButton("Play", onClick = { start() }, style = ArcadeStyle.Coral, icon = Icons.Filled.SportsKabaddi, enabled = bothReady)
        Spacer(Modifier.height(12.dp))
        StreamToTvRow()
    }
}

@Composable
private fun TeamField(
    index: Int,
    value: String,
    onValueChange: (String) -> Unit,
    tint: Color,
    isFocused: Boolean,
    onFocusChange: (Boolean) -> Unit,
    imeAction: ImeAction,
    onAction: () -> Unit,
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    val filled = value.isNotBlank()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Groups, null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("TEAM $index", style = rounded(12f, FontWeight.Bold, 2f), color = Color.White.copy(alpha = 0.6f))
            AnimatedVisibility(filled, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                Icon(Icons.Filled.Check, null, tint = Palette.Emerald, modifier = Modifier.padding(start = 6.dp).size(14.dp))
            }
        }
        GlowField(
            value = value,
            onValueChange = onValueChange,
            placeholder = "Enter team name...",
            tint = tint,
            isFocused = isFocused,
            onFocusChange = onFocusChange,
            filled = filled,
            imeAction = imeAction,
            onAction = onAction,
            focusRequester = focusRequester,
        )
    }
}
