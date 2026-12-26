package com.example.ackalmakistemiyorum

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.compose.ui.unit.dp

private enum class SpeechField { NAME, RECIPE, PLAN }

@Composable
internal fun MealForm(
    modifier: Modifier,
    saving: Boolean,
    saveError: Boolean,
    initialDraft: MealDraft? = null,
    onSave: (MealDraft) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialDraft?.name.orEmpty()) }
    var tags by rememberSaveable { mutableStateOf(initialDraft?.tags?.joinToString(", ").orEmpty()) }
    var difficulty by rememberSaveable { mutableStateOf(initialDraft?.difficulty ?: Difficulty.EASY) }
    var ingredients by rememberSaveable { mutableStateOf(initialDraft?.ingredients?.joinToString("\n").orEmpty()) }
    var recipe by rememberSaveable { mutableStateOf(initialDraft?.recipe.orEmpty()) }
    var plan by rememberSaveable { mutableStateOf("") }
    val intent = remember(plan) { parseRecipe(plan) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val view = LocalView.current
    val speech = remember(context) { TurkishSpeechInput(context) }
    var speechField by remember { mutableStateOf<SpeechField?>(null) }
    var pendingSpeech by remember { mutableStateOf<(() -> Unit)?>(null) }
    val microphonePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val start = pendingSpeech
        pendingSpeech = null
        if (start != null) {
            if (granted) start()
            else speech.showError("Mikrofon izni verilmedi. İstersen klavyeyle devam edebilirsin.")
        }
    }

    DisposableEffect(speech, view) {
        val lifecycle = view.findViewTreeLifecycleOwner()?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) speech.cancel()
        }
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
            speech.cancel()
        }
    }

    fun requestSpeech(field: SpeechField, onText: (String) -> Unit) {
        if (speech.listening || pendingSpeech != null || saving) return
        speechField = field
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            speech.start(onText)
        } else {
            pendingSpeech = { speech.start(onText) }
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val nameMissing = submitted && name.isBlank()
    val field = Modifier.fillMaxWidth()

    Column(
        modifier.imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            plan, { plan = it }, field, enabled = !saving,
            label = { Text("Yemek planını anlat") },
            placeholder = { Text("Yarın akşam tavuklu pilav yapayım, domates de var") }
        )
        SpeechFieldButton(
            label = "Planı sesle anlat",
            listening = speech.listening && speechField == SpeechField.PLAN,
            enabled = !saving && pendingSpeech == null &&
                (!speech.listening || speechField == SpeechField.PLAN),
            error = speech.error.takeIf { speechField == SpeechField.PLAN },
            status = speech.status
        ) {
            if (speech.listening) speech.stop()
            else requestSpeech(SpeechField.PLAN) { plan = "$plan $it".trim() }
        }
        if (plan.isNotBlank()) {
            Card(field) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(intent.dish ?: "Yemek adı bulunamadı", style = MaterialTheme.typography.titleMedium)
                    Text("Öğün: ${intent.meal ?: "—"}   ·   Zaman: ${intent.time ?: "—"}")
                    Text("Malzemeler: " + intent.ingredients.joinToString().ifBlank { "—" })
                    TextButton(enabled = !saving && !speech.listening, onClick = {
                        if (name.isBlank()) name = intent.dish.orEmpty()
                        tags = (splitNames(tags) + listOfNotNull(intent.meal, intent.time))
                            .distinctBy(::normalized).joinToString()
                        val existing = ingredientLines(ingredients)
                        val keys = existing.map { ingredient(it).name }
                        ingredients = (existing + intent.ingredients.filterNot { it in keys }).joinToString("\n")
                        plan = ""
                    }) { Text("Forma ekle · mevcut adı koru") }
                }
            }
        }
        OutlinedTextField(
            name, { name = it }, field,
            enabled = !saving,
            label = { Text("İsim *") },
            singleLine = true,
            isError = nameMissing,
            supportingText = if (nameMissing) ({ Text("Yemek adı zorunlu.") }) else null
        )
        SpeechFieldButton(
            label = "Yemek adını sesle yaz",
            listening = speech.listening && speechField == SpeechField.NAME,
            enabled = !saving && pendingSpeech == null &&
                (!speech.listening || speechField == SpeechField.NAME),
            status = speech.status,
            error = speech.error.takeIf { speechField == SpeechField.NAME }
        ) {
            if (speech.listening) speech.stop()
            else requestSpeech(SpeechField.NAME) {
                name = it
                speech.stop()
            }
        }
        OutlinedTextField(
            tags, { tags = it }, field,
            enabled = !saving,
            label = { Text("Etiketler") },
            supportingText = { Text("Örnek etiketler: Yurt, Tek tava, Kahvaltı") }
        )
        Text("Zorluk", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Difficulty.entries.forEach { option ->
                FilterChip(
                    selected = difficulty == option,
                    onClick = { difficulty = option },
                    enabled = !saving,
                    label = { Text(option.label) }
                )
            }
        }
        OutlinedTextField(
            ingredients, { ingredients = it }, field,
            enabled = !saving,
            label = { Text("Malzemeler") },
            supportingText = { Text("Her satıra bir malzeme yaz. Örnek: 100 g pirinç, 2 adet yumurta") }
        )
        if (ingredients.isNotBlank()) NutritionPanel(ingredientLines(ingredients))
        OutlinedTextField(
            recipe, { recipe = it }, field,
            enabled = !saving,
            label = { Text("Tarif") },
            supportingText = { Text("Nokta, virgül, ünlem veya soru işareti diyebilirsin.") },
            minLines = 3
        )
        SpeechFieldButton(
            label = "Sürekli dikte · sesle yaz",
            listening = speech.listening && speechField == SpeechField.RECIPE,
            enabled = !saving && pendingSpeech == null &&
                (!speech.listening || speechField == SpeechField.RECIPE),
            status = speech.status,
            error = speech.error.takeIf { speechField == SpeechField.RECIPE }
        ) {
            if (speech.listening) speech.stop()
            else requestSpeech(SpeechField.RECIPE) { transcript ->
                recipe = "${recipe.trimEnd()} ${dictate(transcript)}".trim()
            }
        }
        if (saveError) {
            Text("Yemek kaydedilemedi. Tekrar dene.", color = MaterialTheme.colorScheme.error)
        }
        Button(
            enabled = !saving && !speech.listening && pendingSpeech == null,
            modifier = field,
            onClick = {
                submitted = true
                if (name.isNotBlank()) {
                    onSave(MealDraft(name, difficulty, recipe, splitNames(tags), ingredientLines(ingredients)))
                }
            }
        ) {
            Text(when {
                saving -> "Kaydediliyor…"
                initialDraft != null -> "Kaydet"
                else -> "Ekle"
            })
        }
    }
}

@Composable
private fun SpeechFieldButton(
    label: String,
    listening: Boolean,
    enabled: Boolean,
    error: String?,
    status: String,
    onClick: () -> Unit
) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(if (listening) "Dikteyi bitir" else label)
    }
    if (listening) Text(status, color = MaterialTheme.colorScheme.primary)
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}

private fun splitNames(value: String): List<String> =
    value.split(',', '\n').map(String::trim).filter(String::isNotEmpty)
