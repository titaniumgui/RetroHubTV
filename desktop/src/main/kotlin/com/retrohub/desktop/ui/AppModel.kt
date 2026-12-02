package com.retrohub.desktop.ui

import androidx.compose.runtime.mutableStateListOf
import com.retrohub.desktop.data.AppDatabase
import com.retrohub.desktop.data.DesktopSettings
import com.retrohub.desktop.data.SettingsStore
import com.retrohub.desktop.platform.AppPaths
import com.retrohub.desktop.platform.GameDiscovery
import com.retrohub.desktop.platform.Launcher
import com.retrohub.desktop.platform.MetadataService
import com.retrohub.desktop.platform.RetroArch
import com.retrohub.desktop.platform.RetroArchInstall
import com.retrohub.desktop.platform.RomScanner
import com.retrohub.tv.data.GameEntity
import com.retrohub.tv.data.GameStatsEntity
import com.retrohub.tv.data.GameTile
import com.retrohub.tv.data.ProfileEntity
import com.retrohub.tv.data.SystemEntity
import com.retrohub.tv.data.SystemPresets
import com.retrohub.tv.data.SystemWithCount
import com.retrohub.tv.detect.Discovery
import com.retrohub.tv.detect.Proposal
import com.retrohub.tv.i18n.AppLanguage
import com.retrohub.tv.i18n.I18n
import com.retrohub.tv.i18n.tr
import com.retrohub.tv.saves.Netplay
import com.retrohub.tv.i18n.trCount
import com.retrohub.tv.saves.SaveStateInfo
import com.retrohub.tv.saves.SaveStates
import com.retrohub.tv.ui.Screen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** The Windows counterpart of the Android MainViewModel: navigation, data and actions. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppModel(
    private val scope: CoroutineScope,
    private val db: AppDatabase = AppDatabase.create(AppPaths.database),
    private val store: SettingsStore = SettingsStore(AppPaths.settings),
) {
    private val scanner = RomScanner(db)
    private val metadata = MetadataService(db)

    // ---------------- navigation ----------------
    val stack = mutableStateListOf<Screen>(Screen.Home)
    fun navigate(screen: Screen) { stack.add(screen) }
    fun back(): Boolean {
        val first = (stack.last() as? Screen.Language)?.firstRun == true
        return if (stack.size > 1 && !first) { stack.removeAt(stack.lastIndex); true } else false
    }
    fun replaceTop(screen: Screen) { stack[stack.lastIndex] = screen }
    fun goHome() { while (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun goTab(screen: Screen) { goHome(); if (screen != Screen.Home) stack.add(screen) }

    /** Last focused element per screen, so focus lands where the player left it. */
    val focusMemory = HashMap<String, String>()

    // ---------------- data ----------------
    private val started = SharingStarted.WhileSubscribed(5_000)

    val settings: StateFlow<DesktopSettings> = store.settings
    private val profileId: Flow<Long> = settings.map { it.currentProfileId }.distinctUntilChanged()

    val profiles: StateFlow<List<ProfileEntity>?> = db.profiles().observeAll().stateIn(scope, started, null)
    val currentProfile: StateFlow<ProfileEntity?> =
        combine(profiles, profileId) { list, id -> list?.firstOrNull { it.id == id } ?: list?.firstOrNull() }
            .stateIn(scope, started, null)
    val systems: StateFlow<List<SystemWithCount>?> = db.systems().observeWithCounts().stateIn(scope, started, null)
    val systemNames: StateFlow<Map<Long, String>> =
        systems.map { list -> list.orEmpty().associate { it.system.id to it.system.name } }.stateIn(scope, started, emptyMap())
    val recent: StateFlow<List<GameTile>?> =
        profileId.flatMapLatest { db.games().observeRecent(it, 20) }.stateIn(scope, started, null)
    val favorites: StateFlow<List<GameTile>?> =
        profileId.flatMapLatest { db.games().observeFavorites(it, 40) }.stateIn(scope, started, null)
    val gameCount: StateFlow<Int> = db.games().observeCount().stateIn(scope, started, 0)

    fun games(systemId: Long?, favoritesOnly: Boolean): Flow<List<GameTile>> = profileId.flatMapLatest { p ->
        when {
            systemId == null && favoritesOnly -> db.games().observeAllFavorites(p)
            systemId == null -> db.games().observeAll(p)
            favoritesOnly -> db.games().observeFavoritesBySystem(p, systemId)
            else -> db.games().observeBySystem(p, systemId)
        }
    }

    fun search(query: String): Flow<List<GameTile>> {
        val q = query.trim()
        if (q.isEmpty()) return flowOf(emptyList())
        val escaped = q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return profileId.flatMapLatest { db.games().search(it, "%$escaped%", "$escaped%", 120) }
    }

    fun game(id: Long): Flow<GameEntity?> = db.games().observe(id)
    fun stats(gameId: Long): Flow<GameStatsEntity?> = profileId.flatMapLatest { db.games().observeStats(it, gameId) }
    fun system(id: Long): Flow<SystemEntity?> = db.systems().observe(id)
    suspend fun loadSystem(id: Long): SystemEntity? = db.systems().byId(id)

    // ---------------- messages & background work ----------------
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private var messageJob: Job? = null

    fun toast(text: String) {
        _message.value = text
        messageJob?.cancel()
        messageJob = scope.launch { delay(6_000); _message.value = null }
    }

    private val _busy = MutableStateFlow<String?>(null)
    val busy: StateFlow<String?> = _busy.asStateFlow()
    private var workJob: Job? = null

    fun scan(systemId: Long?) = scanSystems(systemId?.let { listOf(it) })

    /** Scans the systems in [ids], or all of them when null. */
    private fun scanSystems(ids: List<Long>?) {
        if (workJob?.isActive == true) { toast(tr("Already working — please wait")); return }
        workJob = scope.launch {
            val targets = if (ids == null) db.systems().all() else ids.mapNotNull { db.systems().byId(it) }
            if (targets.isEmpty()) { toast(tr("Add a system first")); return@launch }
            val summary = StringBuilder()
            for (s in targets) {
                _busy.value = tr("Scanning {0}…", s.name)
                val r = scanner.scan(s) { n -> _busy.value = tr("Scanning {0}…  {1} found", s.name, n) }
                if (summary.isNotEmpty()) summary.append("  •  ")
                summary.append(
                    if (r.error != null) "${r.systemName}: ${r.error}"
                    else "${r.systemName}: " + trCount(r.found, "{0} game", "{0} games") +
                        if (r.removed > 0) " " + tr("({0} removed)", r.removed) else ""
                )
            }
            toast(summary.toString())
            if (settings.value.metadataAuto) runMetadata(targets.map { it.id }, retry = false, quiet = true)
            _busy.value = null
        }
    }

    fun fetchMetadata(retryNotFound: Boolean) {
        if (workJob?.isActive == true) { toast(tr("Already working — please wait")); return }
        workJob = scope.launch {
            runMetadata(null, retryNotFound, quiet = false)
            _busy.value = null
        }
    }

    private suspend fun runMetadata(systemIds: List<Long>?, retry: Boolean, quiet: Boolean) {
        _busy.value = tr("Getting game info…")
        val r = metadata.run(systemIds, retry, settings.value.metadataSnaps) { _busy.value = it }
        val text = buildString {
            if (r.matched > 0 || r.notFound > 0) append(tr("Game info: {0} matched", r.matched))
            if (r.notFound > 0) append(tr(", {0} not in database", r.notFound))
            r.errors.forEach { if (isNotEmpty()) append("  •  "); append(it) }
        }
        if (text.isNotEmpty()) toast(text) else if (!quiet) toast(tr("Game info is up to date"))
    }

    fun cancelWork() { workJob?.cancel(); _busy.value = null }

    suspend fun artworkBytes(): Long = withContext(Dispatchers.IO) { metadata.artworkBytes() }
    fun clearArtwork() = scope.launch {
        metadata.clearArtwork()
        toast(tr("Downloaded artwork removed. Use \"Download game info now\" to fetch it again."))
    }

    // ---------------- games ----------------
    fun setFavorite(gameId: Long, favorite: Boolean) = scope.launch {
        val p = settings.value.currentProfileId
        db.transaction { db.games().ensureStats(p, gameId); db.games().setFavorite(p, gameId, favorite) }
    }

    fun setCoreOverride(id: Long, core: String) = scope.launch { db.games().setCoreOverride(id, core.trim()) }
    fun clearRecent() = scope.launch {
        db.games().clearRecent(settings.value.currentProfileId)
        toast(tr("Recently played cleared"))
    }

    private val _gameRunning = MutableStateFlow(false)
    /** True while RetroArch runs: the window steps aside and ignores the controller. */
    val gameRunning: StateFlow<Boolean> = _gameRunning.asStateFlow()

    private fun plan(game: GameEntity, system: SystemEntity, appendConfig: File, netplay: Netplay? = null): Launcher.Plan = Launcher.plan(
        install = retroArch(),
        romPath = game.path,
        gameCore = game.coreOverride,
        systemCorePath = system.corePath,
        systemCoreName = system.coreName,
        appendConfig = appendConfig,
        fullscreen = settings.value.fullscreenGames,
        netplay = netplay,
        nickname = currentProfile.value?.name.orEmpty(),
    )

    /** For the technical details on the game page (nothing is written). */
    fun planFor(game: GameEntity, system: SystemEntity): Launcher.Plan =
        plan(game, system, File(AppPaths.profileDir(settings.value.currentProfileId), "launch.cfg"))

    /** [fresh] = ignore the auto-save for this launch ("Start fresh"). */
    fun play(gameId: Long, fresh: Boolean = false, netplay: Netplay? = null) {
        if (_gameRunning.value) return
        _gameRunning.value = true
        scope.launch {
            var started = false
            try {
                val game = db.games().byId(gameId) ?: return@launch
                val system = db.systems().byId(game.systemId) ?: return@launch
                if (retroArch() == null) detectRetroArch(quiet = true)
                val s = settings.value
                val config = withContext(Dispatchers.IO) { Launcher.writeAppendConfig(s, autoLoad = !fresh, netplay = netplay) }
                when (val plan = plan(game, system, config, netplay)) {
                    is Launcher.Plan.Blocked -> toast(plan.reason)
                    is Launcher.Plan.Ready -> {
                        val from = System.currentTimeMillis()
                        val process = withContext(Dispatchers.IO) {
                            ProcessBuilder(plan.command)
                                .directory(retroArch()!!.dir)
                                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                                .redirectError(ProcessBuilder.Redirect.DISCARD)
                                .start()
                        }
                        started = true
                        db.transaction {
                            db.games().ensureStats(s.currentProfileId, game.id)
                            db.games().markPlayed(s.currentProfileId, game.id, System.currentTimeMillis())
                        }
                        val exit = withContext(Dispatchers.IO) { process.waitFor() }
                        if (exit != 0 && System.currentTimeMillis() - from < 8_000) {
                            toast(tr("RetroArch closed right away. Details: {0}", AppPaths.retroArchLog.absolutePath))
                        }
                    }
                }
            } catch (e: java.io.IOException) {
                if (!started) toast(tr("Could not start RetroArch: {0}", e.message))
            } finally {
                _gameRunning.value = false
            }
        }
    }

    suspend fun saveStates(game: GameEntity): List<SaveStateInfo> = withContext(Dispatchers.IO) {
        val s = settings.value
        if (!s.profileSaves) emptyList() else SaveStates.find(AppPaths.statesDir(s.currentProfileId), game.fileName)
    }

    fun deleteStates(states: List<SaveStateInfo>, onDone: () -> Unit) = scope.launch {
        val n = withContext(Dispatchers.IO) { SaveStates.deleteAll(states) }
        toast(trCount(n, "Deleted {0} save-state file", "Deleted {0} save-state files"))
        onDone()
    }

    // ---------------- profiles ----------------
    fun selectProfile(id: Long) {
        store.update { it.copy(currentProfileId = id) }
        focusMemory.clear()
        goHome()
    }

    fun addProfile(name: String) = scope.launch {
        val count = db.profiles().all().size
        db.profiles().insert(ProfileEntity(name = name.trim().ifEmpty { tr("Player {0}", count + 1) }, colorIndex = count))
    }

    fun renameProfile(p: ProfileEntity, name: String) = scope.launch {
        if (name.isNotBlank()) db.profiles().update(p.copy(name = name.trim()))
    }

    fun recolorProfile(p: ProfileEntity) = scope.launch { db.profiles().update(p.copy(colorIndex = p.colorIndex + 1)) }

    fun deleteProfile(p: ProfileEntity) = scope.launch {
        val all = db.profiles().all()
        if (all.size <= 1) { toast(tr("Keep at least one profile")); return@launch }
        db.profiles().delete(p)
        if (settings.value.currentProfileId == p.id) {
            store.update { s -> s.copy(currentProfileId = all.first { it.id != p.id }.id) }
        }
        toast(tr("Deleted {0}. Their save files stay in the profile folder.", p.name))
    }

    // ---------------- systems ----------------
    fun saveSystem(system: SystemEntity, scanAfter: Boolean) = scope.launch {
        val named = system.copy(name = system.name.trim().ifEmpty { "Untitled" }, romFolder = system.romFolder.trim())
        val clean = if (named.coreName.isBlank() && named.corePath.isBlank()) {
            named.copy(coreName = RetroArch.chooseCore(named.metadataDb, null, installedCores()).orEmpty())
        } else named
        val id = if (clean.id == 0L) db.systems().insert(clean) else { db.systems().update(clean); clean.id }
        back()
        toast(tr("Saved {0}", clean.name))
        if (scanAfter) scan(id)
    }

    fun deleteSystem(system: SystemEntity) = scope.launch {
        db.systems().delete(system)
        rememberSystems(listOf(system.metadataDb))
        goHome()
        toast(tr("Deleted {0}", system.name))
    }

    // ---------------- settings & RetroArch ----------------
    fun updateSettings(transform: (DesktopSettings) -> DesktopSettings) = store.update(transform)

    private var cachedInstall: RetroArchInstall? = null

    fun retroArch(): RetroArchInstall? {
        val dir = settings.value.retroArchDir
        cachedInstall?.let { if (it.dir.path == File(dir).path && it.exe.isFile) return it }
        return RetroArch.open(dir).also { cachedInstall = it }
    }

    fun installedCores(): List<String> = retroArch()?.installedCores().orEmpty()

    fun detectRetroArch(quiet: Boolean = false) {
        val found = RetroArch.detect()
        if (found == null) {
            if (!quiet) toast(tr("RetroArch wasn't found. Choose its folder in Settings."))
            return
        }
        cachedInstall = null
        store.update { it.copy(retroArchDir = found.absolutePath) }
        toast(tr("Found RetroArch in {0}", found.absolutePath))
    }

    fun chooseRetroArchDir(dir: File) {
        if (RetroArch.open(dir.absolutePath) == null) {
            toast(tr("There is no retroarch.exe in that folder."))
            return
        }
        cachedInstall = null
        store.update { it.copy(retroArchDir = dir.absolutePath) }
    }

    fun openRetroArch() {
        val install = retroArch() ?: return toast(tr("RetroArch wasn't found. Choose its folder in Settings."))
        runCatching { ProcessBuilder(install.exe.absolutePath).directory(install.dir).start() }
            .onFailure { toast(tr("Could not open RetroArch.")) }
    }

    // ---------------- automatic game discovery ----------------
    data class DiscoveryState(
        val running: Boolean,
        val progress: String? = null,
        val proposals: List<Proposal> = emptyList(),
        val playlistsFound: Int = 0,
        val done: Boolean = false,
    )

    private val _discovery = MutableStateFlow<DiscoveryState?>(null)
    val discovery: StateFlow<DiscoveryState?> = _discovery.asStateFlow()
    private var discoveryJob: Job? = null

    fun searchFolders(): List<File> = GameDiscovery.searchFolders(retroArch(), settings.value.scanFolders)

    fun addScanFolder(dir: File) {
        store.update { it.copy(scanFolders = (it.scanFolders + dir.absolutePath).distinct()) }
        startDiscovery()
    }

    fun startDiscovery() {
        autoAddJob?.cancel()
        discoveryJob?.cancel()
        discoveryJob = scope.launch {
            _discovery.value = DiscoveryState(running = true, progress = tr("Searching…"))
            val result = GameDiscovery.run(retroArch(), searchFolders(), db.systems().all()) { msg ->
                _discovery.value = _discovery.value?.copy(progress = msg)
            }
            _discovery.value = DiscoveryState(false, proposals = result.proposals, playlistsFound = result.playlistsFound, done = true)
        }
    }

    private var autoAddJob: Job? = null

    private suspend fun insertSystems(chosen: List<Proposal>): List<Long> {
        val order = db.systems().all().size
        val ids = chosen.mapIndexed { i, p ->
            db.systems().insert(
                SystemEntity(
                    name = p.name,
                    romFolder = p.romFolder,
                    extensions = p.extensions.sorted().joinToString(","),
                    coreName = p.coreName,
                    metadataDb = p.metadataDb,
                    sortOrder = order + i,
                )
            )
        }
        rememberSystems(chosen.map { it.metadataDb })
        return ids
    }

    private fun rememberSystems(dbs: List<String>) {
        val named = dbs.filter { it.isNotBlank() }
        if (named.isNotEmpty()) store.update { it.copy(knownSystems = it.knownSystems + named) }
    }

    /** Looks for new systems in the background and adds them, unless turned off in Settings. */
    private fun addNewSystems() {
        if (!settings.value.autoAddSystems || settings.value.language.isBlank() || autoAddJob?.isActive == true) return
        autoAddJob = scope.launch {
            // A failed search must never stop the app from starting; "Find my games" reports problems.
            val found = runCatching { GameDiscovery.run(retroArch(), searchFolders(), db.systems().all()) {} }
                .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
                .getOrNull() ?: return@launch
            val existing = db.systems().all().map { it.metadataDb }.toSet()
            val fresh = Discovery.autoAddable(found.proposals, existing, settings.value.knownSystems)
            if (fresh.isEmpty()) return@launch
            val ids = insertSystems(fresh)
            workJob?.join()
            toast(tr("New games found. Added: {0}", fresh.joinToString(", ") { it.name }))
            scanSystems(ids)
        }
    }

    fun cancelDiscovery() { discoveryJob?.cancel(); _discovery.value = null }

    fun addProposals(chosen: List<Proposal>) = scope.launch {
        if (chosen.isEmpty()) { toast(tr("Nothing selected")); return@launch }
        insertSystems(chosen)
        _discovery.value = null
        goHome()
        toast(trCount(chosen.size, "Added {0} system. Scanning…", "Added {0} systems. Scanning…"))
        scan(null)
    }

    /** Applies and saves [lang]. After the first-launch choice, continues to the profile picker if needed. */
    fun chooseLanguage(lang: AppLanguage) {
        val firstRun = (stack.last() as? Screen.Language)?.firstRun == true
        I18n.apply(lang)
        store.update { it.copy(language = lang.code) }
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
        if (firstRun) addNewSystems()
        if (firstRun) scope.launch {
            if (settings.value.askProfileOnStart && db.profiles().all().size > 1) navigate(Screen.Profiles())
        }
    }

    /** Presets for "Add system". */
    val presets get() = SystemPresets.all

    init {
        AppLanguage.fromCode(settings.value.language)?.let { I18n.apply(it) }
        if (settings.value.language.isBlank()) navigate(Screen.Language(firstRun = true))
        if (retroArch() == null) detectRetroArch(quiet = true)
        addNewSystems()
        scope.launch {
            val all = db.profiles().all()
            val s = settings.value
            if (all.isNotEmpty() && all.none { it.id == s.currentProfileId }) {
                store.update { it.copy(currentProfileId = all.first().id) }
            }
            if (s.language.isNotBlank() && s.askProfileOnStart && all.size > 1) navigate(Screen.Profiles())
        }
    }
}
