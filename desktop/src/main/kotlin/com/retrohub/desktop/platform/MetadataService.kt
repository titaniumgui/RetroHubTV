package com.retrohub.desktop.platform

import com.retrohub.desktop.data.AppDatabase
import com.retrohub.tv.data.GameEntity
import com.retrohub.tv.data.MetadataStatus
import com.retrohub.tv.i18n.tr
import com.retrohub.tv.metadata.MatchRequest
import com.retrohub.tv.metadata.MetadataMatcher
import com.retrohub.tv.metadata.RdbReader
import com.retrohub.tv.metadata.Thumbnails
import com.retrohub.tv.storage.StoragePaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.CRC32
import java.util.zip.ZipFile
import javax.imageio.ImageIO
import kotlin.coroutines.coroutineContext

data class MetadataResult(val matched: Int, val notFound: Int, val errors: List<String>)

/** Details from libretro-database and artwork from libretro-thumbnails, as on Android. */
class MetadataService(private val db: AppDatabase) {
    private val coverDir = File(AppPaths.art, "covers")
    private val snapDir = File(AppPaths.art, "snaps")

    private fun isOurArtwork(path: String?): Boolean = path != null && path.startsWith(AppPaths.art.slashPath())

    fun artworkBytes(): Long = AppPaths.art.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    suspend fun clearArtwork() {
        withContext(Dispatchers.IO) { AppPaths.art.deleteRecursively() }
        db.games().clearDownloadedArtwork(AppPaths.art.slashPath() + "/%")
    }

    suspend fun run(
        systemIds: List<Long>?,
        retryNotFound: Boolean,
        downloadSnaps: Boolean,
        onProgress: (String) -> Unit,
    ): MetadataResult = withContext(Dispatchers.IO) {
        if (retryNotFound) db.games().resetNotFound()
        val systems = db.systems().all().filter { (systemIds == null || it.id in systemIds) && it.metadataDb.isNotBlank() }
        var matched = 0
        var notFound = 0
        val errors = ArrayList<String>()
        for (system in systems) {
            coroutineContext.ensureActive()
            val games = db.games().forMetadata(system.id, listOf(MetadataStatus.PENDING))
            if (games.isEmpty()) continue
            try {
                onProgress(tr("{0}: reading checksums", system.name))
                val requests = games.map { g ->
                    coroutineContext.ensureActive()
                    val crc = g.crc ?: crcOf(g)?.also { db.games().setCrc(g.id, it) }
                    MatchRequest(g.id, g.fileName, crc)
                }
                onProgress(tr("{0}: updating game database", system.name))
                val rdb = ensureDatabase(system.metadataDb)
                val matcher = MetadataMatcher(requests)
                rdb.inputStream().buffered(64 * 1024).use { RdbReader(it).forEach(matcher::pass1) }
                val resolved = matcher.resolved()
                matcher.preparePass2(resolved)
                rdb.inputStream().buffered(64 * 1024).use { RdbReader(it).forEach(matcher::pass2) }

                games.forEachIndexed { i, g ->
                    coroutineContext.ensureActive()
                    onProgress(tr("{0}: artwork {1}/{2}", system.name, i + 1, games.size))
                    val name = resolved[g.id]
                    if (name == null) {
                        db.games().setMetadataStatus(g.id, MetadataStatus.NOT_FOUND)
                        notFound++
                        return@forEachIndexed
                    }
                    val m = matcher.metadataFor(name)
                    db.games().setMetadata(
                        g.id, m.dbName, m.genre, m.developer, m.publisher, m.releaseYear, m.players, m.region,
                        "libretro", MetadataStatus.MATCHED,
                    )
                    matched++
                    // Never replace artwork the user supplied through an artwork folder.
                    if (g.coverPath == null || isOurArtwork(g.coverPath)) {
                        val out = File(coverDir, "${g.id}.png")
                        val ok = fetchImage(Thumbnails.url(system.metadataDb, "Named_Boxarts", name), out, 450, 630) ||
                            fetchImage(Thumbnails.url(system.metadataDb, "Named_Titles", name), out, 450, 630)
                        if (ok) db.games().setCoverById(g.id, out.slashPath())
                    }
                    if (downloadSnaps && (g.screenshotPath == null || isOurArtwork(g.screenshotPath))) {
                        val out = File(snapDir, "${g.id}.png")
                        if (fetchImage(Thumbnails.url(system.metadataDb, "Named_Snaps", name), out, 960, 720)) {
                            db.games().setSnap(g.id, out.slashPath())
                        }
                    }
                }
            } catch (e: IOException) {
                errors += "${system.name}: ${e.message ?: tr("network error")}"
            } catch (e: IllegalStateException) {
                errors += "${system.name}: ${e.message}"
            } catch (e: IllegalArgumentException) {
                errors += "${system.name}: ${e.message}"
            }
        }
        MetadataResult(matched, notFound, errors)
    }

    /** CRC32 of the ROM. Zips use the stored CRC of their largest entry; files over 64 MB are skipped. */
    private fun crcOf(g: GameEntity): String? = runCatching {
        val f = File(g.path ?: return null)
        if (!f.isFile) return null
        if (StoragePaths.extensionOf(f.name) == "zip") {
            ZipFile(f).use { zip ->
                val entry = zip.entries().asSequence().filter { !it.isDirectory }.maxByOrNull { it.size }
                return entry?.crc?.takeIf { it >= 0 }?.let { "%08x".format(it) }
            }
        }
        if (f.length() > MAX_CRC_BYTES) return null
        f.inputStream().use { crcStream(it) }
    }.getOrNull()

    private fun crcStream(input: InputStream): String {
        val crc = CRC32()
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            crc.update(buf, 0, n)
        }
        return "%08x".format(crc.value)
    }

    private fun ensureDatabase(name: String): File {
        AppPaths.rdb.mkdirs()
        val file = File(AppPaths.rdb, Thumbnails.sanitize(name) + ".rdb")
        if (file.isFile && System.currentTimeMillis() - file.lastModified() < DB_MAX_AGE_MS) return file
        try {
            val tmp = File(AppPaths.rdb, file.name + ".part")
            download(Thumbnails.rdbUrl(name), tmp)
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        } catch (e: IOException) {
            if (!file.isFile) throw e // keep using an older copy when offline
        }
        return file
    }

    private fun connect(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "RetroHubTV/1.0")
        }

    private fun download(url: String, dest: File) {
        val c = connect(url)
        try {
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode} for database")
            c.inputStream.use { input -> dest.outputStream().use { input.copyTo(it, 64 * 1024) } }
        } finally {
            c.disconnect()
        }
    }

    /** Returns null for 404. */
    private fun getBytes(url: String): ByteArray? {
        val c = connect(url)
        try {
            if (c.responseCode == 404) return null
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            if (c.contentLength > MAX_IMAGE_BYTES) return null
            return c.inputStream.use { it.readBytes() }.takeIf { it.size <= MAX_IMAGE_BYTES }
        } finally {
            c.disconnect()
        }
    }

    private fun fetchImage(url: String, out: File, maxW: Int, maxH: Int): Boolean = try {
        var bytes = getBytes(url)
        // Some thumbnail entries are git symlinks: the target path is served as text.
        if (bytes != null && bytes.size < 512) {
            val target = String(bytes, Charsets.UTF_8).trim()
            bytes = if (target.endsWith(".png")) {
                val resolved = URL(URL(url), target.split('/').joinToString("/") { seg ->
                    if (seg == ".." || seg == ".") seg else Thumbnails.encode(seg)
                })
                getBytes(resolved.toString())
            } else null
        }
        bytes != null && saveScaled(bytes, out, maxW, maxH)
    } catch (_: IOException) {
        false
    }

    private fun saveScaled(bytes: ByteArray, out: File, maxW: Int, maxH: Int): Boolean {
        val image = ImageIO.read(ByteArrayInputStream(bytes)) ?: return false
        val scale = minOf(1.0, maxW.toDouble() / image.width, maxH.toDouble() / image.height)
        val w = (image.width * scale).toInt().coerceAtLeast(1)
        val h = (image.height * scale).toInt().coerceAtLeast(1)
        val scaled = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        scaled.createGraphics().apply {
            setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            drawImage(image, 0, 0, w, h, null)
            dispose()
        }
        out.parentFile?.mkdirs()
        return ImageIO.write(scaled, "png", out)
    }

    companion object {
        private const val MAX_CRC_BYTES = 64L * 1024 * 1024
        private const val MAX_IMAGE_BYTES = 6 * 1024 * 1024
        private const val DB_MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000
    }
}
