package com.luisdevlandez.agendagps

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.EnterTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.luisdevlandez.agendagps.data.SalonViewModel
import com.luisdevlandez.agendagps.ui.SalonNavigation
import com.luisdevlandez.agendagps.ui.screens.LoginScreen
import com.luisdevlandez.agendagps.ui.screens.SplashScreen
import com.luisdevlandez.agendagps.ui.theme.AgendaTheme
import com.luisdevlandez.agendagps.util.Formats

class MainActivity : ComponentActivity() {
    // Se tocó el aviso mensual: hay que abrir las cumpleañeras
    private var openBirthdays by mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(OPEN_BIRTHDAYS, false)) openBirthdays = true
    }

    // Toda la app en español, también los calendarios y selectores del sistema
    override fun attachBaseContext(base: Context) {
        val config = Configuration(base.resources.configuration).apply { setLocale(Formats.locale) }
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Solo al abrir: si se recrea (al girar), ya se atendió
        if (savedInstanceState == null) openBirthdays = intent.getBooleanExtra(OPEN_BIRTHDAYS, false)
        val transparent = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(transparent, transparent)

        setContent {
            AgendaTheme {
                val salon: SalonViewModel = viewModel()
                val user by salon.user.collectAsStateWithLifecycle()
                // Solo al abrir la app, no al volver a ella ni al girar el teléfono
                var showingSplash by rememberSaveable { mutableStateOf(true) }

                val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
                LaunchedEffect(user != null, showingSplash) {
                    if (user != null && !showingSplash && Build.VERSION.SDK_INT >= 33) {
                        askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                Box {
                    // El video se muestra encima mientras los datos cargan por detrás
                    if (user != null) SalonNavigation(salon, openBirthdays) { openBirthdays = false } else LoginScreen(salon)

                    AnimatedVisibility(showingSplash, enter = EnterTransition.None, exit = fadeOut(tween(400))) {
                        SplashScreen(onFinish = { showingSplash = false })
                    }
                }
            }
        }
    }

    companion object {
        const val OPEN_BIRTHDAYS = "abrir-cumpleaneras"
    }
}
