package com.yertaypert.foodrescue

import androidx.compose.runtime.CompositionLocalProvider
import com.yertaypert.foodrescue.presentation.components.ListingPhotoLoader
import com.yertaypert.foodrescue.presentation.components.LocalPhotoLoader
import android.content.Intent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import android.os.Bundle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yertaypert.foodrescue.domain.repository.Appearance
import com.yertaypert.foodrescue.domain.repository.AppearanceRepository
import javax.inject.Inject
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.yertaypert.foodrescue.data.notifications.OPEN_LISTINGS
import com.yertaypert.foodrescue.data.notifications.OPEN_PICKUPS
import com.yertaypert.foodrescue.presentation.AppNavHost
import com.yertaypert.foodrescue.presentation.NotificationTarget
import com.yertaypert.foodrescue.presentation.Routes
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var appearanceRepository: AppearanceRepository
    @Inject lateinit var photos: ListingPhotoLoader
    private val notificationTarget = mutableStateOf<NotificationTarget?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotification(intent)
    }

    private fun handleNotification(intent: Intent) {
        val tab = when (intent.action) {
            OPEN_PICKUPS -> Routes.CLAIMS
            OPEN_LISTINGS -> Routes.MY_LISTINGS
            else -> return
        }
        notificationTarget.value = NotificationTarget(intent.getStringExtra("uid") ?: return, tab)
    }

    private val tag = "MainActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleNotification(intent)
        enableEdgeToEdge()
        setContent {
            val appearance by appearanceRepository.appearance.collectAsStateWithLifecycle()
            val dark = when (appearance) {
                Appearance.System -> isSystemInDarkTheme()
                Appearance.Light -> false
                Appearance.Dark -> true
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            FoodRescueTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalPhotoLoader provides photos) {
                    AppNavHost(notificationTarget.value) { notificationTarget.value = null }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
    }

    override fun onResume() {
        super.onResume()
    }

    override fun onPause() {
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    FoodRescueTheme {
        Greeting("Android")
    }
}