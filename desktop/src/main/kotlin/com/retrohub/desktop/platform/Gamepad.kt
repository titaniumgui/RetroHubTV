package com.retrohub.desktop.platform

import com.sun.jna.Function
import com.sun.jna.Memory
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.coroutines.coroutineContext

enum class PadButton { UP, DOWN, LEFT, RIGHT, SELECT, BACK, MENU, DELETE }

/**
 * Reads XInput controllers (Xbox pads and the many pads that act like one) and reports presses,
 * with auto-repeat for directions. Controllers that only speak DirectInput are not seen.
 */
object Gamepad {
    private val getState: Function? by lazy {
        listOf("xinput1_4", "xinput1_3", "xinput9_1_0").firstNotNullOfOrNull { name ->
            runCatching { NativeLibrary.getInstance(name).getFunction("XInputGetState") }.getOrNull()
        }
    }

    /** XINPUT_STATE: DWORD packet; WORD buttons; BYTE triggers[2]; SHORT lx, ly, rx, ry. */
    private fun read(index: Int, state: Memory): Set<PadButton>? {
        val function = getState ?: return null
        if (function.invokeInt(arrayOf<Any>(index, state as Pointer)) != 0) return null
        val b = state.getShort(4).toInt() and 0xFFFF
        val x = state.getShort(8).toInt()
        val y = state.getShort(10).toInt()
        return buildSet {
            if (b and 0x0001 != 0 || y > STICK) add(PadButton.UP)
            if (b and 0x0002 != 0 || y < -STICK) add(PadButton.DOWN)
            if (b and 0x0004 != 0 || x < -STICK) add(PadButton.LEFT)
            if (b and 0x0008 != 0 || x > STICK) add(PadButton.RIGHT)
            if (b and 0x1000 != 0) add(PadButton.SELECT) // A
            if (b and 0x2000 != 0) add(PadButton.BACK)   // B
            if (b and 0x4000 != 0) add(PadButton.DELETE) // X
            if (b and 0x0010 != 0) add(PadButton.MENU)   // Start
        }
    }

    suspend fun poll(onPress: (PadButton) -> Unit) {
        if (getState == null) return
        val state = Memory(16)
        var previous = emptySet<PadButton>()
        val repeatAt = HashMap<PadButton, Long>()
        var connected = emptyList<Int>()
        var lastProbe = 0L
        while (coroutineContext.isActive) {
            val now = System.currentTimeMillis()
            // Asking an empty slot is slow, so only re-check which slots have a pad now and then.
            if (now - lastProbe > 2000) {
                connected = (0..3).filter { read(it, state) != null }
                lastProbe = now
            }
            val pressed = connected.flatMapTo(HashSet()) { read(it, state).orEmpty() }
            for (button in pressed) {
                if (button !in previous) {
                    onPress(button)
                    repeatAt[button] = now + 400
                } else if (button.ordinal <= PadButton.RIGHT.ordinal && now >= (repeatAt[button] ?: Long.MAX_VALUE)) {
                    onPress(button)
                    repeatAt[button] = now + 110
                }
            }
            previous = pressed
            delay(if (connected.isEmpty()) 500 else 16)
        }
    }

    private const val STICK = 16000
}
