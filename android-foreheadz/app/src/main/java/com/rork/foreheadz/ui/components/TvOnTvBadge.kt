package com.rork.foreheadz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.rounded

/** Compact green "ON TV" capsule shown in Home's top corner only while casting to a TV. */
@Composable
fun TvOnTvBadge(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Row(
        modifier
            .semantics { contentDescription = "Connected to TV. Open cast settings" }
            .heightIn(min = 44.dp)
            .shadow(12.dp, CircleShape, ambientColor = Palette.Emerald, spotColor = Palette.Emerald)
            .background(Palette.Emerald.copy(alpha = 0.14f), CircleShape)
            .border(1.dp, Palette.Emerald.copy(alpha = 0.5f), CircleShape)
            .pressable { Haptics.tap(); openCastSettings(context) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "ON TV",
            style = rounded(11f, FontWeight.Black, 1.2f),
            color = Palette.Emerald,
            modifier = Modifier.padding(start = 14.dp),
        )
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Tv, contentDescription = null, tint = Palette.Emerald, modifier = Modifier.size(18.dp))
        }
    }
}
