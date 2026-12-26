package com.example.ackalmakistemiyorum

import android.database.SQLException
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Screen { LIBRARY, ADD, EDIT, DETAIL, SETTINGS, PANTRY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealLibrary(
    database: MealDatabase,
    blackTheme: Boolean,
    onBlackThemeChange: (Boolean) -> Unit
) {
    var screen by rememberSaveable { mutableStateOf(Screen.LIBRARY) }
    var pantry by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableStateOf<Difficulty?>(null) }
    var fromPantry by rememberSaveable { mutableStateOf(false) }
    fun goBack() {
        screen = if (screen == Screen.DETAIL && fromPantry) Screen.PANTRY else Screen.LIBRARY
        fromPantry = false
    }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var meals by remember { mutableStateOf<List<Meal>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf(false) }
    var deleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf(false) }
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
            if (meals.none { it.id == deleteId }) deleteId = null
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

    fun save(draft: MealDraft, mealId: Long? = null) {
        if (saving) return
        saveError = false
        saving = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { database.save(draft, mealId) }
                reload++
                screen = Screen.LIBRARY
            } catch (_: SQLException) {
                saveError = true
            } finally {
                saving = false
            }
        }
    }

    val mealToDelete = meals.firstOrNull { it.id == deleteId }
    if (mealToDelete != null) {
        AlertDialog(
            onDismissRequest = { if (!deleting) deleteId = null },
            title = { Text("Yemeği sil?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("“${mealToDelete.draft.name}” kütüphanenden silinecek.")
                    if (deleteError) {
                        Text("Yemek silinemedi. Tekrar dene.", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = {
                TextButton(enabled = !deleting, onClick = { deleteId = null }) {
                    Text("Vazgeç")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !deleting,
                    onClick = {
                        deleting = true
                        deleteError = false
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { database.delete(mealToDelete.id) }
                                meals = meals.filterNot { it.id == mealToDelete.id }
                                deleteId = null
                            } catch (_: SQLException) {
                                deleteError = true
                            } finally {
                                deleting = false
                            }
                        }
                    }
                ) {
                    Text(if (deleting) "Siliniyor…" else "Sil", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    BackHandler(screen != Screen.LIBRARY && !drawer.isOpen) {
        if (!saving) goBack()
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
                            Screen.EDIT -> "Yemeği düzenle"
                            Screen.DETAIL -> "Yemek detayı"
                            Screen.PANTRY -> "Dolabım"
                            Screen.SETTINGS -> "Ayarlar"
                        })
                    },
                    navigationIcon = {
                        if (screen == Screen.LIBRARY) {
                            ToolbarAction("☰", "Menü") { scope.launch { drawer.open() } }
                        } else {
                            ToolbarAction("‹", "Geri", enabled = !saving) {
                                goBack()
                            }
                        }
                    },
                    actions = {
                        if (screen == Screen.LIBRARY) {
                            TextButton(onClick = { screen = Screen.PANTRY }, enabled = !loading && !loadFailed) {
                                Text("Dolabım")
                            }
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
                    else -> MealList(
                        visibleMeals, body, ::openMeal,
                        onRequestEdit = { meal ->
                            saveError = false
                            selectedId = meal.id
                            screen = Screen.EDIT
                        },
                        onRequestDelete = { meal ->
                            deleteError = false
                            deleteId = meal.id
                        }
                    )
                }
                Screen.PANTRY -> PantryScreen(
                    body, meals, pantry, { pantry = it }, level, { level = it }
                ) {
                    fromPantry = true
                    openMeal(it)
                }
                Screen.ADD -> MealForm(body, saving, saveError) { save(it) }
                Screen.EDIT -> {
                    val meal = meals.firstOrNull { it.id == selectedId }
                    when {
                        loading -> LibraryMessage(body) { CircularProgressIndicator() }
                        meal != null -> MealForm(body, saving, saveError, meal.draft) {
                            save(it, meal.id)
                        }
                        else -> LibraryMessage(body) { Text("Yemek yüklenemedi.") }
                    }
                }
                Screen.DETAIL -> {
                    val meal = meals.firstOrNull { it.id == selectedId }
                    when {
                        loading -> LibraryMessage(body) { CircularProgressIndicator() }
                        meal != null -> MealDetail(meal, body)
                        else -> LibraryMessage(body) { Text("Yemek yüklenemedi.") }
                    }
                }
                Screen.SETTINGS -> Column(body.verticalScroll(rememberScrollState())) {
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(
                                value = blackTheme,
                                role = Role.Switch,
                                onValueChange = onBlackThemeChange
                            )
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Siyah tema",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Switch(checked = blackTheme, onCheckedChange = null)
                    }
                    HorizontalDivider()
                    Column(Modifier.padding(24.dp)) {
                        Text("Veri saklama", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Yemeklerin bu cihazda saklanır. Kütüphaneni internet bağlantısı olmadan kullanabilirsin.",
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        val uriHandler = LocalUriHandler.current
                        val policyUrl = "https://shi-rin404.github.io/neyicem-privacy/"
                        var linkFailed by remember { mutableStateOf(false) }
                        TextButton(onClick = {
                            linkFailed = try {
                                uriHandler.openUri(policyUrl)
                                false
                            } catch (_: IllegalArgumentException) {
                                true
                            }
                        }) {
                            Text("Gizlilik politikası")
                        }
                        if (linkFailed) {
                            Text("Bağlantı açılamadı. Tarayıcı adresi: $policyUrl")
                        }
                    }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MealList(
    meals: List<Meal>,
    modifier: Modifier,
    onMealClick: (Meal) -> Unit,
    onRequestEdit: (Meal) -> Unit,
    onRequestDelete: (Meal) -> Unit
) {
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(meals, key = Meal::id) { meal ->
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                Card(
                    Modifier.fillMaxWidth().combinedClickable(
                        onClick = { onMealClick(meal) },
                        onLongClick = { menuOpen = true },
                        onLongClickLabel = "Yemek menüsünü aç"
                    )
                ) {
                    val draft = meal.draft
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(draft.name, style = MaterialTheme.typography.titleLarge)
                        val nutrition = remember(draft.ingredients) { estimate(draft.ingredients) }
                        if (nutrition.counted > 0) Text(nutrition.summary, color = MaterialTheme.colorScheme.primary)
                        Text(
                            (listOf(draft.difficulty.label) + draft.tags).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Düzenle") },
                        onClick = {
                            menuOpen = false
                            onRequestEdit(meal)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Sil") },
                        onClick = {
                            menuOpen = false
                            onRequestDelete(meal)
                        }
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
            NutritionPanel(draft.ingredients)
            Text("Malzemeler", style = MaterialTheme.typography.titleLarge)
            Text(draft.ingredients.joinToString("\n") { "• $it" })
        }
        if (draft.recipe.isNotBlank()) {
            Text("Tarif", style = MaterialTheme.typography.titleLarge)
            Text(draft.recipe)
        }
    }
}
