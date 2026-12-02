package com.retrohub.desktop.data

import com.retrohub.tv.saves.ProfileConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Properties

data class DesktopSettings(
    /** Folder holding retroarch.exe. Blank until detected or chosen. */
    val retroArchDir: String = "",
    /** Extra folders "Find my games" searches. */
    val scanFolders: List<String> = emptyList(),
    val currentProfileId: Long = AppDatabase.DEFAULT_PROFILE_ID,
    val askProfileOnStart: Boolean = true,
    val profileSaves: Boolean = true,
    val metadataAuto: Boolean = true,
    val metadataSnaps: Boolean = true,
    val exitCombo: Int = ProfileConfig.EXIT_HOLD_START,
    val language: String = "",
    /** RetroHub itself runs fullscreen (F11 toggles). */
    val fullscreen: Boolean = true,
    val fullscreenGames: Boolean = true,
    /** Last address joined for online play. */
    val netplayAddress: String = "",
    /** Add newly found systems when RetroHub starts. */
    val autoAddSystems: Boolean = true,
    /** Systems (database names) added or removed before; they are never added automatically again. */
    val knownSystems: Set<String> = emptySet(),
)

/** Settings kept in a small properties file next to the library. */
class SettingsStore(private val file: File) {
    private val state = MutableStateFlow(read())
    val settings: StateFlow<DesktopSettings> = state.asStateFlow()
    val current: DesktopSettings get() = state.value

    private fun read(): DesktopSettings {
        val p = Properties()
        runCatching { if (file.isFile) file.reader(Charsets.UTF_8).use { p.load(it) } }
        val d = DesktopSettings()
        fun bool(key: String, default: Boolean) = p.getProperty(key)?.toBooleanStrictOrNull() ?: default
        return DesktopSettings(
            retroArchDir = p.getProperty("retroArchDir", ""),
            scanFolders = p.getProperty("scanFolders", "").split('|').filter { it.isNotBlank() },
            currentProfileId = p.getProperty("profile")?.toLongOrNull() ?: d.currentProfileId,
            askProfileOnStart = bool("askProfile", d.askProfileOnStart),
            profileSaves = bool("profileSaves", d.profileSaves),
            metadataAuto = bool("metaAuto", d.metadataAuto),
            metadataSnaps = bool("metaSnaps", d.metadataSnaps),
            exitCombo = p.getProperty("exitCombo")?.toIntOrNull() ?: d.exitCombo,
            language = p.getProperty("lang", ""),
            fullscreen = bool("fullscreen", d.fullscreen),
            fullscreenGames = bool("fullscreenGames", d.fullscreenGames),
            netplayAddress = p.getProperty("netplayAddress", ""),
            autoAddSystems = bool("autoAdd", d.autoAddSystems),
            knownSystems = p.getProperty("knownSystems", "").split('|').filter { it.isNotBlank() }.toSet(),
        )
    }

    @Synchronized
    fun update(transform: (DesktopSettings) -> DesktopSettings) {
        val s = transform(state.value)
        val p = Properties()
        p["retroArchDir"] = s.retroArchDir
        p["scanFolders"] = s.scanFolders.joinToString("|")
        p["profile"] = s.currentProfileId.toString()
        p["askProfile"] = s.askProfileOnStart.toString()
        p["profileSaves"] = s.profileSaves.toString()
        p["metaAuto"] = s.metadataAuto.toString()
        p["metaSnaps"] = s.metadataSnaps.toString()
        p["exitCombo"] = s.exitCombo.toString()
        p["lang"] = s.language
        p["fullscreen"] = s.fullscreen.toString()
        p["fullscreenGames"] = s.fullscreenGames.toString()
        p["netplayAddress"] = s.netplayAddress
        p["autoAdd"] = s.autoAddSystems.toString()
        p["knownSystems"] = s.knownSystems.joinToString("|")
        runCatching {
            file.parentFile?.mkdirs()
            file.writer(Charsets.UTF_8).use { p.store(it, "RetroHub TV") }
        }
        state.value = s
    }
}
