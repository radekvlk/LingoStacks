package cz.slovickaspeak.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashcardSwipeLogicTest {

    private val distanceThresholdPx = 180f
    private val flingVelocityPx = 1500f
    private val minFlingDistancePx = 80f

    @Test
    fun interactiveStateRespectsTransitionAndFeedbackStates() {
        assertTrue(isFlashcardInteractive(isTransitioning = false, feedbackState = CardFeedbackState.NEUTRAL))
        assertTrue(isFlashcardInteractive(isTransitioning = false, feedbackState = CardFeedbackState.SPOKEN_WRONG_FLASH))

        assertFalse(isFlashcardInteractive(isTransitioning = false, feedbackState = CardFeedbackState.SPOKEN_CORRECT))
        assertFalse(isFlashcardInteractive(isTransitioning = false, feedbackState = CardFeedbackState.SWIPED_CORRECT))
        assertFalse(isFlashcardInteractive(isTransitioning = false, feedbackState = CardFeedbackState.SWIPED_WRONG))

        for (state in CardFeedbackState.entries) {
            assertFalse(isFlashcardInteractive(isTransitioning = true, feedbackState = state))
        }
    }

    @Test
    fun slowDragBeyondDistanceThresholdResolvesRightOrLeft() {
        assertEquals(
            SwipeDecision.KNOW,
            evaluateSwipeDecision(
                totalOffsetPx = 181f,
                velocityXPxPerSec = 0f,
                distanceThresholdPx = distanceThresholdPx,
                flingVelocityThresholdPxPerSec = flingVelocityPx,
                minFlingDistancePx = minFlingDistancePx
            )
        )
        assertEquals(
            SwipeDecision.DONT_KNOW,
            evaluateSwipeDecision(
                totalOffsetPx = -181f,
                velocityXPxPerSec = 0f,
                distanceThresholdPx = distanceThresholdPx,
                flingVelocityThresholdPxPerSec = flingVelocityPx,
                minFlingDistancePx = minFlingDistancePx
            )
        )
    }

    @Test
    fun shortSlowDragSnapsBack() {
        assertEquals(
            SwipeDecision.SNAP_BACK,
            evaluateSwipeDecision(
                totalOffsetPx = 120f,
                velocityXPxPerSec = 400f,
                distanceThresholdPx = distanceThresholdPx,
                flingVelocityThresholdPxPerSec = flingVelocityPx,
                minFlingDistancePx = minFlingDistancePx
            )
        )
        assertEquals(
            SwipeDecision.SNAP_BACK,
            evaluateSwipeDecision(
                totalOffsetPx = -120f,
                velocityXPxPerSec = -400f,
                distanceThresholdPx = distanceThresholdPx,
                flingVelocityThresholdPxPerSec = flingVelocityPx,
                minFlingDistancePx = minFlingDistancePx
            )
        )
    }

    @Test
    fun quickFlingPastMinDistanceResolvesWithoutCrossingFullDistance() {
        assertEquals(
            SwipeDecision.KNOW,
            evaluateSwipeDecision(
                totalOffsetPx = 95f,
                velocityXPxPerSec = 1650f,
                distanceThresholdPx = distanceThresholdPx,
                flingVelocityThresholdPxPerSec = flingVelocityPx,
                minFlingDistancePx = minFlingDistancePx
            )
        )
        assertEquals(
            SwipeDecision.DONT_KNOW,
            evaluateSwipeDecision(
                totalOffsetPx = -95f,
                velocityXPxPerSec = -1650f,
                distanceThresholdPx = distanceThresholdPx,
                flingVelocityThresholdPxPerSec = flingVelocityPx,
                minFlingDistancePx = minFlingDistancePx
            )
        )
    }

    @Test
    fun accidentalMicroTapWithHighVelocityDoesNotSwipe() {
        assertEquals(
            SwipeDecision.SNAP_BACK,
            evaluateSwipeDecision(
                totalOffsetPx = 30f,
                velocityXPxPerSec = 2500f,
                distanceThresholdPx = distanceThresholdPx,
                flingVelocityThresholdPxPerSec = flingVelocityPx,
                minFlingDistancePx = minFlingDistancePx
            )
        )
        assertEquals(
            SwipeDecision.SNAP_BACK,
            evaluateSwipeDecision(
                totalOffsetPx = -30f,
                velocityXPxPerSec = -2500f,
                distanceThresholdPx = distanceThresholdPx,
                flingVelocityThresholdPxPerSec = flingVelocityPx,
                minFlingDistancePx = minFlingDistancePx
            )
        )
    }

    @Test
    fun oppositeDirectionPullbackBelowThresholdSnapsBack() {
        assertEquals(
            SwipeDecision.SNAP_BACK,
            evaluateSwipeDecision(
                totalOffsetPx = 110f,
                velocityXPxPerSec = -2000f,
                distanceThresholdPx = distanceThresholdPx,
                flingVelocityThresholdPxPerSec = flingVelocityPx,
                minFlingDistancePx = minFlingDistancePx
            )
        )
        assertEquals(
            SwipeDecision.SNAP_BACK,
            evaluateSwipeDecision(
                totalOffsetPx = -110f,
                velocityXPxPerSec = 2000f,
                distanceThresholdPx = distanceThresholdPx,
                flingVelocityThresholdPxPerSec = flingVelocityPx,
                minFlingDistancePx = minFlingDistancePx
            )
        )
    }
}
