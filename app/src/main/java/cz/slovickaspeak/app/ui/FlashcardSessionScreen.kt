package cz.slovickaspeak.app.ui

import android.content.res.Configuration
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.slovickaspeak.app.model.AnswerMethod
import cz.slovickaspeak.app.model.CardAttemptResult
import cz.slovickaspeak.app.model.LearningLanguage
import cz.slovickaspeak.app.model.StudyDirection
import cz.slovickaspeak.app.model.VocabDeck
import cz.slovickaspeak.app.model.VocabWord
import cz.slovickaspeak.app.speech.SpeechSessionController
import cz.slovickaspeak.app.speech.WordMatcher
import cz.slovickaspeak.app.ui.theme.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

internal enum class CardFeedbackState {
    NEUTRAL,
    SPOKEN_WRONG_FLASH,
    SPOKEN_CORRECT,
    SWIPED_CORRECT,
    SWIPED_WRONG
}

internal enum class SwipeDecision {
    KNOW,
    DONT_KNOW,
    SNAP_BACK
}

internal fun isFlashcardInteractive(
    isTransitioning: Boolean,
    feedbackState: CardFeedbackState
): Boolean {
    return !isTransitioning &&
        (feedbackState == CardFeedbackState.NEUTRAL || feedbackState == CardFeedbackState.SPOKEN_WRONG_FLASH)
}

internal fun evaluateSwipeDecision(
    totalOffsetPx: Float,
    velocityXPxPerSec: Float,
    distanceThresholdPx: Float,
    flingVelocityThresholdPxPerSec: Float,
    minFlingDistancePx: Float
): SwipeDecision {
    return when {
        totalOffsetPx > distanceThresholdPx ||
            (totalOffsetPx >= minFlingDistancePx && velocityXPxPerSec >= flingVelocityThresholdPxPerSec) ->
            SwipeDecision.KNOW
        totalOffsetPx < -distanceThresholdPx ||
            (totalOffsetPx <= -minFlingDistancePx && velocityXPxPerSec <= -flingVelocityThresholdPxPerSec) ->
            SwipeDecision.DONT_KNOW
        else -> SwipeDecision.SNAP_BACK
    }
}

private val AppleGlideEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

@Composable
fun FlashcardSessionScreen(
    deck: VocabDeck,
    wordsToPractice: List<VocabWord> = deck.words,
    progressState: cz.slovickaspeak.app.data.ProgressStateHolder,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onSessionFinished: (List<CardAttemptResult>) -> Unit,
    onCloseSession: () -> Unit
) {
    val context = LocalContext.current
    val strings = rememberAppStrings(progressState.nativeLanguage)
    val coroutineScope = rememberCoroutineScope()
    val dailyGoalWords = progressState.dailyGoalWords

    BackHandler {
        onCloseSession()
    }

    // Spaced Repetition Queue:
    // - Prioritizes words previously not known, then new words, then mastered words.
    // - Whenever a word is answered "Nevím" (isCorrect == false), it is re-inserted a few cards ahead
    //   so it keeps re-appearing until the user masters all target words!
    val initialTargetWords = remember(wordsToPractice) {
        progressState.prioritizeWordsForSession(wordsToPractice, wordsToPractice.size)
    }
    val sessionQueue = remember(wordsToPractice) {
        mutableStateListOf<VocabWord>().apply {
            addAll(initialTargetWords)
        }
    }
    val sessionTargetCount = remember(wordsToPractice) {
        wordsToPractice.distinctBy { it.id }.size.coerceAtLeast(1)
    }
    val masteredWordIdsInSession = remember(wordsToPractice) {
        mutableStateListOf<String>()
    }

    var currentIndex by remember(wordsToPractice) { mutableIntStateOf(0) }
    var masteredInSessionCount by remember(wordsToPractice) { mutableIntStateOf(0) }
    val results = remember(wordsToPractice) { mutableStateListOf<CardAttemptResult>() }
    var showRecentWordsPanel by remember { mutableStateOf(false) }
    var toggleFeedbackPopup by remember { mutableStateOf<String?>(null) }
    var toggleFeedbackSeq by remember { mutableIntStateOf(0) }

    LaunchedEffect(toggleFeedbackSeq) {
        if (toggleFeedbackPopup != null) {
            delay(1900L)
            toggleFeedbackPopup = null
        }
    }

    val currentWord = sessionQueue.getOrNull(currentIndex)
    val nextWord = sessionQueue.getOrNull(currentIndex + 1)
    val thirdWord = sessionQueue.getOrNull(currentIndex + 2)
    val studyDirection = progressState.studyDirection
    val isReversedCard = when (studyDirection) {
        cz.slovickaspeak.app.model.StudyDirection.NATIVE_TO_FOREIGN -> false
        cz.slovickaspeak.app.model.StudyDirection.FOREIGN_TO_NATIVE -> true
        cz.slovickaspeak.app.model.StudyDirection.MIXED -> currentIndex % 2 == 1
    }
    val isReversedCardState by rememberUpdatedState(isReversedCard)

    var feedbackState by remember { mutableStateOf(CardFeedbackState.NEUTRAL) }
    var isTransitioningCard by remember { mutableStateOf(false) }
    var readbackWord by remember { mutableStateOf<VocabWord?>(null) }
    var readbackIsCorrect by remember { mutableStateOf(true) }
    var readbackIsReversed by remember { mutableStateOf(false) }
    var showHintTranslation by remember { mutableStateOf(false) }
    var usedHintOnCurrentCard by remember { mutableStateOf(false) }
    val wordsNeedingSecondConfirmation = remember(wordsToPractice) { mutableStateListOf<String>() }
    var lastHeardText by remember { mutableStateOf<String?>(null) }
    var speechError by remember { mutableStateOf<String?>(null) }

    var isListening by remember { mutableStateOf(false) }
    var micAutoEnabled by remember { mutableStateOf(true) }
    var isAppResumed by remember { mutableStateOf(true) }
    var rmsLevel by remember { mutableFloatStateOf(0f) }

    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 64.dp.toPx() }
    val swipeFlingVelocityPx = with(density) { 520.dp.toPx() }
    val swipeMinFlingDistancePx = with(density) { 28.dp.toPx() }
    val exitDistancePx = maxOf(1050f, with(density) { configuration.screenWidthDp.dp.toPx() } * 1.05f)

    // GPU-driven Animatables (read ONLY inside graphicsLayer draw phase to avoid layout thrashing)
    val offsetX = remember { Animatable(0f) }
    val cardScale = remember { Animatable(1f) }
    val cardAlpha = remember { Animatable(1f) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var isActiveDrag by remember { mutableStateOf(false) }

    val currentWordState by rememberUpdatedState(currentWord)
    val feedbackStateUpdated by rememberUpdatedState(feedbackState)
    val isTransitioningUpdated by rememberUpdatedState(isTransitioningCard)
    val hasMicPermState by rememberUpdatedState(hasMicPermission)
    val micAutoState by rememberUpdatedState(micAutoEnabled)

    var speechControllerRef by remember { mutableStateOf<SpeechSessionController?>(null) }
    var wrongWordDebounceJob by remember { mutableStateOf<Job?>(null) }
    var wrongFlashResetJob by remember { mutableStateOf<Job?>(null) }
    var cardTransitionJob by remember { mutableStateOf<Job?>(null) }
    var cardSnapBackJob by remember { mutableStateOf<Job?>(null) }
    var lastFlashedWrongWord by remember { mutableStateOf<String?>(null) }
    var cardActiveTimestamp by remember(wordsToPractice) { mutableLongStateOf(SystemClock.uptimeMillis()) }

    val currentView = LocalView.current

    fun isCardCurrentlyInteractive(): Boolean =
        isFlashcardInteractive(isTransitioningCard, feedbackState)

    fun snapCardBackToCenter() {
        if (isTransitioningCard) return
        cardSnapBackJob?.cancel()
        cardSnapBackJob = coroutineScope.launch {
            val startX = offsetX.value + dragOffsetX
            offsetX.snapTo(startX)
            dragOffsetX = 0f
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 220, easing = AppleGlideEasing)
            )
        }
    }

    // Movement simulates touch: screen is kept awake ONLY while cards are actively moving/transitioning.
    // When stationary, keepScreenOn is false so the device naturally follows its native display timeout.
    fun setCardMovingAwake(isMoving: Boolean) {
        try {
            currentView.keepScreenOn = isMoving
        } catch (_: Throwable) {
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            setCardMovingAwake(false)
        }
    }

    fun triggerWrongSpokenFlash(heardSnippet: String) {
        val now = SystemClock.uptimeMillis()
        // Ignore stale audio that finished decoding from the previous card transition (within 550ms)
        if (now - cardActiveTimestamp < 550L) return

        if (!isCardCurrentlyInteractive()) return
        val currentState = feedbackState
        if (currentState == CardFeedbackState.SPOKEN_WRONG_FLASH &&
            lastFlashedWrongWord.equals(heardSnippet, ignoreCase = true)
        ) {
            return
        }

        wrongWordDebounceJob?.cancel()
        wrongFlashResetJob?.cancel()
        lastHeardText = heardSnippet
        lastFlashedWrongWord = heardSnippet
        feedbackState = CardFeedbackState.SPOKEN_WRONG_FLASH

        wrongFlashResetJob = coroutineScope.launch {
            // Subtle iOS horizontal error shake on GPU layer (skip if finger is currently dragging the card)
            if (!isActiveDrag && !isTransitioningCard && dragOffsetX == 0f) {
                launch {
                    offsetX.animateTo(-18f, tween(45, easing = FastOutSlowInEasing))
                    offsetX.animateTo(18f, tween(45, easing = FastOutSlowInEasing))
                    offsetX.animateTo(-11f, tween(45, easing = FastOutSlowInEasing))
                    offsetX.animateTo(11f, tween(45, easing = FastOutSlowInEasing))
                    offsetX.animateTo(0f, tween(55, easing = FastOutSlowInEasing))
                }
            }
            delay(1100L)
            if (feedbackState == CardFeedbackState.SPOKEN_WRONG_FLASH) {
                feedbackState = CardFeedbackState.NEUTRAL
                lastFlashedWrongWord = null
            }
        }
    }

    fun triggerCardResolution(
        isCorrect: Boolean,
        method: AnswerMethod,
        spokenMatch: String? = null
    ) {
        val word = currentWordState ?: return
        if (!isCardCurrentlyInteractive()) return

        isTransitioningCard = true
        isActiveDrag = false
        setCardMovingAwake(true)
        cardSnapBackJob?.cancel()
        cardSnapBackJob = null
        showRecentWordsPanel = false
        toggleFeedbackPopup = null
        wrongWordDebounceJob?.cancel()
        wrongWordDebounceJob = null
        wrongFlashResetJob?.cancel()
        wrongFlashResetJob = null
        lastFlashedWrongWord = null

        feedbackState = when {
            method == AnswerMethod.SPOKEN_CORRECT -> CardFeedbackState.SPOKEN_CORRECT
            isCorrect -> CardFeedbackState.SWIPED_CORRECT
            else -> CardFeedbackState.SWIPED_WRONG
        }

        val cardWasReversed = isReversedCardState
        val shouldPronounce = if (cardWasReversed) {
            method == AnswerMethod.SWIPED_DONT_KNOW
        } else {
            method == AnswerMethod.SWIPED_DONT_KNOW || (isCorrect && progressState.autoPronounceEnabled)
        }

        if (hasMicPermState && micAutoState) {
            // Pause microphone immediately so TTS audio or transition noise never leaks into next card
            speechControllerRef?.pauseForCardTransition()
        }

        val speechFinished = AtomicBoolean(!shouldPronounce)
        cardTransitionJob = coroutineScope.launch {
            var sessionCompleted = false
            try {
                if (dragOffsetX != 0f) {
                    val startX = offsetX.value + dragOffsetX
                    offsetX.snapTo(startX)
                    dragOffsetX = 0f
                }

                // Exit direction: Right (+exitDistancePx) for Correct/Know, Left (-exitDistancePx) for Wrong/Don't know
                val exitTargetX = if (isCorrect) exitDistancePx else -exitDistancePx

                // Start pronunciation immediately in parallel so card exit glides smoothly without any freeze
                if (shouldPronounce) {
                    speechControllerRef?.speakEnglish(word.english) {
                        speechFinished.set(true)
                    }
                }

                if (method == AnswerMethod.SPOKEN_CORRECT) {
                    // Quick pulse before gliding off-screen
                    cardScale.animateTo(1.035f, tween(60, easing = FastOutSlowInEasing))
                    cardScale.animateTo(1.0f, tween(60, easing = FastOutSlowInEasing))
                }

                // 1. Current card ALWAYS glides off-screen smoothly right away (never snaps back or freezes)
                launch {
                    cardAlpha.animateTo(0f, tween(durationMillis = 185, easing = FastOutSlowInEasing))
                }
                launch {
                    cardScale.animateTo(0.94f, tween(durationMillis = 195, easing = FastOutSlowInEasing))
                }
                offsetX.animateTo(
                    targetValue = exitTargetX,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                )

                // 2. If enabled in settings, pop a compact bounce readback card in the vacated center while TTS speaks
                val shouldShowReadbackOverlay = shouldPronounce && progressState.pauseCardWhileSpeaking
                if (shouldShowReadbackOverlay) {
                    readbackIsCorrect = isCorrect
                    readbackIsReversed = cardWasReversed
                    readbackWord = word
                    val holdStart = SystemClock.uptimeMillis()
                    val dynamicMaxWaitMs = (2000L + word.english.length * 60L).coerceIn(2000L, 4500L)
                    while (!speechFinished.get() && SystemClock.uptimeMillis() - holdStart < dynamicMaxWaitMs) {
                        delay(40L)
                    }
                    val elapsedHold = SystemClock.uptimeMillis() - holdStart
                    if (elapsedHold < 2000L) {
                        delay(2000L - elapsedHold)
                    } else {
                        delay(220L)
                    }
                    readbackWord = null
                    delay(115L)
                }

                val attempt = CardAttemptResult(
                    word = word,
                    isCorrect = isCorrect && !usedHintOnCurrentCard,
                    method = method,
                    spokenTranscript = spokenMatch ?: lastHeardText,
                    wasReversed = cardWasReversed
                )
                results.add(attempt)
                progressState.recordCardAttempt(
                    result = attempt,
                    usedHint = usedHintOnCurrentCard,
                    isReversed = cardWasReversed
                )

                when {
                    !isCorrect -> {
                        // Stage 1 (Unknown): Mark for 2-stage confirmation and re-insert 3 cards ahead for immediate recall
                        if (word.id !in wordsNeedingSecondConfirmation) {
                            wordsNeedingSecondConfirmation.add(word.id)
                        }
                        val reinsertIndex = (currentIndex + 3).coerceAtMost(sessionQueue.size)
                        sessionQueue.add(reinsertIndex, word)
                    }
                    usedHintOnCurrentCard -> {
                        // Assisted Recall (used hint): Must be answered once without a hint 5 cards ahead before counting!
                        val reinsertIndex = (currentIndex + 5).coerceAtMost(sessionQueue.size)
                        sessionQueue.add(reinsertIndex, word)
                    }
                    word.id in wordsNeedingSecondConfirmation -> {
                        // Stage 2 (First unassisted recall after a mistake):
                        // Remove from first-check list and schedule one final confirmation 7 cards ahead!
                        wordsNeedingSecondConfirmation.remove(word.id)
                        val reinsertIndex = (currentIndex + 7).coerceAtMost(sessionQueue.size)
                        sessionQueue.add(reinsertIndex, word)
                    }
                    else -> {
                        // Unassisted mastery confirmed!
                        masteredInSessionCount += 1
                        if (word.id !in masteredWordIdsInSession) {
                            masteredWordIdsInSession.add(word.id)
                        }
                    }
                }

                if (masteredWordIdsInSession.size >= sessionTargetCount || currentIndex + 1 >= sessionQueue.size) {
                    // Only on the very last card: let final pronunciation finish before disposing SpeechController
                    val startWait = SystemClock.uptimeMillis()
                    while (!speechFinished.get() && SystemClock.uptimeMillis() - startWait < 1000L) {
                        delay(40L)
                    }
                    speechControllerRef?.stopListening()
                    setCardMovingAwake(false)
                    progressState.recordSessionCompleted()
                    sessionCompleted = true
                    onSessionFinished(results.toList())
                } else {
                    // Reset feedback & hint SYNCHRONOUSLY with currentIndex so incoming card NEVER flashes previous revealed answer
                    feedbackState = CardFeedbackState.NEUTRAL
                    showHintTranslation = false
                    usedHintOnCurrentCard = false
                    lastHeardText = null
                    lastFlashedWrongWord = null
                    currentIndex += 1

                    // 2. Next card enters from the OPPOSITE direction smoothly on GPU layer
                    offsetX.snapTo(-exitTargetX * 0.55f)
                    cardScale.snapTo(0.92f)
                    cardAlpha.snapTo(0.15f)
                    launch {
                        cardAlpha.animateTo(1f, tween(durationMillis = 200, easing = AppleGlideEasing))
                    }
                    launch {
                        cardScale.animateTo(1f, tween(durationMillis = 240, easing = AppleGlideEasing))
                    }
                    offsetX.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 240, easing = AppleGlideEasing)
                    )

                    // 3. ONLY AFTER the next card has completely arrived in the center:
                    // Settle timestamp, enable speech acceptance, and start listening cleanly once TTS finishes!
                    cardActiveTimestamp = SystemClock.uptimeMillis()
                    isTransitioningCard = false
                    setCardMovingAwake(false)
                    val nextIsReversed = when (progressState.studyDirection) {
                        StudyDirection.NATIVE_TO_FOREIGN -> false
                        StudyDirection.FOREIGN_TO_NATIVE -> true
                        StudyDirection.MIXED -> (currentIndex % 2 == 1)
                    }
                    val willAutoSpeakOnArrival = nextIsReversed && progressState.autoPronounceEnabled
                    if (hasMicPermState && micAutoState && !willAutoSpeakOnArrival) {
                        speechControllerRef?.startForNewCard()
                    }
                }
            } finally {
                if (!sessionCompleted) {
                    readbackWord = null
                    dragOffsetX = 0f
                    if (feedbackState != CardFeedbackState.NEUTRAL) {
                        feedbackState = CardFeedbackState.NEUTRAL
                    }
                    isTransitioningCard = false
                    setCardMovingAwake(false)
                    if (coroutineScope.isActive && (offsetX.value != 0f || cardScale.value != 1f || cardAlpha.value != 1f)) {
                        coroutineScope.launch {
                            if (!isTransitioningCard && !isActiveDrag) {
                                offsetX.snapTo(0f)
                                cardScale.snapTo(1f)
                                cardAlpha.snapTo(1f)
                            }
                        }
                    }
                }
            }
        }
    }

    val handleSpeechCandidates: (List<String>, Boolean) -> Unit = { candidates, isFinal ->
        val word = currentWordState
        val state = feedbackStateUpdated
        val isReversed = isReversedCardState
        val canAcceptSpeech = !isTransitioningUpdated &&
                (state == CardFeedbackState.NEUTRAL || state == CardFeedbackState.SPOKEN_WRONG_FLASH)
        if (word != null && canAcceptSpeech && candidates.isNotEmpty()) {
            val matchLanguage = if (isReversed) progressState.nativeLanguage else deck.language
            val matched = WordMatcher.matches(
                spokenCandidates = candidates,
                targetWord = word,
                isFinal = isFinal,
                expectCzech = isReversed,
                language = matchLanguage
            )
            if (matched != null) {
                wrongWordDebounceJob?.cancel()
                wrongFlashResetJob?.cancel()
                lastHeardText = matched
                speechControllerRef?.pauseForCardTransition()
                triggerCardResolution(
                    isCorrect = true,
                    method = AnswerMethod.SPOKEN_CORRECT,
                    spokenMatch = matched
                )
            } else {
                val now = SystemClock.uptimeMillis()
                // If the new card arrived in the center less than 500ms ago, ignore residual incoming speech
                // (prevents stale echo from the previous word or pop-up readback from shaking the new card)
                if (now - cardActiveTimestamp >= 500L) {
                    val snippet = WordMatcher.extractLatestSpokenSnippet(candidates)
                    if (!snippet.isNullOrBlank()) {
                        lastHeardText = snippet
                        wrongWordDebounceJob?.cancel()

                        if (isFinal) {
                            triggerWrongSpokenFlash(snippet)
                        } else if (!WordMatcher.isPrefixOfTarget(candidates, word, expectCzech = isReversed, language = matchLanguage)) {
                            // Wait well past Android's 750-900ms complete-silence window + ASR finalization latency
                            // before flashing red on a non-final partial (prevents red-then-green flash before onResults).
                            wrongWordDebounceJob = coroutineScope.launch {
                                delay(1750L)
                                triggerWrongSpokenFlash(snippet)
                            }
                        }
                    }
                }
            }
        }
    }

    val currentHandleSpeech by rememberUpdatedState(handleSpeechCandidates)
    val showOtaDialogUpdated by rememberUpdatedState(progressState.showOtaDialog)
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, deck.language, progressState.nativeLanguage) {
        val controller = SpeechSessionController(
            context = context,
            language = deck.language,
            nativeLanguage = progressState.nativeLanguage,
            listeningCallback = { listening -> isListening = listening },
            rmsCallback = { rms -> rmsLevel = rms },
            partialHeardCallback = { partials -> currentHandleSpeech(partials, false) },
            finalHeardCallback = { finals -> currentHandleSpeech(finals, true) },
            errorCallback = { err -> speechError = err }
        )
        speechControllerRef = controller

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isAppResumed = true
                    rmsLevel = 0f
                    if (hasMicPermState && micAutoState && !showOtaDialogUpdated) {
                        controller.startContinuousListening()
                    }
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    // Immediately release mic DSP, waves, and screen wake lock when paused or minimized
                    isAppResumed = false
                    rmsLevel = 0f
                    setCardMovingAwake(false)
                    controller.stopListening()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.release()
        }
    }

    val isModalBlocking = progressState.showOtaDialog
    val isMicVisualActive = micAutoEnabled && isAppResumed && !isModalBlocking

    LaunchedEffect(hasMicPermission, isModalBlocking, isAppResumed, micAutoEnabled, speechControllerRef) {
        val controller = speechControllerRef ?: return@LaunchedEffect
        if (isModalBlocking || !isAppResumed || !hasMicPermission || !micAutoEnabled) {
            rmsLevel = 0f
            controller.stopListening()
        } else {
            controller.startContinuousListening()
        }
    }

    LaunchedEffect(currentWord?.id, isReversedCard, speechControllerRef, progressState.nativeLanguage) {
        val controller = speechControllerRef ?: return@LaunchedEffect
        controller.listenInNative = isReversedCard
        val activeLanguage = if (isReversedCard) progressState.nativeLanguage else deck.language
        controller.currentTargetBiasStrings = if (currentWord != null) {
            WordMatcher.extractBiasingStrings(currentWord, expectCzech = isReversedCard, language = activeLanguage)
        } else {
            emptyList()
        }
        // Predictive pre-warming of TTS engine so speech audio starts immediately with zero delay
        controller.warmUpTts(if (isReversedCard) progressState.nativeLanguage else deck.language)
        // Pre-cache next card's biasing & normalized strings ahead of time
        if (nextWord != null) {
            val nextReversed = when (studyDirection) {
                cz.slovickaspeak.app.model.StudyDirection.NATIVE_TO_FOREIGN -> false
                cz.slovickaspeak.app.model.StudyDirection.FOREIGN_TO_NATIVE -> true
                cz.slovickaspeak.app.model.StudyDirection.MIXED -> (currentIndex + 1) % 2 == 1
            }
            val nextLang = if (nextReversed) progressState.nativeLanguage else deck.language
            WordMatcher.extractBiasingStrings(nextWord, expectCzech = nextReversed, language = nextLang)
        }
        if (isReversedCard && progressState.autoPronounceEnabled && currentWord != null) {
            delay(180L)
            controller.speakEnglish(currentWord.english) {
                if (hasMicPermState && micAutoState) {
                    controller.startForNewCard()
                }
            }
        }
    }

    if (currentWord == null) return

    val deckMemorySummary = remember(deck.id, progressState.srsRevision, progressState.studyDirection) {
        progressState.getDeckMemorySummary(deck)
    }
    val totalDeckWords = deck.words.size.coerceAtLeast(1)
    val persistentLearnedCount = deckMemorySummary.learnedAnyCount.coerceIn(0, totalDeckWords)
    val sessionMasteredUniqueCount = remember(deck.id, masteredWordIdsInSession.size, progressState.srsRevision) {
        deck.words.count { w ->
            w.id in masteredWordIdsInSession || progressState.isWordMasteredOrLearning(w.id)
        }.coerceIn(0, totalDeckWords)
    }
    val effectiveMasteredCount = maxOf(persistentLearnedCount, sessionMasteredUniqueCount, masteredWordIdsInSession.size).coerceIn(0, totalDeckWords)
    val remainingCount = (totalDeckWords - effectiveMasteredCount).coerceAtLeast(0)
    val sessionProgressFraction by animateFloatAsState(
        targetValue = (effectiveMasteredCount.toFloat() / totalDeckWords.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "sessionProgressBar"
    )

    Scaffold(
        containerColor = SurfaceBg
    ) { innerPadding ->
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
                (configuration.screenWidthDp > configuration.screenHeightDp)
        val isCardInteractive = isCardCurrentlyInteractive()

        // Word translation only reveals on card front via Hint button (answered feedback uses the bounce readback overlay)
        val isTranslationRevealed = showHintTranslation

        val handleToggleHint: () -> Unit = {
            showHintTranslation = !showHintTranslation
            if (showHintTranslation) {
                usedHintOnCurrentCard = true
                speechControllerRef?.speakEnglish(currentWord.english)
            }
        }
        val handlePlayAudio: () -> Unit = {
            speechControllerRef?.speakEnglish(currentWord.english)
        }
        val handleReplayWordText: (String) -> Unit = { wordText ->
            speechControllerRef?.speakEnglish(wordText)
        }
        val handleToggleAutoPronounce: () -> Unit = {
            val next = !progressState.autoPronounceEnabled
            progressState.setAutoPronounce(next)
            showRecentWordsPanel = false
            toggleFeedbackPopup = when {
                next && strings.isCzech -> "🔊 Výslovnost po odpovědi zapnuta — správné slovo se vždy přečte"
                next -> "🔊 Auto pronunciation ON — speaks word after each answer"
                strings.isCzech -> "🔇 Výslovnost po odpovědi vypnuta — přečte se jen při Nevím"
                else -> "🔇 Auto pronunciation OFF — speaks only on Unknown"
            }
            toggleFeedbackSeq += 1
        }
        val handleTogglePauseWhileSpeaking: () -> Unit = {
            val next = !progressState.pauseCardWhileSpeaking
            progressState.updatePauseCardWhileSpeaking(next)
            showRecentWordsPanel = false
            toggleFeedbackPopup = when {
                next && strings.isCzech -> "👁️ Zobrazení slova zapnuto — mezi kartami se ukáže slovo s přepisem"
                next -> "👁️ Word display ON — shows word & phonetics between cards"
                strings.isCzech -> "🙈 Zobrazení slova vypnuto — rychlý přechod rovnou na další kartu"
                else -> "🙈 Word display OFF — fast jump straight to next card"
            }
            toggleFeedbackSeq += 1
        }
        val handleToggleRecentWordsPanel: () -> Unit = {
            toggleFeedbackPopup = null
            showRecentWordsPanel = !showRecentWordsPanel
        }
        val handleReopenPreviousWord: (VocabWord) -> Unit = reopen@{ targetWord ->
            if (isTransitioningCard) return@reopen
            showRecentWordsPanel = false
            toggleFeedbackPopup = null
            if (currentWordState?.id == targetWord.id) return@reopen

            isTransitioningCard = true
            isActiveDrag = false
            setCardMovingAwake(true)
            cardSnapBackJob?.cancel()
            cardSnapBackJob = null
            wrongWordDebounceJob?.cancel()
            wrongWordDebounceJob = null
            wrongFlashResetJob?.cancel()
            wrongFlashResetJob = null
            lastFlashedWrongWord = null
            feedbackState = CardFeedbackState.NEUTRAL
            showHintTranslation = false
            usedHintOnCurrentCard = false
            lastHeardText = null

            cardTransitionJob = coroutineScope.launch {
                try {
                    if (dragOffsetX != 0f) {
                        val startX = offsetX.value + dragOffsetX
                        offsetX.snapTo(startX)
                        dragOffsetX = 0f
                    }
                    if (hasMicPermState && micAutoState) {
                        speechControllerRef?.pauseForCardTransition()
                    }
                    launch {
                        cardAlpha.animateTo(0f, tween(durationMillis = 130, easing = FastOutSlowInEasing))
                    }
                    offsetX.animateTo(320f, tween(durationMillis = 135, easing = FastOutSlowInEasing))

                    sessionQueue.add(currentIndex, targetWord)

                    offsetX.snapTo(-420f)
                    cardScale.snapTo(0.93f)
                    cardAlpha.snapTo(0.15f)
                    launch {
                        cardAlpha.animateTo(1f, tween(durationMillis = 180, easing = AppleGlideEasing))
                    }
                    launch {
                        cardScale.animateTo(1f, tween(durationMillis = 210, easing = AppleGlideEasing))
                    }
                    offsetX.animateTo(0f, tween(durationMillis = 210, easing = AppleGlideEasing))

                    cardActiveTimestamp = SystemClock.uptimeMillis()
                    isTransitioningCard = false
                    setCardMovingAwake(false)
                    val reopenedReversed = when (progressState.studyDirection) {
                        StudyDirection.NATIVE_TO_FOREIGN -> false
                        StudyDirection.FOREIGN_TO_NATIVE -> true
                        StudyDirection.MIXED -> (currentIndex % 2 == 1)
                    }
                    if (hasMicPermState && micAutoState && !(reopenedReversed && progressState.autoPronounceEnabled)) {
                        speechControllerRef?.startForNewCard()
                    }
                } finally {
                    readbackWord = null
                    dragOffsetX = 0f
                    if (feedbackState != CardFeedbackState.NEUTRAL) {
                        feedbackState = CardFeedbackState.NEUTRAL
                    }
                    isTransitioningCard = false
                    setCardMovingAwake(false)
                    if (coroutineScope.isActive && (offsetX.value != 0f || cardScale.value != 1f || cardAlpha.value != 1f)) {
                        coroutineScope.launch {
                            if (!isTransitioningCard && !isActiveDrag) {
                                offsetX.snapTo(0f)
                                cardScale.snapTo(1f)
                                cardAlpha.snapTo(1f)
                            }
                        }
                    }
                }
            }
        }
        val handleDragStart: () -> Unit = {
            if (showRecentWordsPanel) {
                showRecentWordsPanel = false
            }
            if (toggleFeedbackPopup != null) {
                toggleFeedbackPopup = null
            }
            if (!isCardCurrentlyInteractive()) {
                isActiveDrag = false
            } else {
                cardSnapBackJob?.cancel()
                cardSnapBackJob = null
                if (feedbackState == CardFeedbackState.SPOKEN_WRONG_FLASH) {
                    wrongFlashResetJob?.cancel()
                    wrongFlashResetJob = null
                    feedbackState = CardFeedbackState.NEUTRAL
                    lastFlashedWrongWord = null
                }
                isActiveDrag = true
            }
        }
        val handleDragDelta: (Float) -> Unit = { delta ->
            if (!isCardCurrentlyInteractive()) {
                isActiveDrag = false
            } else {
                if (!isActiveDrag) {
                    cardSnapBackJob?.cancel()
                    cardSnapBackJob = null
                    isActiveDrag = true
                }
                dragOffsetX += delta
            }
        }
        val handleDragEnd: (Float) -> Unit = { velocityX ->
            val wasDragging = isActiveDrag
            isActiveDrag = false
            if (!wasDragging || !isCardCurrentlyInteractive()) {
                if (!isTransitioningCard && dragOffsetX != 0f) {
                    snapCardBackToCenter()
                }
            } else {
                when (
                    evaluateSwipeDecision(
                        totalOffsetPx = offsetX.value + dragOffsetX,
                        velocityXPxPerSec = velocityX,
                        distanceThresholdPx = swipeThresholdPx,
                        flingVelocityThresholdPxPerSec = swipeFlingVelocityPx,
                        minFlingDistancePx = swipeMinFlingDistancePx
                    )
                ) {
                    SwipeDecision.KNOW -> {
                        triggerCardResolution(
                            isCorrect = true,
                            method = AnswerMethod.SWIPED_KNOW
                        )
                    }
                    SwipeDecision.DONT_KNOW -> {
                        triggerCardResolution(
                            isCorrect = false,
                            method = AnswerMethod.SWIPED_DONT_KNOW
                        )
                    }
                    SwipeDecision.SNAP_BACK -> {
                        snapCardBackToCenter()
                    }
                }
            }
        }
        val handleDragCancel: () -> Unit = {
            isActiveDrag = false
            if (isCardCurrentlyInteractive() && (dragOffsetX != 0f || offsetX.value != 0f)) {
                snapCardBackToCenter()
            }
        }
        val handleToggleMic: () -> Unit = {
            if (!hasMicPermission) {
                micAutoEnabled = true
                onRequestMicPermission()
            } else {
                micAutoEnabled = !micAutoEnabled
                if (micAutoEnabled) {
                    speechControllerRef?.startContinuousListening()
                } else {
                    speechControllerRef?.stopListening()
                }
            }
        }

        if (isLandscape) {
            // Fold / Tablet Landscape (na sirku): Vlevo studijni kokpit (statistiky, kontext, historie, hlas), vpravo karta + tlacitka pod rukou
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Levy sloupec: Kokpit (TopBar + Zive statistiky + Kontext & Pamet + Posledni odpovedi + Hlasovy monitor)
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppleSessionTopBar(
                        deck = deck,
                        strings = strings,
                        progressState = progressState,
                        masteredCount = effectiveMasteredCount,
                        sessionTargetCount = totalDeckWords,
                        remainingCount = remainingCount,
                        sessionProgressFraction = sessionProgressFraction,
                        onCloseSession = {
                            speechControllerRef?.stopListening()
                            onCloseSession()
                        }
                    )

                    LandscapeSessionTelemetryRow(
                        strings = strings,
                        results = results,
                        repeatPendingCount = wordsNeedingSecondConfirmation.size,
                        todayCompleted = progressState.todayCompletedWords,
                        dailyGoal = progressState.dailyGoalWords
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WordMemoryInsightsCard(
                            strings = strings,
                            language = deck.language,
                            word = currentWord,
                            srsStat = progressState.getWordSrsStat(currentWord.id, isReversed = isReversedCard),
                            isRevealed = isTranslationRevealed,
                            onSpeakSentence = { sentence ->
                                speechControllerRef?.speakEnglish(sentence)
                            },
                            onRevealHint = handleToggleHint,
                            isReversed = isReversedCard
                        )

                        RecentAttemptsCard(
                            strings = strings,
                            results = results,
                            onReplayWord = handleReplayWordText,
                            onSelectWord = handleReopenPreviousWord
                        )
                    }

                    LiveSpeechBanner(
                        strings = strings,
                        language = deck.language,
                        isListening = isListening,
                        micAutoEnabled = micAutoEnabled,
                        lastHeardText = lastHeardText,
                        feedbackState = feedbackState,
                        speechError = speechError,
                        rmsLevelProvider = { rmsLevel },
                        animateMicWaves = isMicVisualActive,
                        expectCzech = isReversedCard,
                        nativeLanguage = progressState.nativeLanguage
                    )
                }

                // Pravy sloupec: 3D balicek karticek + Ovladaci panel (Nevim / Mic / Vim) primo pod rukou
                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Flashcard3DStackArea(
                        strings = strings,
                        deck = deck,
                        nativeLanguage = progressState.nativeLanguage,
                        currentWord = currentWord,
                        nextWord = nextWord,
                        thirdWord = thirdWord,
                        offsetXProvider = { offsetX.value + dragOffsetX },
                        cardScaleProvider = { cardScale.value },
                        cardAlphaProvider = { cardAlpha.value },
                        feedbackState = feedbackState,
                        showHintTranslation = isTranslationRevealed,
                        onToggleHint = handleToggleHint,
                        onPlayAudio = handlePlayAudio,
                        autoPronounceEnabled = progressState.autoPronounceEnabled,
                        onToggleAutoPronounce = handleToggleAutoPronounce,
                        pauseWhileSpeaking = progressState.pauseCardWhileSpeaking,
                        onTogglePauseWhileSpeaking = handleTogglePauseWhileSpeaking,
                        toggleFeedbackText = toggleFeedbackPopup,
                        onDismissToggleFeedback = { toggleFeedbackPopup = null },
                        recentResults = results,
                        showRecentWordsPanel = showRecentWordsPanel,
                        onToggleRecentWordsPanel = handleToggleRecentWordsPanel,
                        onReplayRecentWord = handleReplayWordText,
                        onReopenRecentWord = handleReopenPreviousWord,
                        onDragStart = handleDragStart,
                        onDragDelta = handleDragDelta,
                        onDragEnd = handleDragEnd,
                        onDragCancel = handleDragCancel,
                        isReversed = isReversedCard,
                        isListening = isListening,
                        micAutoEnabled = micAutoEnabled,
                        readbackWord = readbackWord,
                        readbackIsCorrect = readbackIsCorrect,
                        readbackIsReversed = readbackIsReversed,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )

                    BottomControlBar(
                        strings = strings,
                        isListening = isListening,
                        micAutoEnabled = micAutoEnabled,
                        rmsLevelProvider = { rmsLevel },
                        animateMicWaves = isMicVisualActive,
                        enabled = isCardInteractive,
                        onSwipeDontKnow = {
                            triggerCardResolution(
                                isCorrect = false,
                                method = AnswerMethod.SWIPED_DONT_KNOW
                            )
                        },
                        onToggleMic = handleToggleMic,
                        onSwipeKnow = {
                            triggerCardResolution(
                                isCorrect = true,
                                method = AnswerMethod.SWIPED_KNOW
                            )
                        }
                    )
                }
            }
        } else {
            // Portrait (na vysku): Prirozene Apple-style rozvrzeni s garantovanym odstupem od karty
            val fontScale = LocalDensity.current.fontScale
            val isLargeFont = fontScale > 1.15f
            val isConstrainedHeight = configuration.screenHeightDp < 700 || isLargeFont
            val currentWordSrsStat = remember(currentWord.id, isReversedCard, progressState.srsRevision) {
                progressState.getWordSrsStat(currentWord.id, isReversed = isReversedCard)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 12.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AppleSessionTopBar(
                    deck = deck,
                    strings = strings,
                    progressState = progressState,
                    masteredCount = effectiveMasteredCount,
                    sessionTargetCount = totalDeckWords,
                    remainingCount = remainingCount,
                    sessionProgressFraction = sessionProgressFraction,
                    compact = isConstrainedHeight,
                    onCloseSession = {
                        speechControllerRef?.stopListening()
                        onCloseSession()
                    }
                )

                Spacer(modifier = Modifier.height(if (isConstrainedHeight) 4.dp else 6.dp))

                LiveSpeechBanner(
                    strings = strings,
                    language = deck.language,
                    isListening = isListening,
                    micAutoEnabled = micAutoEnabled,
                    lastHeardText = lastHeardText,
                    feedbackState = feedbackState,
                    speechError = speechError,
                    rmsLevelProvider = { rmsLevel },
                    animateMicWaves = isMicVisualActive,
                    expectCzech = isReversedCard,
                    nativeLanguage = progressState.nativeLanguage,
                    compact = isConstrainedHeight
                )

                Spacer(modifier = Modifier.height(if (isConstrainedHeight) 4.dp else 8.dp))

                Flashcard3DStackArea(
                    strings = strings,
                    deck = deck,
                    nativeLanguage = progressState.nativeLanguage,
                    currentWord = currentWord,
                    nextWord = nextWord,
                    thirdWord = thirdWord,
                    srsStat = currentWordSrsStat,
                    offsetXProvider = { offsetX.value + dragOffsetX },
                    cardScaleProvider = { cardScale.value },
                    cardAlphaProvider = { cardAlpha.value },
                    feedbackState = feedbackState,
                    showHintTranslation = isTranslationRevealed,
                    onToggleHint = handleToggleHint,
                    onPlayAudio = handlePlayAudio,
                    autoPronounceEnabled = progressState.autoPronounceEnabled,
                    onToggleAutoPronounce = handleToggleAutoPronounce,
                    pauseWhileSpeaking = progressState.pauseCardWhileSpeaking,
                    onTogglePauseWhileSpeaking = handleTogglePauseWhileSpeaking,
                    toggleFeedbackText = toggleFeedbackPopup,
                    onDismissToggleFeedback = { toggleFeedbackPopup = null },
                    recentResults = results,
                    showRecentWordsPanel = showRecentWordsPanel,
                    onToggleRecentWordsPanel = handleToggleRecentWordsPanel,
                    onReplayRecentWord = handleReplayWordText,
                    onReopenRecentWord = handleReopenPreviousWord,
                    onDragStart = handleDragStart,
                    onDragDelta = handleDragDelta,
                    onDragEnd = handleDragEnd,
                    onDragCancel = handleDragCancel,
                    isReversed = isReversedCard,
                    isListening = isListening,
                    micAutoEnabled = micAutoEnabled,
                    readbackWord = readbackWord,
                    readbackIsCorrect = readbackIsCorrect,
                    readbackIsReversed = readbackIsReversed,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                // WordMemoryInsightsCard: displayed ONLY when there is sufficient vertical space and normal font
                // When font is large or space is tight, all room is dedicated to the flashcard!
                if (!isConstrainedHeight) {
                    Spacer(modifier = Modifier.height(6.dp))
                    WordMemoryInsightsCard(
                        strings = strings,
                        language = deck.language,
                        word = currentWord,
                        srsStat = currentWordSrsStat,
                        isRevealed = isTranslationRevealed,
                        onSpeakSentence = { sentence ->
                            speechControllerRef?.speakEnglish(sentence)
                        },
                        onRevealHint = handleToggleHint,
                        compact = true,
                        showSentence = configuration.screenHeightDp >= 750,
                        isReversed = isReversedCard
                    )
                }

                // Garantovany 14dp odstup - ovladaci bar uz nikdy nebude nalepeny na karte ani na boxu pameti!
                Spacer(modifier = Modifier.height(14.dp))

                BottomControlBar(
                    strings = strings,
                    isListening = isListening,
                    micAutoEnabled = micAutoEnabled,
                    rmsLevelProvider = { rmsLevel },
                    animateMicWaves = isMicVisualActive,
                    enabled = isCardInteractive,
                    onSwipeDontKnow = {
                        triggerCardResolution(
                            isCorrect = false,
                            method = AnswerMethod.SWIPED_DONT_KNOW
                        )
                    },
                    onToggleMic = handleToggleMic,
                    onSwipeKnow = {
                        triggerCardResolution(
                            isCorrect = true,
                            method = AnswerMethod.SWIPED_KNOW
                        )
                    }
                )
            }
        }
    }
}

private fun maskTargetWordInSentence(sentence: String, target: String): Pair<String, Boolean> {
    if (sentence.isBlank() || target.isBlank()) return sentence to false
    val cleanedTarget = target
        .replace(Regex("\\s*[–-]\\s*.*"), "")
        .replace(Regex("\\(.*?\\)"), "")
        .trim()
    val candidateTokens = cleanedTarget
        .split('/', ',', ';', ' ')
        .map { it.trim() }
        .filter { it.length >= 3 && it.lowercase() !in setOf("the", "and", "for", "los", "las", "una") }
        .distinct()
    if (candidateTokens.isEmpty()) return sentence to false

    var masked = sentence
    var didMask = false
    for (token in candidateTokens) {
        val pattern = Regex("(?i)\\b${Regex.escape(token)}\\w*")
        if (pattern.containsMatchIn(masked)) {
            masked = pattern.replace(masked, "______")
            didMask = true
        }
    }
    return masked to didMask
}

@Composable
private fun LandscapeSessionTelemetryRow(
    strings: UiStrings,
    results: List<CardAttemptResult>,
    repeatPendingCount: Int,
    todayCompleted: Int,
    dailyGoal: Int
) {
    val answered = results.size
    val correct = results.count { it.isCorrect }
    val accuracyText = if (answered > 0) "${(correct * 100) / answered}%" else "—"
    val streak = results.asReversed().takeWhile { it.isCorrect }.count()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TelemetryMiniCard(
            label = if (strings.isCzech) "Přesnost" else "Accuracy",
            value = accuracyText,
            accent = if (answered == 0) AppleBlue else AppleGreen,
            modifier = Modifier.weight(1f)
        )
        TelemetryMiniCard(
            label = if (strings.isCzech) "Série" else "Streak",
            value = "$streak",
            leadingIcon = Icons.Default.LocalFireDepartment,
            accent = if (streak > 0) AppleOrange else TextMuted,
            modifier = Modifier.weight(1f)
        )
        TelemetryMiniCard(
            label = if (repeatPendingCount > 0) {
                if (strings.isCzech) "Opakování" else "To repeat"
            } else {
                if (strings.isCzech) "Dnešní cíl" else "Daily goal"
            },
            value = if (repeatPendingCount > 0) "$repeatPendingCount×" else "$todayCompleted/$dailyGoal",
            accent = if (repeatPendingCount > 0) AppleOrange else AppleIndigo,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TelemetryMiniCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(0.5.dp, CardBorderGray.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = value,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
            }
            Text(
                text = label,
                fontSize = 11.sp,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WordMemoryInsightsCard(
    strings: UiStrings,
    language: cz.slovickaspeak.app.model.LearningLanguage,
    word: VocabWord,
    srsStat: cz.slovickaspeak.app.data.WordSrsStat?,
    isRevealed: Boolean,
    onSpeakSentence: (String) -> Unit,
    onRevealHint: () -> Unit,
    compact: Boolean = false,
    showSentence: Boolean = true,
    isReversed: Boolean = false
) {
    val boxLevel = (srsStat?.box ?: 0).coerceIn(0, 5)
    val lapses = srsStat?.lapses ?: 0
    val statusLabel = when {
        srsStat == null -> if (strings.isCzech) "Nové slovíčko" else "New word"
        boxLevel == 0 -> if (strings.isCzech) "K procvičení" else "Needs review"
        boxLevel >= 4 -> if (strings.isCzech) "V dlouhodobé paměti" else "Mastered"
        else -> if (strings.isCzech) "Upevňuje se • Box $boxLevel/5" else "Learning • Box $boxLevel/5"
    }
    val statusColor = when {
        srsStat == null -> AppleBlue
        boxLevel == 0 -> AppleRed
        boxLevel >= 4 -> AppleGreen
        else -> AppleOrange
    }

    Surface(
        shape = RoundedCornerShape(if (compact) 16.dp else 20.dp),
        color = CardSurface,
        border = BorderStroke(0.5.dp, CardBorderGray.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(if (compact) 16.dp else 20.dp), spotColor = Color.Black.copy(alpha = 0.04f))
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (compact) 11.dp else 14.dp,
                vertical = if (compact) 7.dp else 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 10.dp)
        ) {
            if (compact) {
                // Ultra-compact Portrait header: ikona + nazev + 5 SRS dílků v jednom řádku + štítek
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Psychology,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (strings.isCzech) "Paměť" else "Memory",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                    }

                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (step in 1..5) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (step <= boxLevel) statusColor else SurfaceBg)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusColor.copy(alpha = 0.13f)
                    ) {
                        Text(
                            text = statusLabel,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            } else {
                // Full Landscape header: Pametovy stav + SRS indikátor
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Psychology,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (strings.isCzech) "Paměť & Kontext" else "Memory & Context",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusColor.copy(alpha = 0.13f)
                    ) {
                        Text(
                            text = statusLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                // 5-segment Leitner memory progress bar + optional lapses note
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    for (step in 1..5) {
                        val active = step <= boxLevel
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) statusColor else SurfaceBg)
                        )
                    }
                    if (lapses > 0) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (strings.isCzech) "Chyby: $lapses" else "Lapses: $lapses",
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                }
            }

            // Příkladová věta: zakrytý kontext před odpovědí -> plná věta + audio po odkrytí
            if (showSentence && word.exampleSentence.isNotBlank()) {
                val (maskedSentence, didMask) = remember(word.id, word.exampleSentence, word.english) {
                    maskTargetWordInSentence(word.exampleSentence, word.english)
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isRevealed || isReversed) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSpeakSentence(word.exampleSentence) }
                                .padding(
                                    horizontal = 10.dp,
                                    vertical = if (compact) 5.dp else 10.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "“${word.exampleSentence}”",
                                    fontSize = if (compact) 11.5.sp else 13.sp,
                                    fontStyle = FontStyle.Italic,
                                    color = TextDark,
                                    lineHeight = if (compact) 15.sp else 18.sp,
                                    maxLines = if (compact) 1 else 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!compact && (word.phonetic.isNotBlank() || word.acceptedVariants.isNotEmpty())) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val extraInfo = buildList {
                                        if (word.phonetic.isNotBlank()) add(word.phonetic)
                                        if (word.acceptedVariants.isNotEmpty()) {
                                            val prefix = if (strings.isCzech) "Uznávané:" else "Accepted:"
                                            add("$prefix ${word.acceptedVariants.take(3).joinToString(", ")}")
                                        }
                                    }.joinToString(" • ")
                                    Text(
                                        text = extraInfo,
                                        fontSize = 11.5.sp,
                                        color = TextMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(if (compact) 24.dp else 32.dp)
                                    .clip(CircleShape)
                                    .background(AppleBlueTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    tint = AppleBlue,
                                    modifier = Modifier.size(if (compact) 13.dp else 17.dp)
                                )
                            }
                        }
                    } else if (didMask) {
                        if (compact) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SimpleLightbulbIcon(
                                    tint = AppleBlue,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "“$maskedSentence”",
                                    fontSize = 11.5.sp,
                                    fontStyle = FontStyle.Italic,
                                    color = TextDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (strings.isCzech) {
                                        "Kontextová nápověda (${language.localizedTitle(true).lowercase()})"
                                    } else {
                                        "Context clue (${language.localizedTitle(false)})"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppleBlue
                                )
                                Text(
                                    text = "“$maskedSentence”",
                                    fontSize = 13.sp,
                                    fontStyle = FontStyle.Italic,
                                    color = TextDark,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onRevealHint() }
                                .padding(horizontal = 10.dp, vertical = if (compact) 5.dp else 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SimpleLightbulbIcon(
                                tint = AppleOrange,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (strings.isCzech) {
                                    "Zobrazit překlad a příkladovou větu"
                                } else {
                                    "Reveal translation and example sentence"
                                },
                                fontSize = if (compact) 11.5.sp else 12.5.sp,
                                color = TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentAttemptsCard(
    strings: UiStrings,
    results: List<CardAttemptResult>,
    onReplayWord: (String) -> Unit,
    onSelectWord: (VocabWord) -> Unit = {}
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardSurface,
        border = BorderStroke(0.5.dp, CardBorderGray.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(20.dp), spotColor = Color.Black.copy(alpha = 0.04f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RecentAttemptsPanelContent(
                strings = strings,
                results = results,
                onReplayWord = onReplayWord,
                onSelectWord = onSelectWord
            )
        }
    }
}

@Composable
private fun RecentAttemptsPanelContent(
    strings: UiStrings,
    results: List<CardAttemptResult>,
    onReplayWord: (String) -> Unit,
    onSelectWord: (VocabWord) -> Unit
) {
    val recent = results.asReversed().distinctBy { it.word.id }.take(4)
    val spokenCount = results.count { it.method == AnswerMethod.SPOKEN_CORRECT }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                tint = AppleIndigo,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = if (strings.isCzech) "Poslední odpovědi" else "Recent Answers",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = TextDark
            )
        }

        if (results.isNotEmpty()) {
            Text(
                text = if (strings.isCzech) "$spokenCount hlasem" else "$spokenCount spoken",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = TextMuted
            )
        }
    }

    if (recent.isEmpty()) {
        Text(
            text = if (strings.isCzech) {
                "Tvé odpovědi se zobrazí zde — kliknutím na slovo se vrátíš na jeho kartu."
            } else {
                "Your recent answers will appear here — tap any word to return to its card."
            },
            fontSize = 12.sp,
            color = TextMuted,
            lineHeight = 16.sp
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            recent.forEach { item ->
                val statusColor = if (item.isCorrect) AppleGreen else AppleRed
                val statusBg = if (item.isCorrect) AppleGreenTint else AppleRedTint
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceBg)
                        .clickable { onSelectWord(item.word) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(statusBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (item.isCorrect) Icons.Default.Check else Icons.Default.Close,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(13.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        val leadText = if (item.wasReversed) item.word.english else item.word.czech
                        val tailText = if (item.wasReversed) item.word.czech else item.word.english
                        Text(
                            text = "$leadText → $tailText",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!item.spokenTranscript.isNullOrBlank()) {
                            Text(
                                text = if (strings.isCzech) {
                                    "Rozpoznáno: “${item.spokenTranscript}”"
                                } else {
                                    "Heard: “${item.spokenTranscript}”"
                                },
                                fontSize = 11.sp,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { onReplayWord(item.word.english) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = AppleBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyGoalCelebrationBadge(
    todayCompletedWords: Int,
    dailyGoalWords: Int,
    isCzech: Boolean,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val goalReached = todayCompletedWords >= dailyGoalWords

    var previousCompleted by remember { mutableStateOf(todayCompletedWords) }
    var triggerCelebration by remember { mutableStateOf(false) }

    val bounceScale = remember { Animatable(1f) }
    val glowAlpha = remember { Animatable(if (goalReached) 0.12f else 0f) }
    val iconRotation = remember { Animatable(0f) }
    val particleProgress = remember { Animatable(0f) }

    // Trigger celebration when the goal is reached during the session
    LaunchedEffect(todayCompletedWords, dailyGoalWords) {
        if (todayCompletedWords >= dailyGoalWords && previousCompleted < dailyGoalWords) {
            triggerCelebration = true
        }
        previousCompleted = todayCompletedWords
    }

    LaunchedEffect(triggerCelebration) {
        if (triggerCelebration) {
            try {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } catch (_: Exception) {}

            launch {
                particleProgress.snapTo(0f)
                particleProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(900, easing = CubicBezierEasing(0.18f, 0.75f, 0.22f, 1f))
                )
            }
            launch {
                glowAlpha.snapTo(0.38f)
                glowAlpha.animateTo(
                    targetValue = 0.12f,
                    animationSpec = tween(850, easing = FastOutSlowInEasing)
                )
            }
            launch {
                iconRotation.animateTo(
                    targetValue = -16f,
                    animationSpec = tween(90, easing = LinearOutSlowInEasing)
                )
                iconRotation.animateTo(
                    targetValue = 16f,
                    animationSpec = tween(110, easing = FastOutSlowInEasing)
                )
                iconRotation.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                )
            }
            bounceScale.animateTo(
                targetValue = 1.35f,
                animationSpec = tween(180, easing = FastOutSlowInEasing)
            )
            bounceScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
            triggerCelebration = false
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.graphicsLayer(clip = false)
    ) {
        // Interactive Pill Badge - natural compact size, NEVER stretched by particles!
        Surface(
            shape = RoundedCornerShape(50),
            color = if (goalReached) AppleGreen.copy(alpha = glowAlpha.value.coerceIn(0f, 0.4f)) else Color.Transparent,
            modifier = Modifier
                .scale(bounceScale.value)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {
                    if (goalReached) {
                        triggerCelebration = true
                    }
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                val goalColor = if (goalReached) AppleGreen else AppleBlue
                val iconTint = if (goalReached) Color(0xFFFFB300) else AppleBlue
                Icon(
                    imageVector = if (goalReached) Icons.Filled.EmojiEvents else Icons.Filled.TrackChanges,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier
                        .size(13.5.dp)
                        .graphicsLayer {
                            rotationZ = iconRotation.value
                        }
                )
                val isLargeFont = LocalDensity.current.fontScale > 1.15f
                Text(
                    text = if (isCzech) {
                        if (isLargeFont) "Dnes: $todayCompletedWords/$dailyGoalWords"
                        else "Dnes: $todayCompletedWords / $dailyGoalWords"
                    } else {
                        if (isLargeFont) "Today: $todayCompletedWords/$dailyGoalWords"
                        else "Today: $todayCompletedWords / $dailyGoalWords"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isLargeFont) 11.sp else 11.5.sp,
                    color = goalColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Sparkle Particle Burst - uses matchParentSize so it NEVER alters the badge dimensions!
        if (particleProgress.value in 0.001f..0.999f) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer(clip = false)
            ) {
                val p = particleProgress.value
                val particleCount = 16
                val maxRadius = 72.dp.toPx()
                val centerOffset = Offset(size.width / 2f, size.height / 2f)

                val sparkColors = listOf(
                    Color(0xFFFFD700), // Pure Gold
                    AppleGreen,        // Vibrant Apple Green
                    Color(0xFFFF9500), // Amber Gold
                    Color(0xFF34C759), // Emerald
                    Color(0xFFFFDF00), // Golden Yellow
                    Color(0xFF30D158)  // Mint Sparkle
                )

                for (i in 0 until particleCount) {
                    val angle = (i.toFloat() / particleCount) * (2f * Math.PI.toFloat()) + 0.15f * (i % 2)
                    val distanceFactor = 0.65f + 0.55f * ((i * 7) % 5) / 4f
                    val currentRadius = p * maxRadius * distanceFactor
                    val gravityY = p * p * 14.dp.toPx()
                    val x = centerOffset.x + currentRadius * kotlin.math.cos(angle)
                    val y = centerOffset.y + currentRadius * kotlin.math.sin(angle) + gravityY

                    val sparkAlpha = (1f - p * p).coerceIn(0f, 1f)
                    val sparkSize = (5.dp.toPx() * (1f - p * 0.45f)).coerceAtLeast(1.8f)
                    val color = sparkColors[i % sparkColors.size].copy(alpha = sparkAlpha)

                    if (i % 3 == 0) {
                        // 4-point glittering star
                        val arm = sparkSize * 1.8f
                        val strokeW = (2.2.dp.toPx() * (1f - p)).coerceAtLeast(1.2f)
                        drawLine(
                            color = color,
                            start = Offset(x - arm, y),
                            end = Offset(x + arm, y),
                            strokeWidth = strokeW
                        )
                        drawLine(
                            color = color,
                            start = Offset(x, y - arm),
                            end = Offset(x, y + arm),
                            strokeWidth = strokeW
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = sparkAlpha),
                            radius = sparkSize * 0.45f,
                            center = Offset(x, y)
                        )
                    } else if (i % 3 == 1) {
                        // Diamond spark
                        val d = sparkSize * 1.2f
                        val path = Path().apply {
                            moveTo(x, y - d)
                            lineTo(x + d * 0.7f, y)
                            lineTo(x, y + d)
                            lineTo(x - d * 0.7f, y)
                            close()
                        }
                        drawPath(path = path, color = color)
                    } else {
                        // Soft glowing orb with bright center
                        drawCircle(
                            color = color.copy(alpha = sparkAlpha * 0.45f),
                            radius = sparkSize * 1.5f,
                            center = Offset(x, y)
                        )
                        drawCircle(
                            color = color,
                            radius = sparkSize * 0.9f,
                            center = Offset(x, y)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = sparkAlpha * 0.85f),
                            radius = sparkSize * 0.4f,
                            center = Offset(x, y)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleSessionTopBar(
    deck: VocabDeck,
    strings: UiStrings,
    progressState: cz.slovickaspeak.app.data.ProgressStateHolder,
    masteredCount: Int,
    sessionTargetCount: Int,
    remainingCount: Int,
    sessionProgressFraction: Float,
    onCloseSession: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val fontScale = LocalDensity.current.fontScale
    val isLargeFont = fontScale > 1.15f
    val isConstrained = compact || isLargeFont

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(24.dp), spotColor = Color.Black.copy(alpha = 0.04f))
            .background(CardSurface, RoundedCornerShape(24.dp))
            .border(0.5.dp, CardBorderGray.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = 14.dp,
                vertical = if (isConstrained) 6.dp else 10.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (isConstrained) 4.dp else 6.dp)
        ) {
            val levelColor = Color(deck.level.colorHex)
            val memorySummary = remember(deck.id, progressState.srsRevision, progressState.studyDirection) {
                progressState.getDeckMemorySummary(deck)
            }
            val isDeckFullyMastered = memorySummary.isFullyMastered
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isConstrained) 24.dp else 26.dp)
                            .clip(CircleShape)
                            .background(levelColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        DeckVectorIcon(deck = deck, tint = levelColor, modifier = Modifier.size(if (isConstrained) 14.dp else 16.dp))
                    }
                    Text(
                        text = if (strings.isCzech) deck.title else deck.titleEn,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isConstrained) 13.sp else 14.sp,
                        color = TextDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = levelColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = deck.level.label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = levelColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Close button moved to top-right
                Box(
                    modifier = Modifier
                        .size(if (isConstrained) 26.dp else 30.dp)
                        .clip(CircleShape)
                        .background(SurfaceBg)
                        .clickable { onCloseSession() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(if (isConstrained) 14.dp else 16.dp)
                    )
                }
            }

            // Dual Progress Metrics: Lesson progress on left, Daily limit progress on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = if (strings.isCzech) {
                            if (remainingCount <= 0) {
                                if (isDeckFullyMastered) "Lekce: $masteredCount / $sessionTargetCount • Dokončeno!"
                                else "Projito $masteredCount / $sessionTargetCount"
                            } else if (isConstrained) {
                                "Lekce: $masteredCount / $sessionTargetCount"
                            } else "Lekce: $masteredCount / $sessionTargetCount (zbývá $remainingCount)"
                        } else {
                            if (remainingCount <= 0) {
                                if (isDeckFullyMastered) "Lesson: $masteredCount / $sessionTargetCount • Done!"
                                else "Completed $masteredCount / $sessionTargetCount"
                            } else if (isConstrained) {
                                "Lesson: $masteredCount / $sessionTargetCount"
                            } else "Lesson: $masteredCount / $sessionTargetCount ($remainingCount left)"
                        },
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (isConstrained) 11.sp else 11.5.sp,
                        color = if (remainingCount <= 0) (if (isDeckFullyMastered) AppleGreen else AppleBlue) else TextDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (remainingCount <= 0) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (isDeckFullyMastered) AppleGreen else AppleBlue,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                DailyGoalCelebrationBadge(
                    todayCompletedWords = progressState.todayCompletedWords,
                    dailyGoalWords = progressState.dailyGoalWords,
                    isCzech = strings.isCzech
                )
            }

            // Session Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isConstrained) 6.dp else 8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurfaceBg)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(sessionProgressFraction.coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                colors = if (remainingCount <= 0 && isDeckFullyMastered) {
                                    listOf(AppleGreen, AppleGreenDark)
                                } else {
                                    listOf(AppleBlue, AppleIndigo)
                                }
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun Flashcard3DStackArea(
    strings: UiStrings,
    deck: VocabDeck,
    nativeLanguage: cz.slovickaspeak.app.model.LearningLanguage = cz.slovickaspeak.app.model.LearningLanguage.CZECH,
    currentWord: VocabWord,
    nextWord: VocabWord?,
    thirdWord: VocabWord?,
    srsStat: cz.slovickaspeak.app.data.WordSrsStat? = null,
    offsetXProvider: () -> Float,
    cardScaleProvider: () -> Float,
    cardAlphaProvider: () -> Float,
    feedbackState: CardFeedbackState,
    showHintTranslation: Boolean,
    onToggleHint: () -> Unit,
    onPlayAudio: () -> Unit,
    autoPronounceEnabled: Boolean = false,
    onToggleAutoPronounce: () -> Unit = {},
    pauseWhileSpeaking: Boolean = true,
    onTogglePauseWhileSpeaking: () -> Unit = {},
    toggleFeedbackText: String? = null,
    onDismissToggleFeedback: () -> Unit = {},
    recentResults: List<CardAttemptResult> = emptyList(),
    showRecentWordsPanel: Boolean = false,
    onToggleRecentWordsPanel: () -> Unit = {},
    onReplayRecentWord: (String) -> Unit = {},
    onReopenRecentWord: (VocabWord) -> Unit = {},
    onDragStart: () -> Unit = {},
    onDragDelta: (Float) -> Unit,
    onDragEnd: (Float) -> Unit,
    onDragCancel: () -> Unit = {},
    modifier: Modifier = Modifier,
    isReversed: Boolean = false,
    isListening: Boolean = false,
    micAutoEnabled: Boolean = true,
    readbackWord: VocabWord? = null,
    readbackIsCorrect: Boolean = true,
    readbackIsReversed: Boolean = false
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // Active Foreground Card (reads offsetX, scale, alpha ONLY in graphicsLayer)
        SwipeableVocabCard(
            strings = strings,
            language = deck.language,
            nativeLanguage = nativeLanguage,
            word = currentWord,
            deckLevelLabel = "${deck.level.label} • ${deck.level.localizedDescription(strings.isCzech)}",
            deckLevelColor = Color(deck.level.colorHex),
            srsStat = srsStat,
            offsetXProvider = offsetXProvider,
            scaleProvider = cardScaleProvider,
            alphaProvider = cardAlphaProvider,
            feedbackState = feedbackState,
            showHintTranslation = showHintTranslation,
            onToggleHint = onToggleHint,
            onPlayAudio = onPlayAudio,
            autoPronounceEnabled = autoPronounceEnabled,
            onToggleAutoPronounce = onToggleAutoPronounce,
            pauseWhileSpeaking = pauseWhileSpeaking,
            onTogglePauseWhileSpeaking = onTogglePauseWhileSpeaking,
            toggleFeedbackText = toggleFeedbackText,
            onDismissToggleFeedback = onDismissToggleFeedback,
            recentResults = recentResults,
            showRecentWordsPanel = showRecentWordsPanel,
            onToggleRecentWordsPanel = onToggleRecentWordsPanel,
            onReplayRecentWord = onReplayRecentWord,
            onReopenRecentWord = onReopenRecentWord,
            onDragStart = onDragStart,
            onDragDelta = onDragDelta,
            onDragEnd = onDragEnd,
            onDragCancel = onDragCancel,
            isReversed = isReversed,
            isListening = isListening,
            micAutoEnabled = micAutoEnabled
        )

        // Compact Cupertino bounce card displaying spoken word + phonetic after card exits
        // Uses pure scaleIn/scaleOut (no alpha fade layer) + explicit RoundedCornerShape shadow so shadow corners stay rounded from frame 0
        AnimatedVisibility(
            visible = readbackWord != null,
            enter = scaleIn(
                initialScale = 0.76f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ),
            exit = scaleOut(
                targetScale = 0.85f,
                animationSpec = tween(110)
            )
        ) {
            readbackWord?.let { rw ->
                WordPronounceReadbackBubble(
                    strings = strings,
                    word = rw,
                    isCorrect = readbackIsCorrect,
                    isReversed = readbackIsReversed
                )
            }
        }
    }
}

@Composable
private fun WordPronounceReadbackBubble(
    strings: UiStrings,
    word: VocabWord,
    isCorrect: Boolean,
    isReversed: Boolean
) {
    val accentColor = if (isCorrect) AppleGreen else AppleRed
    val pillBg = if (isCorrect) AppleGreenTint else AppleRedTint
    val primaryText = if (isReversed) {
        word.czech.replace(Regex("\\s*\\(.*?\\)"), "").split("/", ";", ",").firstOrNull()?.trim().orEmpty().ifEmpty { word.czech }
    } else {
        word.english
    }
    val secondaryText = if (isReversed) word.english else word.czech
    val statusBadge = when {
        isCorrect && strings.isCzech -> "Výslovnost"
        isCorrect -> "Pronunciation"
        strings.isCzech -> "Zapamatuj si"
        else -> "Remember this"
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = CardElevatedSurface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth(0.84f)
            .padding(horizontal = 8.dp)
            .softRoundedShadow(cornerRadius = 26.dp, maxAlpha = 0.16f, spreadDp = 18.dp, offsetYDp = 7.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = pillBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = statusBadge,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }
            }

            Text(
                text = primaryText,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = TextDark,
                textAlign = TextAlign.Center,
                lineHeight = 31.sp
            )

            if (word.phonetic.isNotBlank()) {
                Text(
                    text = word.phonetic,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppleBlue,
                    textAlign = TextAlign.Center
                )
            }

            if (secondaryText.isNotBlank()) {
                Text(
                    text = secondaryText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AudioWaveVisualizer(
    color: Color,
    rmsLevel: Float = 0f,
    rmsLevelProvider: () -> Float = { rmsLevel },
    animateWaves: Boolean = true,
    modifier: Modifier = Modifier
) {
    // Store State<Float> objects without reading .value during composition -> Canvas draws on GPU with zero layout/recomposition
    val h1State: State<Float>
    val h2State: State<Float>
    val h3State: State<Float>
    val h4State: State<Float>
    val h5State: State<Float>

    if (animateWaves) {
        val infiniteTransition = rememberInfiniteTransition(label = "audioWaveBars")
        h1State = infiniteTransition.animateFloat(
            initialValue = 4f, targetValue = 13f,
            animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "h1"
        )
        h2State = infiniteTransition.animateFloat(
            initialValue = 14f, targetValue = 5f,
            animationSpec = infiniteRepeatable(tween(360, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "h2"
        )
        h3State = infiniteTransition.animateFloat(
            initialValue = 6f, targetValue = 16f,
            animationSpec = infiniteRepeatable(tween(480, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "h3"
        )
        h4State = infiniteTransition.animateFloat(
            initialValue = 13f, targetValue = 6f,
            animationSpec = infiniteRepeatable(tween(400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "h4"
        )
        h5State = infiniteTransition.animateFloat(
            initialValue = 5f, targetValue = 11f,
            animationSpec = infiniteRepeatable(tween(450, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "h5"
        )
    } else {
        h1State = remember { mutableFloatStateOf(5f) }
        h2State = remember { mutableFloatStateOf(8f) }
        h3State = remember { mutableFloatStateOf(11f) }
        h4State = remember { mutableFloatStateOf(8f) }
        h5State = remember { mutableFloatStateOf(5f) }
    }

    val boostAnim = remember { Animatable(0f) }
    LaunchedEffect(animateWaves, rmsLevelProvider) {
        if (!animateWaves) {
            boostAnim.snapTo(0f)
        } else {
            snapshotFlow { (rmsLevelProvider() * 8.0f).coerceIn(0f, 9f) }
                .collectLatest { targetBoost ->
                    val duration = if (targetBoost > boostAnim.value) 150 else 280
                    boostAnim.animateTo(
                        targetValue = targetBoost,
                        animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing)
                    )
                }
        }
    }

    Canvas(
        modifier = modifier
            .width(27.dp)
            .height(18.dp)
    ) {
        val barWidthPx = 3.dp.toPx()
        val gapPx = 3.dp.toPx()
        val corner = CornerRadius(barWidthPx / 2f, barWidthPx / 2f)
        val boost = boostAnim.value
        val maxH = size.height
        val heights = floatArrayOf(h1State.value, h2State.value, h3State.value, h4State.value, h5State.value)
        for (i in heights.indices) {
            val hPx = (heights[i] + boost).coerceIn(4f, 18f).dp.toPx().coerceAtMost(maxH)
            val x = i * (barWidthPx + gapPx)
            val y = (maxH - hPx) * 0.5f
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidthPx, hPx),
                cornerRadius = corner
            )
        }
    }
}

@Composable
private fun LiveSpeechBanner(
    strings: UiStrings,
    language: cz.slovickaspeak.app.model.LearningLanguage,
    isListening: Boolean,
    micAutoEnabled: Boolean,
    lastHeardText: String?,
    feedbackState: CardFeedbackState,
    speechError: String?,
    rmsLevel: Float = 0f,
    rmsLevelProvider: () -> Float = { rmsLevel },
    animateMicWaves: Boolean = micAutoEnabled,
    expectCzech: Boolean = false,
    nativeLanguage: LearningLanguage = LearningLanguage.CZECH,
    isMicSleeping: Boolean = false,
    onWakeMic: () -> Unit = {},
    compact: Boolean = false
) {
    val fontScale = LocalDensity.current.fontScale
    val isLargeFont = fontScale > 1.15f
    val isConstrained = compact || isLargeFont

    val bgColor by animateColorAsState(
        targetValue = when (feedbackState) {
            CardFeedbackState.SPOKEN_CORRECT, CardFeedbackState.SWIPED_CORRECT -> AppleGreenTint
            CardFeedbackState.SWIPED_WRONG, CardFeedbackState.SPOKEN_WRONG_FLASH -> AppleRedTint
            CardFeedbackState.NEUTRAL -> CardSurface
        },
        label = "bannerBg"
    )

    val dotColor = when (feedbackState) {
        CardFeedbackState.SPOKEN_CORRECT, CardFeedbackState.SWIPED_CORRECT -> AppleGreen
        CardFeedbackState.SWIPED_WRONG, CardFeedbackState.SPOKEN_WRONG_FLASH -> AppleRed
        CardFeedbackState.NEUTRAL -> if (micAutoEnabled && !isMicSleeping) AppleGreen else TextMuted
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(0.5.dp, CardBorderGray.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isMicSleeping, onClick = onWakeMic)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = 14.dp,
                vertical = if (isConstrained) 5.dp else 9.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(if (isConstrained) 7.dp else 8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )

            // Dynamic Audio Waveform (Canvas GPU draw phase with zero measure/layout churn)
            if (micAutoEnabled && isListening && feedbackState == CardFeedbackState.NEUTRAL && !isMicSleeping) {
                Spacer(modifier = Modifier.width(6.dp))
                AudioWaveVisualizer(
                    color = dotColor,
                    rmsLevelProvider = rmsLevelProvider,
                    animateWaves = animateMicWaves
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            val statusText = when {
                isMicSleeping ->
                    if (strings.isCzech) "🔋 Mikrofon pozastaven (klepněte pro probuzení)"
                    else "🔋 Mic paused (tap to wake)"
                feedbackState == CardFeedbackState.SPOKEN_CORRECT ->
                    strings.bannerSpokenCorrect(lastHeardText ?: "")
                feedbackState == CardFeedbackState.SPOKEN_WRONG_FLASH ->
                    strings.bannerSpokenWrong(lastHeardText ?: "")
                feedbackState == CardFeedbackState.SWIPED_CORRECT ->
                    strings.bannerMarkedKnow
                feedbackState == CardFeedbackState.SWIPED_WRONG ->
                    strings.bannerMarkedDontKnow
                speechError != null -> speechError
                !micAutoEnabled ->
                    strings.bannerMicOff
                !lastHeardText.isNullOrBlank() ->
                    strings.bannerHeard(lastHeardText)
                micAutoEnabled ->
                    if (isConstrained) {
                        if (strings.isCzech) "Poslouchám... řekni slovo"
                        else "Listening... speak now"
                    } else if (expectCzech) {
                        if (nativeLanguage == LearningLanguage.CZECH) strings.bannerListeningCzech
                        else strings.bannerListeningForLanguage(nativeLanguage)
                    } else {
                        strings.bannerListeningForLanguage(language)
                    }
                else ->
                    strings.bannerMicOff
            }

            Text(
                text = statusText,
                fontSize = if (isConstrained) 12.sp else 13.sp,
                fontWeight = FontWeight.Medium,
                color = TextDark,
                textAlign = TextAlign.Center,
                maxLines = if (isConstrained) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun Modifier.softRoundedShadow(
    cornerRadius: Dp,
    maxAlpha: Float = 0.11f,
    spreadDp: Dp = 16.dp,
    offsetYDp: Dp = 6.dp,
    layers: Int = 6,
    shadowColor: Color = Color.Black,
    alphaProvider: () -> Float = { 1f }
): Modifier = drawBehind {
    val externalAlpha = alphaProvider().coerceIn(0f, 1f)
    if (externalAlpha <= 0.001f) return@drawBehind
    val baseRadius = cornerRadius.toPx()
    val maxSpread = spreadDp.toPx()
    val offsetY = offsetYDp.toPx()
    for (i in layers downTo 1) {
        val fraction = i.toFloat() / layers.toFloat()
        val extra = maxSpread * fraction
        val layerAlpha = ((maxAlpha / layers) * (1.6f - fraction * 0.85f) * externalAlpha)
        drawRoundRect(
            color = shadowColor.copy(alpha = layerAlpha.coerceIn(0f, maxAlpha)),
            topLeft = Offset(-extra * 0.5f, -extra * 0.3f + offsetY * fraction),
            size = Size(size.width + extra, size.height + extra),
            cornerRadius = CornerRadius(baseRadius + extra * 0.5f, baseRadius + extra * 0.5f)
        )
    }
}

@Composable
private fun SimpleEyeIcon(
    enabled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier.size(15.dp)
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = 1.35.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height

        val eyePath = Path().apply {
            moveTo(w * 0.06f, h * 0.50f)
            cubicTo(w * 0.26f, h * 0.08f, w * 0.74f, h * 0.08f, w * 0.94f, h * 0.50f)
            cubicTo(w * 0.74f, h * 0.92f, w * 0.26f, h * 0.92f, w * 0.06f, h * 0.50f)
            close()
        }
        drawPath(eyePath, color = tint, style = stroke)
        drawCircle(
            color = tint,
            radius = w * 0.17f,
            center = Offset(w * 0.50f, h * 0.50f)
        )
        if (!enabled) {
            drawLine(
                color = tint,
                start = Offset(w * 0.12f, h * 0.12f),
                end = Offset(w * 0.88f, h * 0.88f),
                strokeWidth = 1.35.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun SimpleSpeakerIcon(
    enabled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier.size(15.dp)
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height

        val hornPath = Path().apply {
            moveTo(w * 0.16f, h * 0.36f)
            lineTo(w * 0.36f, h * 0.36f)
            lineTo(w * 0.60f, h * 0.18f)
            lineTo(w * 0.60f, h * 0.82f)
            lineTo(w * 0.36f, h * 0.64f)
            lineTo(w * 0.16f, h * 0.64f)
            close()
        }
        drawPath(hornPath, color = tint, style = stroke)

        if (enabled) {
            val wavePath = Path().apply {
                moveTo(w * 0.74f, h * 0.34f)
                quadraticTo(w * 0.86f, h * 0.50f, w * 0.74f, h * 0.66f)
            }
            drawPath(wavePath, color = tint, style = stroke)
        } else {
            drawLine(
                color = tint,
                start = Offset(w * 0.18f, h * 0.18f),
                end = Offset(w * 0.82f, h * 0.82f),
                strokeWidth = 1.3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun SimpleHistoryIcon(
    enabled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier.size(15.dp)
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height
        val cx = w * 0.50f
        val cy = h * 0.50f
        val r = w * 0.36f

        val arcRect = Rect(cx - r, cy - r, cx + r, cy + r)
        val arcPath = Path().apply {
            arcTo(arcRect, 30f, 300f, false)
        }
        drawPath(arcPath, color = tint, style = stroke)

        val arrowTip = Offset(cx - r * 0.50f, cy - r * 0.86f)
        val arrowPath = Path().apply {
            moveTo(arrowTip.x - w * 0.10f, arrowTip.y + h * 0.08f)
            lineTo(arrowTip.x, arrowTip.y)
            lineTo(arrowTip.x + w * 0.08f, arrowTip.y + h * 0.10f)
        }
        drawPath(arrowPath, color = tint, style = stroke)

        drawLine(
            color = tint,
            start = Offset(cx, cy),
            end = Offset(cx, cy - r * 0.55f),
            strokeWidth = 1.3.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(cx, cy),
            end = Offset(cx + r * 0.45f, cy),
            strokeWidth = 1.3.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun SimpleLightbulbIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(15.dp)
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = 1.35.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width
        val h = size.height

        // Bulb glass contour
        val bulbPath = Path().apply {
            moveTo(w * 0.36f, h * 0.70f)
            cubicTo(w * 0.12f, h * 0.48f, w * 0.18f, h * 0.12f, w * 0.50f, h * 0.12f)
            cubicTo(w * 0.82f, h * 0.12f, w * 0.88f, h * 0.48f, w * 0.64f, h * 0.70f)
            lineTo(w * 0.36f, h * 0.70f)
        }
        drawPath(bulbPath, color = tint, style = stroke)

        // Socket threaded base
        drawLine(
            color = tint,
            start = Offset(w * 0.40f, h * 0.82f),
            end = Offset(w * 0.60f, h * 0.82f),
            strokeWidth = 1.35.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.44f, h * 0.92f),
            end = Offset(w * 0.56f, h * 0.92f),
            strokeWidth = 1.35.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun CardCornerToolbarCapsule(
    pauseWhileSpeaking: Boolean,
    onTogglePauseWhileSpeaking: () -> Unit,
    autoPronounceEnabled: Boolean,
    onToggleAutoPronounce: () -> Unit,
    showRecentWordsPanel: Boolean,
    onToggleRecentWordsPanel: () -> Unit,
    strings: UiStrings
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = SurfaceBg,
        border = BorderStroke(0.5.dp, CardBorderGray.copy(alpha = 0.55f)),
        modifier = Modifier.height(28.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onTogglePauseWhileSpeaking),
                contentAlignment = Alignment.Center
            ) {
                SimpleEyeIcon(
                    enabled = pauseWhileSpeaking,
                    tint = if (pauseWhileSpeaking) AppleBlue else TextMuted.copy(alpha = 0.45f)
                )
            }

            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleAutoPronounce),
                contentAlignment = Alignment.Center
            ) {
                SimpleSpeakerIcon(
                    enabled = autoPronounceEnabled,
                    tint = if (autoPronounceEnabled) AppleBlue else TextMuted.copy(alpha = 0.45f)
                )
            }

            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleRecentWordsPanel),
                contentAlignment = Alignment.Center
            ) {
                SimpleHistoryIcon(
                    enabled = !showRecentWordsPanel,
                    tint = if (!showRecentWordsPanel) AppleBlue else TextMuted.copy(alpha = 0.45f)
                )
            }
        }
    }
}

@Composable
private fun SwipeableVocabCard(
    strings: UiStrings,
    language: cz.slovickaspeak.app.model.LearningLanguage,
    nativeLanguage: cz.slovickaspeak.app.model.LearningLanguage = cz.slovickaspeak.app.model.LearningLanguage.CZECH,
    word: VocabWord,
    deckLevelLabel: String,
    deckLevelColor: Color,
    srsStat: cz.slovickaspeak.app.data.WordSrsStat? = null,
    offsetXProvider: () -> Float,
    scaleProvider: () -> Float,
    alphaProvider: () -> Float,
    feedbackState: CardFeedbackState,
    showHintTranslation: Boolean,
    onToggleHint: () -> Unit,
    onPlayAudio: () -> Unit,
    autoPronounceEnabled: Boolean = false,
    onToggleAutoPronounce: () -> Unit = {},
    pauseWhileSpeaking: Boolean = true,
    onTogglePauseWhileSpeaking: () -> Unit = {},
    toggleFeedbackText: String? = null,
    onDismissToggleFeedback: () -> Unit = {},
    recentResults: List<CardAttemptResult> = emptyList(),
    showRecentWordsPanel: Boolean = false,
    onToggleRecentWordsPanel: () -> Unit = {},
    onReplayRecentWord: (String) -> Unit = {},
    onReopenRecentWord: (VocabWord) -> Unit = {},
    onDragStart: () -> Unit = {},
    onDragDelta: (Float) -> Unit,
    onDragEnd: (Float) -> Unit,
    onDragCancel: () -> Unit = {},
    isReversed: Boolean = false,
    isListening: Boolean = false,
    micAutoEnabled: Boolean = true
) {
    val currentOffsetXProvider by rememberUpdatedState(offsetXProvider)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragDelta by rememberUpdatedState(onDragDelta)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    val badgeThresholdPx = with(LocalDensity.current) { 26.dp.toPx() }

    // Derived states so swipe badges only recompose when crossing the 26dp threshold, NOT every frame!
    val showLeftSwipeBadge by remember(badgeThresholdPx) {
        derivedStateOf { currentOffsetXProvider() < -badgeThresholdPx }
    }
    val showRightSwipeBadge by remember(badgeThresholdPx) {
        derivedStateOf { currentOffsetXProvider() > badgeThresholdPx }
    }

    val isListeningActive = micAutoEnabled && isListening && feedbackState == CardFeedbackState.NEUTRAL
    val infiniteTransition = rememberInfiniteTransition(label = "micBreathing")
    val breathingPulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulse"
    )

    val cardBg by animateColorAsState(
        targetValue = when (feedbackState) {
            CardFeedbackState.SPOKEN_CORRECT, CardFeedbackState.SWIPED_CORRECT -> AppleGreenTint
            CardFeedbackState.SWIPED_WRONG, CardFeedbackState.SPOKEN_WRONG_FLASH -> AppleRedTint
            CardFeedbackState.NEUTRAL -> CardSurface
        },
        animationSpec = tween(160),
        label = "cardBg"
    )

    val cardBorder by animateColorAsState(
        targetValue = when {
            feedbackState == CardFeedbackState.SPOKEN_CORRECT ||
                    feedbackState == CardFeedbackState.SWIPED_CORRECT ||
                    showRightSwipeBadge -> AppleGreen
            feedbackState == CardFeedbackState.SWIPED_WRONG ||
                    feedbackState == CardFeedbackState.SPOKEN_WRONG_FLASH ||
                    showLeftSwipeBadge -> AppleRed
            isListeningActive -> AppleBlue.copy(alpha = 0.45f + 0.45f * breathingPulse)
            else -> CardBorderGray.copy(alpha = 0.55f)
        },
        animationSpec = tween(160),
        label = "cardBorder"
    )

    // Draw shadow outside the alpha graphicsLayer so saveLayer never clips shadow spread to a sharp rectangle
    // Place .pointerInput(Unit) BEFORE .graphicsLayer so touch deltas are read in the stationary card slot!
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.97f)
            .pointerInput(Unit) {
                val velocityTracker = VelocityTracker()
                detectHorizontalDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                        currentOnDragStart()
                    },
                    onDragEnd = {
                        val velocityX = velocityTracker.calculateVelocity().x
                        currentOnDragEnd(velocityX)
                    },
                    onDragCancel = {
                        currentOnDragCancel()
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        currentOnDragDelta(dragAmount)
                    }
                )
            }
            .graphicsLayer {
                val x = currentOffsetXProvider()
                val s = scaleProvider()
                translationX = x
                translationY = -abs(x) * 0.035f
                rotationZ = (x / 52f).coerceIn(-12f, 12f)
                scaleX = s
                scaleY = s
                alpha = alphaProvider()
            }
            .softRoundedShadow(
                cornerRadius = 34.dp,
                maxAlpha = if (isListeningActive) (0.12f + 0.08f * breathingPulse) else 0.11f,
                spreadDp = if (isListeningActive) (16f + 6f * breathingPulse).dp else 16.dp,
                offsetYDp = 6.dp,
                shadowColor = if (isListeningActive) AppleBlue else Color.Black,
                alphaProvider = alphaProvider
            )
    ) {
        Surface(
            shape = RoundedCornerShape(34.dp),
            color = cardBg,
            border = BorderStroke(
                if (feedbackState == CardFeedbackState.NEUTRAL && !showLeftSwipeBadge && !showRightSwipeBadge) {
                    if (isListeningActive) 1.5.dp else 1.dp
                } else 2.5.dp,
                cardBorder
            ),
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = alphaProvider()
                }
        ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val fontScale = LocalDensity.current.fontScale
            val isLargeFont = fontScale > 1.15f
            val isUltraCompactCard = maxHeight < 290.dp || isLargeFont
            val isCompactCard = maxHeight < 350.dp
            val cardVertPadding = when {
                maxHeight < 240.dp -> 6.dp
                isUltraCompactCard -> 8.dp
                isCompactCard -> 10.dp
                else -> 14.dp
            }
            val emojiBoxSize = when {
                maxHeight < 240.dp -> 36.dp
                isUltraCompactCard -> 44.dp
                isCompactCard -> 56.dp
                else -> 74.dp
            }
            val emojiFontSize = when {
                maxHeight < 240.dp -> 19.sp
                isUltraCompactCard -> 23.sp
                isCompactCard -> 29.sp
                else -> 38.sp
            }
            val hintSlotMinHeight = when {
                maxHeight < 240.dp -> 38.dp
                isUltraCompactCard -> 42.dp
                isCompactCard -> 48.dp
                else -> 56.dp
            }
            val showEmoji = maxHeight >= 200.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = cardVertPadding),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Top Row: Left/Right Swipe Badges + Word Display & Auto-Pronounce Corner Toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (showLeftSwipeBadge ||
                            feedbackState == CardFeedbackState.SWIPED_WRONG ||
                            feedbackState == CardFeedbackState.SPOKEN_WRONG_FLASH
                        ) {
                            Surface(
                                color = AppleRed,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (feedbackState == CardFeedbackState.SPOKEN_WRONG_FLASH) {
                                        strings.badgeTryAgain
                                    } else {
                                        strings.badgeDontKnow
                                    },
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        } else {
                            val boxLevel = (srsStat?.box ?: 0).coerceIn(0, 5)
                            val badgeLabel = if (boxLevel > 0 && isLargeFont) "$deckLevelLabel • Box $boxLevel/5" else deckLevelLabel
                            Surface(
                                color = deckLevelColor.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = badgeLabel,
                                    color = deckLevelColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (showRightSwipeBadge ||
                        feedbackState == CardFeedbackState.SPOKEN_CORRECT ||
                        feedbackState == CardFeedbackState.SWIPED_CORRECT
                    ) {
                        Surface(
                            color = AppleGreen,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (feedbackState == CardFeedbackState.SPOKEN_CORRECT) {
                                    strings.badgeSpoken
                                } else {
                                    strings.badgeKnow
                                },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    } else {
                        CardCornerToolbarCapsule(
                            pauseWhileSpeaking = pauseWhileSpeaking,
                            onTogglePauseWhileSpeaking = onTogglePauseWhileSpeaking,
                            autoPronounceEnabled = autoPronounceEnabled,
                            onToggleAutoPronounce = onToggleAutoPronounce,
                            showRecentWordsPanel = showRecentWordsPanel,
                            onToggleRecentWordsPanel = onToggleRecentWordsPanel,
                            strings = strings
                        )
                    }
                }

                // 2. Middle Content (Word is King - centered with weight(1f), verticalScroll safety)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (showEmoji) {
                            val emojiCorner = if (isUltraCompactCard) 14.dp else 22.dp
                            Surface(
                                shape = RoundedCornerShape(emojiCorner),
                                color = SurfaceBg,
                                border = BorderStroke(1.dp, CardBorderGray.copy(alpha = 0.45f)),
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .size(emojiBoxSize)
                                    .softRoundedShadow(
                                        cornerRadius = emojiCorner,
                                        maxAlpha = 0.08f,
                                        spreadDp = 6.dp,
                                        offsetYDp = 2.dp
                                    )
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(CardElevatedSurface, SurfaceBg)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = word.emoji,
                                        fontSize = emojiFontSize
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(if (isUltraCompactCard) 4.dp else 8.dp))
                        }

                        val targetSpeakLanguage = if (isReversed) nativeLanguage else language
                        Text(
                            text = strings.cardPromptSpeakLanguage(targetSpeakLanguage),
                            fontSize = if (isUltraCompactCard) 9.5.sp else 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleBlue,
                            letterSpacing = 1.1.sp
                        )

                        Spacer(modifier = Modifier.height(if (isUltraCompactCard) 2.dp else 4.dp))

                        val frontWordText = if (isReversed) word.english else word.czech
                        Text(
                            text = frontWordText,
                            fontSize = when {
                                isUltraCompactCard && frontWordText.length > 22 -> 19.sp
                                isUltraCompactCard -> 22.sp
                                frontWordText.length > 34 -> 20.sp
                                frontWordText.length > 22 -> 23.sp
                                else -> 26.sp
                            },
                            fontWeight = FontWeight.ExtraBold,
                            color = TextDark,
                            textAlign = TextAlign.Center,
                            lineHeight = when {
                                isUltraCompactCard -> 25.sp
                                frontWordText.length > 34 -> 25.sp
                                frontWordText.length > 22 -> 28.sp
                                else -> 32.sp
                            },
                            letterSpacing = (-0.4).sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        if (isReversed && word.phonetic.isNotEmpty() && !isUltraCompactCard) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = word.phonetic,
                                fontSize = 12.5.sp,
                                color = TextMuted
                            )
                        }
                    }
                }

                // 3. Dedicated Bottom Slot: either Hint pill OR Translation card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = hintSlotMinHeight),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !showHintTranslation,
                        enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.92f, animationSpec = tween(150)),
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.92f, animationSpec = tween(120))
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SurfaceBg,
                            border = BorderStroke(0.5.dp, CardBorderGray.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onToggleHint)
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = 16.dp,
                                    vertical = if (isUltraCompactCard) 7.dp else 9.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                SimpleLightbulbIcon(
                                    tint = AppleOrange,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = strings.showHintButton,
                                    fontSize = if (isUltraCompactCard) 12.sp else 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextDark
                                )
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showHintTranslation,
                        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(180, easing = AppleGlideEasing)),
                        exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.94f, animationSpec = tween(130))
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = SurfaceBg,
                            border = BorderStroke(0.5.dp, CardBorderGray),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(
                                    horizontal = 14.dp,
                                    vertical = if (isCompactCard) 8.dp else 12.dp
                                ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                val revealedText = if (isReversed) word.czech else word.english
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                                ) {
                                    Text(
                                        text = revealedText,
                                        fontSize = when {
                                            revealedText.length > 26 -> 18.sp
                                            isCompactCard || revealedText.length > 18 -> 20.sp
                                            else -> 24.sp
                                        },
                                        lineHeight = when {
                                            revealedText.length > 26 -> 22.sp
                                            isCompactCard || revealedText.length > 18 -> 24.sp
                                            else -> 28.sp
                                        },
                                        fontWeight = FontWeight.Bold,
                                        color = AppleBlue,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (!isReversed) {
                                        IconButton(
                                            onClick = onPlayAudio,
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = null,
                                                tint = AppleBlue
                                            )
                                        }
                                    }
                                }
                                if (!isReversed && word.phonetic.isNotEmpty()) {
                                    Text(
                                        text = word.phonetic,
                                        fontSize = if (isCompactCard) 12.5.sp else 14.sp,
                                        color = TextMuted
                                    )
                                }
                                if (!isCompactCard && word.exampleSentence.isNotEmpty()) {
                                    Text(
                                        text = "“${word.exampleSentence}”",
                                        fontSize = 12.sp,
                                        fontStyle = FontStyle.Italic,
                                        color = TextMuted,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showRecentWordsPanel) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onToggleRecentWordsPanel
                        )
                )
            }

            AnimatedVisibility(
                visible = showRecentWordsPanel,
                enter = scaleIn(
                    initialScale = 0.92f,
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMedium
                    )
                ),
                exit = scaleOut(
                    targetScale = 0.94f,
                    animationSpec = tween(120)
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = cardVertPadding + 42.dp, start = 14.dp, end = 14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CardElevatedSurface,
                    border = BorderStroke(0.5.dp, CardBorderGray.copy(alpha = 0.85f)),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .softRoundedShadow(
                            cornerRadius = 20.dp,
                            maxAlpha = 0.14f,
                            spreadDp = 12.dp,
                            offsetYDp = 5.dp
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RecentAttemptsPanelContent(
                            strings = strings,
                            results = recentResults,
                            onReplayWord = onReplayRecentWord,
                            onSelectWord = onReopenRecentWord
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !showRecentWordsPanel && !toggleFeedbackText.isNullOrBlank(),
                enter = scaleIn(
                    initialScale = 0.90f,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMedium
                    )
                ),
                exit = scaleOut(
                    targetScale = 0.92f,
                    animationSpec = tween(120)
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = cardVertPadding + 42.dp, start = 14.dp, end = 14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardElevatedSurface,
                    border = BorderStroke(0.8.dp, AppleBlue.copy(alpha = 0.35f)),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .softRoundedShadow(
                            cornerRadius = 16.dp,
                            maxAlpha = 0.12f,
                            spreadDp = 10.dp,
                            offsetYDp = 4.dp
                        )
                        .clickable { onDismissToggleFeedback() }
                ) {
                    Text(
                        text = toggleFeedbackText ?: "",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextDark,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun BottomControlBar(
    strings: UiStrings,
    isListening: Boolean,
    micAutoEnabled: Boolean,
    rmsLevel: Float = 0f,
    rmsLevelProvider: () -> Float = { rmsLevel },
    animateMicWaves: Boolean = micAutoEnabled,
    enabled: Boolean,
    onSwipeDontKnow: () -> Unit,
    onToggleMic: () -> Unit,
    onSwipeKnow: () -> Unit,
    floating: Boolean = false,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val micClickScale = remember { Animatable(1f) }
    val dontKnowClickScale = remember { Animatable(1f) }
    val knowClickScale = remember { Animatable(1f) }

    // Store animated states without reading .value during composition -> zero per-frame recomposition!
    val smoothRmsAnim = remember { Animatable(0f) }
    LaunchedEffect(animateMicWaves, rmsLevelProvider) {
        if (!animateMicWaves) {
            smoothRmsAnim.snapTo(0f)
        } else {
            snapshotFlow { rmsLevelProvider().coerceIn(0f, 1f) }
                .collectLatest { target ->
                    val duration = if (target > smoothRmsAnim.value) 170 else 340
                    smoothRmsAnim.animateTo(
                        targetValue = target,
                        animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing)
                    )
                }
        }
    }

    val isVoiceActive by remember(animateMicWaves) {
        derivedStateOf { animateMicWaves && rmsLevelProvider() > 0.10f }
    }
    val voicePulseScaleState = animateFloatAsState(
        targetValue = if (isVoiceActive) 1.10f else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = 175f
        ),
        label = "voicePulseScale"
    )
    val iconVoiceScaleState = animateFloatAsState(
        targetValue = if (isVoiceActive) 1.06f else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 185f
        ),
        label = "iconVoiceScale"
    )

    val breathScaleState: State<Float>
    val wave1State: State<Float>
    val wave2State: State<Float>
    if (animateMicWaves) {
        val infiniteTransition = rememberInfiniteTransition(label = "micBreathing")
        breathScaleState = infiniteTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathScale"
        )
        wave1State = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "micWave1"
        )
        wave2State = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearOutSlowInEasing),
                repeatMode = RepeatMode.Restart,
                initialStartOffset = StartOffset(1100)
            ),
            label = "micWave2"
        )
    } else {
        breathScaleState = remember { mutableFloatStateOf(1.0f) }
        wave1State = remember { mutableFloatStateOf(0f) }
        wave2State = remember { mutableFloatStateOf(0f) }
    }

    val activeMicBrush = remember(AppleBlue, AppleIndigo) {
        Brush.linearGradient(listOf(AppleBlue, AppleIndigo))
    }
    val inactiveMicBrush = remember {
        Brush.linearGradient(listOf(Color(0xFF636366), Color(0xFF48484A)))
    }

    // Symmetrical expansion progress: 0f = compact circle (mic only), 1f = 3-button island [✕] [🎤] [✓]
    val expandProgress by animateFloatAsState(
        targetValue = if (!micAutoEnabled) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "controlBarExpand"
    )

    val capsuleWidth = 68.dp + (138.dp * expandProgress)
    val density = LocalDensity.current
    val travelDistancePx = with(density) { 64.dp.toPx() }

    Surface(
        shape = RoundedCornerShape(percent = 50),
        color = CardSurface.copy(alpha = 0.95f),
        border = BorderStroke(0.5.dp, CardBorderGray.copy(alpha = 0.65f)),
        modifier = modifier
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(percent = 50),
                spotColor = Color.Black.copy(alpha = 0.08f)
            )
            .width(capsuleWidth)
            .height(68.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            // Left Button: Nevím (✕)
            // Symmetrically emerges from behind the center mic to the left by 64dp
            if (expandProgress > 0.005f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer {
                            translationX = -travelDistancePx * expandProgress
                            val s = (0.25f + 0.75f * expandProgress) * dontKnowClickScale.value
                            scaleX = s
                            scaleY = s
                            alpha = expandProgress.coerceIn(0f, 1f)
                        }
                        .size(46.dp)
                        .shadow(4.dp, CircleShape, spotColor = AppleRed.copy(alpha = 0.22f))
                        .clip(CircleShape)
                        .background(AppleRedTint)
                        .clickable(
                            enabled = enabled && !micAutoEnabled && expandProgress > 0.8f,
                            onClick = {
                                coroutineScope.launch {
                                    dontKnowClickScale.animateTo(0.85f, tween(60))
                                    dontKnowClickScale.animateTo(1f, spring(dampingRatio = 0.45f))
                                }
                                onSwipeDontKnow()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = CardElevatedSurface,
                        border = BorderStroke(1.2.dp, AppleRed.copy(alpha = 0.55f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.badgeDontKnow,
                                tint = AppleRed.copy(alpha = 0.88f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Right Button: Vím (✓)
            // Symmetrically emerges from behind the center mic to the right by 64dp
            if (expandProgress > 0.005f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer {
                            translationX = travelDistancePx * expandProgress
                            val s = (0.25f + 0.75f * expandProgress) * knowClickScale.value
                            scaleX = s
                            scaleY = s
                            alpha = expandProgress.coerceIn(0f, 1f)
                        }
                        .size(46.dp)
                        .shadow(4.dp, CircleShape, spotColor = AppleGreen.copy(alpha = 0.22f))
                        .clip(CircleShape)
                        .background(AppleGreenTint)
                        .clickable(
                            enabled = enabled && !micAutoEnabled && expandProgress > 0.8f,
                            onClick = {
                                coroutineScope.launch {
                                    knowClickScale.animateTo(0.85f, tween(60))
                                    knowClickScale.animateTo(1f, spring(dampingRatio = 0.45f))
                                }
                                onSwipeKnow()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = CardElevatedSurface,
                        border = BorderStroke(1.2.dp, AppleGreen.copy(alpha = 0.55f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = strings.badgeKnow,
                                tint = AppleGreen.copy(alpha = 0.88f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Center Button: Microphone
            // Anchored strictly at Alignment.Center -> ZERO horizontal and ZERO vertical shift!
            // Tactile click bounce in place!
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(54.dp)
                    .graphicsLayer {
                        val pulse = if (micAutoEnabled) {
                            breathScaleState.value * (voicePulseScaleState.value + smoothRmsAnim.value * 0.02f)
                        } else {
                            1.0f
                        }
                        val s = pulse * micClickScale.value
                        scaleX = s
                        scaleY = s
                    }
                    .shadow(
                        elevation = if (micAutoEnabled) (if (isVoiceActive) 10.dp else 6.dp) else 4.dp,
                        shape = CircleShape,
                        spotColor = if (micAutoEnabled) {
                            AppleBlue.copy(alpha = if (isVoiceActive) 0.55f else 0.35f)
                        } else {
                            Color.Black.copy(alpha = 0.18f)
                        }
                    )
                    .clip(CircleShape)
                    .background(if (micAutoEnabled) activeMicBrush else inactiveMicBrush)
                    .clickable(
                        onClick = {
                            coroutineScope.launch {
                                micClickScale.animateTo(0.86f, tween(60, easing = FastOutSlowInEasing))
                                micClickScale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium))
                            }
                            onToggleMic()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (micAutoEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                    contentDescription = if (micAutoEnabled) "Mikrofon zapnutý" else "Mikrofon vypnutý",
                    tint = Color.White,
                    modifier = Modifier
                        .size(25.dp)
                        .graphicsLayer {
                            val glyphScale = if (micAutoEnabled) iconVoiceScaleState.value else 1.0f
                            scaleX = glyphScale
                            scaleY = glyphScale
                        }
                )
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 390, heightDp = 800)
@Composable
fun FlashcardSessionScreenPreview() {
    val sampleDeck = cz.slovickaspeak.app.model.BuiltInVocabulary.decks.first()
    val strings = getUiStrings(true)
    SlovickaSpeakTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SurfaceBg)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LiveSpeechBanner(
                strings = strings,
                language = sampleDeck.language,
                isListening = true,
                micAutoEnabled = true,
                lastHeardText = null,
                feedbackState = CardFeedbackState.NEUTRAL,
                speechError = null
            )
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                SwipeableVocabCard(
                    strings = strings,
                    language = sampleDeck.language,
                    word = sampleDeck.words.first(),
                    deckLevelLabel = "A1 • Jídlo a nápoje",
                    deckLevelColor = AppleGreen,
                    offsetXProvider = { 0f },
                    scaleProvider = { 1f },
                    alphaProvider = { 1f },
                    feedbackState = CardFeedbackState.NEUTRAL,
                    showHintTranslation = true,
                    onToggleHint = {},
                    onPlayAudio = {},
                    onDragDelta = {},
                    onDragEnd = {}
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            BottomControlBar(
                strings = strings,
                isListening = true,
                micAutoEnabled = false,
                rmsLevel = 0.5f,
                enabled = true,
                onSwipeDontKnow = {},
                onToggleMic = {},
                onSwipeKnow = {}
            )
        }
    }
}

