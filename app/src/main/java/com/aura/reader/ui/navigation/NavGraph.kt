package com.aura.reader.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.aura.reader.data.preferences.PreferencesManager
import com.aura.reader.ui.screens.library.LibraryScreen
import com.aura.reader.ui.screens.library.LibraryViewModel
import com.aura.reader.ui.screens.onboarding.OnboardingScreen
import com.aura.reader.ui.screens.opds.OpdsScreen
import com.aura.reader.ui.screens.opds.OpdsViewModel
import com.aura.reader.ui.screens.reader.ReaderScreen
import com.aura.reader.ui.screens.reader.ReaderViewModel

object NavRoutes {
    const val LIBRARY = "library"
    const val READER = "reader"
    const val CATALOG = "catalog"
    const val ONBOARDING = "onboarding"
}

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AuraNavGraph(
    navController: NavHostController = rememberNavController(),
    libraryViewModel: LibraryViewModel,
    readerViewModel: ReaderViewModel,
    opdsViewModel: OpdsViewModel,
    preferencesManager: PreferencesManager,
    startDestination: String = NavRoutes.LIBRARY
) {
    val lastBackSwipeEdge = remember { intArrayOf(NavigationEvent.EDGE_LEFT) }
    val navigationEventDispatcher =
        LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher

    LaunchedEffect(navigationEventDispatcher) {
        if (navigationEventDispatcher == null) return@LaunchedEffect
        withContext(Dispatchers.Main.immediate) {
            navigationEventDispatcher.transitionState.collect { state ->
                if (state is NavigationEventTransitionState.InProgress) {
                    val edge = state.latestEvent.swipeEdge
                    lastBackSwipeEdge[0] =
                        if (edge == NavigationEvent.EDGE_LEFT || edge == NavigationEvent.EDGE_RIGHT) {
                            edge
                        } else {
                            NavigationEvent.EDGE_LEFT
                        }
                }
            }
        }
    }

    val isEInk = com.aura.reader.ui.theme.LocalEInkMode.current
    val motionTier = com.aura.reader.ui.components.LocalDeviceMotionTier.current
    val simplifiedMotion = isEInk || !motionTier.atLeast(com.aura.reader.ui.components.DeviceMotionTier.MID)

    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    enterTransition = {
                        lastBackSwipeEdge[0] = NavigationEvent.EDGE_LEFT
                        sharedAxisEnterTransition(
                            towards = AnimatedContentTransitionScope.SlideDirection.Start,
                            simplified = simplifiedMotion,
                            steadyStartDelayMs = if (!simplifiedMotion && targetState.destination.route == NavRoutes.READER) 16 else 0
                        )
                    },
                    exitTransition = {
                        sharedAxisExitTransition(
                            towards = AnimatedContentTransitionScope.SlideDirection.Start,
                            simplified = simplifiedMotion
                        )
                    },
                    popEnterTransition = {
                        sharedAxisEnterTransition(
                            towards = predictivePopSlideDirection(lastBackSwipeEdge[0]),
                            simplified = simplifiedMotion
                        )
                    },
                    popExitTransition = {
                        sharedAxisExitTransition(
                            towards = predictivePopSlideDirection(lastBackSwipeEdge[0]),
                            simplified = simplifiedMotion
                        )
                    },
                    predictivePopEnterTransition = { swipeEdge ->
                        val resolved = resolveSwipeEdge(swipeEdge, lastBackSwipeEdge)
                        sharedAxisEnterTransition(
                            towards = predictivePopSlideDirection(resolved),
                            simplified = simplifiedMotion
                        )
                    },
                    predictivePopExitTransition = { swipeEdge ->
                        val resolved = resolveSwipeEdge(swipeEdge, lastBackSwipeEdge)
                        sharedAxisExitTransition(
                            towards = predictivePopSlideDirection(resolved),
                            simplified = simplifiedMotion
                        )
                    }
                ) {
                composable(NavRoutes.ONBOARDING) {
                    OnboardingScreen(
                        preferencesManager = preferencesManager,
                        onFinish = {
                            navController.navigate(NavRoutes.LIBRARY) {
                                popUpTo(NavRoutes.ONBOARDING) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable(route = NavRoutes.LIBRARY) {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        LibraryScreen(
                            viewModel = libraryViewModel,
                            onBookSelected = { book ->
                                readerViewModel.openBook(book)
                                navController.navigate(NavRoutes.READER) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenBookAtWord = { book, savedWord ->
                                readerViewModel.openBookAtWord(book, savedWord)
                                navController.navigate(NavRoutes.READER) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenCatalog = {
                                navController.navigate(NavRoutes.CATALOG)
                            },
                            onOpenOnboarding = {
                                navController.navigate(NavRoutes.ONBOARDING)
                            }
                        )
                    }
                }

                composable(route = NavRoutes.READER) {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        ReaderScreen(
                            viewModel = readerViewModel,
                            onNavigateBack = {
                                lastBackSwipeEdge[0] = NavigationEvent.EDGE_LEFT
                                navController.popBackStack()
                            }
                        )
                    }
                }

                composable(route = NavRoutes.CATALOG) {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        OpdsScreen(
                            viewModel = opdsViewModel,
                            onNavigateBack = {
                                lastBackSwipeEdge[0] = NavigationEvent.EDGE_LEFT
                                navController.popBackStack()
                            },
                            onOpenBook = { book ->
                                readerViewModel.openBook(book)
                                navController.navigate(NavRoutes.READER) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
}

private const val NAV_SLIDE_OFFSET_DENOMINATOR = 4
private const val NAV_SCALE_FACTOR = 0.88f
private const val NAV_ENTER_DURATION_MS = 280
private const val NAV_EXIT_DURATION_MS = 240
private val NavStandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

private fun resolveSwipeEdge(
    swipeEdge: Int,
    lastEdgeHolder: IntArray
): Int =
    if (swipeEdge == NavigationEvent.EDGE_LEFT || swipeEdge == NavigationEvent.EDGE_RIGHT) {
        lastEdgeHolder[0] = swipeEdge
        swipeEdge
    } else {
        lastEdgeHolder[0]
    }

private fun predictivePopSlideDirection(
    swipeEdge: Int
): AnimatedContentTransitionScope.SlideDirection =
    when (swipeEdge) {
        NavigationEvent.EDGE_LEFT -> AnimatedContentTransitionScope.SlideDirection.Right
        NavigationEvent.EDGE_RIGHT -> AnimatedContentTransitionScope.SlideDirection.Left
        else -> AnimatedContentTransitionScope.SlideDirection.End
    }

private fun <T> AnimatedContentTransitionScope<T>.sharedAxisEnterTransition(
    towards: AnimatedContentTransitionScope.SlideDirection,
    simplified: Boolean = false,
    steadyStartDelayMs: Int = 0
): EnterTransition {
    if (simplified) {
        return fadeIn(animationSpec = tween(durationMillis = 120))
    }
    return fadeIn(
        animationSpec = tween(
            durationMillis = NAV_ENTER_DURATION_MS,
            delayMillis = steadyStartDelayMs,
            easing = NavStandardEasing
        )
    ) +
        scaleIn(
            initialScale = NAV_SCALE_FACTOR,
            animationSpec = tween(
                durationMillis = NAV_ENTER_DURATION_MS,
                delayMillis = steadyStartDelayMs,
                easing = NavStandardEasing
            )
        ) +
        slideIntoContainer(
            towards = towards,
            animationSpec = tween(
                durationMillis = NAV_ENTER_DURATION_MS,
                delayMillis = steadyStartDelayMs,
                easing = NavStandardEasing
            ),
            initialOffset = { it / NAV_SLIDE_OFFSET_DENOMINATOR }
        )
}

private fun <T> AnimatedContentTransitionScope<T>.sharedAxisExitTransition(
    towards: AnimatedContentTransitionScope.SlideDirection,
    simplified: Boolean = false
): ExitTransition {
    if (simplified) {
        return fadeOut(animationSpec = tween(durationMillis = 100))
    }
    return fadeOut(animationSpec = tween(durationMillis = NAV_EXIT_DURATION_MS, easing = NavStandardEasing)) +
        scaleOut(
            targetScale = NAV_SCALE_FACTOR,
            animationSpec = tween(durationMillis = NAV_EXIT_DURATION_MS, easing = NavStandardEasing)
        ) +
        slideOutOfContainer(
            towards = towards,
            animationSpec = tween(durationMillis = NAV_EXIT_DURATION_MS, easing = NavStandardEasing),
            targetOffset = { it / NAV_SLIDE_OFFSET_DENOMINATOR }
        )
}
