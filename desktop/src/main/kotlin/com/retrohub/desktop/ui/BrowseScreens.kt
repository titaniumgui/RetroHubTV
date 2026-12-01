package com.retrohub.desktop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.retrohub.tv.data.GameTile
import com.retrohub.tv.i18n.relativeTime
import com.retrohub.tv.i18n.tr
import com.retrohub.tv.ui.Screen
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

enum class Tab { HOME, GAMES, SEARCH, NONE }

val LocalQuit = androidx.compose.runtime.staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun TopBar(model: AppModel, selected: Tab, memory: FocusMemory? = null) {
    val profile by model.currentProfile.collectAsState()
    var confirmQuit by remember { mutableStateOf(false) }
    val quit = LocalQuit.current
    @Composable
    fun mod(key: String): Modifier = if (memory != null) Modifier.remembered(memory, key) else Modifier

    Box(Modifier.fillMaxWidth().padding(start = 48.dp, end = 40.dp, top = 20.dp, bottom = 6.dp)) {
        BrandMark(Modifier.align(Alignment.CenterStart))
        Row(
            Modifier.align(Alignment.Center).background(RH.Glass, RoundedCornerShape(50))
                .border(1.dp, RH.GlassLine, RoundedCornerShape(50)).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            TabPill(tr("Home"), selected == Tab.HOME, mod("tab:home")) { model.goHome() }
            TabPill(tr("Games"), selected == Tab.GAMES, mod("tab:games")) { model.goTab(Screen.Library(null)) }
            TabPill(tr("Search"), selected == Tab.SEARCH, mod("tab:search")) { model.goTab(Screen.Search) }
        }
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Clock()
            Spacer(Modifier.width(6.dp))
            RhButton("", { model.navigate(Screen.Settings) }, mod("top:settings"), icon = Icons.Filled.Settings)
            RhButton("", { confirmQuit = true }, mod("top:quit"), icon = Icons.Filled.PowerSettingsNew)
            FocusSurface({ model.navigate(Screen.Profiles()) }, mod("top:profile").size(44.dp), shape = CircleShape, container = Color.Transparent, focusedContainer = Color.White, ring = false) {
                Box(Modifier.padding(3.dp)) { Avatar(profile, 38.dp) }
            }
        }
    }
    if (confirmQuit) {
        ConfirmDialog(tr("Quit RetroHub?"), tr("You can open it again from the Start menu."), tr("Quit"), { confirmQuit = false }, quit)
    }
}

@Composable
private fun TabPill(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    FocusSurface(
        onClick, modifier, shape = RoundedCornerShape(50),
        container = if (selected) Color.White.copy(alpha = 0.2f) else Color.Transparent,
        focusedContainer = Color.White, focusedContentColor = Color.Black, ring = false,
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
    }
}

@Composable
private fun Clock() {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            now = System.currentTimeMillis()
        }
    }
    Text(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(now)), style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = 0.85f))
}

/** Standard page: top bar, title row with actions, then content. */
@Composable
fun Page(
    model: AppModel,
    title: String,
    subtitle: String? = null,
    scroll: Boolean = false,
    background: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().then(background)) {
        TopBar(model, Tab.NONE)
        Column(
            Modifier.fillMaxSize()
                .then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(start = 48.dp, end = 48.dp, top = 18.dp, bottom = 40.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.headlineMedium, maxLines = 1, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { actions() }
            }
            if (subtitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = RH.TextDim)
            }
            Spacer(Modifier.height(20.dp))
            content()
        }
    }
}

// ------------------------------------------------------------------ home

private data class Hero(val tile: GameTile, val label: String)

@Composable
fun HomeScreen(model: AppModel) {
    val recentOrNull by model.recent.collectAsState()
    val favoritesOrNull by model.favorites.collectAsState()
    val systemsOrNull by model.systems.collectAsState()
    val names by model.systemNames.collectAsState()
    val total by model.gameCount.collectAsState()
    val profile by model.currentProfile.collectAsState()
    val ready = recentOrNull != null && favoritesOrNull != null && systemsOrNull != null
    val recent = recentOrNull.orEmpty()
    val favorites = favoritesOrNull.orEmpty()
    val systems = systemsOrNull.orEmpty()

    val featured = recent.firstOrNull()?.let { Hero(it, tr("CONTINUE PLAYING")) }
        ?: favorites.firstOrNull()?.let { Hero(it, tr("FAVOURITE")) }
    var focused by remember { mutableStateOf<Hero?>(null) }
    // Drop a focused hero that no longer exists (deleted game, other profile).
    val hero = focused?.takeIf { f -> (recent + favorites).any { it.id == f.tile.id } } ?: featured

    val default = recent.firstOrNull()?.let { "recent:${it.id}" }
        ?: favorites.firstOrNull()?.let { "fav:${it.id}" }
        ?: systems.firstOrNull()?.let { "sys:${it.system.id}" }
        ?: "onboard:find"
    val memory = rememberFocus(model, "home", default, ready)

    Box(Modifier.fillMaxSize()) {
        if (hero != null) {
            val art = hero.tile.screenshotPath ?: hero.tile.coverPath
            if (art != null) {
                Box(Modifier.fillMaxWidth().height(400.dp)) {
                    Artwork(art, Modifier.fillMaxSize())
                    Box(Modifier.fillMaxSize().background(startScrim(0f to Color.Black.copy(alpha = 0.92f), 0.45f to Color.Black.copy(alpha = 0.45f), 0.8f to Color.Transparent)))
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black)))
                }
            }
        }
        Column(Modifier.fillMaxSize()) {
            TopBar(model, Tab.HOME, memory)
            Column(Modifier.fillMaxWidth().height(214.dp).padding(start = 56.dp, top = 22.dp)) {
                if (hero == null) {
                    Text(tr("WELCOME"), style = MaterialTheme.typography.labelMedium, color = RH.TextDim)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        profile?.name?.let { tr("Hello, {0}", it) } ?: tr("Hello"),
                        style = MaterialTheme.typography.displayLarge, maxLines = 1,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(tr("{0} in your library", gamesLabel(total)), style = MaterialTheme.typography.bodyLarge, color = RH.TextDim)
                } else {
                    val t = hero.tile
                    Text(hero.label, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.75f))
                    Spacer(Modifier.height(6.dp))
                    Text(t.title, style = MaterialTheme.typography.displayLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                    val meta = listOfNotNull(
                        names[t.systemId], t.genre, t.releaseYear?.toString(),
                        t.lastPlayed?.let { tr("Played {0}", relativeTime(it)) },
                    ).joinToString("  ·  ")
                    Text(meta, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.78f), maxLines = 1)
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RhButton(tr("Play"), { model.play(t.id) }, Modifier.remembered(memory, "hero:play"), icon = Icons.Filled.PlayArrow, primary = true)
                        RhButton(tr("Details"), { model.navigate(Screen.Game(t.id)) }, Modifier.remembered(memory, "hero:info"), icon = Icons.Filled.Info)
                    }
                }
            }
            if (!ready) return@Column
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (systems.isEmpty()) item("onboarding") {
                    Column(Modifier.padding(start = 56.dp, end = 56.dp, top = 8.dp, bottom = 18.dp)) {
                        RhButton(tr("Find my games automatically"), { model.navigate(Screen.Discover) }, Modifier.remembered(memory, "onboard:find"), primary = true)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            tr("RetroHub reads RetroArch's playlists, then searches your game folders. You review the result before anything is added."),
                            style = MaterialTheme.typography.bodyLarge, color = RH.TextDim,
                        )
                    }
                }
                if (recent.isNotEmpty()) item("recent") {
                    Shelf(tr("Continue playing"), recent, "recent", memory, onFocused = { focused = Hero(it, tr("CONTINUE PLAYING")) }) {
                        model.navigate(Screen.Game(it.id))
                    }
                }
                if (favorites.isNotEmpty()) item("fav") {
                    Shelf(tr("Favourites"), favorites, "fav", memory, onFocused = { focused = Hero(it, tr("FAVOURITE")) }) {
                        model.navigate(Screen.Game(it.id))
                    }
                }
                item("systems") {
                    Column {
                        SectionTitle(tr("Systems"), Modifier.padding(start = 56.dp))
                        LazyRow(contentPadding = PaddingValues(horizontal = 56.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            items(systems, key = { it.system.id }) { s ->
                                SystemTile(s.system.name, gamesLabel(s.gameCount), Modifier.remembered(memory, "sys:${s.system.id}")) {
                                    model.goTab(Screen.Library(s.system.id))
                                }
                            }
                            if (systems.isNotEmpty()) item("all") {
                                SystemTile(tr("All games"), tr("Every system"), Modifier.remembered(memory, "sys:all")) { model.goTab(Screen.Library(null)) }
                            }
                            item("add") {
                                SystemTile(tr("+ Add system"), tr("ROM folder · core · BIOS"), Modifier.remembered(memory, "sys:add")) { model.navigate(Screen.Systems) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemTile(title: String, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    FocusSurface(onClick, modifier.size(200.dp, 96.dp)) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = RH.TextDim, maxLines = 1)
        }
    }
}

// ------------------------------------------------------------------ library

private val tints = listOf(Color(0xFF1D4ED8), Color(0xFF7E22CE), Color(0xFF0F766E), Color(0xFFB45309), Color(0xFF9D174D), Color(0xFF3730A3))

@Composable
fun LibraryScreen(model: AppModel, screen: Screen.Library) {
    val flow = remember(screen) { model.games(screen.systemId, screen.favoritesOnly) }
    val games by flow.collectAsState(initial = null)
    val systemsOrNull by model.systems.collectAsState()
    val systems = systemsOrNull.orEmpty()
    val list = games.orEmpty()
    val default = list.firstOrNull()?.let { "g:${it.id}" } ?: "f:all"
    val memory = rememberFocus(model, "library-${screen.systemId}-${screen.favoritesOnly}", default, games != null && systemsOrNull != null)

    // The background takes its colour from the focused game.
    var tintIndex by remember { mutableStateOf(0L) }
    val tint by animateColorAsState(tints[(tintIndex % tints.size).toInt()], tween(450))

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to tint.copy(alpha = 0.6f), 0.7f to Color.Black))) {
        TopBar(model, Tab.GAMES)
        Row(Modifier.padding(start = 48.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Games"), style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.width(14.dp))
            Text(if (games == null) "" else gamesLabel(list.size), style = MaterialTheme.typography.bodyLarge, color = RH.TextDim)
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 48.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item("all") {
                RhButton(tr("All"), { model.replaceTop(Screen.Library(null)) }, Modifier.remembered(memory, "f:all"), primary = screen.systemId == null && !screen.favoritesOnly)
            }
            item("fav") {
                RhButton(tr("★ Favourites"), { model.replaceTop(Screen.Library(null, favoritesOnly = true)) }, Modifier.remembered(memory, "f:fav"), primary = screen.favoritesOnly)
            }
            items(systems, key = { it.system.id }) { s ->
                RhButton(s.system.name, { model.replaceTop(Screen.Library(s.system.id)) }, primary = screen.systemId == s.system.id)
            }
            if (screen.systemId != null) {
                item("scan") { RhButton(tr("Scan"), { model.scan(screen.systemId) }) }
                item("edit") { RhButton(tr("Edit system"), { model.navigate(Screen.EditSystem(screen.systemId)) }) }
            }
        }
        if (games != null && list.isEmpty()) {
            Notice(
                if (screen.favoritesOnly) tr("No favourites yet. Open a game and press ☆ to add it.")
                else tr("No games here yet. Check the system's ROM folder and extensions, then scan."),
                Modifier.padding(48.dp),
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(start = 40.dp, end = 40.dp, bottom = 40.dp, top = 6.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(list, key = { it.id }) { tile ->
                GridTile(tile, Modifier.remembered(memory, "g:${tile.id}").onFocusChanged { if (it.hasFocus) tintIndex = tile.id }) {
                    model.navigate(Screen.Game(tile.id))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ search

@Composable
fun SearchScreen(model: AppModel) {
    var query by rememberSaveable { mutableStateOf("") }
    val flow = remember(query) { model.search(query) }
    val results by flow.collectAsState(initial = null)
    val list = results.orEmpty()
    val first = remember { FocusRequester() }
    var typingFocused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(120); if (!typingFocused) runCatching { first.requestFocus() } }
    val results1 = remember { FocusRequester() }

    Column(Modifier.fillMaxSize()) {
        TopBar(model, Tab.SEARCH)
        Row(Modifier.fillMaxSize().padding(start = 48.dp, end = 32.dp, top = 16.dp)) {
            Column(Modifier.onFocusChanged { typingFocused = it.hasFocus }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.width(486.dp).background(RH.Surface, RoundedCornerShape(50)).border(1.dp, RH.Line, RoundedCornerShape(50))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = RH.TextDim)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            query.ifEmpty { tr("Search your games") },
                            style = MaterialTheme.typography.headlineSmall.copy(textDirection = TextDirection.Content),
                            color = if (query.isEmpty()) RH.TextFaint else RH.Text,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Keyboard(query, { query = it.take(60) }, first, tr("Done")) { runCatching { results1.requestFocus() } }
            }
            Spacer(Modifier.width(24.dp))
            Column(Modifier.fillMaxSize()) {
                Text(
                    when {
                        query.isBlank() -> tr("Type a title. Matches file names and database names.")
                        results == null -> tr("Searching…")
                        list.isEmpty() -> tr("No games match \"{0}\"", query)
                        else -> gamesLabel(list.size)
                    },
                    style = MaterialTheme.typography.bodyMedium, color = RH.TextDim,
                )
                LazyVerticalGrid(GridCells.Adaptive(120.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(list, key = { it.id }) { tile ->
                        GridTile(tile, if (tile.id == list.first().id) Modifier.focusRequester(results1) else Modifier) {
                            model.navigate(Screen.Game(tile.id))
                        }
                    }
                }
            }
        }
    }
}
