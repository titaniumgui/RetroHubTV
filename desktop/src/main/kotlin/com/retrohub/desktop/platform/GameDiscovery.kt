package com.retrohub.desktop.platform

import com.retrohub.tv.data.SystemEntity
import com.retrohub.tv.detect.Discovery
import com.retrohub.tv.detect.Playlists
import com.retrohub.tv.detect.Proposal
import com.retrohub.tv.i18n.tr
import com.retrohub.tv.storage.StoragePaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

/**
 * Finds games from RetroArch's playlists and from game folders. Unlike a TV, a PC has too many
 * files to search whole drives, so it looks in the usual ROM folders plus any the user adds.
 */
object GameDiscovery {
    data class Result(val proposals: List<Proposal>, val playlistsFound: Int)

    private fun defaultFolders(install: RetroArchInstall?): List<File> {
        val home = System.getProperty("user.home")
        val out = ArrayList<File>()
        install?.let { out += File(it.dir, "roms"); out += File(it.dir, "downloads") }
        listOf("ROMs", "Documents/ROMs", "Games/ROMs", "Emulation/roms").forEach { out += File(home, it) }
        // Folders named after a console ("NES", "PS1Games") in places people commonly drop them.
        val parents = listOf("Downloads", "Documents", "Desktop").map { File(home, it) } +
            listOfNotNull(install?.dir, install?.systemDir)
        parents.forEach { parent -> parent.listFiles()?.filter { it.isDirectory && isConsoleFolder(it.name) }?.let { out += it } }
        File.listRoots().orEmpty().forEach { root ->
            listOf("ROMs", "Games/ROMs", "Emulation/roms").forEach { out += File(root, it) }
        }
        return out
    }

    fun isConsoleFolder(name: String): Boolean = Discovery.presetFromFolders("$name/game") != null

    fun searchFolders(install: RetroArchInstall?, extra: List<String>): List<File> =
        (extra.map { File(it) } + defaultFolders(install)).filter { it.isDirectory }.distinctBy { it.slashPath().lowercase() }

    suspend fun run(
        install: RetroArchInstall?,
        folders: List<File>,
        existing: List<SystemEntity>,
        onProgress: (String) -> Unit,
    ): Result = withContext(Dispatchers.IO) {
        val existingFolders = existing.mapNotNull { it.romFolder.replace('\\', '/').trimEnd('/').ifEmpty { null } }.toSet()
        val installed = install?.installedCores().orEmpty()

        onProgress(tr("Reading RetroArch playlists…"))
        val playlists = readPlaylists(install)

        onProgress(tr("Looking for games on storage…"))
        val scanned = scanFolders(folders, onProgress)

        fun proposal(key: String, db: String, files: List<String>, fromRetroArch: Boolean): Proposal {
            val playlistCore = playlists.cores[db]?.maxByOrNull { it.value }?.key
            val base = Discovery.propose(
                key = key,
                preset = Discovery.presetForDb(db),
                db = db,
                files = files,
                coreName = playlistCore,
                storageRoot = files.first().substringBefore('/'),
                fromRetroArch = fromRetroArch,
                existingFolders = existingFolders,
            )
            // A system is one folder: count only what will actually be added.
            val folder = base.romFolder.trimEnd('/') + "/"
            return base.copy(
                gameCount = files.count { it.startsWith(folder) },
                coreName = RetroArch.chooseCore(base.metadataDb, playlistCore, installed).orEmpty(),
                coreFromRetroArch = playlistCore != null && playlistCore in installed,
            )
        }

        val fromLists = playlists.files.map { (db, files) -> proposal("ra:$db", db, files.toList(), true) }
        val fromScan = scanned.map { (db, files) -> proposal("scan:$db", db, files, false) }
        Result(Discovery.merge(fromLists, fromScan), playlists.count)
    }

    data class PlaylistData(val files: Map<String, Set<String>>, val cores: Map<String, Map<String, Int>>, val count: Int)

    suspend fun readPlaylists(install: RetroArchInstall?): PlaylistData {
        val files = LinkedHashMap<String, MutableSet<String>>()
        val cores = HashMap<String, MutableMap<String, Int>>()
        var count = 0
        if (install == null) return PlaylistData(files, cores, count)
        val lists = install.playlistsDir.listFiles { f -> f.isFile && f.name.endsWith(".lpl") }.orEmpty()
        for (lpl in lists) {
            coroutineContext.ensureActive()
            if (lpl.length() > 32L * 1024 * 1024) continue
            val items = runCatching { Playlists.parse(lpl.readText()) }.getOrDefault(emptyList())
            if (items.isEmpty()) continue
            count++
            val listDb = if (Playlists.isSpecial(lpl.name)) null else Playlists.dbName(lpl.name)
            for (item in items) {
                val file = RetroArch.resolve(fileOnDisk(item.path), install.dir) ?: continue
                if (!file.isFile) continue
                // A playlist made by scanning a mixed folder ("system.lpl") isn't one console: sort by file.
                val named = item.dbName?.let { Playlists.dbName(it) } ?: listDb
                val db = named?.takeIf { Discovery.presetForDb(it) != null || " - " in it }
                    ?: Discovery.classify(file.slashPath())?.metadataDb ?: continue
                Discovery.coreNameFromPath(item.corePath?.replace('\\', '/'))?.let { core ->
                    val m = cores.getOrPut(db) { HashMap() }
                    m[core] = (m[core] ?: 0) + 1
                }
                files.getOrPut(db) { linkedSetOf() }.add(file.slashPath())
            }
        }
        return PlaylistData(files, cores, count)
    }

    /** "game.zip#game.nes" is an archive member; a '#' elsewhere is part of the file name. */
    fun fileOnDisk(path: String): String {
        val match = Regex("(?i)\\.(zip|7z|apk)#").find(path) ?: return path
        return path.substring(0, match.range.last)
    }

    private suspend fun scanFolders(roots: List<File>, onProgress: (String) -> Unit): Map<String, List<String>> {
        val byDb = LinkedHashMap<String, MutableList<String>>()
        val seen = HashSet<String>()
        var visited = 0
        var lastReport = 0
        val stack = ArrayDeque<Pair<File, Int>>()
        roots.forEach { stack.add(it to 0) }
        while (stack.isNotEmpty() && visited < MAX_ENTRIES) {
            coroutineContext.ensureActive()
            val (dir, depth) = stack.removeLast()
            if (!seen.add(dir.slashPath().lowercase())) continue
            val children = dir.listFiles() ?: continue
            val found = ArrayList<Pair<File, String>>()
            for (f in children) {
                visited++
                if (f.name.startsWith('.') || f.isHidden) continue
                if (f.isDirectory) {
                    if (depth < MAX_DEPTH && f.name.lowercase() !in SKIP) stack.add(f to depth + 1)
                } else {
                    val preset = Discovery.classify(f.slashPath()) ?: continue
                    // ".md" is also every README on a PC, so it only counts inside a console's folder.
                    if (f.extension.lowercase() == "md" && Discovery.presetFromFolders(f.slashPath()) == null) continue
                    found.add(f to preset.metadataDb)
                }
            }
            val visible = StoragePaths.visibleGameFiles(found.map { it.first.name }) { RomScanner.readM3u(File(dir, it)) }.toHashSet()
            for ((f, db) in found) if (f.name in visible) byDb.getOrPut(db) { ArrayList() }.add(f.slashPath())
            if (visited - lastReport >= 2000) {
                lastReport = visited
                onProgress(tr("Looking for games… {0} found", byDb.values.sumOf { it.size }))
            }
        }
        return byDb
    }

    private const val MAX_DEPTH = 6
    private const val MAX_ENTRIES = 200_000
    private val SKIP = setOf(
        "assets", "autoconfig", "cheats", "config", "cores", "database", "info", "logs", "overlays", "saves",
        "screenshots", "shaders", "states", "system", "temp", "thumbnails", "filters", "\$recycle.bin",
    )
}
