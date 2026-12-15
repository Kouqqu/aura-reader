package com.aura.reader.ui.navigation

import androidx.activity.BackEventCompat
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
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
                        sharedAxisEnterTransition(AnimatedContentTransitionScope.SlideDirection.End)
                    },
                    exitTransition = {
                        sharedAxisExitTransition(AnimatedContentTransitionScope.SlideDirection.End)
                    },
                    popEnterTransition = {
                        sharedAxisEnterTransition(AnimatedContentTransitionScope.SlideDirection.Start)
                    },
                    popExitTransition = {
                        sharedAxisExitTransition(AnimatedContentTransitionScope.SlideDirection.Start)
                    },
                    predictivePopEnterTransition = { swipeEdge ->
                        sharedAxisPredictiveEnterTransition(predictivePopSlideDirection(swipeEdge))
                    },
                    predictivePopExitTransition = { swipeEdge ->
                        sharedAxisPredictiveExitTransition(predictivePopSlideDirection(swipeEdge))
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
private const val PREDICTIVE_EXIT_OFFSET_DENOMINATOR = 3
private const val NAV_SCALE_FACTOR = 0.9f
private const val PREDICTIVE_ENTER_SCALE_FACTOR = 0.92f
private const val PREDICTIVE_POP_DURATION_MS = 300

private fun predictivePopSlideDirection(
    swipeEdge: Int
): AnimatedContentTransitionScope.SlideDirection =
    when (swipeEdge) {
        BackEventCompat.EDGE_RIGHT -> AnimatedContentTransitionScope.SlideDirection.Right
        BackEventCompat.EDGE_LEFT -> AnimatedContentTransitionScope.SlideDirection.Left
        else -> AnimatedContentTransitionScope.SlideDirection.Start
    }

private fun <T> AnimatedContentTransitionScope<T>.sharedAxisEnterTransition(
    towards: AnimatedContentTransitionScope.SlideDirection
): EnterTransition =
    fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
        scaleIn(
            initialScale = NAV_SCALE_FACTOR,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
        ) +
        slideIntoContainer(
            towards = towards,
            initialOffset = { it / NAV_SLIDE_OFFSET_DENOMINATOR }
        )

private fun <T> AnimatedContentTransitionScope<T>.sharedAxisExitTransition(
    towards: AnimatedContentTransitionScope.SlideDirection
): ExitTransition =
    fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
        scaleOut(
            targetScale = NAV_SCALE_FACTOR,
            animationSpec = spring(stiffness = Spring.StiffnessMedium)
        ) +
        slideOutOfContainer(
            towards = towards,
            targetOffset = { it / NAV_SLIDE_OFFSET_DENOMINATOR }
        )

private fun <T> AnimatedContentTransitionScope<T>.sharedAxisPredictiveEnterTransition(
    towards: AnimatedContentTransitionScope.SlideDirection
): EnterTransition =
    fadeIn(
        animationSpec = tween(PREDICTIVE_POP_DURATION_MS, easing = LinearEasing),
        initialAlpha = 0.25f
    ) +
        scaleIn(
            initialScale = PREDICTIVE_ENTER_SCALE_FACTOR,
            animationSpec = tween(PREDICTIVE_POP_DURATION_MS, easing = LinearEasing)
        ) +
        slideIntoContainer(
            towards = towards,
            animationSpec = tween(PREDICTIVE_POP_DURATION_MS, easing = LinearEasing),
            initialOffset = { it / NAV_SLIDE_OFFSET_DENOMINATOR }
        )

private fun <T> AnimatedContentTransitionScope<T>.sharedAxisPredictiveExitTransition(
    towards: AnimatedContentTransitionScope.SlideDirection
): ExitTransition =
    fadeOut(animationSpec = tween(PREDICTIVE_POP_DURATION_MS, easing = LinearEasing)) +
        scaleOut(
            targetScale = NAV_SCALE_FACTOR,
            animationSpec = tween(PREDICTIVE_POP_DURATION_MS, easing = LinearEasing)
        ) +
        slideOutOfContainer(
            towards = towards,
            animationSpec = tween(PREDICTIVE_POP_DURATION_MS, easing = LinearEasing),
            targetOffset = { it / PREDICTIVE_EXIT_OFFSET_DENOMINATOR }
        )
