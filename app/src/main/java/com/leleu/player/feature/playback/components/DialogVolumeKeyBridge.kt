package com.leleu.player.feature.playback.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.KeyEvent
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import com.leleu.player.domain.audio.VolumeKeyRouter

/**
 * Encaminha teclas físicas de volume para a [Activity] enquanto um `ModalBottomSheet`
 * está aberto. Sem isso, o `Dialog` do sheet possui sua própria `Window` e absorve
 * os eventos antes que cheguem em `MainActivity.dispatchKeyEvent`.
 */
@Composable
internal fun ForwardVolumeKeysToActivity() {
    val view = LocalView.current
    val context = LocalContext.current

    DisposableEffect(view, context) {
        val window = (view.parent as? DialogWindowProvider)?.window
        val activity = context.findActivity()
        val originalCallback = window?.callback
        if (window != null && activity != null && originalCallback != null) {
            val wrapped = object : Window.Callback by originalCallback {
                override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                    if (VolumeKeyRouter.isVolumeKey(event.keyCode) && activity.dispatchKeyEvent(event)) {
                        return true
                    }
                    return originalCallback.dispatchKeyEvent(event)
                }
            }
            window.callback = wrapped
            onDispose {
                if (window.callback === wrapped) {
                    window.callback = originalCallback
                }
            }
        } else {
            onDispose {}
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
