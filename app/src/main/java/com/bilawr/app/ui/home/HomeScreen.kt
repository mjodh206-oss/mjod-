package com.bilawr.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bilawr.app.MainViewModel
import com.bilawr.app.Screen
import com.bilawr.app.core.Catalog
import com.bilawr.app.core.Tab
import com.bilawr.app.core.WidgetDesign
import com.bilawr.app.ui.preview.WidgetPreview
import com.bilawr.app.ui.theme.BilawrColors
import com.bilawr.app.ui.theme.Calligraphy
import com.bilawr.app.ui.theme.calligraphyFontFamily

private enum class Sort(val label: String) { TRENDING("الأكثر استخداماً"), NEW("جديد"), FAV("المفضلة") }

/** الشاشة الرئيسية: تبويبات + بحث + تصميم اليوم + رائج الآن + شبكة المعاينات الحيّة. */
@Composable
fun HomeScreen(vm: MainViewModel) {
    val settings by vm.settings.collectAsState()
    val saved by vm.designsRepo.designs.collectAsState(initial = emptyList())
    val favorites by vm.designsRepo.favorites.collectAsState(initial = emptySet())
    val usage by vm.designsRepo.usage.collectAsState(initial = emptyMap())

    var selectedTab by remember { mutableStateOf(Tab.ALL) }
    var sort by remember { mutableStateOf(Sort.TRENDING) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    val catalogIds = remember { Catalog.all.map { it.id }.toSet() }
    val all = remember(saved) {
        Catalog.all + saved.filter { it.userDesign && it.id !in catalogIds }
    }

    val list: List<WidgetDesign> = when {
        query.isNotBlank() -> all.filter { it.name.contains(query.trim()) }
        sort == Sort.FAV -> all.filter { it.id in favorites }
        selectedTab == Tab.CUSTOM -> saved.filter { it.userDesign }
        else -> {
            val filtered = all.filter { it.matches(selectedTab) }
            when (sort) {
                Sort.TRENDING -> filtered.sortedByDescending { usage[it.id] ?: 0 }
                Sort.NEW -> filtered.sortedByDescending { it.createdAt }
                else -> filtered
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val snackMsg by vm.snackbar.collectAsState()
    LaunchedEffect(snackMsg) {
        snackMsg?.let {
            snackbarHostState.showSnackbar(it)
            vm.dismissSnack()
        }
    }

    val showHero = selectedTab == Tab.ALL && query.isBlank() && sort == Sort.TRENDING

    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // ── الشريط العلوي ──
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (searching) {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("ابحث عن تصميم…", color = Color.White.copy(alpha = 0.4f)) },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.White.copy(alpha = 0.08f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
                            focusedTextColor = Color(BilawrColors.IvoryLong),
                            unfocusedTextColor = Color(BilawrColors.IvoryLong),
                            cursorColor = Color(BilawrColors.GoldLong),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )
                    IconButton(onClick = { searching = false; query = "" }) {
                        Icon(Icons.Default.Search, contentDescription = "إغلاق البحث", tint = Color.White.copy(alpha = 0.7f))
                    }
                } else {
                    Text(
                        "بلّور",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color(BilawrColors.GoldLong),
                        fontFamily = calligraphyFontFamily(Calligraphy.RUQAA)
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { searching = true }) {
                        Icon(Icons.Default.Search, contentDescription = "بحث", tint = Color(BilawrColors.IvoryLong))
                    }
                    IconButton(onClick = { vm.open(Screen.Settings) }) {
                        Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = Color(BilawrColors.IvoryLong))
                    }
                }
            }

            // ── التبويبات ──
            val tabIndex = Tab.entries.indexOf(selectedTab)
            ScrollableTabRow(
                selectedTabIndex = tabIndex.coerceAtLeast(0),
                containerColor = Color.Transparent,
                contentColor = Color(BilawrColors.GoldLong),
                edgePadding = 12.dp,
                indicator = {},
                divider = {}
            ) {
                Tab.entries.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab; sort = Sort.TRENDING },
                        text = {
                            Text(
                                tab.label,
                                color = if (selectedTab == tab) Color(BilawrColors.GoldLong)
                                else Color.White.copy(alpha = 0.55f),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            // ── شرائح الترتيب ──
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Sort.entries.forEach { s ->
                    val active = sort == s
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) Color(BilawrColors.EmeraldLong).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.06f))
                            .border(1.dp, if (active) Color(BilawrColors.GoldLong) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                            .clickable { sort = s }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            s.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) Color(BilawrColors.GoldLong) else Color.White.copy(alpha = 0.65f)
                        )
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 150.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (showHero) {
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        DesignOfDayCard(vm, favorites.contains(Catalog.designOfDay().id))
                    }
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        TrendingRow(vm, all, usage, favorites)
                    }
                }
                if (list.isEmpty()) {
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        Column(
                            Modifier.fillMaxWidth().padding(top = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("لا نتائج", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.titleMedium)
                            Text("جرّب كلمة أخرى أو تبويباً مختلفاً", color = Color.White.copy(alpha = 0.4f), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                items(list, key = { it.id }) { design ->
                    DesignCard(
                        design = design,
                        isFavorite = design.id in favorites,
                        onOpen = { vm.openEditor(design) },
                        onAdd = { vm.pinToHome(design) },
                        onFavorite = { vm.toggleFavorite(design.id) }
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
        )
    }
}

@Composable
private fun DesignCard(
    design: WidgetDesign,
    isFavorite: Boolean,
    onOpen: () -> Unit,
    onAdd: () -> Unit,
    onFavorite: () -> Unit
) {
    Column(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(20.dp))
            .clickable { onOpen() }
    ) {
        Box(Modifier.height(126.dp).fillMaxWidth().padding(7.dp)) {
            WidgetPreview(design, Modifier.fillMaxSize())
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                design.name,
                style = MaterialTheme.typography.labelLarge,
                color = Color(BilawrColors.IvoryLong),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (design.pro) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(BilawrColors.GoldLong).copy(alpha = 0.18f))
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text("برو", style = MaterialTheme.typography.labelSmall, color = Color(BilawrColors.GoldLong))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onAdd, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Add, contentDescription = "أضف للشاشة", tint = Color(BilawrColors.EmeraldLong))
            }
            IconButton(onClick = onOpen, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = Color.White.copy(alpha = 0.65f))
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onFavorite, modifier = Modifier.size(34.dp)) {
                Icon(
                    if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "مفضلة",
                    tint = if (isFavorite) Color(0xFFE57373) else Color.White.copy(alpha = 0.55f)
                )
            }
        }
    }
}

@Composable
private fun DesignOfDayCard(vm: MainViewModel, isFavorite: Boolean) {
    val design = remember { Catalog.designOfDay() }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(Color(BilawrColors.NightLong), Color(BilawrColors.EmeraldLong).copy(alpha = 0.55f))
                )
            )
            .border(1.dp, Color(BilawrColors.GoldLong).copy(alpha = 0.55f), RoundedCornerShape(24.dp))
            .clickable { vm.openEditor(design) }
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("تصميم اليوم", color = Color(BilawrColors.GoldLong), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.weight(1f))
            Text(design.name, color = Color(BilawrColors.IvoryLong), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.height(110.dp).weight(1f)) {
                WidgetPreview(design, Modifier.fillMaxSize())
            }
            Spacer(Modifier.width(12.dp))
            Column {
                AddButton({ vm.pinToHome(design) })
                Spacer(Modifier.height(8.dp))
                Text(
                    if (isFavorite) "في المفضلة ♥" else "جرّبه الآن ←",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun AddButton(onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(BilawrColors.GoldLong))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text("أضف للشاشة", color = Color(BilawrColors.InkLong), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TrendingRow(vm: MainViewModel, all: List<WidgetDesign>, usage: Map<String, Int>, favorites: Set<String>) {
    val trending = remember(usage) {
        val sorted = all.sortedByDescending { usage[it.id] ?: 0 }
        if (usage.values.all { it == 0 }) all.take(8) else sorted.take(8)
    }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(
            "رائج الآن",
            color = Color(BilawrColors.GoldLong),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(trending, key = { it.id }) { design ->
                Column(
                    Modifier
                        .width(140.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                        .clickable { vm.openEditor(design) }
                        .padding(7.dp)
                ) {
                    Box(Modifier.height(96.dp).fillMaxWidth()) {
                        WidgetPreview(design, Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        design.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(BilawrColors.IvoryLong),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
