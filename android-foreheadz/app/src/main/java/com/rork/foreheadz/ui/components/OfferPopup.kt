package com.rork.foreheadz.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.model.PackCatalog
import com.rork.foreheadz.services.Offer
import com.rork.foreheadz.services.OfferCenter
import com.rork.foreheadz.services.StoreService
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded

/** Small bottom card for the Remove Ads and Everything Bundle offers. */
@Composable
fun OfferPopup() {
    val current by OfferCenter.current.collectAsStateWithLifecycle()
    val store by StoreService.state.collectAsStateWithLifecycle()
    val offer = current ?: return
    val bundle = offer == Offer.Bundle
    val owned = OfferCenter.isOwned(offer, store)
    LaunchedEffect(offer, owned) { if (owned) OfferCenter.purchased(offer) }
    BackHandler { OfferCenter.decline() }

    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .pointerInput(Unit) { detectTapGestures { OfferCenter.decline() } }
            .safeDrawingPadding()
            .padding(16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .background(hex(0x1A1035), shape)
                .border(1.5.dp, (if (bundle) Palette.Amber else Palette.Coral).copy(alpha = 0.55f), shape)
                // Swallow taps so only the backdrop dismisses.
                .pointerInput(Unit) { detectTapGestures { } }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(if (bundle) "💎" else "🚫", style = rounded(40f))
            Text(if (bundle) "EVERYTHING BUNDLE" else "REMOVE ADS", style = display(22f), color = Color.White)
            Text(
                if (bundle) {
                    "All ${PackCatalog.packs.size} packs and no ads. One-time purchase."
                } else {
                    "No more ads between games, and extra lives without videos. One-time purchase."
                },
                style = rounded(14f, FontWeight.Bold),
                color = Color.White.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
            )
            ArcadeButton(
                "Get it for ${StoreService.priceText(offer.id, store.offerings, "")}",
                onClick = { StoreService.purchase(offer.id) },
                style = if (bundle) ArcadeStyle.Purple else ArcadeStyle.Coral,
                enabled = !store.isPurchasing,
            )
            store.errorMessage?.let {
                Text(it, style = rounded(12f, FontWeight.Bold), color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center)
            }
            Text(
                "Not now",
                style = rounded(14f, FontWeight.Bold),
                color = Color.White.copy(alpha = 0.5f),
                modifier = Modifier.pressable { OfferCenter.decline() }.padding(horizontal = 24.dp, vertical = 12.dp),
            )
        }
    }
}
