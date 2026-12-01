package com.leleu.player.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.window.core.layout.WindowWidthSizeClass
import com.leleu.player.R
import com.leleu.player.core.design.component.LeleuIcons
import com.leleu.player.core.design.theme.LeleuEasing
import com.leleu.player.core.design.theme.LeleuMotionDurations
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.feature.library.LibraryScreen
import com.leleu.player.feature.memories.MemoriesScreen
import com.leleu.player.feature.playback.PlaybackViewModel
import com.leleu.player.feature.playback.PlayerScreen
import com.leleu.player.feature.settings.SettingsScreen
import kotlinx.coroutines.launch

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
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    var isPlayerOpen by rememberSaveable { mutableStateOf(false) }

    val adaptiveInfo = currentWindowAdaptiveInfo()
    val layoutType = NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(adaptiveInfo)
    val isCompact = adaptiveInfo.windowSizeClass.windowWidthSizeClass == WindowWidthSizeClass.COMPACT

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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val viewportHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val cornerRadiusMaxPx = with(density) { 24.dp.toPx() }
        val sheetOffsetY = remember { Animatable(if (isPlayerOpen) 0f else viewportHeightPx) }

        // Mantém o sheet estacionado fora da tela quando fechado (inclusive após rotação).
        LaunchedEffect(viewportHeightPx, isPlayerOpen) {
            if (!isPlayerOpen && !sheetOffsetY.isRunning) {
                sheetOffsetY.snapTo(viewportHeightPx)
            }
        }

        val openPlayer: () -> Unit = {
            if (!isPlayerOpen) {
                isPlayerOpen = true
            }
            coroutineScope.launch {
                if (sheetOffsetY.value > viewportHeightPx || !isPlayerOpen) {
                    sheetOffsetY.snapTo(viewportHeightPx)
                }
                sheetOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = LeleuMotionDurations.Medium,
                        easing = LeleuEasing
                    )
                )
            }
        }

        val closePlayer: () -> Unit = {
            coroutineScope.launch {
                sheetOffsetY.animateTo(
                    targetValue = viewportHeightPx,
                    animationSpec = tween(
                        durationMillis = LeleuMotionDurations.Medium,
                        easing = LeleuEasing
                    )
                )
                isPlayerOpen = false
            }
        }

        LaunchedEffect(openPlayerSignal) {
            if (openPlayerSignal > 0) {
                openPlayer()
            }
        }

        BackHandler(enabled = isPlayerOpen) {
            closePlayer()
        }

        // Shape reutilizável lido apenas durante o draw/layer update (zero recomposição por frame).
        val backgroundShape = remember(viewportHeightPx, cornerRadiusMaxPx) {
            object : Shape {
                override fun createOutline(
                    size: Size,
                    layoutDirection: LayoutDirection,
                    density: Density
                ): Outline {
                    val currentY = sheetOffsetY.value.coerceIn(0f, viewportHeightPx)
                    val openFraction = (1f - currentY / viewportHeightPx).coerceIn(0f, 1f)
                    val radiusPx = cornerRadiusMaxPx * openFraction
                    return if (radiusPx <= 0.5f) {
                        Outline.Rectangle(size.toRect())
                    } else {
                        Outline.Rounded(RoundRect(size.toRect(), CornerRadius(radiusPx, radiusPx)))
                    }
                }
            }
        }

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
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val currentY = sheetOffsetY.value.coerceIn(0f, viewportHeightPx)
                    val openFraction = (1f - currentY / viewportHeightPx).coerceIn(0f, 1f)
                    val scale = 1f - 0.08f * openFraction
                    scaleX = scale
                    scaleY = scale
                    shape = backgroundShape
                    clip = openFraction > 0.001f
                }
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
                        onOpenPlayer = openPlayer,
                        onOpenMemories = {
                            navController.navigate(LeleuDestinations.Memories) {
                                launchSingleTop = true
                            }
                        },
                        playbackViewModel = playbackViewModel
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

        // Scrim de escurecimento proporcional ao progresso do player (0 -> 40%).
        if (isPlayerOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val currentY = sheetOffsetY.value.coerceIn(0f, viewportHeightPx)
                        val openFraction = (1f - currentY / viewportHeightPx).coerceIn(0f, 1f)
                        alpha = 0.40f * openFraction
                    }
                    .background(Color.Black)
            )

            PlayerScreen(
                onBack = closePlayer,
                onSwipeDismiss = {
                    isPlayerOpen = false
                },
                viewModel = playbackViewModel,
                showBackButton = true,
                externalOffsetY = sheetOffsetY,
                viewportHeightPx = viewportHeightPx
            )
        }
    }
}
