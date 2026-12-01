package com.retrohub.desktop.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.retrohub.desktop.platform.PadButton
import kotlinx.coroutines.delay

/** A full-window layer (dialog, folder picker) shown above the current screen. */
class OverlayEntry(val onDismiss: () -> Unit, val content: @Composable () -> Unit)

/** Receives typed characters while an on-screen keyboard is showing. */
class Typing(val type: (String) -> Unit, val delete: () -> Unit, val done: () -> Unit)

/** One place that turns controller and keyboard input into focus moves, clicks and "back". */
class InputHub {
    var focusManager: FocusManager? = null
    /** Click action and requester of the focused element. */
    var activate: (() -> Unit)? = null
    var focused: FocusRequester? = null
    var pendingRestore by mutableStateOf<FocusRequester?>(null)
    val overlays = mutableStateListOf<OverlayEntry>()
    val typing = ArrayList<Typing>()
    var onBack: () -> Unit = {}
    var onMenu: () -> Unit = {}

    fun back() {
        val overlay = overlays.lastOrNull()
        if (overlay != null) overlay.onDismiss() else onBack()
    }

    fun move(direction: FocusDirection) {
        val manager = focusManager ?: return
        if (!manager.moveFocus(direction) && activate == null) manager.moveFocus(FocusDirection.Next)
    }

    fun press(button: PadButton) {
        when (button) {
            PadButton.UP -> move(FocusDirection.Up)
            PadButton.DOWN -> move(FocusDirection.Down)
            PadButton.LEFT -> move(FocusDirection.Left)
            PadButton.RIGHT -> move(FocusDirection.Right)
            PadButton.SELECT -> activate?.invoke()
            PadButton.BACK -> back()
            PadButton.DELETE -> typing.lastOrNull()?.delete?.invoke()
            PadButton.MENU -> typing.lastOrNull()?.done?.invoke() ?: onMenu()
        }
    }
}

val LocalInput = staticCompositionLocalOf<InputHub> { error("No InputHub") }

/** Shows [content] above the whole window until this call leaves composition. */
@Composable
fun Overlay(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val hub = LocalInput.current
    val currentDismiss by rememberUpdatedState(onDismiss)
    val currentContent by rememberUpdatedState(content)
    DisposableEffect(Unit) {
        val previous = hub.focused
        val entry = OverlayEntry({ currentDismiss() }) { currentContent() }
        hub.overlays.add(entry)
        onDispose {
            hub.overlays.remove(entry)
            hub.pendingRestore = previous
        }
    }
}

/** Remembers which element of a screen had focus, and gives it back on return. */
class FocusMemory(private val model: AppModel, private val screen: String, private val target: String?) {
    private val requesters = HashMap<String, FocusRequester>()
    var done = false

    fun requester(key: String) = requesters.getOrPut(key) { FocusRequester() }
    fun focused(key: String) { model.focusMemory[screen] = key }
    fun isTarget(key: String) = key == target
}

@Composable
fun rememberFocus(model: AppModel, screen: String, default: String, ready: Boolean = true): FocusMemory {
    val memory = remember(screen, ready) {
        FocusMemory(model, screen, if (ready) model.focusMemory[screen] ?: default else null)
    }
    val hub = LocalInput.current
    // If the remembered element no longer exists, land on whatever comes first.
    LaunchedEffect(memory, ready) {
        if (!ready) return@LaunchedEffect
        delay(450)
        // Nothing took focus (the remembered element is gone): use the default, else the first one.
        if (!memory.done && hub.overlays.isEmpty() && hub.activate == null) {
            runCatching { memory.requester(default).requestFocus() }
            delay(80)
            if (hub.activate == null) hub.focusManager?.moveFocus(FocusDirection.Next)
        }
    }
    return memory
}

@Composable
fun Modifier.remembered(memory: FocusMemory, key: String): Modifier {
    if (memory.isTarget(key)) {
        LaunchedEffect(memory) {
            repeat(6) {
                if (memory.done) return@LaunchedEffect
                delay(40)
                runCatching { memory.requester(key).requestFocus() }
            }
        }
    }
    return focusRequester(memory.requester(key)).onFocusChanged {
        if (it.isFocused || it.hasFocus) {
            if (memory.isTarget(key)) memory.done = true
            memory.focused(key)
        }
    }
}
