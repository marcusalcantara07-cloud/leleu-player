package com.leleu.player.navigation

import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.window.core.layout.WindowWidthSizeClass
import com.leleu.player.R
import com.leleu.player.core.design.theme.LeleuEasing
import com.leleu.player.core.design.theme.LeleuMotionDurations
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.feature.library.LibraryScreen
import com.leleu.player.feature.playback.PlaybackViewModel
import com.leleu.player.feature.playback.PlayerScreen
import com.leleu.player.feature.settings.SettingsScreen
import com.leleu.player.feature.memories.MemoriesScreen
import com.leleu.player.core.design.component.LeleuIcons

@Composable
fun LeleuNavHost(
    navController: NavHostController,
    playbackViewModel: PlaybackViewModel,
    openPlayerSignal: Int = 0,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: LeleuDestinations.Library
    var skipPlayerExitTransition by remember { mutableStateOf(false) }

    LaunchedEffect(currentRoute) {
        if (currentRoute == LeleuDestinations.Player) {
            skipPlayerExitTransition = false
        }
    }

    val adaptiveInfo = currentWindowAdaptiveInfo()
    val defaultSuiteType = NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(adaptiveInfo)
    val isCompact = adaptiveInfo.windowSizeClass.windowWidthSizeClass == WindowWidthSizeClass.COMPACT
    val layoutType = if (currentRoute == LeleuDestinations.Player) {
        NavigationSuiteType.None
    } else {
        defaultSuiteType
    }

    LaunchedEffect(openPlayerSignal) {
        if (openPlayerSignal > 0 &&
            navController.currentDestination?.route != LeleuDestinations.Player
        ) {
            navController.navigate(LeleuDestinations.Player) {
                launchSingleTop = true
            }
        }
    }

    val navigateToTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val suiteColors = NavigationSuiteDefaults.colors(
        navigationBarContainerColor = colors.surface.copy(alpha = 0.94f),
        navigationBarContentColor = colors.textPrimary,
        navigationRailContainerColor = colors.surface.copy(alpha = 0.94f),
        navigationRailContentColor = colors.textPrimary,
        navigationDrawerContainerColor = colors.surface.copy(alpha = 0.96f),
        navigationDrawerContentColor = colors.textPrimary
    )

    NavigationSuiteScaffold(
        layoutType = layoutType,
        containerColor = Color.Transparent,
        contentColor = colors.textPrimary,
        navigationSuiteColors = suiteColors,
        navigationSuiteItems = {
            item(
                selected = currentRoute == LeleuDestinations.Library,
                onClick = { navigateToTopLevel(LeleuDestinations.Library) },
                icon = {
                    Icon(
                        imageVector = if (currentRoute == LeleuDestinations.Library) {
                            LeleuIcons.LibraryMusicFilled
                        } else {
                            LeleuIcons.LibraryMusic
                        },
                        contentDescription = stringResource(R.string.nav_library)
                    )
                },
                label = { Text(stringResource(R.string.nav_library)) }
            )
            item(
                selected = currentRoute == LeleuDestinations.Settings,
                onClick = { navigateToTopLevel(LeleuDestinations.Settings) },
                icon = {
                    Icon(
                        imageVector = if (currentRoute == LeleuDestinations.Settings) {
                            LeleuIcons.SettingsFilled
                        } else {
                            LeleuIcons.Settings
                        },
                        contentDescription = stringResource(R.string.nav_settings)
                    )
                },
                label = { Text(stringResource(R.string.nav_settings)) }
            )
        },
        modifier = modifier
    ) {
        NavHost(
            navController = navController,
            startDestination = LeleuDestinations.Library,
            enterTransition = {
                fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 12 }
            },
            exitTransition = {
                fadeOut(tween(140))
            },
            popEnterTransition = {
                fadeIn(tween(200, easing = FastOutSlowInEasing))
            },
            popExitTransition = {
                fadeOut(tween(140)) +
                    slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { it / 12 }
            }
        ) {
            composable(LeleuDestinations.Library) {
                LibraryScreen(
                    onOpenSettings = {
                        navigateToTopLevel(LeleuDestinations.Settings)
                    },
                    onOpenPlayer = {
                        navController.navigate(LeleuDestinations.Player) {
                            launchSingleTop = true
                        }
                    },
                    onOpenMemories = {
                        navController.navigate(LeleuDestinations.Memories) {
                            launchSingleTop = true
                        }
                    },
                    playbackViewModel = playbackViewModel
                )
            }

            composable(
                route = LeleuDestinations.Player,
                enterTransition = {
                    fadeIn(tween(LeleuMotionDurations.Short, easing = LeleuEasing)) +
                        slideInVertically(tween(LeleuMotionDurations.Medium, easing = LeleuEasing)) { it / 6 }
                },
                exitTransition = {
                    fadeOut(tween(LeleuMotionDurations.Short, easing = LeleuEasing))
                },
                popExitTransition = {
                    if (skipPlayerExitTransition) {
                        ExitTransition.None
                    } else {
                        fadeOut(tween(LeleuMotionDurations.Short, easing = LeleuEasing)) +
                            slideOutVertically(tween(LeleuMotionDurations.Medium, easing = LeleuEasing)) { it / 6 }
                    }
                }
            ) {
                PlayerScreen(
                    onBack = {
                        skipPlayerExitTransition = false
                        navController.popBackStack()
                    },
                    onSwipeDismiss = {
                        skipPlayerExitTransition = true
                        navController.popBackStack()
                    },
                    viewModel = playbackViewModel,
                    showBackButton = true
                )
            }

            composable(LeleuDestinations.Settings) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenMemories = {
                        navController.navigate(LeleuDestinations.Memories) {
                            launchSingleTop = true
                        }
                    },
                    playbackViewModel = playbackViewModel,
                    showBackButton = isCompact
                )
            }

            composable(LeleuDestinations.Memories) {
                MemoriesScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
