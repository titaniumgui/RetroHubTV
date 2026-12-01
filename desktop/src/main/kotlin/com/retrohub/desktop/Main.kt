package com.retrohub.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.retrohub.desktop.platform.Gamepad
import com.retrohub.desktop.ui.AppModel
import com.retrohub.desktop.ui.DiscoverScreen
import com.retrohub.desktop.ui.EditSystemScreen
import com.retrohub.desktop.ui.GameScreen
import com.retrohub.desktop.ui.HomeScreen
import com.retrohub.desktop.ui.InputHub
import com.retrohub.desktop.ui.LanguageScreen
import com.retrohub.desktop.ui.LibraryScreen
import com.retrohub.desktop.ui.LocalInput
import com.retrohub.desktop.ui.LocalQuit
import com.retrohub.desktop.ui.ProfilesScreen
import com.retrohub.desktop.ui.RH
import com.retrohub.desktop.ui.RetroHubTheme
import com.retrohub.desktop.ui.SearchScreen
import com.retrohub.desktop.ui.SettingsScreen
import com.retrohub.desktop.ui.SystemsScreen
import com.retrohub.tv.i18n.AppLanguage
import com.retrohub.tv.ui.Screen
import kotlinx.coroutines.delay
import java.awt.KeyEventDispatcher
import java.awt.KeyboardFocusManager
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.event.KeyEvent as AwtKeyEvent

/** The TV layout is designed for a 600 dp tall screen; scale it to whatever the window is. */
private const val DESIGN_HEIGHT = 600f
private const val DESIGN_WIDTH = 1000f

fun main() = application {
    val hub = remember { InputHub() }
    val scope = rememberCoroutineScope()
    val model = remember { AppModel(scope) }
    val settings by model.settings.collectAsState()
    val running by model.gameRunning.collectAsState()
    // Step aside while a game runs, and come back to the front when it closes.
    var wasRunning = remember { booleanArrayOf(false) }

    // Windows only drops the title bar for a window created without one, so switching modes makes a new window.
    key(settings.fullscreen) {
    val windowState = rememberWindowState(
        placement = if (settings.fullscreen) WindowPlacement.Fullscreen else WindowPlacement.Floating,
        size = DpSize(1280.dp, 760.dp),
    )
    Window(
        undecorated = settings.fullscreen,
        onCloseRequest = ::exitApplication,
        title = "RetroHub TV",
        state = windowState,
        icon = painterResource("retrohub.png"),
        onPreviewKeyEvent = { event -> handleKey(event, hub) { model.updateSettings { it.copy(fullscreen = !it.fullscreen) } } },
    ) {
        LaunchedEffect(running) {
            if (running) {
                wasRunning[0] = true
                delay(1500) // let RetroArch open first, so the desktop doesn't flash
                windowState.isMinimized = true
            } else if (wasRunning[0]) {
                wasRunning[0] = false
                windowState.isMinimized = false
                window.toFront()
                window.requestFocus()
            }
        }
        // Typed characters (any keyboard layout) go to the visible on-screen keyboard.
        DisposableEffect(Unit) {
            val dispatcher = KeyEventDispatcher { e ->
                val target = hub.typing.lastOrNull()
                if (target != null && e.id == AwtKeyEvent.KEY_TYPED && !e.isControlDown && e.keyChar.code >= 32 && e.keyChar.code != 127) {
                    target.type(e.keyChar.toString())
                }
                false
            }
            KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(dispatcher)
            onDispose { KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(dispatcher) }
        }
        LaunchedEffect(Unit) {
            Gamepad.poll { button -> if (!model.gameRunning.value && window.isActive) hub.press(button) }
        }

        RetroHubContent(model, hub, ::exitApplication)
    }
    }
}

/** The whole UI, scaled to the window. */
@Composable
internal fun RetroHubContent(model: AppModel, hub: InputHub, quit: () -> Unit) {
    RetroHubTheme {
        BoxWithConstraints(Modifier.fillMaxSize().background(RH.Bg)) {
            val density = LocalDensity.current
            val scale = minOf(constraints.maxWidth / DESIGN_WIDTH, constraints.maxHeight / DESIGN_HEIGHT).coerceAtLeast(0.6f)
            CompositionLocalProvider(
                LocalDensity provides Density(scale, density.fontScale),
                LocalInput provides hub,
                LocalQuit provides quit,
            ) { AppRoot(model, hub) }
        }
    }
}

private fun handleKey(event: KeyEvent, hub: InputHub, toggleFullscreen: () -> Unit): Boolean {
    val typing = hub.typing.lastOrNull()
    val down = event.type == KeyEventType.KeyDown
    // While typing, the space bar writes a space instead of pressing the focused key.
    if (typing != null && event.key == Key.Spacebar) return true
    if (!down) return false
    return when (event.key) {
        Key.DirectionUp -> { hub.move(FocusDirection.Up); true }
        Key.DirectionDown -> { hub.move(FocusDirection.Down); true }
        Key.DirectionLeft -> { hub.move(FocusDirection.Left); true }
        Key.DirectionRight -> { hub.move(FocusDirection.Right); true }
        Key.Escape -> { hub.back(); true }
        Key.Backspace -> { if (typing != null) typing.delete() else hub.back(); true }
        Key.F11 -> { toggleFullscreen(); true }
        Key.V -> if (typing != null && event.isCtrlPressed) {
            runCatching { Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as String }
                .onSuccess { typing.type(it.trim()) }
            true
        } else false
        else -> false
    }
}

@Composable
private fun AppRoot(model: AppModel, hub: InputHub) {
    val holder = rememberSaveableStateHolder()
    val top = model.stack.last()
    val focusManager = LocalFocusManager.current
    hub.focusManager = focusManager
    hub.onBack = { model.back() }
    hub.onMenu = { if (model.stack.last() != Screen.Settings && model.stack.last() !is Screen.Language) model.navigate(Screen.Settings) }

    // Give focus back to where it was when a dialog closes.
    LaunchedEffect(hub.pendingRestore) {
        val requester = hub.pendingRestore ?: return@LaunchedEffect
        delay(40)
        if (hub.overlays.isEmpty()) runCatching { requester.requestFocus() }
        hub.pendingRestore = null
    }

    // The whole UI follows the app language: right to left for Arabic, rebuilt when it changes.
    val settings by model.settings.collectAsState()
    val lang = AppLanguage.fromCode(settings.language) ?: AppLanguage.ENGLISH
    CompositionLocalProvider(LocalLayoutDirection provides if (lang.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        key(lang) {
            Box(Modifier.fillMaxSize()) {
                holder.SaveableStateProvider(top.key) {
                    key(top.key) {
                        when (top) {
                            Screen.Home -> HomeScreen(model)
                            is Screen.Library -> LibraryScreen(model, top)
                            is Screen.Game -> GameScreen(model, top.gameId)
                            Screen.Search -> SearchScreen(model)
                            Screen.Systems -> SystemsScreen(model)
                            is Screen.EditSystem -> EditSystemScreen(model, top)
                            Screen.Settings -> SettingsScreen(model)
                            is Screen.Profiles -> ProfilesScreen(model, top)
                            Screen.Discover -> DiscoverScreen(model)
                            is Screen.Language -> LanguageScreen(model)
                        }
                    }
                }
                hub.overlays.forEach { entry -> key(entry) { entry.content() } }
                if (top !is Screen.Language) Status(model, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

@Composable
private fun Status(model: AppModel, modifier: Modifier) {
    val busy by model.busy.collectAsState()
    val message by model.message.collectAsState()
    val text = message ?: busy ?: return
    Row(
        modifier.padding(bottom = 28.dp, start = 48.dp, end = 48.dp).widthIn(max = 920.dp)
            .background(RH.SurfaceHi, RoundedCornerShape(24.dp))
            .border(1.dp, RH.Line, RoundedCornerShape(24.dp))
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (message == null) {
            Box(Modifier.size(8.dp).background(RH.Ok, CircleShape))
            Spacer(Modifier.width(12.dp))
        }
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
