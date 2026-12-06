package cz.slovickaspeak.app.ui

import cz.slovickaspeak.app.BuildConfig

import android.content.res.Configuration
import android.os.SystemClock
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import cz.slovickaspeak.app.data.DeckMemorySummary
import cz.slovickaspeak.app.data.LanguageCompleteStats
import cz.slovickaspeak.app.model.CefrLevel
import cz.slovickaspeak.app.model.LearningLanguage
import cz.slovickaspeak.app.model.StudyDirection
import cz.slovickaspeak.app.model.VocabDeck
import cz.slovickaspeak.app.ui.theme.*

val GoalOptions = listOf(5, 10, 15, 20, 30)

@Composable
fun DeckSelectionScreen(
    decks: List<VocabDeck>,
    progressState: cz.slovickaspeak.app.data.ProgressStateHolder,
    onSelectDeck: (VocabDeck) -> Unit,
    initialOpenStats: Boolean = false,
    onStatsOpened: () -> Unit = {}
) {
    val strings = rememberAppStrings(progressState.nativeLanguage)
    val selectedLanguage = progressState.selectedLanguage
    val selectedLevel = progressState.selectedCefrLevel
    val studyDirection = progressState.studyDirection
    var activeBottomTab by remember { mutableIntStateOf(0) }
    var showCompleteStatsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialOpenStats) {
        if (initialOpenStats) {
            activeBottomTab = 1
            onStatsOpened()
        }
    }

    BackHandler(enabled = activeBottomTab != 0) {
        activeBottomTab = 0
    }
    val portraitListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val dailyGoalWords = progressState.dailyGoalWords
    val completedTodayWords = progressState.todayCompletedWords

    val allLanguageDecks = remember(decks, selectedLanguage) {
        decks
            .filter { it.language == selectedLanguage }
            .sortedBy { it.level.ordinal }
    }

    val filteredDecks = remember(allLanguageDecks, selectedLevel) {
        if (selectedLevel == null) allLanguageDecks else allLanguageDecks.filter { it.level == selectedLevel }
    }

    val totalDueReview = remember(filteredDecks, progressState.srsRevision, studyDirection) {
        filteredDecks.sumOf { progressState.getDeckNeedsReviewCount(it) }
    }

    val recommendedPair = remember(filteredDecks, allLanguageDecks, progressState.srsRevision, studyDirection, progressState.lastStudiedDeckId) {
        val targetDeckList = if (filteredDecks.isNotEmpty()) filteredDecks else allLanguageDecks
        if (targetDeckList.isEmpty()) return@remember null

        val withSummaries = targetDeckList.map { it to progressState.getDeckMemorySummary(it) }
        val lastId = progressState.lastStudiedDeckId

        // 1. If user previously studied a deck, check its progress
        if (!lastId.isNullOrBlank()) {
            val lastIdx = withSummaries.indexOfFirst { it.first.id == lastId }
            if (lastIdx != -1) {
                val (lastDeck, lastSummary) = withSummaries[lastIdx]
                // 1A. If the last studied deck still has unlearned words, continue it!
                if (lastSummary.learnedAnyCount < lastSummary.totalCount) {
                    return@remember lastDeck to lastSummary
                }
                // 1B. The last studied deck was completed by word count!
                // Advance forward to the next incomplete deck in targetDeckList (from lastIdx + 1 onward)
                for (i in (lastIdx + 1) until withSummaries.size) {
                    val candidate = withSummaries[i]
                    if (candidate.second.learnedAnyCount < candidate.second.totalCount) {
                        return@remember candidate
                    }
                }
                // If not found in filteredDecks (e.g. reached end of current level), check allLanguageDecks!
                val allWithSummaries = allLanguageDecks.map { it to progressState.getDeckMemorySummary(it) }
                val allLastIdx = allWithSummaries.indexOfFirst { it.first.id == lastId }
                if (allLastIdx != -1) {
                    for (i in (allLastIdx + 1) until allWithSummaries.size) {
                        val candidate = allWithSummaries[i]
                        if (candidate.second.learnedAnyCount < candidate.second.totalCount) {
                            return@remember candidate
                        }
                    }
                }
                // If still not found after, search earlier decks in current list that might have been skipped
                for (i in 0 until lastIdx) {
                    val candidate = withSummaries[i]
                    if (candidate.second.learnedAnyCount < candidate.second.totalCount) {
                        return@remember candidate
                    }
                }
            }
        }

        // 2. Fallbacks:
        // 2A. Any deck partially in progress (1 until totalCount)
        val inProgress = withSummaries.firstOrNull { it.second.learnedAnyCount in 1 until it.second.totalCount }
        if (inProgress != null) return@remember inProgress

        // 2B. First unstarted deck (learnedAnyCount < totalCount)
        val firstIncomplete = withSummaries.firstOrNull { it.second.learnedAnyCount < it.second.totalCount }
        if (firstIncomplete != null) return@remember firstIncomplete

        // 2C. In allLanguageDecks, find next uncompleted level/deck
        val allWithSummaries = allLanguageDecks.map { it to progressState.getDeckMemorySummary(it) }
        val nextInAll = allWithSummaries.firstOrNull { it.second.learnedAnyCount < it.second.totalCount }
        if (nextInAll != null) return@remember nextInAll

        // 2D. If all decks completed: check for reviews due
        val needsReview = withSummaries.firstOrNull { it.second.needsReviewCount > 0 }
            ?: allWithSummaries.firstOrNull { it.second.needsReviewCount > 0 }
        if (needsReview != null) return@remember needsReview

        // 2E. Deck with lowest retention score (not yet fully mastered Box 4-5)
        val lowestRetention = withSummaries.filter { !it.second.isFullyMastered }.minByOrNull { it.second.retentionPercent }
        if (lowestRetention != null) return@remember lowestRetention

        // 2F. Final fallback
        withSummaries.firstOrNull()
    }

    val remainingWords = (dailyGoalWords - completedTodayWords).coerceAtLeast(0)
    val isGoalReached = completedTodayWords >= dailyGoalWords
    val goalProgressFraction by animateFloatAsState(
        targetValue = (completedTodayWords.toFloat() / dailyGoalWords.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "homeGoalProgressBar"
    )

    if (!progressState.hasSelectedNativeLanguage) {
        NativeLanguageOnboardingDialog(
            strings = strings,
            defaultNative = progressState.nativeLanguage,
            onSelectNativeLanguage = { native ->
                progressState.updateNativeLanguage(native)
            }
        )
    } else if (!progressState.hasSelectedInitialLanguage) {
        InitialLanguageDialog(
            strings = strings,
            nativeLanguage = progressState.nativeLanguage,
            onSelectLanguage = { lang ->
                progressState.selectInitialLanguage(lang)
            }
        )
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
            (configuration.screenWidthDp > configuration.screenHeightDp)

    val backdropLayer = rememberGraphicsLayer()
    val currentSurfaceBg = SurfaceBg

    Scaffold(
        containerColor = SurfaceBg
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        backdropLayer.record {
                            drawRect(currentSurfaceBg)
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(backdropLayer)
                    }
            ) {
            when (activeBottomTab) {
                0 -> {
                    if (isLandscape) {
                        // Fold / Tablet Landscape (na sirku): 2 sloupce vedle sebe (Plnohodnotny Dashboard vlevo, Balicky vpravo)
                        val allLanguageStats = remember(progressState.srsRevision, studyDirection, progressState.nativeLanguage) {
                            LearningLanguage.entries.filter { it != progressState.nativeLanguage }.map { progressState.getLanguageCompleteStats(it) }
                        }
                        val activeLangStats = allLanguageStats.firstOrNull { it.language == selectedLanguage }
                            ?: allLanguageStats.first()

                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            // Levy sloupec: Hlavicka, denni cil, rychly start, statistiky a prehled jazyku
                            val landscapeListState = rememberLazyListState()
                            val isLandscapeHeaderVisible by remember {
                                derivedStateOf { landscapeListState.firstVisibleItemIndex == 0 }
                            }
                            LazyColumn(
                                state = landscapeListState,
                                modifier = Modifier
                                    .weight(0.92f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    DeckHeaderRow(
                                        selectedLanguage = selectedLanguage,
                                        strings = strings,
                                        animateWave = isLandscapeHeaderVisible,
                                        onOpenLeaderboard = {
                                            activeBottomTab = 1
                                        },
                                        onOpenSettings = {
                                            activeBottomTab = 2
                                        }
                                    )
                                }

                    val pendingOta = if (BuildConfig.ENABLE_OTA_UPDATES) progressState.availableOtaRelease else null
                    if (pendingOta != null && !progressState.otaBannerDismissed) {
                        item {
                            OtaUpdateBannerCard(
                                strings = strings,
                                newVersionName = pendingOta.versionName,
                                onUpdateClick = { progressState.openOtaModal() },
                                onDismissClick = { progressState.dismissOtaBanner() }
                            )
                        }
                    }

                    item {
                        DeckGoalIndicatorCard(
                            strings = strings,
                            nativeLanguage = progressState.nativeLanguage,
                            selectedLanguage = selectedLanguage,
                            selectedLevel = selectedLevel,
                            studyDirection = studyDirection,
                            completedTodayWords = completedTodayWords,
                            dailyGoalWords = dailyGoalWords,
                            streakDays = progressState.streakDays,
                            isGoalReached = isGoalReached,
                            goalProgressFraction = goalProgressFraction,
                            goalBonusXp = progressState.todayGoalBonusXp,
                            totalBonusXp = progressState.todayTotalBonusXp,
                            onSelectLanguage = { lang ->
                                progressState.updateSelectedLanguage(lang)
                            },
                            onSelectLevel = { level ->
                                progressState.updateSelectedCefrLevel(level)
                            },
                            onSelectDirection = { direction ->
                                progressState.updateStudyDirection(direction)
                            },
                            onOpenStats = { activeBottomTab = 1 }
                        )
                    }

                    if (recommendedPair != null) {
                        item {
                            LandscapeQuickResumeCard(
                                deck = recommendedPair.first,
                                summary = recommendedPair.second,
                                strings = strings,
                                onClick = { onSelectDeck(recommendedPair.first) }
                            )
                        }
                    }

                    item {
                        LandscapeQuickStatsCard(
                            strings = strings,
                            selectedLanguage = selectedLanguage,
                            studyDirection = studyDirection,
                            streakDays = progressState.streakDays,
                            accuracyPercent = progressState.accuracyPercent,
                            totalSpokenCorrect = progressState.totalSpokenCorrect,
                            activeLangStats = activeLangStats,
                            onOpenStats = { activeBottomTab = 1 }
                        )
                    }

                    item {
                        LandscapeLanguagesCard(
                            strings = strings,
                            selectedLanguage = selectedLanguage,
                            studyDirection = studyDirection,
                            languageStats = allLanguageStats,
                            onSelectLanguage = { lang ->
                                progressState.updateSelectedLanguage(lang)
                            }
                        )
                    }
                }

                // Pravy sloupec: Seznam tematickych balicku
                LazyColumn(
                    modifier = Modifier
                        .weight(1.08f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            text = if (strings.isCzech) "Tematické balíčky" else "Topic Decks",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    items(filteredDecks, key = { it.id }) { deck ->
                        val memorySummary = remember(deck.id, progressState.srsRevision, studyDirection) {
                            progressState.getDeckMemorySummary(deck)
                        }
                        DeckCard(
                            deck = deck,
                            strings = strings,
                            memorySummary = memorySummary,
                            onClick = { onSelectDeck(deck) }
                        )
                    }
                }
            }
        } else {
            // Portrait (na vysku): Nechano plne roztazene pres celou sirku podle zadani
            val isPortraitHeaderVisible by remember {
                derivedStateOf { portraitListState.firstVisibleItemIndex == 0 }
            }
            LazyColumn(
                state = portraitListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = innerPadding.calculateTopPadding() + 18.dp,
                    bottom = innerPadding.calculateBottomPadding() + 115.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    DeckHeaderRow(
                        selectedLanguage = selectedLanguage,
                        strings = strings,
                        animateWave = isPortraitHeaderVisible
                    )
                }

                val pendingOta = if (BuildConfig.ENABLE_OTA_UPDATES) progressState.availableOtaRelease else null
                if (pendingOta != null && !progressState.otaBannerDismissed) {
                    item {
                        OtaUpdateBannerCard(
                            strings = strings,
                            newVersionName = pendingOta.versionName,
                            onUpdateClick = { progressState.openOtaModal() },
                            onDismissClick = { progressState.dismissOtaBanner() }
                        )
                    }
                }

                item {
                    DeckGoalIndicatorCard(
                        strings = strings,
                        nativeLanguage = progressState.nativeLanguage,
                        selectedLanguage = selectedLanguage,
                        selectedLevel = selectedLevel,
                        studyDirection = studyDirection,
                        completedTodayWords = completedTodayWords,
                        dailyGoalWords = dailyGoalWords,
                        streakDays = progressState.streakDays,
                        isGoalReached = isGoalReached,
                        goalProgressFraction = goalProgressFraction,
                        goalBonusXp = progressState.todayGoalBonusXp,
                        totalBonusXp = progressState.todayTotalBonusXp,
                        onSelectLanguage = { lang ->
                            progressState.updateSelectedLanguage(lang)
                        },
                        onSelectLevel = { level ->
                            progressState.updateSelectedCefrLevel(level)
                        },
                        onSelectDirection = { direction ->
                            progressState.updateStudyDirection(direction)
                        },
                        onOpenStats = { activeBottomTab = 1 }
                    )
                }

                items(filteredDecks, key = { it.id }) { deck ->
                    val memorySummary = remember(deck.id, progressState.srsRevision, studyDirection) {
                        progressState.getDeckMemorySummary(deck)
                    }
                    DeckCard(
                        deck = deck,
                        strings = strings,
                        memorySummary = memorySummary,
                        onClick = { onSelectDeck(deck) }
                    )
                }
            }
        }
    }
    1 -> {
            StatsTabContent(
                progressState = progressState,
                onOpenCompleteStats = { showCompleteStatsDialog = true },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
            )
        }
        2 -> {
            SettingsTabContent(
                progressState = progressState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
            )
        }
    }
    } // end backdropLayer recording Box

    // Real subtle Gaussian blur starting tightly above the floating bar (~8dp above)
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val blurRegionHeight = navBottomPadding + 88.dp
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(blurRegionHeight)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                val featherPx = 12.dp.toPx()
                val featherFrac = (featherPx / size.height).coerceIn(0.05f, 0.30f)
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        featherFrac to Color.Black,
                        1.0f to Color.Black
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .blur(radius = 5.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                .drawBehind {
                    val fullHeight = backdropLayer.size.height.toFloat()
                    if (fullHeight > 0f) {
                        val offsetY = fullHeight - size.height
                        translate(top = -offsetY) {
                            drawLayer(backdropLayer)
                        }
                    }
                }
        )
    }

    // Apple Floating Glass Bar
    AppleFloatingGlassBar(
        selectedTab = activeBottomTab,
        onSelectTab = { idx ->
            if (idx == 0 && activeBottomTab == 0) {
                coroutineScope.launch {
                    portraitListState.animateScrollToItem(0)
                }
            }
            activeBottomTab = idx
        },
        onStartPractice = {
            // ⚡ Trénink: Rychlý start procvičování doporučeného balíčku / posun na další lekci
            val targetDeck = recommendedPair?.first ?: filteredDecks.firstOrNull()
            if (targetDeck != null) {
                if (selectedLevel != null && targetDeck.level != selectedLevel) {
                    progressState.updateSelectedCefrLevel(targetDeck.level)
                }
                progressState.updateLastStudiedDeck(targetDeck.id)
                onSelectDeck(targetDeck)
            }
        },
        isCzech = strings.isCzech,
        reviewBadgeCount = if (isGoalReached) 0 else remainingWords,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    )

    AppleCompleteStatsDialog(
        visible = showCompleteStatsDialog,
        progressState = progressState,
        onOpenLeaderboard = {
            showCompleteStatsDialog = false
            activeBottomTab = 1
        },
        onDismiss = {
            showCompleteStatsDialog = false
        }
    )
}
}
}

@Composable
private fun OtaUpdateBannerCard(
    strings: UiStrings,
    newVersionName: String,
    onUpdateClick: () -> Unit,
    onDismissClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = AppleGreenTint,
        border = BorderStroke(1.dp, AppleGreen.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onUpdateClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AppleGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDownload,
                        contentDescription = null,
                        tint = AppleGreen,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = if (strings.isCzech) "Nová verze v$newVersionName" else "New version v$newVersionName",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    Text(
                        text = if (strings.isCzech) "Klepni pro stažení OTA aktualizace" else "Tap to download OTA update",
                        fontSize = 11.sp,
                        color = AppleGreenDark,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = AppleGreen
                ) {
                    Text(
                        text = if (strings.isCzech) "Aktualizovat" else "Update",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                IconButton(
                    onClick = onDismissClick,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LingoWordsHeaderMark(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(36.dp)) {
        val w = size.width
        val h = size.height
        val corner = CornerRadius(w * 0.14f, w * 0.14f)
        val cardW = w * 0.52f
        val cardH = h * 0.72f

        // Back frosted glass flashcard (tilted -13 deg, without circular wrapper)
        rotate(degrees = -13f, pivot = Offset(w * 0.42f, h * 0.50f)) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        AppleBlue.copy(alpha = 0.28f),
                        AppleIndigo.copy(alpha = 0.38f)
                    )
                ),
                topLeft = Offset(w * 0.15f, h * 0.12f),
                size = Size(cardW, cardH),
                cornerRadius = corner
            )
            drawRoundRect(
                color = AppleBlue.copy(alpha = 0.45f),
                topLeft = Offset(w * 0.15f, h * 0.12f),
                size = Size(cardW, cardH),
                cornerRadius = corner,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Front white flashcard + 4-point star emblem (tilted +4 deg)
        rotate(degrees = 4f, pivot = Offset(w * 0.56f, h * 0.54f)) {
            drawRoundRect(
                color = Color(0x22002B66),
                topLeft = Offset(w * 0.31f, h * 0.20f),
                size = Size(cardW, cardH),
                cornerRadius = corner
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.30f, h * 0.16f),
                size = Size(cardW, cardH),
                cornerRadius = corner
            )
            drawRoundRect(
                color = CardBorderGray.copy(alpha = 0.75f),
                topLeft = Offset(w * 0.30f, h * 0.16f),
                size = Size(cardW, cardH),
                cornerRadius = corner,
                style = Stroke(width = 0.75.dp.toPx())
            )

            val cx = w * 0.56f
            val cy = h * 0.52f
            val r = w * 0.21f
            val ri = w * 0.052f
            val starPath = Path().apply {
                moveTo(cx, cy - r)
                lineTo(cx + ri, cy - ri)
                lineTo(cx + r, cy)
                lineTo(cx + ri, cy + ri)
                lineTo(cx, cy + r)
                lineTo(cx - ri, cy + ri)
                lineTo(cx - r, cy)
                lineTo(cx - ri, cy - ri)
                close()
            }
            drawPath(
                path = starPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF007AFF), Color(0xFF5856D6)),
                    start = Offset(cx - r, cy - r),
                    end = Offset(cx + r, cy + r)
                )
            )
        }
    }
}

@Composable
private fun WavingLanguageFlagBackdrop(
    selectedLanguage: LearningLanguage,
    modifier: Modifier = Modifier,
    animateWave: Boolean = true
) {
    // Battery optimization: animate wave smoothly when visible, pause when scrolled off-screen
    val wavePhase: Float = if (animateWave) {
        val infiniteTransition = rememberInfiniteTransition(label = "headerFlagWave")
        val phase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "headerFlagWavePhase"
        )
        phase
    } else {
        0.85f
    }

    val reusableRibbonPath = remember { Path() }

    Crossfade(
        targetState = selectedLanguage,
        animationSpec = tween(durationMillis = 420),
        modifier = modifier,
        label = "headerFlagCrossfade"
    ) { language ->
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val dark = isDarkThemeActive
            val whiteBeamAlpha = if (dark) 0.16f else 0.44f
            val whiteCenterAlpha = if (dark) 0.15f else 0.54f
            val ribbonGain = if (dark) 0.14f else 0.10f
            val amp = (h * 0.068f).coerceAtLeast(3.dp.toPx())
            val steps = 28

            fun waveY(xFrac: Float, baseY: Float, phaseShift: Float = 0f): Float {
                return baseY + sin(xFrac * 2f * PI.toFloat() * 1.45f - wavePhase + phaseShift) * amp
            }

            fun horizontalWaveRibbon(
                topFrac: Float,
                bottomFrac: Float,
                phaseShift: Float = 0f
            ): Path {
                reusableRibbonPath.reset()
                for (i in 0..steps) {
                    val f = i / steps.toFloat()
                    val x = w * f
                    val y = waveY(f, h * topFrac, phaseShift)
                    if (i == 0) reusableRibbonPath.moveTo(x, y) else reusableRibbonPath.lineTo(x, y)
                }
                for (i in steps downTo 0) {
                    val f = i / steps.toFloat()
                    val x = w * f
                    val y = waveY(f, h * bottomFrac, phaseShift + 0.35f)
                    reusableRibbonPath.lineTo(x, y)
                }
                reusableRibbonPath.close()
                return reusableRibbonPath
            }

            fun verticalWaveRibbon(
                leftFrac: Float,
                rightFrac: Float,
                tiltFrac: Float = 0.055f,
                phaseShift: Float = 0f
            ): Path {
                reusableRibbonPath.reset()
                for (i in 0..steps) {
                    val yf = i / steps.toFloat()
                    val ripple = sin(yf * PI.toFloat() * 1.4f - wavePhase + phaseShift) * (w * 0.022f)
                    val x = w * (leftFrac + (yf - 0.5f) * tiltFrac) + ripple
                    val y = h * yf
                    if (i == 0) reusableRibbonPath.moveTo(x, y) else reusableRibbonPath.lineTo(x, y)
                }
                for (i in steps downTo 0) {
                    val yf = i / steps.toFloat()
                    val ripple = sin(yf * PI.toFloat() * 1.4f - wavePhase + phaseShift + 0.5f) * (w * 0.022f)
                    val x = w * (rightFrac + (yf - 0.5f) * tiltFrac) + ripple
                    val y = h * yf
                    reusableRibbonPath.lineTo(x, y)
                }
                reusableRibbonPath.close()
                return reusableRibbonPath
            }

            when (language) {
                LearningLanguage.ENGLISH -> {
                    val ukBlue = Color(0xFF012169)
                    val ukRed = Color(0xFFC8102E)

                    // Soft Royal Blue sea wash
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                ukBlue.copy(alpha = 0.16f),
                                ukBlue.copy(alpha = 0.22f),
                                ukBlue.copy(alpha = 0.14f)
                            ),
                            start = Offset(0f, waveY(0f, h * 0.15f)),
                            end = Offset(w, waveY(1f, h * 0.85f))
                        )
                    )
                    // Soft diagonal St. Andrew (white) & St. Patrick (red) glow beams
                    val diagShift = sin(wavePhase) * (h * 0.07f)
                    drawLine(
                        color = Color.White.copy(alpha = whiteBeamAlpha),
                        start = Offset(0f, -h * 0.08f + diagShift),
                        end = Offset(w, h * 1.08f - diagShift),
                        strokeWidth = h * 0.30f
                    )
                    drawLine(
                        color = Color.White.copy(alpha = whiteBeamAlpha),
                        start = Offset(0f, h * 1.08f - diagShift),
                        end = Offset(w, -h * 0.08f + diagShift),
                        strokeWidth = h * 0.30f
                    )
                    drawLine(
                        color = ukRed.copy(alpha = if (dark) 0.24f else 0.17f),
                        start = Offset(0f, -h * 0.08f + diagShift),
                        end = Offset(w, h * 1.08f - diagShift),
                        strokeWidth = h * 0.12f
                    )
                    drawLine(
                        color = ukRed.copy(alpha = if (dark) 0.24f else 0.17f),
                        start = Offset(0f, h * 1.08f - diagShift),
                        end = Offset(w, -h * 0.08f + diagShift),
                        strokeWidth = h * 0.12f
                    )
                    // Soft waving St. George cross halo & crimson ribbon
                    drawPath(
                        path = horizontalWaveRibbon(0.32f, 0.68f, phaseShift = 0.2f),
                        color = Color.White.copy(alpha = whiteBeamAlpha)
                    )
                    drawPath(
                        path = verticalWaveRibbon(0.37f, 0.49f, tiltFrac = 0.03f, phaseShift = 0.4f),
                        color = Color.White.copy(alpha = whiteBeamAlpha * 0.9f)
                    )
                    drawPath(
                        path = horizontalWaveRibbon(0.41f, 0.59f, phaseShift = 0.25f),
                        color = ukRed.copy(alpha = if (dark) 0.30f else 0.22f)
                    )
                    drawPath(
                        path = verticalWaveRibbon(0.405f, 0.455f, tiltFrac = 0.03f, phaseShift = 0.45f),
                        color = ukRed.copy(alpha = if (dark) 0.28f else 0.20f)
                    )
                }

                LearningLanguage.SPANISH -> {
                    val esRed = Color(0xFFC60B1E)
                    val esGold = Color(0xFFFFC400)
                    val shift = sin(wavePhase) * 0.04f

                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to esRed.copy(alpha = if (dark) 0.28f else 0.22f),
                                (0.26f + shift) to esRed.copy(alpha = if (dark) 0.24f else 0.18f),
                                (0.36f + shift) to esGold.copy(alpha = if (dark) 0.26f else 0.30f),
                                (0.64f - shift) to esGold.copy(alpha = if (dark) 0.28f else 0.32f),
                                (0.74f - shift) to esRed.copy(alpha = if (dark) 0.24f else 0.18f),
                                1.0f to esRed.copy(alpha = if (dark) 0.28f else 0.22f)
                            )
                        )
                    )
                    drawPath(
                        path = horizontalWaveRibbon(-0.08f, 0.29f, phaseShift = 0f),
                        color = esRed.copy(alpha = ribbonGain + 0.04f)
                    )
                    drawPath(
                        path = horizontalWaveRibbon(0.28f, 0.72f, phaseShift = 0.3f),
                        color = esGold.copy(alpha = ribbonGain + 0.08f)
                    )
                    drawPath(
                        path = horizontalWaveRibbon(0.71f, 1.08f, phaseShift = 0.6f),
                        color = esRed.copy(alpha = ribbonGain + 0.04f)
                    )
                }

                LearningLanguage.GERMAN -> {
                    val deBlack = if (dark) Color(0xFF4A4A55) else Color(0xFF1C1C22)
                    val deRed = Color(0xFFDD0000)
                    val deGold = Color(0xFFFFCE00)
                    val shift = sin(wavePhase) * 0.04f

                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to deBlack.copy(alpha = if (dark) 0.24f else 0.13f),
                                (0.31f + shift) to deBlack.copy(alpha = if (dark) 0.20f else 0.12f),
                                (0.40f + shift) to deRed.copy(alpha = if (dark) 0.28f else 0.22f),
                                (0.63f - shift) to deRed.copy(alpha = if (dark) 0.28f else 0.22f),
                                (0.72f - shift) to deGold.copy(alpha = if (dark) 0.26f else 0.32f),
                                1.0f to deGold.copy(alpha = if (dark) 0.24f else 0.28f)
                            )
                        )
                    )
                    drawPath(
                        path = horizontalWaveRibbon(-0.08f, 0.34f, phaseShift = 0f),
                        color = deBlack.copy(alpha = if (dark) 0.14f else 0.08f)
                    )
                    drawPath(
                        path = horizontalWaveRibbon(0.33f, 0.67f, phaseShift = 0.35f),
                        color = deRed.copy(alpha = ribbonGain + 0.08f)
                    )
                    drawPath(
                        path = horizontalWaveRibbon(0.66f, 1.08f, phaseShift = 0.7f),
                        color = deGold.copy(alpha = ribbonGain + 0.10f)
                    )
                }

                LearningLanguage.FRENCH -> {
                    val frBlue = Color(0xFF0055A4)
                    val frRed = Color(0xFFEF4135)
                    val shift = sin(wavePhase) * 0.03f

                    drawRect(
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0.0f to frBlue.copy(alpha = if (dark) 0.32f else 0.24f),
                                (0.31f + shift) to frBlue.copy(alpha = if (dark) 0.26f else 0.19f),
                                (0.43f + shift) to Color.White.copy(alpha = whiteCenterAlpha),
                                (0.57f - shift) to Color.White.copy(alpha = whiteCenterAlpha),
                                (0.69f - shift) to frRed.copy(alpha = if (dark) 0.26f else 0.19f),
                                1.0f to frRed.copy(alpha = if (dark) 0.32f else 0.24f)
                            ),
                            start = Offset(0f, waveY(0f, h * 0.30f)),
                            end = Offset(w, waveY(1f, h * 0.70f))
                        )
                    )
                    drawPath(
                        path = verticalWaveRibbon(-0.04f, 0.35f, tiltFrac = 0.06f, phaseShift = 0f),
                        color = frBlue.copy(alpha = 0.08f)
                    )
                    drawPath(
                        path = verticalWaveRibbon(0.33f, 0.67f, tiltFrac = 0.06f, phaseShift = 0.4f),
                        color = Color.White.copy(alpha = if (dark) 0.08f else 0.16f)
                    )
                    drawPath(
                        path = verticalWaveRibbon(0.65f, 1.04f, tiltFrac = 0.06f, phaseShift = 0.8f),
                        color = frRed.copy(alpha = 0.08f)
                    )
                }

                LearningLanguage.ITALIAN -> {
                    val itGreen = Color(0xFF009246)
                    val itRed = Color(0xFFCE2B37)
                    val shift = sin(wavePhase) * 0.03f

                    drawRect(
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0.0f to itGreen.copy(alpha = if (dark) 0.30f else 0.23f),
                                (0.31f + shift) to itGreen.copy(alpha = if (dark) 0.24f else 0.18f),
                                (0.43f + shift) to Color.White.copy(alpha = whiteCenterAlpha),
                                (0.57f - shift) to Color.White.copy(alpha = whiteCenterAlpha),
                                (0.69f - shift) to itRed.copy(alpha = if (dark) 0.26f else 0.19f),
                                1.0f to itRed.copy(alpha = if (dark) 0.32f else 0.24f)
                            ),
                            start = Offset(0f, waveY(0f, h * 0.30f)),
                            end = Offset(w, waveY(1f, h * 0.70f))
                        )
                    )
                    drawPath(
                        path = verticalWaveRibbon(-0.04f, 0.35f, tiltFrac = 0.06f, phaseShift = 0f),
                        color = itGreen.copy(alpha = 0.08f)
                    )
                    drawPath(
                        path = verticalWaveRibbon(0.33f, 0.67f, tiltFrac = 0.06f, phaseShift = 0.4f),
                        color = Color.White.copy(alpha = if (dark) 0.08f else 0.16f)
                    )
                    drawPath(
                        path = verticalWaveRibbon(0.65f, 1.04f, tiltFrac = 0.06f, phaseShift = 0.8f),
                        color = itRed.copy(alpha = 0.08f)
                    )
                }

                LearningLanguage.PORTUGUESE -> {
                    val ptGreen = Color(0xFF046A38)
                    val ptRed = Color(0xFFDA291C)
                    val ptYellow = Color(0xFFFFD100)
                    val shift = sin(wavePhase) * 0.03f

                    drawRect(
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0.0f to ptGreen.copy(alpha = if (dark) 0.32f else 0.25f),
                                (0.38f + shift) to ptGreen.copy(alpha = if (dark) 0.28f else 0.20f),
                                (0.42f + shift) to ptRed.copy(alpha = if (dark) 0.28f else 0.20f),
                                1.0f to ptRed.copy(alpha = if (dark) 0.34f else 0.26f)
                            ),
                            start = Offset(0f, waveY(0f, h * 0.30f)),
                            end = Offset(w, waveY(1f, h * 0.70f))
                        )
                    )
                    drawPath(
                        path = verticalWaveRibbon(-0.04f, 0.42f, tiltFrac = 0.06f, phaseShift = 0f),
                        color = ptGreen.copy(alpha = 0.08f)
                    )
                    drawPath(
                        path = verticalWaveRibbon(0.38f, 1.04f, tiltFrac = 0.06f, phaseShift = 0.5f),
                        color = ptRed.copy(alpha = 0.08f)
                    )
                    drawCircle(
                        color = ptYellow.copy(alpha = if (dark) 0.22f else 0.18f),
                        radius = h * 0.24f,
                        center = Offset(w * (0.40f + shift * 0.5f), waveY(0.40f, h * 0.50f))
                    )
                }

                LearningLanguage.CZECH -> {
                    val czBlue = Color(0xFF11457E)
                    val czRed = Color(0xFFD7141A)
                    val shift = sin(wavePhase) * 0.04f

                    // Soft vertical base gradient reflecting Czech tricolor tones (top white, bottom red)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.White.copy(alpha = if (dark) 0.24f else 0.30f),
                                (0.44f + shift) to Color.White.copy(alpha = if (dark) 0.18f else 0.24f),
                                (0.52f - shift) to czRed.copy(alpha = if (dark) 0.22f else 0.18f),
                                1.0f to czRed.copy(alpha = if (dark) 0.28f else 0.24f)
                            )
                        )
                    )

                    // Top white ribbon waving smoothly
                    drawPath(
                        path = horizontalWaveRibbon(-0.08f, 0.52f, phaseShift = 0f),
                        color = Color.White.copy(alpha = if (dark) 0.20f else 0.26f)
                    )

                    // Bottom red ribbon waving smoothly
                    drawPath(
                        path = horizontalWaveRibbon(0.48f, 1.08f, phaseShift = 0.35f),
                        color = czRed.copy(alpha = ribbonGain + 0.10f)
                    )

                    // Dynamic waving blue wedge (klín) from left edge to center tip
                    // Top edge goes from (0, -0.04*h) to (tipX, 0.50*h), bottom edge goes from (tipX, 0.50*h) to (0, 1.04*h)
                    val tipX = w * (0.48f + sin(wavePhase * 0.9f) * 0.025f)
                    reusableRibbonPath.reset()
                    reusableRibbonPath.moveTo(0f, waveY(0f, -h * 0.04f, phaseShift = 0f))
                    for (i in 0..steps) {
                        val f = i / steps.toFloat()
                        val x = tipX * f
                        val baseY = h * (-0.04f + 0.54f * f)
                        val y = waveY(f * 0.48f, baseY, phaseShift = 0.2f * f)
                        reusableRibbonPath.lineTo(x, y)
                    }
                    for (i in steps downTo 0) {
                        val f = i / steps.toFloat()
                        val x = tipX * f
                        val baseY = h * (1.04f - 0.54f * f)
                        val y = waveY(f * 0.48f, baseY, phaseShift = 0.35f + 0.2f * f)
                        reusableRibbonPath.lineTo(x, y)
                    }
                    reusableRibbonPath.close()
                    drawPath(
                        path = reusableRibbonPath,
                        color = czBlue.copy(alpha = if (dark) 0.38f else 0.32f)
                    )
                }
            }

            // Moving diagonal silk-fold highlights (creates realistic 3D cloth wave shimmer)
            val sheenMax = if (dark) 0.10f else 0.24f
            val sheenStops = Array(8) { idx ->
                val f = idx / 7f
                val crest = ((sin(f * 2f * PI.toFloat() * 1.45f - wavePhase) + 1f) * 0.5f)
                f to Color.White.copy(alpha = 0.01f + crest * sheenMax)
            }
            drawRect(
                brush = Brush.linearGradient(
                    colorStops = sheenStops,
                    start = Offset(0f, 0f),
                    end = Offset(w, h * 0.45f)
                )
            )

            // Soft feathered fade on top/bottom & left/right edges so flag shines broadly above & below header
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        0.22f to Color.White.copy(alpha = 0.85f),
                        0.40f to Color.White,
                        0.58f to Color.White,
                        0.80f to Color.White.copy(alpha = 0.45f),
                        1.0f to Color.Transparent
                    )
                ),
                blendMode = BlendMode.DstIn
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        0.04f to Color.White.copy(alpha = 0.72f),
                        0.18f to Color.White,
                        0.86f to Color.White.copy(alpha = 0.88f),
                        1.0f to Color.Transparent
                    )
                ),
                blendMode = BlendMode.DstIn
            )
        }
    }
}

@Composable
private fun DeckHeaderRow(
    selectedLanguage: LearningLanguage,
    strings: UiStrings,
    animateWave: Boolean = true,
    onOpenLeaderboard: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        contentAlignment = Alignment.Center
    ) {
        WavingLanguageFlagBackdrop(
            selectedLanguage = selectedLanguage,
            animateWave = animateWave,
            modifier = Modifier
                .matchParentSize()
                .layout { measurable, constraints ->
                    val extraW = 24.dp.roundToPx()
                    val extraTop = 44.dp.roundToPx()
                    val extraBottom = 46.dp.roundToPx()
                    val expandedW = (constraints.maxWidth + extraW * 2).coerceAtLeast(1)
                    val expandedH = (constraints.maxHeight + extraTop + extraBottom).coerceAtLeast(1)
                    val placeable = measurable.measure(Constraints.fixed(expandedW, expandedH))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(-extraW, -extraTop)
                    }
                }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LingoWordsHeaderMark()
                Text(
                    text = strings.appHeaderTitle,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark,
                    letterSpacing = (-0.5).sp
                )
            }
        }
    }
}

@Composable
private fun FilterDropdownPill(
    label: String,
    leadingBadge: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    var fontSizeSp by remember(label, screenWidthDp) { mutableFloatStateOf(12f) }

    Surface(
        shape = CircleShape,
        color = SurfaceBg,
        border = BorderStroke(0.75.dp, CardBorderGray.copy(alpha = 0.85f)),
        modifier = modifier
            .height(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
        ) {
            if (leadingBadge != null) {
                leadingBadge()
            }
            Text(
                text = label,
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextDark,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
                onTextLayout = { result ->
                    if (result.hasVisualOverflow && fontSizeSp > 8.5f) {
                        fontSizeSp = (fontSizeSp - 0.5f).coerceAtLeast(8.5f)
                    }
                }
            )
            Text(
                text = "▾",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = AppleBlue
            )
        }
    }
}

@Composable
private fun ModernDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 8.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = cz.slovickaspeak.app.ui.theme.isDarkThemeActive
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = offset,
        shape = RoundedCornerShape(18.dp),
        containerColor = if (isDark) Color(0xFF242428) else Color.White,
        tonalElevation = 0.dp,
        shadowElevation = 14.dp,
        border = BorderStroke(
            width = if (isDark) 0.75.dp else 0.5.dp,
            color = if (isDark) Color(0x35FFFFFF) else CardBorderGray.copy(alpha = 0.75f)
        ),
        modifier = modifier
            .widthIn(min = 185.dp)
            .padding(vertical = 4.dp),
        content = content
    )
}

@Composable
private fun ModernDropdownMenuItem(
    text: String,
    leadingBadge: (@Composable () -> Unit)? = null,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = cz.slovickaspeak.app.ui.theme.isDarkThemeActive
    DropdownMenuItem(
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    if (leadingBadge != null) {
                        leadingBadge()
                    }
                    Text(
                        text = text,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) AppleBlue else TextDark
                    )
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = AppleBlue,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        },
        onClick = onClick,
        modifier = modifier
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isSelected) {
                    if (isDark) Color(0xFF142C48) else AppleBlue.copy(alpha = 0.12f)
                } else Color.Transparent
            ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
    )
}

@Composable
private fun DeckGoalIndicatorCard(
    strings: UiStrings,
    nativeLanguage: LearningLanguage = LearningLanguage.CZECH,
    selectedLanguage: LearningLanguage,
    selectedLevel: CefrLevel?,
    studyDirection: StudyDirection,
    completedTodayWords: Int,
    dailyGoalWords: Int,
    streakDays: Int = 0,
    isGoalReached: Boolean,
    goalProgressFraction: Float,
    goalBonusXp: Int = 0,
    totalBonusXp: Int = 0,
    onSelectLanguage: (LearningLanguage) -> Unit,
    onSelectLevel: (CefrLevel?) -> Unit,
    onSelectDirection: (StudyDirection) -> Unit,
    onOpenStats: () -> Unit
) {
    var languageDropdownExpanded by remember { mutableStateOf(false) }
    var levelDropdownExpanded by remember { mutableStateOf(false) }
    var directionDropdownExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = CardSurface,
        border = BorderStroke(0.5.dp, CardBorderGray.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(26.dp), spotColor = Color.Black.copy(alpha = 0.05f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val screenWidthDp = LocalConfiguration.current.screenWidthDp
            val pillWidthDp = ((screenWidthDp - 80) / 3).dp
            val menuWidthDp = 185.dp
            val centerOffsetXDp = (pillWidthDp - menuWidthDp) / 2
            val rightOffsetXDp = pillWidthDp - menuWidthDp

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Learning Language Dropdown (equal 1/3 pill width)
                Box(modifier = Modifier.weight(1f)) {
                    FilterDropdownPill(
                        label = selectedLanguage.localizedTitle(strings.isCzech),
                        leadingBadge = { LanguageVisualBadge(language = selectedLanguage) },
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { languageDropdownExpanded = true }
                    )

                    ModernDropdownMenu(
                        expanded = languageDropdownExpanded,
                        onDismissRequest = { languageDropdownExpanded = false },
                        offset = DpOffset(0.dp, 8.dp)
                    ) {
                        LearningLanguage.entries.filter { it != nativeLanguage }.forEach { lang ->
                            ModernDropdownMenuItem(
                                text = lang.localizedTitle(strings.isCzech),
                                leadingBadge = { LanguageVisualBadge(language = lang) },
                                isSelected = selectedLanguage == lang,
                                onClick = {
                                    onSelectLanguage(lang)
                                    languageDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                // Study Direction Dropdown (CZ -> EN / EN -> CZ / Mix)
                Box(modifier = Modifier.weight(1f)) {
                    FilterDropdownPill(
                        label = studyDirection.shortLabel(selectedLanguage, nativeLanguage),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { directionDropdownExpanded = true }
                    )

                    ModernDropdownMenu(
                        expanded = directionDropdownExpanded,
                        onDismissRequest = { directionDropdownExpanded = false },
                        offset = DpOffset(centerOffsetXDp, 8.dp)
                    ) {
                        StudyDirection.entries.forEach { dir ->
                            ModernDropdownMenuItem(
                                text = dir.localizedDescription(strings.isCzech, selectedLanguage, nativeLanguage),
                                isSelected = studyDirection == dir,
                                onClick = {
                                    onSelectDirection(dir)
                                    directionDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                // CEFR Level Dropdown (equal 1/3 pill width, compact A1-C2 label on pill)
                Box(modifier = Modifier.weight(1f)) {
                    FilterDropdownPill(
                        label = selectedLevel?.label ?: "A1–C2",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { levelDropdownExpanded = true }
                    )

                    ModernDropdownMenu(
                        expanded = levelDropdownExpanded,
                        onDismissRequest = { levelDropdownExpanded = false },
                        offset = DpOffset(rightOffsetXDp, 8.dp)
                    ) {
                        ModernDropdownMenuItem(
                            text = strings.allLevelsLabel,
                            isSelected = selectedLevel == null,
                            onClick = {
                                onSelectLevel(null)
                                levelDropdownExpanded = false
                            }
                        )
                        CefrLevel.entries.forEach { level ->
                            ModernDropdownMenuItem(
                                text = "${level.label} • ${level.localizedDescription(strings.isCzech)}",
                                isSelected = selectedLevel == level,
                                onClick = {
                                    onSelectLevel(level)
                                    levelDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            val isOverachiever = completedTodayWords > dailyGoalWords
            val haptic = LocalHapticFeedback.current
            var prevGoalReached by remember { mutableStateOf(isGoalReached) }
            LaunchedEffect(isGoalReached) {
                if (isGoalReached && !prevGoalReached) {
                    try {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    } catch (_: Throwable) {}
                }
                prevGoalReached = isGoalReached
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            var screenVisitEpoch by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        screenVisitEpoch = SystemClock.uptimeMillis()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            val shimmerAnim = remember { Animatable(0f) }
            LaunchedEffect(isGoalReached, screenVisitEpoch) {
                if (isGoalReached) {
                    shimmerAnim.snapTo(0f)
                    shimmerAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 1800, easing = FastOutSlowInEasing)
                    )
                }
            }

            val remaining = (dailyGoalWords - completedTodayWords).coerceAtLeast(0)
            val progressPercent = if (dailyGoalWords > 0) ((completedTodayWords.toFloat() / dailyGoalWords) * 100f).toInt() else 0

            // Dynamic Island Capsule for Daily Goal & Streak
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SurfaceBg,
                border = BorderStroke(0.5.dp, CardBorderGray.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenStats
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Left: Streak Badge Pill
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (streakDays > 0) AppleOrange.copy(alpha = 0.14f) else Color.Transparent,
                            border = if (streakDays > 0) BorderStroke(0.5.dp, AppleOrange.copy(alpha = 0.35f)) else null,
                            modifier = Modifier.align(Alignment.CenterStart)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalFireDepartment,
                                    contentDescription = "Streak",
                                    tint = if (streakDays > 0) AppleOrange else TextMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (streakDays > 0) {
                                        if (strings.isCzech) "$streakDays d" else "${streakDays}d"
                                    } else {
                                        if (strings.isCzech) "0 d" else "0d"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (streakDays > 0) AppleOrange else TextMuted
                                )
                            }
                        }

                        // Center: Words Progress (Dynamic Island Pill) - EXACTLY ALIGNED WITH CS -> EN PILL ABOVE
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = when {
                                isOverachiever -> AppleOrange.copy(alpha = 0.12f)
                                isGoalReached -> AppleGreen.copy(alpha = 0.14f)
                                else -> CardElevatedSurface
                            },
                            border = BorderStroke(
                                0.5.dp,
                                when {
                                    isOverachiever -> AppleOrange.copy(alpha = 0.4f)
                                    isGoalReached -> AppleGreen.copy(alpha = 0.4f)
                                    else -> CardBorderGray.copy(alpha = 0.6f)
                                }
                            ),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "$completedTodayWords / $dailyGoalWords",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isOverachiever -> AppleOrange
                                        isGoalReached -> AppleGreen
                                        else -> TextDark
                                    }
                                )
                                Text(
                                    text = if (strings.isCzech) "slov" else "words",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextMuted
                                )
                            }
                        }

                        // Right: Status / Remaining / XP
                        Text(
                            text = when {
                                isOverachiever -> "+$totalBonusXp XP"
                                isGoalReached -> "+$goalBonusXp XP"
                                remaining in 1..9 -> if (strings.isCzech) "zbývá $remaining" else "$remaining left"
                                else -> "$progressPercent %"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isOverachiever -> AppleOrange
                                isGoalReached -> AppleGreen
                                remaining in 1..9 -> AppleIndigo
                                else -> AppleBlue
                            },
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }

                    // Sleek compact progress bar along bottom of island capsule (height 6.dp)
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(CardBorderGray.copy(alpha = 0.35f))
                    ) {
                        val barWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                        val activeFraction = goalProgressFraction.coerceIn(0f, 1f)
                        val activeWidthPx = barWidthPx * activeFraction
                        val bandWidth = (barWidthPx * 0.35f).coerceIn(180f, 700f)

                        val isAnimating = shimmerAnim.value in 0.001f..0.999f
                        val sweepCenter = if (isAnimating) {
                            val totalDistance = activeWidthPx + (2f * bandWidth)
                            -bandWidth + (shimmerAnim.value * totalDistance)
                        } else {
                            0f
                        }
                        val gradientStartX = if (isAnimating) sweepCenter - (bandWidth / 2f) else 0f
                        val gradientEndX = if (isAnimating) sweepCenter + (bandWidth / 2f) else activeWidthPx.coerceAtLeast(1f)

                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(activeFraction)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    when {
                                        isOverachiever -> {
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color(0xFFFFB300),
                                                    Color(0xFFFFE082),
                                                    AppleGreen,
                                                    AppleGreenDark
                                                ),
                                                startX = gradientStartX,
                                                endX = gradientEndX
                                            )
                                        }
                                        isGoalReached -> {
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    AppleGreenDark,
                                                    AppleGreen,
                                                    Color(0xFFA5D6A7),
                                                    AppleGreen
                                                ),
                                                startX = gradientStartX,
                                                endX = gradientEndX
                                            )
                                        }
                                        else -> {
                                            Brush.horizontalGradient(
                                                colors = listOf(AppleBlue, AppleIndigo)
                                            )
                                        }
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppleGoalSettingsDialog(
    currentGoal: Int,
    onSelectGoal: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = CardSurface,
            border = BorderStroke(0.5.dp, CardBorderGray),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(20.dp, RoundedCornerShape(26.dp), spotColor = Color.Black.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Nastavení",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(SurfaceBg)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Zavřít",
                            tint = TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Počet slovíček (denní cíl)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextDark
                    )
                    Text(
                        text = "Zvolte, kolik slovíček chcete v rámci cíle procvičit:",
                        fontSize = 13.sp,
                        color = TextMuted
                    )
                }

                // iOS Segmented Control for Word Count
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GoalOptions.forEach { option ->
                            val isSelected = currentGoal == option
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) CardSurface else Color.Transparent,
                                shadowElevation = if (isSelected) 2.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectGoal(option) }
                            ) {
                                Text(
                                    text = "$option",
                                    color = if (isSelected) AppleBlue else TextDark,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 15.sp,
                                    modifier = Modifier
                                        .padding(vertical = 10.dp)
                                        .wrapContentWidth(Alignment.CenterHorizontally)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isDark = cz.slovickaspeak.app.ui.theme.isDarkThemeActive
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) TextDark else (if (isDark) CardSurface else Color.White),
        border = BorderStroke(0.5.dp, if (selected) TextDark else CardBorderGray),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) (if (isDark) Color.Black else Color.White) else TextDark,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun DeckCard(
    deck: VocabDeck,
    strings: UiStrings,
    memorySummary: DeckMemorySummary,
    onClick: () -> Unit
) {
    val levelColor = Color(deck.level.colorHex)
    val learnedAnyCount = memorySummary.learnedAnyCount
    val needsReviewCount = memorySummary.needsReviewCount
    val isMastered = memorySummary.isFullyMastered
    val retentionScore = memorySummary.retentionPercent

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CardSurface,
        border = BorderStroke(0.5.dp, CardBorderGray.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(5.dp, RoundedCornerShape(24.dp), spotColor = Color.Black.copy(alpha = 0.04f))
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Sleek circular vector icon container
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(levelColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    DeckVectorIcon(deck = deck, tint = levelColor)
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Header row: Level & metadata dots
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = levelColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = deck.level.label,
                                color = levelColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }

                        Text(
                            text = "•",
                            fontSize = 11.sp,
                            color = TextMuted
                        )

                        if (learnedAnyCount == 0) {
                            Text(
                                text = strings.wordsInDeck(deck.words.size),
                                fontSize = 12.sp,
                                color = TextMuted,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (isMastered) {
                            Text(
                                text = if (strings.isCzech) "${deck.words.size} zvládnuto" else "${deck.words.size} mastered",
                                fontSize = 12.sp,
                                color = AppleGreen,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            val statusText = if (strings.isCzech) {
                                if (memorySummary.masteredCount > 0) "${memorySummary.masteredCount} zvládnuto • ${memorySummary.learningCount} v tréninku"
                                else "$learnedAnyCount ze ${deck.words.size} v tréninku"
                            } else {
                                if (memorySummary.masteredCount > 0) "${memorySummary.masteredCount} mastered • ${memorySummary.learningCount} learning"
                                else "$learnedAnyCount of ${deck.words.size} in training"
                            }
                            Text(
                                text = statusText,
                                fontSize = 12.sp,
                                color = if (memorySummary.masteredCount > 0) AppleGreen else AppleOrange,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (needsReviewCount > 0) {
                            Text(
                                text = "•",
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                            Text(
                                text = if (strings.isCzech) "$needsReviewCount k opakování" else "$needsReviewCount to review",
                                color = AppleRed,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp
                            )
                        }
                    }

                    // Title
                    Text(
                        text = deck.localizedTitle(strings.isCzech),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextDark
                    )

                    // Subtitle
                    Text(
                        text = deck.localizedSubtitle(strings.isCzech),
                        fontSize = 12.sp,
                        color = TextMuted,
                        maxLines = 1
                    )
                }

                // Trailing progress indicator or chevron
                if (learnedAnyCount > 0) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "$retentionScore%",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isMastered -> AppleGreen
                                memorySummary.needsReviewCount > 0 && memorySummary.masteredCount == 0 && memorySummary.learningCount == 0 -> AppleRed
                                memorySummary.masteredCount > 0 -> AppleGreen
                                else -> AppleOrange
                            }
                        )
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = TextMuted.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(SurfaceBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Spustit lekci",
                            tint = TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Sleek multi-segmented docked memory retention bar
            if (learnedAnyCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .height(3.5.dp)
                        .clip(CircleShape)
                        .background(SurfaceBg),
                    horizontalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    if (memorySummary.masteredCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(memorySummary.masteredCount.toFloat())
                                .fillMaxHeight()
                                .background(AppleGreen)
                        )
                    }
                    if (memorySummary.learningCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(memorySummary.learningCount.toFloat())
                                .fillMaxHeight()
                                .background(AppleOrange)
                        )
                    }
                    if (memorySummary.needsReviewCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(memorySummary.needsReviewCount.toFloat())
                                .fillMaxHeight()
                                .background(AppleRed)
                        )
                    }
                    if (memorySummary.unseenCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(memorySummary.unseenCount.toFloat())
                                .fillMaxHeight()
                                .background(SurfaceBg)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DeckVectorIcon(
    deck: VocabDeck,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val idLower = deck.id.lowercase()
    val titleLower = deck.titleEn.lowercase()
    val titleCsLower = deck.title.lowercase()

    val iconVector: androidx.compose.ui.graphics.vector.ImageVector = when {
        idLower.contains("academic") || titleLower.contains("academic") || titleCsLower.contains("akademick") || idLower.contains("study") || titleLower.contains("study") ->
            Icons.Filled.School
        idLower.contains("mastery") || titleLower.contains("mastery") || titleCsLower.contains("mistrovsk") || idLower.contains("c2") || titleLower.contains("nuance") ->
            Icons.Filled.WorkspacePremium
        idLower.contains("society") || titleLower.contains("society") || idLower.contains("env") || titleLower.contains("environment") || titleLower.contains("global") || titleCsLower.contains("společnost") || titleCsLower.contains("prostředí") ->
            Icons.Filled.Public
        idLower.contains("law") || titleLower.contains("law") || titleCsLower.contains("právo") || titleLower.contains("legal") ->
            Icons.Filled.Gavel
        idLower.contains("irregular") || idLower.contains("grammar") ->
            Icons.Filled.Spellcheck
        idLower.contains("verb") || titleLower.contains("verb") || idLower.contains("routine") || titleLower.contains("routine") || idLower.contains("phrasal") || titleLower.contains("phrasal") ->
            Icons.Filled.Bolt
        idLower.contains("food") || titleLower.contains("food") || idLower.contains("restaurant") || titleLower.contains("restaurant") || idLower.contains("drink") || titleLower.contains("drink") || idLower.contains("tapas") ->
            Icons.Filled.Restaurant
        idLower.contains("travel") || titleLower.contains("travel") || idLower.contains("transport") || titleLower.contains("airport") || idLower.contains("vacation") || titleLower.contains("flight") ->
            Icons.Filled.Flight
        idLower.contains("animal") || titleLower.contains("animal") || idLower.contains("nature") || titleLower.contains("nature") ->
            Icons.Filled.Pets
        idLower.contains("family") || titleLower.contains("family") || idLower.contains("people") || titleLower.contains("people") || idLower.contains("human") ->
            Icons.Filled.Groups
        idLower.contains("phrase") || titleLower.contains("phrase") || idLower.contains("conversation") || titleLower.contains("talk") || idLower.contains("dialog") || idLower.contains("survival") ->
            Icons.Filled.ChatBubble
        idLower.contains("work") || titleLower.contains("work") || idLower.contains("business") || titleLower.contains("business") || idLower.contains("career") || titleLower.contains("office") || titleCsLower.contains("práce") || titleCsLower.contains("byznys") || titleCsLower.contains("profesn") ->
            Icons.Filled.Work
        idLower.contains("health") || titleLower.contains("health") || idLower.contains("medical") || titleLower.contains("doctor") || idLower.contains("body") ->
            Icons.Filled.LocalHospital
        idLower.contains("shop") || titleLower.contains("shop") || idLower.contains("clothes") || titleLower.contains("fashion") ->
            Icons.Filled.ShoppingBag
        idLower.contains("home") || titleLower.contains("home") || idLower.contains("house") || titleLower.contains("living") || idLower.contains("city") ->
            Icons.Filled.Home
        idLower.contains("tech") || titleLower.contains("tech") || idLower.contains("computer") || titleLower.contains("internet") || idLower.contains("digital") || idLower.contains("media") || titleLower.contains("media") ->
            Icons.Filled.Devices
        idLower.contains("sport") || titleLower.contains("sport") || idLower.contains("fitness") || idLower.contains("hobby") ->
            Icons.Filled.FitnessCenter
        idLower.contains("art") || titleLower.contains("art") || idLower.contains("culture") || titleLower.contains("music") || idLower.contains("cinema") ->
            Icons.Filled.Palette
        idLower.contains("emotion") || titleLower.contains("emotion") || idLower.contains("feeling") || titleLower.contains("psychology") ->
            Icons.Filled.Mood
        idLower.contains("time") || titleLower.contains("time") || idLower.contains("calendar") || idLower.contains("season") ->
            Icons.Filled.Schedule
        else ->
            Icons.AutoMirrored.Filled.MenuBook
    }

    Icon(
        imageVector = iconVector,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(28.dp)
    )
}

@Composable
private fun DeckMemoryProgressRow(summary: DeckMemorySummary) {
    val pct = summary.progressPercent
    val pctColor = when {
        summary.needsReviewCount > 0 && summary.learnedAnyCount == 0 -> AppleRed
        pct >= 80 -> AppleGreen
        summary.learnedAnyCount > 0 -> AppleBlue
        else -> TextMuted
    }
    val minSegmentWeight = maxOf(2f, summary.totalCount * 0.035f)
    val segments = buildList {
        if (summary.masteredCount > 0) {
            add(AppleGreen to summary.masteredCount.toFloat().coerceAtLeast(minSegmentWeight))
        }
        if (summary.learningCount > 0) {
            add(AppleBlue to summary.learningCount.toFloat().coerceAtLeast(minSegmentWeight))
        }
        if (summary.needsReviewCount > 0) {
            add(AppleRed to summary.needsReviewCount.toFloat().coerceAtLeast(minSegmentWeight))
        }
        if (summary.unseenCount > 0 || isEmpty()) {
            add(SurfaceBg to summary.unseenCount.toFloat().coerceAtLeast(1f))
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            segments.forEach { (color, segWeight) ->
                Box(
                    modifier = Modifier
                        .weight(segWeight)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(color)
                )
            }
        }
        Text(
            text = "$pct %",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = pctColor
        )
    }
}

@Composable
fun NativeLanguageOnboardingDialog(
    strings: UiStrings,
    defaultNative: LearningLanguage,
    onSelectNativeLanguage: (LearningLanguage) -> Unit
) {
    var selectedNative by remember { mutableStateOf(defaultNative) }

    Dialog(
        onDismissRequest = {},
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = CardSurface,
            border = BorderStroke(0.5.dp, CardBorderGray),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(24.dp, RoundedCornerShape(28.dp), spotColor = Color.Black.copy(alpha = 0.2f))
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = AppleBlueTint,
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.RecordVoiceOver,
                            contentDescription = null,
                            tint = AppleBlue,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (selectedNative == LearningLanguage.CZECH) "Vítejte v LingoStacks!" else "Welcome to LingoStacks!",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Text(
                        text = if (selectedNative == LearningLanguage.CZECH) {
                            "Jaký je váš rodný jazyk? (Jakou řečí mluvíte?)"
                        } else {
                            "What is your native language? (Language you speak)"
                        },
                        fontSize = 14.sp,
                        color = TextMuted,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    LearningLanguage.entries.forEach { lang ->
                        val isSelected = selectedNative == lang
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) AppleBlueTint else SurfaceBg,
                            border = BorderStroke(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) AppleBlue else CardBorderGray.copy(alpha = 0.8f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { selectedNative = lang }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                LanguageVisualBadge(language = lang, modifier = Modifier.size(width = 28.dp, height = 20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lang.localizedTitle(selectedNative == LearningLanguage.CZECH),
                                        fontSize = 16.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) AppleBlue else TextDark
                                    )
                                    val nativeName = when (lang) {
                                        LearningLanguage.CZECH -> "Čeština"
                                        LearningLanguage.ENGLISH -> "English"
                                        LearningLanguage.SPANISH -> "Español"
                                        LearningLanguage.GERMAN -> "Deutsch"
                                        LearningLanguage.FRENCH -> "Français"
                                        LearningLanguage.ITALIAN -> "Italiano"
                                        LearningLanguage.PORTUGUESE -> "Português"
                                    }
                                    Text(
                                        text = nativeName,
                                        fontSize = 12.sp,
                                        color = TextMuted
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = AppleBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = { onSelectNativeLanguage(selectedNative) },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppleBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = if (selectedNative == LearningLanguage.CZECH) "Pokračovat →" else "Continue →",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun InitialLanguageDialog(
    strings: UiStrings,
    nativeLanguage: LearningLanguage = LearningLanguage.CZECH,
    onSelectLanguage: (LearningLanguage) -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = CardSurface,
            border = BorderStroke(0.5.dp, CardBorderGray),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(24.dp, RoundedCornerShape(28.dp), spotColor = Color.Black.copy(alpha = 0.2f))
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = AppleBlueTint,
                    modifier = Modifier.size(68.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Public,
                            contentDescription = null,
                            tint = AppleBlue,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = strings.initialLanguageWelcomeTitle,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Text(
                        text = strings.initialLanguageWelcomeSubtitle,
                        fontSize = 14.sp,
                        color = TextMuted,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LearningLanguage.entries.filter { it != nativeLanguage }.forEach { lang ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SurfaceBg,
                            border = BorderStroke(1.dp, CardBorderGray.copy(alpha = 0.8f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onSelectLanguage(lang) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                LanguageVisualBadge(language = lang, modifier = Modifier.size(width = 30.dp, height = 21.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lang.localizedTitle(strings.isCzech),
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextDark
                                    )
                                    val (wordCount, deckCount) = remember(lang) {
                                        cz.slovickaspeak.app.model.BuiltInVocabulary.catalogMetadata(lang)
                                    }
                                    Text(
                                        text = if (strings.isCzech) {
                                            "$wordCount slov a frází • $deckCount okruhů (A1–C2)"
                                        } else {
                                            "$wordCount words & phrases • $deckCount decks (A1–C2)"
                                        },
                                        fontSize = 12.sp,
                                        color = TextMuted
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = AppleBlue
                                )
                            }
                        }
                    }
                }

                Text(
                    text = strings.initialLanguageChooseHint,
                    fontSize = 12.sp,
                    color = TextMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun LandscapeQuickResumeCard(
    deck: VocabDeck,
    summary: DeckMemorySummary,
    strings: UiStrings,
    onClick: () -> Unit
) {
    val hasReview = summary.needsReviewCount > 0
    val statusText = when {
        hasReview && strings.isCzech -> "K opakování: ${summary.needsReviewCount}"
        hasReview -> "Due review: ${summary.needsReviewCount}"
        strings.isCzech -> "Doporučená lekce"
        else -> "Continue Learning"
    }
    val statusBg = if (hasReview) AppleRedTint else AppleBlueTint
    val statusColor = if (hasReview) AppleRed else AppleBlue

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CardSurface,
        border = BorderStroke(0.5.dp, CardBorderGray.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(5.dp, RoundedCornerShape(24.dp), spotColor = Color.Black.copy(alpha = 0.05f))
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = SurfaceBg,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = deck.emoji, fontSize = 22.sp)
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusBg
                ) {
                    Text(
                        text = statusText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = deck.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (strings.isCzech) {
                        "${deck.level.label} • ${summary.learnedAnyCount} / ${summary.totalCount} slov"
                    } else {
                        "${deck.level.label} • ${summary.learnedAnyCount} / ${summary.totalCount} words"
                    },
                    fontSize = 11.5.sp,
                    color = TextMuted,
                    fontWeight = FontWeight.Medium
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.horizontalGradient(listOf(AppleBlue, AppleIndigo))
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (strings.isCzech) "Spustit" else "Start",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun LandscapeQuickStatTile(
    vectorIcon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    accentColor: Color,
    tintBg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tintBg,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(accentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = vectorIcon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = value,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    maxLines = 1
                )
                Text(
                    text = label,
                    fontSize = 10.sp,
                    color = TextMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LandscapeQuickStatsCard(
    strings: UiStrings,
    selectedLanguage: LearningLanguage,
    studyDirection: StudyDirection,
    streakDays: Int,
    accuracyPercent: Int,
    totalSpokenCorrect: Int,
    activeLangStats: LanguageCompleteStats,
    onOpenStats: () -> Unit
) {
    val masteredInLang = if (studyDirection == StudyDirection.FOREIGN_TO_NATIVE) {
        activeLangStats.passiveMasteredCount
    } else {
        activeLangStats.activeMasteredCount
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CardSurface,
        border = BorderStroke(0.5.dp, CardBorderGray.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(5.dp, RoundedCornerShape(24.dp), spotColor = Color.Black.copy(alpha = 0.05f))
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onOpenStats)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (strings.isCzech) "Tvůj přehled" else "Your Progress",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
                Text(
                    text = if (strings.isCzech) "Statistiky ›" else "Details ›",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppleBlue
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LandscapeQuickStatTile(
                    vectorIcon = Icons.Filled.LocalFireDepartment,
                    value = if (strings.isCzech) "$streakDays d" else "$streakDays days",
                    label = if (strings.isCzech) "Řada dnů" else "Streak",
                    accentColor = AppleOrange,
                    tintBg = AppleOrange.copy(alpha = 0.11f),
                    modifier = Modifier.weight(1f)
                )
                LandscapeQuickStatTile(
                    vectorIcon = Icons.Filled.TrackChanges,
                    value = "$accuracyPercent %",
                    label = if (strings.isCzech) "Přesnost" else "Accuracy",
                    accentColor = if (isDarkThemeActive) AppleGreen else AppleGreenDark,
                    tintBg = AppleGreenTint,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LandscapeQuickStatTile(
                    vectorIcon = Icons.Filled.MenuBook,
                    value = "$masteredInLang / ${activeLangStats.totalWords}",
                    label = if (strings.isCzech) "Naučeno (${selectedLanguage.code.uppercase()})" else "Learned (${selectedLanguage.code.uppercase()})",
                    accentColor = AppleBlue,
                    tintBg = AppleBlueTint,
                    modifier = Modifier.weight(1f)
                )
                LandscapeQuickStatTile(
                    vectorIcon = Icons.Filled.Mic,
                    value = "$totalSpokenCorrect",
                    label = if (strings.isCzech) "Hlasem" else "Spoken",
                    accentColor = AppleIndigo,
                    tintBg = AppleIndigo.copy(alpha = 0.11f),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun LandscapeLanguagesCard(
    strings: UiStrings,
    selectedLanguage: LearningLanguage,
    studyDirection: StudyDirection,
    languageStats: List<LanguageCompleteStats>,
    onSelectLanguage: (LearningLanguage) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CardSurface,
        border = BorderStroke(0.5.dp, CardBorderGray.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(5.dp, RoundedCornerShape(24.dp), spotColor = Color.Black.copy(alpha = 0.05f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (strings.isCzech) "Moje jazyky" else "My Languages",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
                Text(
                    text = if (strings.isCzech) "6 jazyků • 10 000+ slov" else "6 languages • 10,000+ words",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextMuted
                )
            }

            languageStats.forEach { stat ->
                val isSelected = stat.language == selectedLanguage
                val learned = if (studyDirection == StudyDirection.FOREIGN_TO_NATIVE) {
                    stat.passiveMasteredCount
                } else {
                    stat.activeMasteredCount
                }
                val fraction = if (stat.totalWords == 0) 0f else (learned.toFloat() / stat.totalWords.toFloat()).coerceIn(0f, 1f)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) AppleBlueTint else SurfaceBg,
                    border = if (isSelected) BorderStroke(1.dp, AppleBlue.copy(alpha = 0.55f)) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectLanguage(stat.language) }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LanguageVisualBadge(language = stat.language, modifier = Modifier.size(width = 16.dp, height = 11.dp))
                                Text(
                                    text = stat.language.localizedTitle(strings.isCzech),
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = TextDark
                                )
                            }
                            Text(
                                text = "$learned / ${stat.totalWords}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) AppleBlue else TextMuted
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(CardBorderGray.copy(alpha = 0.4f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fraction)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isSelected) AppleBlue else AppleGreen)
                            )
                        }
                    }
                }
            }
        }
    }
}

data class AppleBottomTabItem(
    val index: Int,
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val badge: Int = 0
)

@Composable
fun AppleFloatingGlassBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onStartPractice: () -> Unit,
    isCzech: Boolean,
    reviewBadgeCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val isDark = cz.slovickaspeak.app.ui.theme.isDarkThemeActive
    val tabs = remember(isCzech) {
        listOf(
            AppleBottomTabItem(0, if (isCzech) "Domů" else "Home", Icons.Filled.Home),
            AppleBottomTabItem(1, if (isCzech) "Statistiky" else "Stats", Icons.Filled.Leaderboard),
            AppleBottomTabItem(2, if (isCzech) "Nastavení" else "Settings", Icons.Filled.Settings)
        )
    }

    // Specular light edge border (Apple Vision / iOS 18 glass rim highlight)
    val glassBorderBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.40f),
                    Color.White.copy(alpha = 0.12f),
                    Color(0x06FFFFFF)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color.White.copy(alpha = 0.50f),
                    Color(0x18000000)
                )
            )
        }
    }

    // Frosted glass gradient body with high-grade translucency
    val glassBgBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xE026262A),
                    Color(0xE618181A),
                    Color(0xEC101012)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xE6FFFFFF),
                    Color(0xDFF6F8FC),
                    Color(0xD8EDF2F9)
                )
            )
        }
    }

    val pillBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.22f),
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.08f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.96f),
                    Color.White.copy(alpha = 0.85f),
                    Color.White.copy(alpha = 0.72f)
                )
            )
        }
    }

    val pillBorderBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.45f),
                    Color.White.copy(alpha = 0.18f),
                    Color.White.copy(alpha = 0.06f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.95f),
                    Color.White.copy(alpha = 0.40f),
                    Color(0x18000000)
                )
            )
        }
    }

    Row(
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Left container (3 tabs pill)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .shadow(
                    elevation = 22.dp,
                    shape = CircleShape,
                    spotColor = if (isDark) Color(0xB8000000) else Color(0x35001830),
                    ambientColor = Color(0x28000000)
                )
                .border(
                    width = 1.dp,
                    brush = glassBorderBrush,
                    shape = CircleShape
                )
                .clip(CircleShape)
                .background(brush = glassBgBrush)
                .padding(4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val barWidth = maxWidth
            val tabCount = tabs.size
            val tabWidth = barWidth / tabCount
            val density = LocalDensity.current
            val tabWidthPx = with(density) { tabWidth.toPx() }

            val tabFraction = remember { Animatable(selectedTab.toFloat()) }
            var isDragging by remember { mutableStateOf(false) }
            val coroutineScope = rememberCoroutineScope()
            val haptics = LocalHapticFeedback.current
            var lastHapticIndex by remember { mutableStateOf(selectedTab) }

            // Keep synced when selectedTab changes externally
            LaunchedEffect(selectedTab) {
                if (!isDragging && tabFraction.targetValue != selectedTab.toFloat() && tabFraction.value != selectedTab.toFloat()) {
                    tabFraction.animateTo(
                        targetValue = selectedTab.toFloat(),
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }

            // Liquid squash & stretch deformation while in transit
            val currentFraction = tabFraction.value
            val distFromNearest = kotlin.math.abs(currentFraction - currentFraction.roundToInt())
            val stretchProgress = kotlin.math.sin(distFromNearest * kotlin.math.PI.toFloat()).coerceIn(0f, 1f)
            val pillScaleX = 1f + 0.16f * stretchProgress
            val pillScaleY = 1f - 0.06f * stretchProgress

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .pointerInput(tabWidthPx, tabCount) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var dragStarted = false
                            var totalDragX = 0f
                            val touchSlop = viewConfiguration.touchSlop

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break

                                    if (!change.pressed) {
                                        // Pointer UP
                                        if (dragStarted) {
                                            isDragging = false
                                            val targetIndex = tabFraction.value.roundToInt().coerceIn(0, tabCount - 1)
                                            coroutineScope.launch {
                                                tabFraction.animateTo(
                                                    targetValue = targetIndex.toFloat(),
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                            onSelectTab(targetIndex)
                                        } else {
                                            // Tap detected
                                            val tappedIndex = (change.position.x / tabWidthPx).toInt().coerceIn(0, tabCount - 1)
                                            coroutineScope.launch {
                                                tabFraction.animateTo(
                                                    targetValue = tappedIndex.toFloat(),
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                            onSelectTab(tappedIndex)
                                        }
                                        change.consume()
                                        break
                                    }

                                    val dragAmount = change.position.x - change.previousPosition.x
                                    totalDragX += dragAmount

                                    if (!dragStarted && kotlin.math.abs(totalDragX) > touchSlop) {
                                        dragStarted = true
                                        isDragging = true
                                    }

                                    if (dragStarted) {
                                        change.consume()
                                        val deltaFraction = dragAmount / tabWidthPx
                                        val newFraction = (tabFraction.value + deltaFraction).coerceIn(-0.15f, (tabCount - 1).toFloat() + 0.15f)
                                        val rounded = newFraction.roundToInt().coerceIn(0, tabCount - 1)
                                        if (rounded != lastHapticIndex) {
                                            lastHapticIndex = rounded
                                            try {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } catch (_: Exception) {}
                                        }
                                        coroutineScope.launch {
                                            tabFraction.snapTo(newFraction)
                                        }
                                    }
                                }
                            } finally {
                                if (isDragging) {
                                    isDragging = false
                                    val targetIndex = tabFraction.value.roundToInt().coerceIn(0, tabCount - 1)
                                    coroutineScope.launch {
                                        tabFraction.animateTo(
                                            targetValue = targetIndex.toFloat(),
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                    onSelectTab(targetIndex)
                                }
                            }
                        }
                    }
            ) {
                // 1. Single Continuous Sliding Liquid Glass Pill Indicator
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (tabFraction.value * tabWidthPx).roundToInt(),
                                y = 0
                            )
                        }
                        .width(tabWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = pillScaleX
                            scaleY = pillScaleY
                        }
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                        .shadow(
                            elevation = if (isDark) 5.dp else 4.dp,
                            shape = CircleShape,
                            spotColor = if (isDark) Color(0x60000000) else Color(0x25001830),
                            ambientColor = Color.Transparent
                        )
                        .border(
                            width = 0.85.dp,
                            brush = pillBorderBrush,
                            shape = CircleShape
                        )
                        .clip(CircleShape)
                        .background(brush = pillBrush)
                )

                // 2. Tab Items Row (icons + labels)
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        val distance = kotlin.math.abs(tabFraction.value - tab.index)
                        val proximity = (1f - distance).coerceIn(0f, 1f)
                        val itemScale = 0.94f + 0.12f * proximity

                        val contentColor = if (isDark) {
                            Color.White.copy(alpha = 0.48f + 0.52f * proximity)
                        } else {
                            androidx.compose.ui.graphics.lerp(
                                Color(0xFF8E8E93),
                                Color(0xFF141416),
                                proximity
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.graphicsLayer {
                                    scaleX = itemScale
                                    scaleY = itemScale
                                },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.title,
                                    tint = contentColor,
                                    modifier = Modifier.size(21.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = tab.title,
                                    fontSize = 10.sp,
                                    fontWeight = if (proximity > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                                    color = contentColor
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // 2. Right separated Training button (Trénink)
        val practiceInteractionSource = remember { MutableInteractionSource() }
        val isPracticePressed by practiceInteractionSource.collectIsPressedAsState()
        val practiceScale by animateFloatAsState(
            targetValue = if (isPracticePressed) 0.88f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "practiceScale"
        )
        val haptics = LocalHapticFeedback.current

        Box(
            modifier = Modifier
                .size(66.dp)
                .graphicsLayer {
                    scaleX = practiceScale
                    scaleY = practiceScale
                },
            contentAlignment = Alignment.Center
        ) {
            // Circular button body (clipped to CircleShape)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(
                        elevation = 22.dp,
                        shape = CircleShape,
                        spotColor = if (isDark) Color(0xB8000000) else Color(0x35001830),
                        ambientColor = Color(0x28000000)
                    )
                    .border(
                        width = 1.dp,
                        brush = glassBorderBrush,
                        shape = CircleShape
                    )
                    .clip(CircleShape)
                    .background(brush = glassBgBrush)
                    .clickable(
                        interactionSource = practiceInteractionSource,
                        indication = null
                    ) {
                        try {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        } catch (_: Exception) {}
                        onStartPractice()
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = if (isCzech) "Trénink" else "Practice",
                        tint = if (isDark) AppleOrange else Color(0xFFE65100),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isCzech) "Trénink" else "Practice",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) AppleOrange else Color(0xFFE65100)
                    )
                }
            }

            // Unclipped Badge (pill) allowed to overflow freely outside the circular button
            if (reviewBadgeCount > 0) {
                val badgeText = if (reviewBadgeCount > 999) "999+" else reviewBadgeCount.toString()
                val isSingleDigit = badgeText.length == 1
                Surface(
                    shape = CircleShape,
                    color = if (isDark) Color(0xFF2C2C2E) else Color.White,
                    border = BorderStroke(
                        width = 1.3.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.50f) else Color.Black.copy(alpha = 0.22f)
                    ),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-2).dp)
                        .then(
                            if (isSingleDigit) Modifier.size(20.dp)
                            else Modifier
                                .height(20.dp)
                                .widthIn(min = 20.dp)
                        )
                ) {
                    Box(
                        modifier = if (isSingleDigit) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier
                                .fillMaxHeight()
                                .padding(horizontal = 6.dp)
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = if (isSingleDigit) 10.sp else 9.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 10.sp,
                            color = if (isDark) Color.White else Color(0xFF1C1C1E),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 390, heightDp = 800)
@Composable
fun DeckSelectionScreenPreview() {
    val context = androidx.compose.ui.platform.LocalContext.current
    SlovickaSpeakTheme {
        DeckSelectionScreen(
            decks = cz.slovickaspeak.app.model.BuiltInVocabulary.decks,
            progressState = remember { cz.slovickaspeak.app.data.ProgressStateHolder(context) },
            onSelectDeck = {}
        )
    }
}

