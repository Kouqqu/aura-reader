package com.aura.reader.ui.navigation

import androidx.activity.BackEventCompat
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
                        sharedAxisEnterTransition(AnimatedContentTransitionScope.SlideDirection.Start)
                    },
                    exitTransition = {
                        sharedAxisExitTransition(AnimatedContentTransitionScope.SlideDirection.Start)
                    },
                    popEnterTransition = {
                        sharedAxisEnterTransition(AnimatedContentTransitionScope.SlideDirection.End)
                    },
                    popExitTransition = {
                        sharedAxisExitTransition(AnimatedContentTransitionScope.SlideDirection.End)
                    },
                    predictivePopEnterTransition = { swipeEdge ->
                        sharedAxisEnterTransition(predictivePopSlideDirection(swipeEdge))
                    },
                    predictivePopExitTransition = { swipeEdge ->
                        sharedAxisExitTransition(predictivePopSlideDirection(swipeEdge))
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
private const val NAV_SCALE_FACTOR = 0.9f

private fun predictivePopSlideDirection(
    swipeEdge: Int
): AnimatedContentTransitionScope.SlideDirection =
    when (swipeEdge) {
        BackEventCompat.EDGE_LEFT -> AnimatedContentTransitionScope.SlideDirection.Right
        BackEventCompat.EDGE_RIGHT -> AnimatedContentTransitionScope.SlideDirection.Left
        else -> AnimatedContentTransitionScope.SlideDirection.End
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
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            initialOffset = { it / NAV_SLIDE_OFFSET_DENOMINATOR }
        )

private fun <T> AnimatedContentTransitionScope<T>.sharedAxisExitTransition(
    towards: AnimatedContentTransitionScope.SlideDirection
): ExitTransition =
    fadeOut(animationSpec = spring(stiffness = Spring.StiffnessHigh)) +
        scaleOut(
            targetScale = NAV_SCALE_FACTOR,
            animationSpec = spring(stiffness = Spring.StiffnessHigh)
        ) +
        slideOutOfContainer(
            towards = towards,
            animationSpec = spring(stiffness = Spring.StiffnessHigh),
            targetOffset = { it / NAV_SLIDE_OFFSET_DENOMINATOR }
        )
