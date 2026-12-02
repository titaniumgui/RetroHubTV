package com.retrohub.desktop.platform

import com.retrohub.desktop.data.DesktopSettings
import com.retrohub.tv.data.CoreCatalog
import com.retrohub.tv.i18n.tr
import com.retrohub.tv.saves.Netplay
import com.retrohub.tv.saves.ProfileConfig
import java.io.File

/** A RetroArch installation on this PC. */
data class RetroArchInstall(
    val dir: File,
    val config: File?,
    val coresDir: File,
    val playlistsDir: File,
    val systemDir: File,
) {
    val exe: File get() = File(dir, "retroarch.exe")

    /** Core ids installed, e.g. "snes9x" for cores\snes9x_libretro.dll. */
    fun installedCores(): List<String> = coresDir.listFiles()
        ?.filter { it.isFile && it.name.endsWith(CORE_SUFFIX) }
        ?.map { it.name.removeSuffix(CORE_SUFFIX) }
        ?.sorted().orEmpty()

    /** A core id, file name or full path to the DLL RetroArch should load. */
    fun coreFile(nameOrPath: String): File? {
        val v = nameOrPath.trim()
        if (v.isEmpty()) return null
        if (v.contains('/') || v.contains('\\')) return File(v)
        val id = v.removeSuffix(".dll").removeSuffix("_libretro")
        return File(coresDir, RetroArch.windowsCoreId(id) + CORE_SUFFIX)
    }

    companion object {
        const val CORE_SUFFIX = "_libretro.dll"
    }
}

object RetroArch {
    /** The catalog uses Android core ids; the Windows builds drop the GLES suffix. */
    fun windowsCoreId(id: String): String = id.removeSuffix("_gles3").removeSuffix("_gles2")

    /** Core name as shown in RetroArch's Core Downloader, when known. */
    fun coreDisplayName(id: String): String? =
        CoreCatalog.displayName(id) ?: CoreCatalog.displayName(id + "_gles3")

    /**
     * The core to use for a system: the one RetroArch's playlists already use if installed, else the
     * first compatible core that is installed, else the recommendation (the user is told to install it).
     */
    fun chooseCore(metadataDb: String, playlistCore: String?, installed: Collection<String>): String? {
        playlistCore?.takeIf { it.isNotBlank() && it in installed }?.let { return it }
        val options = CoreCatalog.optionsFor(metadataDb).map { windowsCoreId(it.id) }
        return options.firstOrNull { it in installed }
            ?: playlistCore?.takeIf { it.isNotBlank() }
            ?: options.firstOrNull()
    }

    private fun candidateDirs(): List<File> {
        val home = System.getProperty("user.home")
        val out = ArrayList<File>()
        for (root in File.listRoots().orEmpty()) {
            listOf("RetroArch-Win64", "RetroArch", "RetroArch-Win32", "Emulators/RetroArch", "Games/RetroArch", "SteamLibrary/steamapps/common/RetroArch")
                .forEach { out += File(root, it) }
        }
        System.getenv("APPDATA")?.let { out += File(it, "RetroArch") }
        listOf("ProgramFiles", "ProgramFiles(x86)").mapNotNull { System.getenv(it) }.forEach {
            out += File(it, "RetroArch")
            out += File(it, "RetroArch-Win64")
            out += File(it, "Steam/steamapps/common/RetroArch")
        }
        out += File(home, "RetroArch")
        out += File(home, "RetroArch-Win64")
        out += File(home, "scoop/apps/retroarch/current")
        return out
    }

    fun detect(): File? = candidateDirs().firstOrNull { File(it, "retroarch.exe").isFile }

    /** Reads an installation from its folder, or null when there is no retroarch.exe there. */
    fun open(dir: String): RetroArchInstall? {
        if (dir.isBlank()) return null
        val root = File(dir)
        if (!File(root, "retroarch.exe").isFile) return null
        val config = File(root, "retroarch.cfg").takeIf { it.isFile }
            ?: System.getenv("APPDATA")?.let { File(it, "RetroArch/retroarch.cfg") }?.takeIf { it.isFile }
        val values = config?.let { parseConfig(it) }.orEmpty()
        fun folder(key: String, fallback: String): File = resolve(values[key], root) ?: File(root, fallback)
        return RetroArchInstall(
            dir = root,
            config = config,
            coresDir = folder("libretro_directory", "cores"),
            playlistsDir = folder("playlist_directory", "playlists"),
            systemDir = folder("system_directory", "system"),
        )
    }

    fun parseConfig(file: File): Map<String, String> = runCatching {
        file.useLines { lines ->
            lines.mapNotNull { line ->
                val eq = line.indexOf('=')
                if (eq <= 0 || line.trimStart().startsWith("#")) null
                else line.substring(0, eq).trim() to line.substring(eq + 1).trim().trim('"')
            }.toMap()
        }
    }.getOrDefault(emptyMap())

    /** RetroArch writes paths inside its own folder as ":\cores". */
    fun resolve(value: String?, root: File): File? {
        val v = value?.trim().orEmpty()
        if (v.isEmpty() || v == "default") return null
        if (v.startsWith(":\\") || v.startsWith(":/")) return File(root, v.substring(2))
        if (v.startsWith("~")) return File(System.getProperty("user.home"), v.removePrefix("~").trimStart('\\', '/'))
        return File(v)
    }
}

/** Builds the launch command and the settings RetroHub adds for one launch. */
object Launcher {
    sealed interface Plan {
        data class Ready(val command: List<String>, val core: File) : Plan
        data class Blocked(val reason: String) : Plan
    }

    fun plan(
        install: RetroArchInstall?,
        romPath: String?,
        gameCore: String,
        systemCorePath: String,
        systemCoreName: String,
        appendConfig: File,
        fullscreen: Boolean,
        netplay: Netplay? = null,
        nickname: String = "",
    ): Plan {
        if (install == null) return Plan.Blocked(tr("RetroArch wasn't found. Choose its folder in Settings."))
        val rom = romPath?.takeIf { it.isNotBlank() }?.let { File(it) }
            ?: return Plan.Blocked(tr("This game has no file path."))
        if (!rom.isFile) return Plan.Blocked(tr("The game file is missing: {0}", rom.path))
        // Per-game override > system core path > system core name.
        val core = install.coreFile(gameCore)
            ?: systemCorePath.trim().takeIf { it.isNotEmpty() }?.let { File(it) }
            ?: install.coreFile(systemCoreName)
            ?: return Plan.Blocked(tr("No core configured. Set a core name or core path for this system (or this game)."))
        if (!core.isFile) {
            val id = core.name.removeSuffix(RetroArchInstall.CORE_SUFFIX)
            return Plan.Blocked(
                tr("The core isn't installed. In RetroArch: Online Updater → Core Downloader → {0}", RetroArch.coreDisplayName(id) ?: id)
            )
        }
        val command = buildList {
            add(install.exe.absolutePath)
            install.config?.let { add("--config"); add(it.absolutePath) }
            add("-L"); add(core.absolutePath)
            add("--appendconfig"); add(appendConfig.absolutePath)
            add("--verbose"); add("--log-file"); add(AppPaths.retroArchLog.absolutePath)
            if (fullscreen) add("--fullscreen")
            when (netplay) {
                is Netplay.Host -> add("--host")
                is Netplay.Join -> { add("--connect"); add(netplay.address) }
                Netplay.Browse, null -> Unit
            }
            val nick = nickname.filter { it.isLetterOrDigit() || it in " _-." }.trim().trimStart('-')
            if (netplay != null && nick.isNotEmpty()) { add("--nick"); add(nick) }
            add(rom.absolutePath)
        }
        return Plan.Ready(command, core)
    }

    /**
     * Settings layered over the user's retroarch.cfg for this launch only.
     * config_save_on_exit is off so RetroArch never writes them into the user's own config.
     */
    fun appendConfigText(savesDir: File?, statesDir: File?, autoLoad: Boolean, exitCombo: Int): String =
        ProfileConfig.build(savesDir?.absolutePath, statesDir?.absolutePath, autoLoad, null, exitCombo) +
            buildString {
                appendLine("config_save_on_exit = \"false\"")
                // One press of Esc (or one hold of the pad shortcut) returns to RetroHub, as the app promises.
                appendLine("input_exit_emulator = \"escape\"")
                appendLine("quit_press_twice = \"false\"")
                if (savesDir != null) {
                    appendLine("savefiles_in_content_dir = \"false\"")
                    appendLine("savestates_in_content_dir = \"false\"")
                }
            }

    fun writeAppendConfig(settings: DesktopSettings, autoLoad: Boolean, netplay: Netplay? = null): File {
        val perProfile = settings.profileSaves
        val dir = AppPaths.profileDir(settings.currentProfileId).apply { mkdirs() }
        val saves = if (perProfile) AppPaths.savesDir(settings.currentProfileId).apply { mkdirs() } else null
        val states = if (perProfile) AppPaths.statesDir(settings.currentProfileId).apply { mkdirs() } else null
        val text = appendConfigText(saves, states, autoLoad && netplay == null, settings.exitCombo)
        return File(dir, "launch.cfg").apply { writeText(if (netplay == null) text else Netplay.adjustConfig(text, netplay)) }
    }

    /** One line telling the player how to get back from a game. */
    fun exitHint(exitCombo: Int): String {
        val label = ProfileConfig.EXIT_CHOICES.firstOrNull { it.first == exitCombo }?.second
        return if (exitCombo == ProfileConfig.EXIT_OFF || label == null) tr("press Esc, or choose Close Content in RetroArch's menu")
        else tr("{0} on your controller, or press Esc on the keyboard", tr(label.substringBefore(" (")))
    }
}
