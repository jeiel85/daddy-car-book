package com.jeiel85.daddycarbook

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jeiel85.daddycarbook.data.ThemeMode
import com.jeiel85.daddycarbook.notification.Reminders
import com.jeiel85.daddycarbook.ui.screens.AppScreen
import com.jeiel85.daddycarbook.ui.theme.CarTheme
import com.jeiel85.daddycarbook.ui.theme.LocalInk
import com.jeiel85.daddycarbook.viewmodel.LedgerViewModel
import com.jeiel85.daddycarbook.viewmodel.Request
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: LedgerViewModel by viewModels()
    private val app get() = application as CarApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Reminders.createChannel(this)
        if (savedInstanceState == null) receive(intent)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(style, style)
            }
            CarTheme(dark) {
                CompositionLocalProvider(LocalContentColor provides LocalInk.current.ink) {
                    Box(Modifier.fillMaxSize().background(LocalInk.current.paper)) { AppScreen(vm) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    private fun receive(intent: Intent?) {
        vm.request.value = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let { Request.Shared(it.take(3_000)) }
            ACTION_FUEL -> Request.Fuel
            ACTION_ODO -> Request.Odometer
            else -> null
        } ?: return
    }

    override fun onStart() {
        super.onStart()
        vm.refreshToday()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) app.scope.launch { app.backUp(force = false) }
    }

    companion object {
        const val ACTION_FUEL = "com.jeiel85.daddycarbook.FUEL"
        const val ACTION_ODO = "com.jeiel85.daddycarbook.ODO"
    }
}
