package com.example.ackalmakistemiyorum

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.vosk.Recognizer

@RunWith(AndroidJUnit4::class)
class OfflineKitchenTest {
    @Test fun packagedModelAndFoodTableLoadWithoutMicrophone() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(120.0, estimate(listOf("100 g tavuk")).total.kcal, 0.01)
        Recognizer(loadModel(context), 16000f).use { recognizer ->
            val silence = ShortArray(16000)
            recognizer.acceptWaveForm(silence, silence.size)
            assertTrue(JSONObject(recognizer.finalResult).getString("text").isBlank())
        }
    }
}
