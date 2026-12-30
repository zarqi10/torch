package com.touchbridge.app

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.touchbridge.app.ui.navigation.TouchBridgeRoot
import com.touchbridge.app.ui.theme.TouchBridgeTheme
import com.touchbridge.app.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val touchBridgeApp: TouchBridgeApp
        get() = application as TouchBridgeApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TouchBridgeTheme {
                val vm: MainViewModel = viewModel()
                TouchBridgeRoot(viewModel = vm)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handled = touchBridgeApp.controllerEngine.handleKeyEvent(event)
        // Let system handle BACK/HOME/VOLUME while still recording gamepad key events for calibration
        return when (event.keyCode) {
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN -> super.dispatchKeyEvent(event)
            else -> if (handled) true else super.dispatchKeyEvent(event)
        }
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val handled = touchBridgeApp.controllerEngine.handleMotionEvent(event)
        return if (handled) true else super.dispatchGenericMotionEvent(event)
    }
}
