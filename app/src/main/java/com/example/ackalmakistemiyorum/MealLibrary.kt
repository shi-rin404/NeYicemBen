package com.example.ackalmakistemiyorum

import android.database.SQLException
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Screen { LIBRARY, ADD, DETAIL, SETTINGS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealLibrary(database: MealDatabase) {
    var screen by rememberSaveable { mutableStateOf(Screen.LIBRARY) }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var meals by remember { mutableStateOf<List<Meal>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf(false) }
    var selectedTags by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var selectedDifficulties by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var selectedIngredients by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val filters = MealFilters(selectedTags, selectedDifficulties, selectedIngredients)
    val visibleMeals = remember(meals, filters) { meals.filter(filters::matches) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(database, reload) {
        loading = true
        loadFailed = false
        try {
            meals = withContext(Dispatchers.IO) { database.list() }
        } catch (_: SQLException) {
            loadFailed = true
        } finally {
            loading = false
        }
    }

    fun openMeal(meal: Meal) {
        selectedId = meal.id
        screen = Screen.DETAIL
    }

    fun save(draft: MealDraft) {
        if (saving) return
        saveError = false
        saving = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { database.add(draft) }
                reload++
                screen = Screen.LIBRARY
            } catch (_: SQLException) {
                saveError = true
            } finally {
                saving = false
            }
        }
    }

    BackHandler(screen != Screen.LIBRARY && !drawer.isOpen) {
        if (!saving) screen = Screen.LIBRARY
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = !saving && (screen == Screen.LIBRARY || drawer.isOpen),
        drawerContent = {
            ModalDrawerSheet {
                Spacer(Modifier.height(24.dp))
                NavigationDrawerItem(
                    label = { Text("Yemek kütüphanesi") },
                    selected = screen == Screen.LIBRARY,
                    onClick = {
                        screen = Screen.LIBRARY
                        scope.launch { drawer.close() }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Ayarlar") },
                    selected = screen == Screen.SETTINGS,
                    onClick = {
                        screen = Screen.SETTINGS
                        scope.launch { drawer.close() }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    ) {
        Scaffold(
            bottomBar = {
                if (screen == Screen.LIBRARY) {
                    SelectionBar(if (loading || loadFailed) 0 else visibleMeals.size) {
                        visibleMeals.randomOrNull()?.let(::openMeal)
                    }
                }
            },
            topBar = {
                TopAppBar(
                    title = {
                        Text(when (screen) {
                            Screen.LIBRARY -> "Ne Yicem?"
                            Screen.ADD -> "Yemek ekle"
                            Screen.DETAIL -> "Yemek detayı"
                            Screen.SETTINGS -> "Ayarlar"
                        })
                    },
                    navigationIcon = {
                        if (screen == Screen.LIBRARY) {
                            ToolbarAction("☰", "Menü") { scope.launch { drawer.open() } }
                        } else {
                            ToolbarAction("‹", "Geri", enabled = !saving) {
                                screen = Screen.LIBRARY
                            }
                        }
                    },
                    actions = {
                        if (screen == Screen.LIBRARY) {
                            FilterMenu(meals, filters, enabled = !loading && !loadFailed) { updated ->
                                selectedTags = ArrayList(updated.tags)
                                selectedDifficulties = ArrayList(updated.difficulties)
                                selectedIngredients = ArrayList(updated.ingredients)
                            }
                            ToolbarAction("+", "Yemek ekle") {
                                saveError = false
                                screen = Screen.ADD
                            }
                        }
                    }
                )
            }
        ) { insets ->
            val body = Modifier.fillMaxSize().padding(insets)
            when (screen) {
                Screen.LIBRARY -> when {
                    loading -> LibraryMessage(body) { CircularProgressIndicator() }
                    loadFailed -> LibraryMessage(body) {
                        Text("Yemekler yüklenemedi.")
                        TextButton(onClick = { reload++ }) { Text("Tekrar dene") }
                    }
                    meals.isEmpty() -> LibraryMessage(body) {
                        Text("Kütüphanen henüz boş", style = MaterialTheme.typography.headlineSmall)
                        Button(onClick = {
                            saveError = false
                            screen = Screen.ADD
                        }) { Text("İlk yemeğini ekle") }
                    }
                    visibleMeals.isEmpty() -> LibraryMessage(body) {
                        Text("Filtrelere uygun yemek yok.")
                        TextButton(onClick = {
                            selectedTags = arrayListOf()
                            selectedDifficulties = arrayListOf()
                            selectedIngredients = arrayListOf()
                        }) { Text("Filtreleri temizle") }
                    }
                    else -> MealList(visibleMeals, body, ::openMeal)
                }
                Screen.ADD -> MealForm(body, saving, saveError, ::save)
                Screen.DETAIL -> {
                    val meal = meals.firstOrNull { it.id == selectedId }
                    when {
                        loading -> LibraryMessage(body) { CircularProgressIndicator() }
                        meal != null -> MealDetail(meal, body)
                        else -> LibraryMessage(body) { Text("Yemek yüklenemedi.") }
                    }
                }
                Screen.SETTINGS -> Column(body.padding(24.dp)) {
                    Text("Veri saklama", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Yemeklerin bu cihazda saklanır. Kütüphaneni internet bağlantısı olmadan kullanabilirsin.",
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ToolbarAction(
    symbol: String, label: String, enabled: Boolean = true, onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = label }
    ) {
        Text(symbol, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun LibraryMessage(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

@Composable
private fun MealList(meals: List<Meal>, modifier: Modifier, onMealClick: (Meal) -> Unit) {
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(meals, key = Meal::id) { meal ->
            Card(Modifier.fillMaxWidth().clickable { onMealClick(meal) }) {
                val draft = meal.draft
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(draft.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        (listOf(draft.difficulty.label) + draft.tags).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun MealDetail(meal: Meal, modifier: Modifier) {
    val draft = meal.draft
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(draft.name, style = MaterialTheme.typography.headlineLarge)
        Text(draft.difficulty.label, color = MaterialTheme.colorScheme.primary)
        if (draft.tags.isNotEmpty()) {
            Text(draft.tags.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
        }
        if (draft.ingredients.isNotEmpty()) {
            Text("Malzemeler", style = MaterialTheme.typography.titleLarge)
            Text(draft.ingredients.joinToString("\n") { "• $it" })
        }
        if (draft.recipe.isNotBlank()) {
            Text("Tarif", style = MaterialTheme.typography.titleLarge)
            Text(draft.recipe)
        }
    }
}
