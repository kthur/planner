package com.planner.tracker.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset

object PlannerMotion {
    const val TAB_ENTER_MS = 200
    const val TAB_EXIT_MS = 140
    const val PUSH_MS = 240
    const val POP_MS = 200

    fun <T> gentleSpring() = spring<T>(
        dampingRatio = 0.82f,
        stiffness = 260f
    )

    fun <T> snappySpring() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMedium
    )

    val tabEnter: EnterTransition =
        fadeIn(tween(TAB_ENTER_MS, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(TAB_ENTER_MS, easing = FastOutSlowInEasing)) { (it * 0.03f).toInt() }

    val tabExit: ExitTransition =
        fadeOut(tween(TAB_EXIT_MS, easing = FastOutSlowInEasing))

    val pushEnter: EnterTransition =
        slideInHorizontally(tween(PUSH_MS, easing = FastOutSlowInEasing)) { it / 5 } +
            fadeIn(tween(PUSH_MS, easing = FastOutSlowInEasing))

    val pushExit: ExitTransition =
        fadeOut(tween(POP_MS, easing = FastOutSlowInEasing))

    val popEnter: EnterTransition =
        fadeIn(tween(POP_MS, easing = FastOutSlowInEasing))

    val popExit: ExitTransition =
        slideOutHorizontally(tween(POP_MS, easing = FastOutSlowInEasing)) { it / 5 } +
            fadeOut(tween(POP_MS, easing = FastOutSlowInEasing))

    fun slideOffset(fullHeight: Int): IntOffset = IntOffset(0, (fullHeight * 0.04f).toInt())
}
