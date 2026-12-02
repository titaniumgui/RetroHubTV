package com.retrohub.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.retrohub.desktop.platform.Launcher
import com.retrohub.desktop.platform.RetroArch
import com.retrohub.desktop.platform.RetroArchInstall
import com.retrohub.tv.data.GameEntity
import com.retrohub.tv.data.GameStatsEntity
import com.retrohub.tv.data.GameTile
import com.retrohub.tv.data.SystemEntity
import com.retrohub.tv.i18n.tr
import com.retrohub.tv.saves.Netplay
import com.retrohub.tv.i18n.trCount
import com.retrohub.tv.saves.SaveStateInfo
import com.retrohub.tv.ui.Screen
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GameScreen(model: AppModel, gameId: Long) {
    var missing by remember { mutableStateOf(false) }
    val gameFlow = remember(gameId) { model.game(gameId) }
    val game by gameFlow.collectAsState(initial = null)
    LaunchedEffect(game) {
        if (game == null) { kotlinx.coroutines.delay(800); missing = true } else missing = false
    }
    val g = game
    if (g == null) {
        if (missing) {
            val memory = rememberFocus(model, "missing", "back")
            Column(Modifier.fillMaxSize().padding(80.dp)) {
                Text(tr("This game is no longer in your library"), style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text(tr("It was removed by a scan or its system was deleted."), color = RH.TextDim)
                Spacer(Modifier.height(20.dp))
                RhButton(tr("Back"), { model.back() }, Modifier.remembered(memory, "back"), primary = true)
            }
        }
        return
    }
    GameDetails(model, g)
}

@Composable
private fun GameDetails(model: AppModel, g: GameEntity) {
    val systemFlow = remember(g.systemId) { model.system(g.systemId) }
    val system by systemFlow.collectAsState(initial = null)
    val statsFlow = remember(g.id) { model.stats(g.id) }
    val stats by statsFlow.collectAsState(initial = null)
    val settings by model.settings.collectAsState()
    val running by model.gameRunning.collectAsState()
    var states by remember { mutableStateOf<List<SaveStateInfo>>(emptyList()) }
    var refresh by remember { mutableStateOf(0) }
    LaunchedEffect(g.id, running, refresh, settings.currentProfileId) { states = model.saveStates(g) }

    var menu by remember { mutableStateOf(false) }
    var editCore by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var technical by remember { mutableStateOf(false) }
    var online by remember { mutableStateOf(false) }
    var onlineStart by remember { mutableStateOf<Netplay?>(null) }
    var joinAddress by remember { mutableStateOf(false) }

    val memory = rememberFocus(model, "game-${g.id}", "play")
    val s = system ?: return
    val auto = states.firstOrNull { it.slot < 0 }
    val favorite = stats?.favorite == true

    Box(Modifier.fillMaxSize()) {
        val backdrop = g.screenshotPath ?: g.coverPath
        if (backdrop != null) {
            Artwork(backdrop, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.82f)))
        }
        Row(Modifier.fillMaxSize().padding(start = 56.dp, end = 56.dp, top = 56.dp)) {
            Box(Modifier.size(236.dp, 322.dp).clip(RoundedCornerShape(14.dp))) {
                CoverBox(
                    GameTile(g.id, g.systemId, g.title, g.coverPath, g.screenshotPath, g.genre, g.releaseYear, false, null),
                    Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(44.dp))
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
                Text(s.name.uppercase(), style = MaterialTheme.typography.labelMedium, color = RH.TextDim)
                Spacer(Modifier.height(4.dp))
                Text(g.title, style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    g.releaseYear?.let { Chip(it.toString()) }
                    g.genre?.let { Chip(it) }
                    g.players?.let { Chip(trCount(it, "{0} player", "{0} players")) }
                    g.region?.let { Chip(it) }
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RhButton(if (auto != null) tr("Resume") else tr("Play"), { model.play(g.id) }, Modifier.remembered(memory, "play"), icon = Icons.Filled.PlayArrow, primary = true)
                    if (auto != null) RhButton(tr("Start fresh"), { model.play(g.id, fresh = true) }, Modifier.remembered(memory, "fresh"), icon = Icons.Filled.Refresh)
                    RhButton(if (favorite) tr("Favourite") else tr("Add to favourites"), { model.setFavorite(g.id, !favorite) }, Modifier.remembered(memory, "fav"), icon = if (favorite) Icons.Filled.Star else null)
                    RhButton(tr("Play online"), { online = true }, Modifier.remembered(memory, "online"))
                    RhButton("", { menu = true }, Modifier.remembered(memory, "more"), icon = Icons.Filled.MoreVert)
                }
                Spacer(Modifier.height(10.dp))
                Text(tr("Back to RetroHub: {0}.", Launcher.exitHint(settings.exitCombo)), style = MaterialTheme.typography.bodySmall, color = RH.TextDim)
                Spacer(Modifier.height(18.dp))
                Details(model, g, s, stats)
                if (settings.profileSaves) SaveStatesSection(states)
                if (technical) Technical(model, g, s)
            }
        }
    }

    if (menu) {
        val options = buildList<Pair<String, () -> Unit>> {
            add(tr("Core for this game") to { editCore = true })
            add(tr("Edit {0}", s.name) to { model.navigate(Screen.EditSystem(s.id)) })
            if (states.isNotEmpty()) add(tr("Delete saved progress") to { confirmDelete = true })
            add((if (technical) tr("Hide technical details") else tr("Show technical details")) to { technical = !technical })
        }
        ChoiceDialog(tr("Options"), options.map { it.first }, onDismiss = { menu = false }) { i ->
            menu = false
            options[i].second()
        }
    }
    if (online) {
        val options = listOf(tr("Host: anyone can join"), tr("Host: only people with my address"), tr("Join with an address"), tr("Join from the public list"))
        ChoiceDialog(tr("Play online"), options, onDismiss = { online = false }) { i ->
            online = false
            when (i) {
                0 -> onlineStart = Netplay.Host(public = true)
                1 -> onlineStart = Netplay.Host(public = false)
                2 -> joinAddress = true
                else -> onlineStart = Netplay.Browse
            }
        }
    }
    onlineStart?.let { choice ->
        val (title, text) = when {
            choice is Netplay.Host && choice.public -> tr("Host: anyone can join") to tr("Your profile name and this game will appear in RetroArch's public lobby, where strangers can see and join. Your friend needs the same game file and core.")
            choice is Netplay.Host -> tr("Host: only people with my address") to tr("Works on your home network or a VPN. Over the internet without a VPN, open port 55435 on your router. Your friend joins with your IP address.")
            else -> tr("Join from the public list") to tr("The game will start. Press F1, go to the Main Menu, then Netplay → Refresh Netplay Host List, and pick your friend's session.")
        }
        ConfirmDialog(title = title, text = text, confirm = tr("Start"), onDismiss = { onlineStart = null }) {
            onlineStart = null
            model.play(g.id, fresh = true, netplay = choice)
        }
    }
    if (joinAddress) {
        TextDialog(tr("Host's address"), settings.netplayAddress, tr("An IP address or name, with :port if it is not 55435"), onDismiss = { joinAddress = false }) { typed ->
            val address = Netplay.parseAddress(typed)
            if (address == null) model.toast(tr("That doesn't look like an address."))
            else {
                joinAddress = false
                model.updateSettings { it.copy(netplayAddress = typed.trim()) }
                model.play(g.id, fresh = true, netplay = Netplay.Join(address))
            }
        }
    }
    if (editCore) {
        val cores = model.installedCores()
        val options = listOf(tr("Use the system's core")) + cores.map { RetroArch.coreDisplayName(it) ?: it }
        ChoiceDialog(tr("Core for this game"), options, onDismiss = { editCore = false }) { i ->
            editCore = false
            model.setCoreOverride(g.id, if (i == 0) "" else cores[i - 1])
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = tr("Delete saved progress?"),
            text = tr("Removes this profile's {0} save state(s) for {1}, including the auto-save. In-game battery saves are kept. This cannot be undone.", states.size, g.title),
            confirm = tr("Delete"),
            onDismiss = { confirmDelete = false },
        ) {
            confirmDelete = false
            model.deleteStates(states) { refresh++ }
        }
    }
}

@Composable
private fun Details(model: AppModel, g: GameEntity, s: SystemEntity, stats: GameStatsEntity?) {
    g.developer?.let { InfoLine(tr("Developer"), it) }
    g.publisher?.let { InfoLine(tr("Publisher"), it) }
    InfoLine(tr("Played"), when (val n = stats?.playCount ?: 0) { 0 -> tr("Never"); 1 -> tr("Once"); else -> trCount(n, "{0} time", "{0} times") })
    stats?.lastPlayed?.let { InfoLine(tr("Last played"), DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it))) }
    InfoLine(tr("File"), g.fileName)
    InfoLine(tr("Size"), formatSize(g.sizeBytes))
    val coreId = g.coreOverride.ifBlank { s.corePath.ifBlank { s.coreName } }
    if (coreId.isNotBlank()) {
        val install = model.retroArch()
        val installed = install?.coreFile(coreId)?.isFile == true
        val id = coreId.substringAfterLast('/').substringAfterLast('\\').removeSuffix(RetroArchInstall.CORE_SUFFIX)
        val name = RetroArch.coreDisplayName(id) ?: id
        InfoLine(tr("Core"), name, if (installed) RH.Text else RH.Gold)
        if (!installed) {
            Text(tr("The core isn't installed. In RetroArch: Online Updater → Core Downloader → {0}", name), style = MaterialTheme.typography.bodySmall, color = RH.Gold)
        }
    }
}

@Composable
private fun SaveStatesSection(states: List<SaveStateInfo>) {
    Spacer(Modifier.height(18.dp))
    SectionTitle(tr("Save states"))
    if (states.isEmpty()) {
        Text(
            tr("No saves yet for this profile. Progress is saved automatically whenever you return to RetroHub. To save mid-game: RetroArch's menu → Save States → Save State."),
            style = MaterialTheme.typography.bodyMedium, color = RH.TextDim,
        )
        return
    }
    val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    states.take(6).forEach { InfoLine(it.label, format.format(Date(it.modified))) }
    Spacer(Modifier.height(8.dp))
    Text(tr("Resume loads the auto save. Load other slots in RetroArch: menu → Save States → State Slot → Load State."), style = MaterialTheme.typography.bodySmall, color = RH.TextFaint)
}

@Composable
private fun Technical(model: AppModel, g: GameEntity, s: SystemEntity) {
    Spacer(Modifier.height(18.dp))
    SectionTitle(tr("Technical details"))
    InfoLine(tr("Path"), g.path.orEmpty(), mono = true)
    g.crc?.let { InfoLine("CRC32", it, mono = true) }
    g.dbName?.let { InfoLine(tr("Database name"), it) }
    when (val plan = model.planFor(g, s)) {
        is Launcher.Plan.Blocked -> Notice(plan.reason, color = RH.Gold)
        is Launcher.Plan.Ready -> {
            InfoLine(tr("Core file"), plan.core.path, mono = true)
            InfoLine(tr("Command"), plan.command.joinToString(" ") { if (' ' in it) "\"$it\"" else it }, mono = true)
        }
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes <= 0 -> tr("Unknown")
    bytes < 1024 * 1024 -> tr("{0} KB", String.format(Locale.US, "%.1f", bytes / 1024.0))
    bytes < 1024L * 1024 * 1024 -> tr("{0} MB", String.format(Locale.US, "%.1f", bytes / (1024.0 * 1024)))
    else -> tr("{0} GB", String.format(Locale.US, "%.2f", bytes / (1024.0 * 1024 * 1024)))
}
