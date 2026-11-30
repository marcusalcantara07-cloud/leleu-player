package com.leleu.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.leleu.player.core.design.component.LeleuBackground
import com.leleu.player.core.design.component.LeleuSplashOverlay
import com.leleu.player.core.design.component.LocalCoverRepository
import com.leleu.player.data.cover.CoverRepository
import com.leleu.player.feature.playback.PlaybackViewModel
import com.leleu.player.navigation.LeleuNavHost

private var coldStartSplashShown = false

@Composable
fun LeleuApp(
    openPlayerSignal: Int = 0,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val coverRepository = remember(context) {
        CoverRepository.get(context.applicationContext)
    }
    // Escopo da Activity: mantém a reprodução viva ao navegar entre telas.
    val playbackViewModel: PlaybackViewModel = viewModel()

    // Splash roda exclusivamente uma vez no cold start, durando no máximo 350ms
    // (220ms visível + 130ms fade-out). Ao finalizar, é completamente removida da árvore Compose.
    var showSplash by remember {
        val shouldShow = !coldStartSplashShown
        coldStartSplashShown = true
        mutableStateOf(shouldShow)
    }

    LeleuBackground(modifier = modifier) {
        CompositionLocalProvider(LocalCoverRepository provides coverRepository) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                LeleuNavHost(
                    navController = navController,
                    playbackViewModel = playbackViewModel,
                    openPlayerSignal = openPlayerSignal
                )
            }
        }

        if (showSplash) {
            LeleuSplashOverlay(
                onFinished = { showSplash = false }
            )
        }
    }
}
