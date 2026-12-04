package com.leleu.player

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.view.KeyEvent
import android.util.Log
import com.leleu.player.BuildConfig
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.core.locale.LocaleHelper
import com.leleu.player.data.ThemeMode
import com.leleu.player.data.ThemePreferences
import com.leleu.player.data.ThemeSettings
import com.leleu.player.domain.audio.PlayerVolumeController
import com.leleu.player.domain.audio.VolumeKeyRouter

class MainActivity : ComponentActivity() {

    private var openPlayerSignal by mutableIntStateOf(0)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Se negado, a reprodução continua; só o aviso fica oculto. */ }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapBaseContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LocaleHelper.ensureDefaultLocaleInitialized(applicationContext)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        handleIntent(intent)
        requestNotificationPermissionIfNeeded()

        setContent {
            val themePreferences = remember { ThemePreferences.get(applicationContext) }
            val themeSettings by themePreferences.settings.collectAsStateWithLifecycle(
                initialValue = ThemeSettings()
            )
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeSettings.mode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }

            DisposableEffect(isDark) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
                onDispose {}
            }

            LeleuTheme(themeSettings = themeSettings) {
                LeleuApp(openPlayerSignal = openPlayerSignal)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /**
     * Teclas físicas de volume com o player aberto.
     *
     * A captura acontece aqui, no nível da Activity, e não mais no painel Compose:
     * em aparelho de toque o painel nunca ganha foco, então `onPreviewKeyEvent` jamais
     * era chamado e o evento caía no sistema (overlay de volume nativo).
     *
     * Regras:
     * - player aberto + KEYCODE_VOLUME_UP/DOWN → [PlayerVolumeController.onVolumeKey] e
     *   `return true` (evento consumido, sem overlay do sistema);
     * - qualquer outra situação → `super.dispatchKeyEvent`, mantendo o comportamento padrão.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val volumeController = PlayerVolumeController.get(this)
        val intercept = VolumeKeyRouter.shouldIntercept(
            playerOpen = volumeController.isPlayerOpen,
            keyCode = event.keyCode,
            action = event.action
        )
        if (intercept) {
            val isIncrease = VolumeKeyRouter.isIncrease(event.keyCode)
            volumeController.onVolumeKey(isIncrease)
            if (BuildConfig.DEBUG) {
                Log.d(
                    VOLUME_KEY_LOG_TAG,
                    "tecla capturada: ${if (isIncrease) "VOLUME_UP" else "VOLUME_DOWN"}" +
                        " (keyCode=${event.keyCode}, action=${event.action}," +
                        " repeat=${event.repeatCount}) → overlay do app"
                )
            }
            return true
        }
        // Consome o ACTION_UP correspondente enquanto o player está aberto para evitar que
        // OEMs exibam o overlay nativo na soltura da tecla.
        if (volumeController.isPlayerOpen && VolumeKeyRouter.isVolumeKey(event.keyCode)) {
            return true
        }
        if (BuildConfig.DEBUG && VolumeKeyRouter.isVolumeKey(event.keyCode) &&
            event.action == VolumeKeyRouter.ACTION_DOWN
        ) {
            Log.d(
                VOLUME_KEY_LOG_TAG,
                "tecla ignorada pelo player (playerOpen=${volumeController.isPlayerOpen})" +
                    " → overlay do sistema"
            )
        }
        return super.dispatchKeyEvent(event)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_PLAYER, false) == true) {
            openPlayerSignal++
            intent.removeExtra(EXTRA_OPEN_PLAYER)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        const val EXTRA_OPEN_PLAYER = "com.leleu.player.EXTRA_OPEN_PLAYER"

        /** Filtro do logcat: `adb logcat | grep VolumeKey`. */
        const val VOLUME_KEY_LOG_TAG = "VolumeKey"
    }
}
