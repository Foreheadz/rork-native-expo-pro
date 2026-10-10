package com.rork.foreheadz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.model.Pack
import com.rork.foreheadz.model.PackCatalog
import com.rork.foreheadz.services.AdsService
import com.rork.foreheadz.services.CelebrityCatalog
import com.rork.foreheadz.services.CoinBundles
import com.rork.foreheadz.services.CoinBundle
import com.rork.foreheadz.services.CoinEconomy
import com.rork.foreheadz.services.CoinService
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.StoreService
import com.rork.foreheadz.services.StoreState
import com.rork.foreheadz.ui.components.ArcadeButton
import com.rork.foreheadz.ui.components.ArcadeStyle
import com.rork.foreheadz.ui.components.CoinCounter
import com.rork.foreheadz.ui.components.FreeCoinsButton
import com.rork.foreheadz.ui.components.GoldCoin
import com.rork.foreheadz.ui.components.pressable
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.hex
import com.rork.foreheadz.ui.theme.rounded
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun StoreScreen(onBack: (() -> Unit)? = null) {
    val store by StoreService.state.collectAsStateWithLifecycle()
    val roster by CelebrityCatalog.celebrities.collectAsStateWithLifecycle()
    val unlocked = remember(roster, store.ownedPacks) { roster.count { StoreService.isUnlocked(it, store.ownedPacks) } }
    val hasOffering = store.offerings?.current != null

    LaunchedEffect(Unit) { if (!hasOffering) StoreService.loadOfferings() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (StoreService.state.value.offerings?.current == null) StoreService.loadOfferings()
    }

    ScreenScaffold(onBack, maxContentWidth = 480.dp, horizontalPadding = 18.dp) {
        Text(
            "STORE",
            style = display(36f, 2f).copy(brush = Palette.TitleGradient, shadow = glow(Palette.Purple.copy(alpha = 0.8f), 20f)),
        )
        Text(
            "ONE-TIME PURCHASES · YOURS FOREVER",
            style = rounded(12f, FontWeight.ExtraBold, 1.5f),
            color = Color.White.copy(alpha = 0.4f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )

        Column(Modifier.padding(top = 20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            RosterBanner(unlocked, roster.size)
            CoinsSection(store)
            if (store.isTestStore) TestModeBanner()
            when {
                hasOffering -> {
                    BundleCard(store)
                    RemoveAdsCard(store)
                    PackGrid(store, roster)
                }
                store.isLoadingOfferings -> Box(Modifier.fillMaxWidth().padding(top = 80.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White)
                }
                else -> Unavailable(store)
            }
            RestoreSection(store)
        }
    }

    store.errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = StoreService::clearError,
            containerColor = Palette.IndigoNight,
            title = { Text("Store", style = rounded(20f, FontWeight.Black), color = Color.White) },
            text = { Text(message, style = rounded(14f, FontWeight.Medium), color = Color.White.copy(alpha = 0.7f)) },
            confirmButton = {
                TextButton(onClick = StoreService::clearError) { Text("OK", style = rounded(15f, FontWeight.ExtraBold), color = Palette.Amber) }
            },
        )
    }
}

@Composable
private fun CoinsSection(store: StoreState) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("COINS", style = display(17f, 2f), color = Color.White.copy(alpha = 0.85f))
            CoinCounter()
        }
        Text(
            "Earn coins by playing — spend them on extra seconds and extra lives.",
            style = rounded(12f, FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.4f),
        )

        // Free coins card: rewarded video, up to 3 a day.
        val shape = RoundedCornerShape(20.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .background(Palette.Amber.copy(alpha = 0.07f), shape)
                .border(1.dp, Palette.Amber.copy(alpha = 0.3f), shape)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconBadge(Icons.Filled.SmartDisplay, Palette.Amber)
            Column(Modifier.weight(1f)) {
                Text("FREE COINS", style = display(15f), color = Color.White)
                Text(
                    "Watch a short video for +${CoinEconomy.COINS_PER_VIDEO} coins",
                    style = rounded(12f, FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.55f),
                )
            }
            FreeCoinsButton(onWatch = {
                Haptics.tap()
                AdsService.showRewardedForCoins { earned -> if (earned) Haptics.success() }
            })
        }

        // Coin bundles: "Coming soon" until the products exist in Play Console / App Store Connect.
        CoinBundles.all.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { bundle -> CoinBundleCard(bundle, store, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CoinBundleCard(bundle: CoinBundle, store: StoreState, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    // Available once the matching package shows up in the current offering.
    val available = store.offerings?.current?.availablePackages?.any { it.identifier == bundle.id } ?: false
    Column(
        modifier
            .pressable(enabled = available && !store.isPurchasing) {
                Haptics.tap()
                StoreService.purchase(bundle.id)
            }
            .background(Color.White.copy(alpha = 0.05f), shape)
            .border(1.dp, Color.White.copy(alpha = 0.1f), shape)
            .padding(vertical = 16.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        GoldCoin(34.dp, shimmer = true)
        Text("${bundle.coins}", style = display(22f), color = Color.White)
        Text("COINS", style = rounded(10f, FontWeight.Black, 1.5f), color = Palette.Amber.copy(alpha = 0.8f))
        bundle.tag?.let { tag ->
            Text(
                tag,
                style = rounded(9f, FontWeight.Black, 0.8f),
                color = Color.Black,
                modifier = Modifier.background(Palette.Amber, CircleShape).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        if (available) {
            Text(
                StoreService.priceText(bundle.id, store.offerings, bundle.fallbackPrice),
                style = rounded(15f, FontWeight.Black),
                color = Color.White,
                modifier = Modifier
                    .padding(top = 3.dp)
                    .background(Color.White.copy(alpha = 0.1f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        } else {
            Text(
                "Coming soon",
                style = rounded(12f, FontWeight.Bold),
                color = Color.White.copy(alpha = 0.4f),
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

@Composable
private fun IconBadge(icon: ImageVector, tint: Color) {
    Box(
        Modifier.size(44.dp).background(tint.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun TestModeBanner() {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .background(Palette.Amber.copy(alpha = 0.08f), shape)
            .border(1.dp, Palette.Amber.copy(alpha = 0.35f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Filled.Science, null, tint = Palette.Amber, modifier = Modifier.size(20.dp))
        Column {
            Text("TEST MODE", style = rounded(12f, FontWeight.Black, 1.5f), color = Palette.Amber)
            Text(
                "Purchases are free fakes. Pick \"Successful Purchase\" in the test dialog to unlock.",
                style = rounded(11f, FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.55f),
            )
        }
    }
}

@Composable
private fun RosterBanner(unlocked: Int, total: Int) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .background(Palette.Emerald.copy(alpha = 0.08f), shape)
            .border(1.dp, Palette.Emerald.copy(alpha = 0.3f), shape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconBadge(Icons.Filled.Groups, Palette.Emerald)
        Column {
            Text("$unlocked of $total foreheads unlocked", style = display(16f), color = Color.White)
            Text(
                if (unlocked >= total) "You've got the whole game" else "Buy packs to grow your game",
                style = rounded(12f, FontWeight.Bold),
                color = Palette.Amber.copy(alpha = 0.9f),
            )
        }
    }
}

@Composable
private fun BundleCard(store: StoreState) {
    val owned = store.hasRemoveAds && store.ownedPacks.size == PackCatalog.packs.size
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(24.dp, shape, ambientColor = Palette.Purple.copy(alpha = 0.4f), spotColor = Palette.Purple.copy(alpha = 0.4f))
            .background(Palette.Night, shape)
            .background(Brush.linearGradient(listOf(Palette.Purple.copy(alpha = 0.45f), hex(0x4F46E5, 0.35f))), shape)
            .border(1.5.dp, Palette.Amber.copy(alpha = 0.5f), shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("💎", style = rounded(34f))
            Column(Modifier.weight(1f)) {
                Text("EVERYTHING BUNDLE", style = display(19f), color = Color.White, maxLines = 1)
                Text(
                    "Remove Ads + all ${PackCatalog.packs.size} packs",
                    style = rounded(12f, FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.55f),
                )
            }
            Text(
                "BEST VALUE",
                style = rounded(10f, FontWeight.Black, 1f),
                color = Color.Black,
                modifier = Modifier.background(Palette.Amber, CircleShape).padding(horizontal = 8.dp, vertical = 5.dp),
            )
        }
        ActionButton(
            owned = owned,
            price = StoreService.priceText(StoreService.BUNDLE, store.offerings, "$9.99"),
            style = ArcadeStyle.Purple,
            isPurchasing = store.isPurchasing,
        ) { StoreService.purchase(StoreService.BUNDLE) }
    }
}

@Composable
private fun RemoveAdsCard(store: StoreState) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.05f), shape)
            .border(1.dp, Color.White.copy(alpha = 0.1f), shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(Icons.Filled.VisibilityOff, Palette.Coral)
            Column {
                Text("REMOVE ADS", style = display(17f), color = Color.White)
                Text("Play distraction-free", style = rounded(12f, FontWeight.Bold), color = Color.White.copy(alpha = 0.55f))
            }
        }
        BenefitRow("No ads between games")
        BenefitRow("Extra lives without videos (still 2 a day)")
        ActionButton(
            owned = store.hasRemoveAds,
            price = StoreService.priceText(StoreService.REMOVE_ADS, store.offerings, "$3.99"),
            style = ArcadeStyle.Coral,
            isPurchasing = store.isPurchasing,
        ) { StoreService.purchase(StoreService.REMOVE_ADS) }
    }
}

@Composable
private fun BenefitRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.CheckCircle, null, tint = Palette.Emerald, modifier = Modifier.size(15.dp))
        Spacer(Modifier.size(8.dp))
        Text(text, style = rounded(13f, FontWeight.SemiBold), color = Color.White.copy(alpha = 0.75f))
    }
}

@Composable
private fun ActionButton(owned: Boolean, price: String, style: ArcadeStyle, isPurchasing: Boolean, onClick: () -> Unit) {
    if (owned) {
        val shape = RoundedCornerShape(14.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .height(46.dp)
                .background(Palette.Emerald.copy(alpha = 0.12f), shape)
                .border(1.dp, Palette.Emerald.copy(alpha = 0.4f), shape),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Verified, null, tint = Palette.Emerald, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text("Owned", style = rounded(15f, FontWeight.ExtraBold), color = Palette.Emerald)
        }
    } else {
        ArcadeButton(
            text = "Unlock · $price",
            onClick = { Haptics.tap(); onClick() },
            style = style,
            height = 46.dp,
            enabled = !isPurchasing,
            leading = if (isPurchasing) {
                { CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp)) }
            } else null,
        )
    }
}

@Composable
private fun PackGrid(store: StoreState, roster: List<com.rork.foreheadz.model.Celebrity>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("CELEBRITY PACKS", style = display(17f, 2f), color = Color.White.copy(alpha = 0.85f))
        Text(
            "Locked foreheads join your game the moment you buy.",
            style = rounded(12f, FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.4f),
        )
        PackCatalog.packs.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { pack ->
                    val live = remember(roster, pack.id) { CelebrityCatalog.memberCount(pack.id, roster) }
                    PackCard(pack, if (live > 0) live else pack.names.size, store, Modifier.weight(1f))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PackCard(pack: Pack, count: Int, store: StoreState, modifier: Modifier = Modifier) {
    val owned = pack.id in store.ownedPacks
    val samples = remember(pack.id) { pack.names.sorted().take(3).joinToString(" · ") }
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .pressable(enabled = !owned && !store.isPurchasing) {
                Haptics.tap()
                StoreService.purchase(pack.id)
            }
            .background(if (owned) Palette.Emerald.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.05f), shape)
            .border(1.dp, if (owned) Palette.Emerald.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.1f), shape)
            .padding(vertical = 16.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Text(pack.emoji, style = rounded(38f))
        Text(pack.title, style = display(14f), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("$count FOREHEADS", style = rounded(11f, FontWeight.ExtraBold, 0.5f), color = Palette.Amber.copy(alpha = 0.9f))
        Text(
            samples,
            style = rounded(10f, FontWeight.Medium),
            color = Color.White.copy(alpha = 0.35f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (owned) {
            Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, null, tint = Palette.Emerald, modifier = Modifier.size(14.dp))
                Spacer(Modifier.size(4.dp))
                Text("Owned", style = rounded(12f, FontWeight.Black), color = Palette.Emerald)
            }
        } else {
            Text(
                StoreService.priceText(pack.id, store.offerings, "$0.99"),
                style = rounded(15f, FontWeight.Black),
                color = Color.White,
                modifier = Modifier
                    .padding(top = 3.dp)
                    .background(Color.White.copy(alpha = 0.1f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun RestoreSection(store: StoreState) {
    var confirmReset by remember { mutableStateOf(false) }
    var resetFeedback by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier
                .heightIn(min = 44.dp)
                .pressable(enabled = !store.isRestoring) { StoreService.restore() }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (store.isRestoring) {
                CircularProgressIndicator(color = Color.White.copy(alpha = 0.6f), strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            } else {
                Icon(Icons.Filled.Refresh, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.size(8.dp))
            Text("Restore Purchases", style = rounded(14f, FontWeight.Bold), color = Color.White.copy(alpha = 0.6f))
        }
        Text(
            "Purchases are one-time and never expire. Remove Ads also claims extra lives instantly, no video needed.",
            style = rounded(11f, FontWeight.Medium),
            color = Color.White.copy(alpha = 0.3f),
            textAlign = TextAlign.Center,
        )
        if (store.canResetPurchases) {
            Row(
                Modifier
                    .heightIn(min = 32.dp)
                    .pressable(enabled = !store.isResetting) { confirmReset = true }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val color = if (resetFeedback == null) Color.White.copy(alpha = 0.3f) else Palette.Emerald
                if (store.isResetting) {
                    CircularProgressIndicator(color = Color.White.copy(alpha = 0.4f), strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                } else {
                    Icon(Icons.Filled.Sync, null, tint = color, modifier = Modifier.size(15.dp))
                }
                Spacer(Modifier.size(6.dp))
                Text(resetFeedback ?: "Reset Test Purchases (Testing only)", style = rounded(12f, FontWeight.SemiBold), color = color)
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = Palette.IndigoNight,
            title = { Text("Reset test purchases?", style = rounded(20f, FontWeight.Black), color = Color.White) },
            text = {
                Text(
                    "The app gets a fresh store identity and every test purchase shows as unbought again.",
                    style = rounded(14f, FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.7f),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    StoreService.resetForTesting { ok ->
                        if (!ok) return@resetForTesting
                        scope.launch {
                            resetFeedback = "Purchases reset ✓"
                            delay(2500)
                            resetFeedback = null
                        }
                    }
                }) { Text("Reset purchases", style = rounded(15f, FontWeight.ExtraBold), color = Palette.Red) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancel", style = rounded(15f, FontWeight.ExtraBold), color = Color.White) }
            },
        )
    }
}

@Composable
private fun Unavailable(store: StoreState) {
    Column(
        Modifier.fillMaxWidth().padding(top = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Filled.WifiOff, null, tint = Color.White.copy(alpha = 0.3f), modifier = Modifier.size(42.dp))
        Text("Couldn't load the store", style = rounded(17f, FontWeight.ExtraBold), color = Color.White.copy(alpha = 0.7f))
        Text(
            store.loadFailureReason ?: "Something went wrong loading the store. Try again.",
            style = rounded(14f, FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.45f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Text("Packs you already own stay unlocked.", style = rounded(12f, FontWeight.SemiBold), color = Color.White.copy(alpha = 0.3f))
        store.loadFailureDetails?.let {
            Text(
                "Details: $it",
                style = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
                color = Color.White.copy(alpha = 0.25f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 28.dp),
            )
        }
        Text(
            "Try again",
            style = rounded(15f, FontWeight.Bold),
            color = Palette.Amber,
            modifier = Modifier
                .heightIn(min = 44.dp)
                .pressable { StoreService.loadOfferings() }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}
