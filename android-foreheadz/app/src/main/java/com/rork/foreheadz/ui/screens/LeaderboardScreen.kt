package com.rork.foreheadz.ui.screens

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rork.foreheadz.model.GameMode
import com.rork.foreheadz.model.ScoreEntry
import com.rork.foreheadz.services.CountryFlag
import com.rork.foreheadz.services.DailyChallengeService
import com.rork.foreheadz.services.DailyResult
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.ScoreStore
import com.rork.foreheadz.services.WorldBoardService
import com.rork.foreheadz.services.WorldDailyBoard
import com.rork.foreheadz.services.WorldSoloBoard
import com.rork.foreheadz.services.WorldStreakBoard
import com.rork.foreheadz.ui.components.ArcadeButton
import com.rork.foreheadz.ui.components.pressable
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.display
import com.rork.foreheadz.ui.theme.glow
import com.rork.foreheadz.ui.theme.rounded
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class BoardSection { Daily, Streaks, Solo, Mine }

private class PinnedRow(val rank: Int?, val country: String?, val name: String, val value: String, val detail: String)

@Composable
fun LeaderboardScreen(onBack: (() -> Unit)? = null) {
    val daily by DailyChallengeService.state.collectAsStateWithLifecycle()
    val pending by WorldBoardService.pending.collectAsStateWithLifecycle()
    val playerName by ScoreStore.playerName.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var section by rememberSaveable { mutableStateOf(BoardSection.Daily) }
    var viewedDaily by rememberSaveable { mutableIntStateOf(daily.number) }
    var dailyBoard by remember { mutableStateOf<WorldDailyBoard?>(null) }
    var streakBoard by remember { mutableStateOf<WorldStreakBoard?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var soloMode by rememberSaveable { mutableStateOf(GameMode.Infinite) }
    var soloBoard by remember { mutableStateOf<WorldSoloBoard?>(null) }
    val pendingSolo by WorldBoardService.pendingSolo.collectAsStateWithLifecycle()
    var reloadTick by remember { mutableIntStateOf(0) }
    var renaming by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        DailyChallengeService.refresh()
        if (viewedDaily > DailyChallengeService.state.value.number) viewedDaily = DailyChallengeService.state.value.number
    }

    LaunchedEffect(section, viewedDaily, soloMode, reloadTick) {
        if (section == BoardSection.Mine) return@LaunchedEffect
        WorldBoardService.flush()
        loadFailed = false
        try {
            when (section) {
                BoardSection.Daily -> {
                    dailyBoard = WorldBoardService.loadDaily(viewedDaily)
                }
                BoardSection.Streaks -> streakBoard = WorldBoardService.loadStreaks()
                BoardSection.Solo -> soloBoard = WorldBoardService.loadSolo(soloMode.raw)
                BoardSection.Mine -> Unit
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            loadFailed = true
        }
    }

    val shownDaily = dailyBoard?.takeIf { it.daily == viewedDaily }
    val shownSolo = soloBoard?.takeIf { it.mode == soloMode.raw }
    val pinned: PinnedRow? = when (section) {
        BoardSection.Daily -> shownDaily?.me?.let { me ->
            PinnedRow(
                rank = if (me.correct) me.rank else null,
                country = me.country,
                name = me.name,
                value = if (me.correct) "${me.points}" else "Missed",
                detail = if (me.correct) {
                    "${fmtSeconds(me.seconds)}s" + (shownDaily.percentBeaten?.let { " · beat $it%" } ?: "")
                } else {
                    "Better luck tomorrow"
                },
            )
        }
        BoardSection.Streaks -> streakBoard?.me?.let { me ->
            PinnedRow(if (me.rank > 0) me.rank else null, me.country, me.name, "🔥 ${me.streak}", "Best ${me.best}")
        }
        BoardSection.Solo -> shownSolo?.me?.let { me ->
            PinnedRow(me.rank, me.country, me.name, "${me.score}", "${me.correct} correct")
        }
        BoardSection.Mine -> null
    }
    val waiting = when (section) {
        BoardSection.Solo -> pendingSolo.containsKey(soloMode.raw)
        BoardSection.Mine -> false
        else -> pending.any { it.daily == viewedDaily }
    }
    val offlineNote = pinned == null && waiting

    Box(Modifier.fillMaxSize()) {
        ScreenScaffold(
            onBack,
            maxContentWidth = 480.dp,
            horizontalPadding = 18.dp,
            trailing = if (section != BoardSection.Mine) {
                {
                    Box(
                        Modifier
                            .size(44.dp)
                            .pressable { Haptics.tap(); reloadTick++ }
                            .background(Color.White.copy(alpha = 0.08f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Refresh, "Refresh", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
                    }
                }
            } else {
                null
            },
        ) {
            Text(
                "LEADERBOARD",
                style = display(36f, 2f).copy(brush = Palette.TitleGradient, shadow = glow(Palette.Purple.copy(alpha = 0.8f), 20f)),
                maxLines = 1,
            )
            SectionPicker(section) { section = it }
            Text(
                when (section) {
                    BoardSection.Mine -> "Your own history, saved on this phone."
                    BoardSection.Solo -> "All-time best per player, worldwide."
                    else -> "Head to Head scores stay on this phone."
                },
                style = rounded(12f, FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.55f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp),
            )

            Column(Modifier.padding(top = 16.dp).fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (section) {
                    BoardSection.Daily -> DailySection(
                        viewedDaily = viewedDaily,
                        today = daily.number,
                        playedToday = daily.hasPlayedToday,
                        board = shownDaily,
                        loadFailed = loadFailed,
                        onPrev = { viewedDaily -= 1 },
                        onNext = { viewedDaily += 1 },
                        onRetry = { reloadTick++ },
                    )
                    BoardSection.Streaks -> StreakSection(streakBoard, loadFailed) { reloadTick++ }
                    BoardSection.Solo -> SoloSection(soloMode, shownSolo, loadFailed, { soloMode = it }) { reloadTick++ }
                    BoardSection.Mine -> LocalSection()
                }
            }
            if (pinned != null || offlineNote) Spacer(Modifier.height(90.dp))
        }

        AnimatedVisibility(
            visible = pinned != null || offlineNote,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
        ) {
            if (pinned != null) {
                MeBar(pinned) {
                    nameDraft = playerName
                    renaming = true
                }
            } else {
                Text(
                    "Your score will appear once you're back online",
                    style = rounded(13f, FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.75f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .background(Palette.Night.copy(alpha = 0.9f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                )
            }
        }
    }

    if (renaming) {
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Your name on the board") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Everyone sees this next to your scores. Keep it friendly.")
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it.take(20) },
                        singleLine = true,
                        placeholder = { Text("Name") },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    renaming = false
                    val name = nameDraft.trim().take(20)
                    scope.launch {
                        WorldBoardService.rename(name)
                        reloadTick++
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
}

private fun fmtSeconds(seconds: Double): String = String.format(Locale.US, "%.1f", seconds)

@Composable
private fun SectionPicker(selected: BoardSection, onSelect: (BoardSection) -> Unit) {
    Row(
        Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.06f), CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(
            BoardSection.Daily to "Daily",
            BoardSection.Streaks to "Streaks",
            BoardSection.Solo to "Solo",
            BoardSection.Mine to "My scores",
        ).forEach { (value, title) ->
            val isOn = value == selected
            Text(
                title,
                style = rounded(14f, FontWeight.ExtraBold),
                color = if (isOn) Color.White else Color.White.copy(alpha = 0.55f),
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .pressable { Haptics.tap(); onSelect(value) }
                    .background(if (isOn) Palette.Purple.copy(alpha = 0.55f) else Color.Transparent, CircleShape)
                    .border(1.dp, if (isOn) Palette.Purple else Color.Transparent, CircleShape)
                    .padding(vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun DailySection(
    viewedDaily: Int,
    today: Int,
    playedToday: Boolean,
    board: WorldDailyBoard?,
    loadFailed: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
) {
    val fmt = remember { NumberFormat.getIntegerInstance() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        DayArrow(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous Daily", viewedDaily > 1, onPrev)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (viewedDaily == today) "TODAY" else "DAILY #$viewedDaily",
                style = rounded(12f, FontWeight.Black, 3f),
                color = Palette.Amber,
            )
            if (board != null) {
                Text(
                    "${fmt.format(board.total)} players worldwide · ${board.solvedPercent}% got it",
                    style = rounded(13f, FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        DayArrow(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next Daily", viewedDaily < today, onNext)
    }

    when {
        board == null -> StatusView(loadFailed, onRetry)
        board.top.isEmpty() -> EmptyState(
            Icons.Outlined.Public,
            "No one has solved it yet",
            if (viewedDaily == today && !playedToday) "Play today's Daily to take the top spot." else "Check back as more players finish.",
        )
        else -> board.top.forEach { e ->
            WorldRow(e.rank, e.country, e.name, "${fmtSeconds(e.seconds)}s", "${e.points}", e.me)
        }
    }
}

@Composable
private fun StreakSection(board: WorldStreakBoard?, loadFailed: Boolean, onRetry: () -> Unit) {
    Text(
        "Most Dailies solved in a row, worldwide",
        style = rounded(13f, FontWeight.SemiBold),
        color = Color.White.copy(alpha = 0.6f),
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    when {
        board == null -> StatusView(loadFailed, onRetry)
        board.top.isEmpty() -> EmptyState(Icons.Outlined.LocalFireDepartment, "No streaks yet", "Solve the Daily two days running to start one.")
        else -> board.top.forEach { e ->
            WorldRow(e.rank, e.country, e.name, "Best ${e.best}", "🔥 ${e.streak}", e.me)
        }
    }
}

@Composable
private fun SoloSection(
    mode: GameMode,
    board: WorldSoloBoard?,
    loadFailed: Boolean,
    onMode: (GameMode) -> Unit,
    onRetry: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
        GameMode.entries.forEach { item -> FilterChip("${item.emoji} ${item.label}", item == mode) { onMode(item) } }
    }
    when {
        board == null -> StatusView(loadFailed, onRetry)
        board.top.isEmpty() -> EmptyState(Icons.Outlined.Public, "No scores yet", "Play ${mode.label} to take the top spot.")
        else -> board.top.forEach { e ->
            WorldRow(e.rank, e.country, e.name, "${e.correct} correct", "${e.score}", e.me)
        }
    }
}

@Composable
private fun StatusView(loadFailed: Boolean, onRetry: () -> Unit) {
    if (loadFailed) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EmptyState(Icons.Outlined.WifiOff, "Couldn't load the board", "Check your connection and try again.")
            ArcadeButton("Try again", onClick = onRetry, modifier = Modifier.width(180.dp), height = 50.dp)
        }
    } else {
        Box(Modifier.fillMaxWidth().padding(top = 50.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun DayArrow(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .pressable(enabled = enabled) { Haptics.tap(); onClick() }
            .background(Color.White.copy(alpha = if (enabled) 0.08f else 0.03f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = Color.White.copy(alpha = if (enabled) 0.85f else 0.2f))
    }
}

@Composable
private fun WorldRow(rank: Int, country: String?, name: String, detail: String, value: String, me: Boolean) {
    val medal = when (rank) {
        1 -> "🥇"
        2 -> "🥈"
        3 -> "🥉"
        else -> null
    }
    val top = rank <= 3
    val shape = RoundedCornerShape(16.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(
                when {
                    me -> Palette.Purple.copy(alpha = 0.3f)
                    top -> Color.White.copy(alpha = 0.08f)
                    else -> Color.White.copy(alpha = 0.04f)
                },
                shape,
            )
            .border(
                1.dp,
                when {
                    me -> Palette.Purple
                    top -> Palette.Amber.copy(alpha = 0.25f)
                    else -> Color.White.copy(alpha = 0.06f)
                },
                shape,
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) {
            if (medal != null) Text(medal, style = rounded(24f))
            else Text("$rank", style = rounded(16f, FontWeight.Black), color = Color.White.copy(alpha = 0.5f))
        }
        Text(CountryFlag.emoji(country), style = rounded(20f))
        Column(Modifier.weight(1f)) {
            Text(
                if (me) "$name (you)" else name,
                style = rounded(16f, FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(detail, style = rounded(11f, FontWeight.SemiBold), color = Color.White.copy(alpha = 0.45f), maxLines = 1)
        }
        Text(value, style = rounded(20f, FontWeight.Black), color = if (top) Palette.Amber else Color.White, maxLines = 1)
    }
}

@Composable
private fun MeBar(row: PinnedRow, onRename: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val fmt = remember { NumberFormat.getIntegerInstance() }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .shadow(16.dp, shape, ambientColor = Palette.Purple, spotColor = Palette.Purple)
                .background(Brush.horizontalGradient(listOf(Palette.Purple.copy(alpha = 0.92f), Palette.Indigo.copy(alpha = 0.92f))), shape)
                .border(1.dp, Color.White.copy(alpha = 0.2f), shape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                row.rank?.let { "#${fmt.format(it)}" } ?: "—",
                style = rounded(15f, FontWeight.Black),
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 44.dp),
            )
            Text(CountryFlag.emoji(row.country), style = rounded(20f))
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.pressable { Haptics.tap(); onRename() },
                ) {
                    Text(
                        "You (${row.name})",
                        style = rounded(15f, FontWeight.ExtraBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(Icons.Filled.Edit, "Change name", tint = Color.White, modifier = Modifier.size(13.dp))
                }
                Text(row.detail, style = rounded(11f, FontWeight.SemiBold), color = Color.White.copy(alpha = 0.7f), maxLines = 1)
            }
            Text(row.value, style = rounded(19f, FontWeight.Black), color = Palette.Amber, maxLines = 1)
        }
    }
}

@Composable
private fun EmptyState(icon: ImageVector, title: String, subtitle: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, tint = Color.White.copy(alpha = 0.25f), modifier = Modifier.size(48.dp))
        Text(title, style = rounded(17f, FontWeight.Bold), color = Color.White.copy(alpha = 0.6f))
        Text(subtitle, style = rounded(14f, FontWeight.Medium), color = Color.White.copy(alpha = 0.4f), textAlign = TextAlign.Center)
    }
}

// MARK: My scores (local, unchanged)

@Composable
private fun LocalSection() {
    val all by ScoreStore.entries.collectAsStateWithLifecycle()
    val daily by DailyChallengeService.state.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf<GameMode?>(null) }
    val entries = remember(all, filter) { ScoreStore.top(all, filter) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
        FilterChip("All", filter == null) { filter = null }
        GameMode.entries.forEach { mode ->
            FilterChip("${mode.emoji} ${mode.label}", filter == mode) { filter = mode }
        }
    }

    Column(Modifier.padding(top = 10.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (entries.isEmpty()) {
            EmptyState(Icons.Outlined.EmojiEvents, "No scores yet", "Play a round to claim the top spot.")
        } else {
            entries.forEachIndexed { index, entry -> ScoreRow(index + 1, entry) }
        }
    }

    if (daily.history.isNotEmpty()) {
        Column(Modifier.padding(top = 24.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "DAILY HISTORY",
                style = rounded(12f, FontWeight.Bold, 3f),
                color = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.padding(start = 4.dp),
            )
            daily.history.reversed().forEach { result -> DailyHistoryRow(result) }
        }
    }
}

@Composable
private fun FilterChip(title: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        title,
        style = rounded(13f, FontWeight.ExtraBold),
        color = if (selected) Color.White else Color.White.copy(alpha = 0.6f),
        maxLines = 1,
        modifier = Modifier
            .pressable {
                Haptics.tap()
                onClick()
            }
            .background(if (selected) Palette.Purple.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.08f), CircleShape)
            .border(1.dp, if (selected) Palette.Purple else Color.Transparent, CircleShape)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    )
}

/** One past Daily attempt in the history section. */
@Composable
private fun DailyHistoryRow(result: DailyResult) {
    val shape = RoundedCornerShape(16.dp)
    val date = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(result.dateMillis))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.04f), shape)
            .border(1.dp, Color.White.copy(alpha = 0.06f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(if (result.correct) "✅" else "❌", style = rounded(22f))
        Column(Modifier.weight(1f)) {
            Text(
                "Daily #${result.number} · ${result.celebrityName}",
                style = rounded(16f, FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (result.correct) "Got it in ${fmtSeconds(result.seconds)}s · $date" else "Missed · $date",
                style = rounded(11f, FontWeight.Medium),
                color = Color.White.copy(alpha = 0.45f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            "${result.points}",
            style = rounded(20f, FontWeight.Black),
            color = if (result.correct) Palette.Amber else Color.White.copy(alpha = 0.4f),
        )
    }
}

@Composable
private fun ScoreRow(rank: Int, entry: ScoreEntry) {
    val medal = when (rank) {
        1 -> "🥇"
        2 -> "🥈"
        3 -> "🥉"
        else -> null
    }
    val top = rank <= 3
    val shape = RoundedCornerShape(16.dp)
    val mode = entry.gameMode
    val relative = DateUtils.getRelativeTimeSpanString(
        entry.dateMillis,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    ).toString()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = if (top) 0.08f else 0.04f), shape)
            .border(1.dp, if (top) Palette.Amber.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) {
            if (medal != null) {
                Text(medal, style = rounded(24f))
            } else {
                Text("$rank", style = rounded(16f, FontWeight.Black), color = Color.White.copy(alpha = 0.5f))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(entry.playerName, style = rounded(16f, FontWeight.ExtraBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${mode.emoji} ${mode.label} · ${entry.correct} correct · $relative",
                style = rounded(11f, FontWeight.Medium),
                color = Color.White.copy(alpha = 0.45f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text("${entry.score}", style = rounded(20f, FontWeight.Black), color = if (top) Palette.Amber else Color.White)
    }
}
