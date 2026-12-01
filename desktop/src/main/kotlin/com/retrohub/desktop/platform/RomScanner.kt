package com.retrohub.desktop.platform

import com.retrohub.desktop.data.AppDatabase
import com.retrohub.tv.data.GameEntity
import com.retrohub.tv.data.SystemEntity
import com.retrohub.tv.i18n.tr
import com.retrohub.tv.storage.StoragePaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

data class ScanResult(val systemName: String, val found: Int, val removed: Int, val error: String? = null)

/** Same rules as the Android scanner: batched inserts, history kept, never wipe on an empty result. */
class RomScanner(private val db: AppDatabase) {

    suspend fun scan(system: SystemEntity, onProgress: (Int) -> Unit): ScanResult = withContext(Dispatchers.IO) {
        val extensions = StoragePaths.parseExtensions(system.extensions)
        if (system.romFolder.isBlank()) return@withContext ScanResult(system.name, 0, 0, tr("No ROM folder set"))
        if (extensions.isEmpty()) return@withContext ScanResult(system.name, 0, 0, tr("No file extensions set"))
        val root = File(system.romFolder.trim())
        if (!root.isDirectory) {
            return@withContext ScanResult(system.name, 0, 0, tr("Folder not found or not readable: {0}", root.path))
        }

        val stamp = System.currentTimeMillis()
        val art = loadArtwork(system.artworkFolder)
        val batch = ArrayList<File>(BATCH)
        var total = 0

        suspend fun flush() {
            if (batch.isEmpty()) return
            val rows = batch.map { f ->
                val location = f.slashPath()
                GameEntity(
                    systemId = system.id,
                    title = StoragePaths.titleFromFileName(f.name),
                    fileName = f.name,
                    path = location,
                    documentUri = null,
                    location = location,
                    sizeBytes = f.length(),
                    coverPath = art[StoragePaths.baseName(f.name).lowercase()],
                    scanStamp = stamp,
                )
            }
            db.transaction {
                db.games().insertIgnore(rows)
                rows.chunked(SQL_CHUNK).forEach { chunk -> db.games().touch(system.id, chunk.map { it.location }, stamp) }
                if (art.isNotEmpty()) rows.forEach { db.games().setCover(system.id, it.location, it.coverPath) }
            }
            total += rows.size
            batch.clear()
            onProgress(total)
        }

        val stack = ArrayDeque<Pair<File, Int>>().apply { add(root to 0) }
        while (stack.isNotEmpty()) {
            coroutineContext.ensureActive()
            val (dir, depth) = stack.removeLast()
            val children = dir.listFiles() ?: continue
            val games = ArrayList<File>()
            for (f in children) {
                if (f.name.startsWith('.') || f.isHidden) continue
                if (f.isDirectory) {
                    if (system.recursive && depth < MAX_DEPTH) stack.add(f to depth + 1)
                } else if (StoragePaths.extensionOf(f.name) in extensions) {
                    games.add(f)
                }
            }
            val visible = StoragePaths.visibleGameFiles(games.map { it.name }) { readM3u(File(dir, it)) }.toHashSet()
            for (f in games) if (f.name in visible) {
                batch.add(f)
                if (batch.size >= BATCH) flush()
            }
        }
        flush()

        if (total == 0 && db.games().countBySystem(system.id) > 0) {
            return@withContext ScanResult(
                system.name, 0, 0,
                tr("found no games in {0}. Nothing was removed — check that the storage is connected and readable.", system.romFolder),
            )
        }
        val removed = db.games().deleteStale(system.id, stamp)
        db.systems().setLastScan(system.id, stamp)
        ScanResult(system.name, total, removed)
    }

    private fun loadArtwork(folder: String): Map<String, String> {
        if (folder.isBlank()) return emptyMap()
        val out = HashMap<String, String>()
        File(folder.trim()).listFiles()?.forEach {
            if (it.isFile && StoragePaths.extensionOf(it.name) in IMAGE_EXT) {
                out.putIfAbsent(StoragePaths.baseName(it.name).lowercase(), it.slashPath())
            }
        }
        return out
    }

    companion object {
        private const val BATCH = 200
        private const val SQL_CHUNK = 500
        private const val MAX_DEPTH = 6
        private val IMAGE_EXT = setOf("png", "jpg", "jpeg", "webp")

        fun readM3u(f: File): List<String> = runCatching {
            if (f.length() < 64 * 1024) f.readLines().filter { it.isNotBlank() && !it.startsWith("#") } else emptyList()
        }.getOrDefault(emptyList())
    }
}
