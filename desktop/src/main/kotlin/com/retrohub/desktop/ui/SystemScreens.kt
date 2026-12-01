package com.retrohub.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.retrohub.desktop.platform.RetroArch
import com.retrohub.desktop.platform.slashPath
import com.retrohub.tv.data.CoreCatalog
import com.retrohub.tv.data.SystemEntity
import com.retrohub.tv.data.SystemPresets
import com.retrohub.tv.detect.Proposal
import com.retrohub.tv.i18n.tr
import com.retrohub.tv.i18n.trCount
import com.retrohub.tv.storage.StoragePaths
import com.retrohub.tv.ui.Screen
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
private fun CardRow(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FocusSurface(onClick, modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), container = Color.White.copy(alpha = 0.06f), focusedContainer = Color.White.copy(alpha = 0.15f), focusedScale = 1.01f) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) { content() }
    }
}

@Composable
fun SystemsScreen(model: AppModel) {
    val systemsOrNull by model.systems.collectAsState()
    val systems = systemsOrNull.orEmpty()
    val busy by model.busy.collectAsState()
    var choosePreset by remember { mutableStateOf(false) }
    val memory = rememberFocus(model, "systems", systems.firstOrNull()?.let { "s:${it.system.id}" } ?: "find", systemsOrNull != null)

    Page(
        model, tr("Systems"),
        subtitle = tr("Each system is a ROM folder, its file types and the RetroArch core that runs them"),
        actions = {
            RhButton(tr("Find my games"), { model.navigate(Screen.Discover) }, Modifier.remembered(memory, "find"), icon = Icons.Filled.Search, primary = true)
            RhButton(tr("Add system"), { choosePreset = true }, Modifier.remembered(memory, "add"), icon = Icons.Filled.Add)
            if (busy == null) RhButton(tr("Scan all"), { model.scan(null) }, icon = Icons.Filled.Refresh)
            else RhButton(tr("Stop"), { model.cancelWork() })
        },
    ) {
        if (systemsOrNull != null && systems.isEmpty()) {
            Notice(tr("No systems yet. Press \"Add system\" and start from a preset (it fills in the name, file types and metadata database)."))
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(systems, key = { it.system.id }) { row ->
                val s = row.system
                CardRow({ model.navigate(Screen.EditSystem(s.id)) }, Modifier.remembered(memory, "s:${s.id}")) {
                    Row {
                        Text(s.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(gamesLabel(row.gameCount), style = MaterialTheme.typography.bodyMedium, color = RH.TextDim)
                    }
                    Text(s.romFolder.ifBlank { tr("No ROM folder") }, style = MaterialTheme.typography.bodySmall, color = RH.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row {
                        Text(
                            tr("Core: {0}", s.corePath.ifBlank { s.coreName }.ifBlank { tr("not set") }) +
                                "   ·   " + (if (s.extensions.isBlank()) tr("no extensions") else "." + s.extensions.replace(",", " .")),
                            style = MaterialTheme.typography.bodySmall, color = RH.TextFaint, maxLines = 1, modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (s.lastScan == 0L) tr("Never scanned") else tr("Scanned {0}", DateFormat.getDateInstance(DateFormat.SHORT).format(Date(s.lastScan))),
                            style = MaterialTheme.typography.bodySmall, color = RH.TextFaint,
                        )
                    }
                }
            }
        }
    }
    if (choosePreset) {
        ChoiceDialog(tr("Start from"), SystemPresets.all.map { it.name }, { choosePreset = false }) { i ->
            choosePreset = false
            model.navigate(Screen.EditSystem(null, i))
        }
    }
}

private enum class Field { NAME, EXT, BIOS_FILES }

@Composable
fun EditSystemScreen(model: AppModel, screen: Screen.EditSystem) {
    var draft by remember { mutableStateOf<SystemEntity?>(null) }
    LaunchedEffect(screen.key) {
        if (draft != null) return@LaunchedEffect
        val preset = SystemPresets.all[screen.presetIndex]
        draft = screen.systemId?.let { model.loadSystem(it) } ?: SystemEntity(
            name = if (screen.presetIndex == 0) "" else preset.name,
            extensions = preset.extensions,
            metadataDb = preset.metadataDb,
            coreName = RetroArch.chooseCore(preset.metadataDb, null, model.installedCores()).orEmpty(),
        )
    }
    val d = draft ?: return

    var editing by remember { mutableStateOf<Field?>(null) }
    var pickFolder by remember { mutableStateOf<String?>(null) }
    var chooseCore by remember { mutableStateOf(false) }
    var chooseDb by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val memory = rememberFocus(model, screen.key, "name")
    val install = model.retroArch()
    val core = install?.coreFile(d.corePath.ifBlank { d.coreName })

    Page(
        model, if (d.id == 0L) tr("New system") else tr("Edit {0}", d.name),
        subtitle = tr("Set the folder, file types and core for this system."),
        scroll = true,
        actions = {
            RhButton(tr("Save & scan"), { model.saveSystem(d, scanAfter = true) }, primary = true)
            RhButton(tr("Save"), { model.saveSystem(d, scanAfter = false) })
            if (d.id != 0L) RhButton(tr("Delete"), { confirmDelete = true })
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FieldRow(tr("Name"), d.name, { editing = Field.NAME }, Modifier.remembered(memory, "name"))

            SectionTitle(tr("ROMs"))
            FieldRow(tr("ROM folder"), d.romFolder, { pickFolder = "roms" }, Modifier.remembered(memory, "folder"))
            FieldRow(tr("File extensions"), d.extensions, { editing = Field.EXT }, Modifier.remembered(memory, "ext"), hint = tr("Comma separated, without dots."))
            ToggleRow(tr("Scan sub-folders"), d.recursive, { draft = d.copy(recursive = !d.recursive) }, hint = tr("Up to 6 levels deep"))

            SectionTitle(tr("RetroArch core"))
            FieldRow(
                tr("Core"),
                d.coreName.takeIf { it.isNotBlank() }?.let { id -> RetroArch.coreDisplayName(id)?.let { "$it  ·  $id" } ?: id }.orEmpty(),
                { chooseCore = true },
                Modifier.remembered(memory, "core"),
            )
            InfoLine(
                tr("Core file"),
                if (core?.isFile == true) core.slashPath() else tr("Not installed. In RetroArch: Online Updater → Core Downloader."),
                if (core?.isFile == true) RH.Ok else RH.Gold,
            )

            SectionTitle("BIOS")
            FieldRow(tr("BIOS folder"), d.biosFolder, { pickFolder = "bios" }, hint = tr("Leave empty to use RetroArch's system folder."))
            FieldRow(tr("Required BIOS files"), d.biosFiles, { editing = Field.BIOS_FILES }, hint = tr("Comma separated file names to verify, e.g. as listed in the core's documentation."))
            val biosDir = d.biosFolder.takeIf { it.isNotBlank() }?.let { File(it) } ?: install?.systemDir
            d.biosFiles.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach { name ->
                val ok = biosDir?.let { File(it, name).isFile } == true
                InfoLine(name, if (ok) tr("✓ found") else tr("✗ missing"), if (ok) RH.Ok else RH.Gold)
            }

            SectionTitle(tr("Game info & artwork"))
            FieldRow(tr("Metadata database (libretro)"), d.metadataDb, { chooseDb = true }, hint = tr("Covers, screenshots and game details are downloaded from this libretro database."))
            FieldRow(tr("Artwork folder (optional)"), d.artworkFolder, { pickFolder = "art" }, hint = tr("Images named like the ROM: <rom name>.png / .jpg / .webp"))
            if (d.artworkFolder.isNotBlank()) RhButton(tr("Clear artwork folder"), { draft = d.copy(artworkFolder = "") })
        }
    }

    editing?.let { field ->
        val (title, value) = when (field) {
            Field.NAME -> tr("Name") to d.name
            Field.EXT -> tr("File extensions") to d.extensions
            Field.BIOS_FILES -> tr("Required BIOS files") to d.biosFiles
        }
        TextDialog(title, value, null, { editing = null }) { v ->
            draft = when (field) {
                Field.NAME -> d.copy(name = v)
                Field.EXT -> d.copy(extensions = StoragePaths.parseExtensions(v).joinToString(","))
                Field.BIOS_FILES -> d.copy(biosFiles = v)
            }
            editing = null
        }
    }
    pickFolder?.let { which ->
        val initial = when (which) { "roms" -> d.romFolder; "bios" -> d.biosFolder; else -> d.artworkFolder }
        FolderDialog(tr("Choose a folder"), initial, { pickFolder = null }) { dir ->
            val path = dir.slashPath()
            draft = when (which) {
                "roms" -> d.copy(romFolder = path)
                "bios" -> d.copy(biosFolder = path)
                else -> d.copy(artworkFolder = path)
            }
            pickFolder = null
        }
    }
    if (chooseCore) {
        // Installed cores first (compatible ones on top), then compatible cores still to be installed.
        val installed = model.installedCores()
        val compatible = CoreCatalog.optionsFor(d.metadataDb).map { RetroArch.windowsCoreId(it.id) }
        val ids = compatible.filter { it in installed } + installed.filter { it !in compatible } + compatible.filter { it !in installed }
        val labels = ids.map { (RetroArch.coreDisplayName(it) ?: it) + if (it !in installed) "  " + tr("(not installed)") else "" }
        ChoiceDialog(tr("Core for {0}", d.name.ifBlank { tr("this system") }), labels, { chooseCore = false }) { i ->
            draft = d.copy(coreName = ids[i], corePath = "")
            chooseCore = false
        }
    }
    if (chooseDb) {
        val options = listOf(tr("None (no metadata)")) + SystemPresets.metadataDatabases
        ChoiceDialog(tr("Metadata database"), options, { chooseDb = false }) { i ->
            draft = d.copy(metadataDb = if (i == 0) "" else options[i])
            chooseDb = false
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            tr("Delete {0}?", d.name),
            tr("Removes the system and its game list from RetroHub (favourites and play history for it too). ROM files are not touched."),
            tr("Delete"),
            { confirmDelete = false },
        ) {
            confirmDelete = false
            model.deleteSystem(d)
        }
    }
}

@Composable
fun DiscoverScreen(model: AppModel) {
    val state by model.discovery.collectAsState()
    val settings by model.settings.collectAsState()
    var addFolder by remember { mutableStateOf(false) }
    var skipped by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(Unit) { if (model.discovery.value == null) model.startDiscovery() }
    val proposals = state?.proposals.orEmpty()
    fun isChosen(p: Proposal) = !p.alreadyAdded && p.key !in skipped
    val chosen = proposals.filter { isChosen(it) }
    val memory = rememberFocus(model, "discover", if (chosen.isNotEmpty()) "add" else "folder", state?.done == true)
    val folders = remember(settings.scanFolders, settings.retroArchDir, state?.done) { model.searchFolders() }

    Page(
        model, tr("Find my games"),
        subtitle = tr("Uses RetroArch's playlists, then searches your game folders"),
        actions = {
            if (chosen.isNotEmpty()) RhButton(trCount(chosen.size, "Add {0} system", "Add {0} systems"), { model.addProposals(chosen) }, Modifier.remembered(memory, "add"), primary = true)
            RhButton(tr("Add folder to search"), { addFolder = true }, Modifier.remembered(memory, "folder"), icon = Icons.Filled.Add)
            if (state?.running == true) RhButton(tr("Stop"), { model.cancelDiscovery() })
            else RhButton(tr("Search again"), { model.startDiscovery() }, icon = Icons.Filled.Search)
        },
    ) {
        Text(
            if (folders.isEmpty()) tr("No game folders yet. Add the folder where you keep your games.")
            else tr("Searching in: {0}", folders.joinToString("   ·   ") { it.slashPath() }),
            style = MaterialTheme.typography.bodySmall, color = RH.TextDim,
        )
        Spacer(Modifier.height(12.dp))
        val st = state
        when {
            st == null -> Unit
            st.running -> Notice(st.progress ?: tr("Searching…"))
            proposals.isEmpty() -> Notice(tr("No games found. Add the folder where you keep your games, or scan them in RetroArch (Import Content), then search again."))
            else -> Text(
                trCount(proposals.size, "Found {0} system", "Found {0} systems") + ". " + tr("Choose what to add, then press Add."),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(proposals, key = { it.key }) { p ->
                CardRow({ if (!p.alreadyAdded) skipped = if (p.key in skipped) skipped - p.key else skipped + p.key }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isChosen(p)) "☑" else "☐", style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name + "  ·  " + gamesLabel(p.gameCount), style = MaterialTheme.typography.titleMedium)
                            Text(p.romFolder, style = MaterialTheme.typography.bodySmall, color = RH.TextDim, maxLines = 1)
                            val installed = model.installedCores()
                            Text(
                                when {
                                    p.coreName.isBlank() -> tr("Core: no recommendation for this system — choose one later")
                                    p.coreName !in installed -> tr("Core: {0} · not installed yet", p.coreName)
                                    p.coreFromRetroArch -> tr("Core: {0} · the one RetroArch already uses", p.coreName)
                                    else -> tr("Core: {0} · chosen automatically", p.coreName)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (p.coreName.isNotBlank() && p.coreName !in installed) RH.Gold else RH.TextFaint,
                            )
                        }
                        if (p.fromRetroArch) { Chip(tr("From RetroArch")); Spacer(Modifier.width(6.dp)) }
                        if (p.alreadyAdded) Chip(tr("Already added"))
                    }
                }
            }
        }
    }
    if (addFolder) {
        FolderDialog(tr("Add folder to search"), "", { addFolder = false }) {
            addFolder = false
            model.addScanFolder(it)
        }
    }
}
