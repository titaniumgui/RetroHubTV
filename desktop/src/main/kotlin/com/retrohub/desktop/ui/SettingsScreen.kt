package com.retrohub.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.retrohub.desktop.platform.AppPaths
import com.retrohub.desktop.platform.slashPath
import com.retrohub.tv.i18n.AppLanguage
import com.retrohub.tv.i18n.tr
import com.retrohub.tv.saves.ProfileConfig
import com.retrohub.tv.ui.Screen
import java.awt.Desktop
import java.util.Locale

const val APP_VERSION = "1.0.1"

private val Aurora = Modifier.background(
    Brush.linearGradient(
        0f to Color(0xFF2A0F5C), 0.5f to Color(0xFF0F1C4A), 1f to Color(0xFF0A2A33),
        start = Offset(0f, 0f), end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
    )
)

@Composable
fun SettingsScreen(model: AppModel) {
    val s by model.settings.collectAsState()
    val profile by model.currentProfile.collectAsState()
    var chooseRetroArch by remember { mutableStateOf(false) }
    var chooseExit by remember { mutableStateOf(false) }
    var confirmClearArt by remember { mutableStateOf(false) }
    var artBytes by remember { mutableStateOf(0L) }
    val busy by model.busy.collectAsState()
    LaunchedEffect(busy, confirmClearArt) { artBytes = model.artworkBytes() }
    val install = remember(s.retroArchDir) { model.retroArch() }
    val cores = remember(s.retroArchDir) { model.installedCores() }
    val memory = rememberFocus(model, "settings", "about")
    val quit = LocalQuit.current

    Page(model, tr("Settings"), subtitle = "RetroHub TV for Windows $APP_VERSION", scroll = true, background = Aurora) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            About(Modifier.remembered(memory, "about"))
            Spacer(Modifier.height(10.dp))

            SectionTitle(tr("Language"))
            RhButton((AppLanguage.fromCode(s.language) ?: AppLanguage.ENGLISH).nativeName, { model.navigate(Screen.Language()) }, Modifier.remembered(memory, "language"))
            Spacer(Modifier.height(10.dp))

            SectionTitle(tr("Profiles"))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RhButton(tr("Switch profile ({0})", profile?.name ?: "…"), { model.navigate(Screen.Profiles()) }, Modifier.remembered(memory, "switch"))
                RhButton(tr("Manage profiles"), { model.navigate(Screen.Profiles(manage = true)) })
            }
            ToggleRow(tr("Ask who's playing at start"), s.askProfileOnStart, { model.updateSettings { it.copy(askProfileOnStart = !it.askProfileOnStart) } }, hint = tr("Shown when there is more than one profile"))
            ToggleRow(tr("Add new systems automatically"), s.autoAddSystems, { model.updateSettings { it.copy(autoAddSystems = !it.autoAddSystems) } }, hint = tr("Checks for new game folders when RetroHub starts. Systems you remove stay removed."))
            ToggleRow(tr("Separate saves per profile + Resume"), s.profileSaves, { model.updateSettings { it.copy(profileSaves = !it.profileSaves) } }, hint = tr("Each profile gets its own save and state folders, and games resume where you left them. Turn this off to keep using RetroArch's own saves."))

            SectionTitle("RetroArch", Modifier.padding(top = 16.dp))
            if (install == null) Notice(tr("RetroArch wasn't found. Choose its folder in Settings."), color = RH.Danger)
            FieldRow(tr("RetroArch folder"), s.retroArchDir, { chooseRetroArch = true }, Modifier.remembered(memory, "retroarch"), hint = tr("The folder that contains retroarch.exe"))
            if (install != null) {
                InfoLine(tr("Installed cores"), if (cores.isEmpty()) tr("None. Install cores in RetroArch: Online Updater → Core Downloader.") else cores.joinToString(", "), if (cores.isEmpty()) RH.Gold else RH.Ok)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RhButton(tr("Detect RetroArch"), { model.detectRetroArch() }, icon = Icons.Filled.Refresh)
                RhButton(tr("Open RetroArch"), { model.openRetroArch() })
            }
            ToggleRow(tr("Start games fullscreen"), s.fullscreenGames, { model.updateSettings { it.copy(fullscreenGames = !it.fullscreenGames) } })
            FieldRow(tr("Return to RetroHub from a game"), ProfileConfig.exitLabel(s.exitCombo), { chooseExit = true }, hint = tr("Controller shortcut that closes the game. Esc on the keyboard also works."))

            SectionTitle(tr("Game info & artwork"), Modifier.padding(top = 16.dp))
            Notice(tr("Covers, screenshots and details (genre, developer, publisher, year, players) come from libretro-database and libretro-thumbnails. Games are matched by checksum, then by name. Needs an internet connection."))
            ToggleRow(tr("Download after every scan"), s.metadataAuto, { model.updateSettings { it.copy(metadataAuto = !it.metadataAuto) } })
            ToggleRow(tr("Include screenshots"), s.metadataSnaps, { model.updateSettings { it.copy(metadataSnaps = !it.metadataSnaps) } }, hint = tr("Used as backgrounds on the dashboard and game pages"))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RhButton(tr("Download game info now"), { model.fetchMetadata(false) }, primary = true)
                RhButton(tr("Retry unmatched games"), { model.fetchMetadata(true) })
                RhButton(tr("Remove downloaded artwork"), { confirmClearArt = true })
            }
            InfoLine(tr("Artwork stored"), tr("{0} MB", String.format(Locale.US, "%.1f", artBytes / (1024.0 * 1024))))

            SectionTitle(tr("Display"), Modifier.padding(top = 16.dp))
            ToggleRow(tr("Fullscreen"), s.fullscreen, { model.updateSettings { it.copy(fullscreen = !it.fullscreen) } }, hint = tr("F11 switches at any time"))

            SectionTitle(tr("Library"), Modifier.padding(top = 16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RhButton(tr("Find my games"), { model.navigate(Screen.Discover) }, primary = true)
                RhButton(tr("Manage systems"), { model.navigate(Screen.Systems) })
                RhButton(tr("Clear recently played"), { model.clearRecent() })
            }
            InfoLine(tr("Data folder"), AppPaths.home.slashPath(), mono = true)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RhButton(tr("Open data folder"), { runCatching { Desktop.getDesktop().open(AppPaths.home) } })
                RhButton(tr("Quit RetroHub"), quit)
            }
        }
    }

    if (chooseRetroArch) {
        FolderDialog(tr("RetroArch folder"), s.retroArchDir, { chooseRetroArch = false }) {
            chooseRetroArch = false
            model.chooseRetroArchDir(it)
        }
    }
    if (chooseExit) {
        ChoiceDialog(tr("Return to RetroHub"), ProfileConfig.EXIT_CHOICES.map { tr(it.second) }, { chooseExit = false }) { i ->
            chooseExit = false
            model.updateSettings { it.copy(exitCombo = ProfileConfig.EXIT_CHOICES[i].first) }
        }
    }
    if (confirmClearArt) {
        ConfirmDialog(
            tr("Remove downloaded artwork?"),
            tr("Deletes covers and screenshots RetroHub downloaded (artwork from your own artwork folders is kept). Game info can be downloaded again."),
            tr("Remove"),
            { confirmClearArt = false },
        ) {
            confirmClearArt = false
            model.clearArtwork()
        }
    }
}

@Composable
private fun About(modifier: Modifier) {
    FocusSurface({}, modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), container = Color.White.copy(alpha = 0.08f), focusedContainer = Color.White.copy(alpha = 0.14f), focusedScale = 1.01f) {
        Row(Modifier.padding(28.dp), verticalAlignment = Alignment.CenterVertically) {
            ControllerMark(Modifier.size(90.dp, 60.dp))
            Spacer(Modifier.width(32.dp))
            Column {
                Text(tr("ABOUT"), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.6f))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row {
                        Text("RetroHub", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
                        Text(" TV", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Light))
                    }
                }
                Text(tr("Version {0}", APP_VERSION), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.6f))
                Spacer(Modifier.height(6.dp))
                Text(tr("Co-developed with Claude"), style = MaterialTheme.typography.titleMedium)
                Text("Hassan Khallaf", style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.75f))
            }
        }
    }
}
