package com.example.ackalmakistemiyorum

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.ackalmakistemiyorum.ui.theme.AcKalmakIstemiyorumTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = MealDatabase(applicationContext)
        val settings = getSharedPreferences("settings", Context.MODE_PRIVATE)
        setContent {
            var blackTheme by remember { mutableStateOf(settings.getBoolean("black_theme", true)) }
            SideEffect {
                val bars = if (blackTheme) {
                    SystemBarStyle.dark(Color.BLACK)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.BLACK)
                }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            AcKalmakIstemiyorumTheme(blackTheme = blackTheme) {
                MealLibrary(database, blackTheme) { enabled ->
                    settings.edit().putBoolean("black_theme", enabled).apply()
                    blackTheme = enabled
                }
            }
        }
    }
}
