package com.example.ackalmakistemiyorum

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ackalmakistemiyorum.ui.theme.AcKalmakIstemiyorumTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val database = MealDatabase(applicationContext)
        setContent {
            AcKalmakIstemiyorumTheme(dynamicColor = false) {
                MealLibrary(database)
            }
        }
    }
}
