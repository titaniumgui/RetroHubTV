package com.retrohub.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.retrohub.desktop.platform.slashPath
import com.retrohub.tv.i18n.AppLanguage
import com.retrohub.tv.i18n.I18n
import com.retrohub.tv.i18n.tr
import kotlinx.coroutines.delay
import java.io.File

/** Dimmed layer with a card; focus stays inside until it closes. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun DialogCard(width: Dp, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Overlay(onDismiss) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f))
                // Swallow clicks so the screen underneath can't be used.
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .width(width)
                    .background(RH.Surface, RoundedCornerShape(16.dp))
                    .border(1.dp, RH.Line, RoundedCornerShape(16.dp))
                    .focusProperties { onExit = { cancelFocusChange() } }
                    .focusGroup()
                    .padding(24.dp),
            ) { content() }
        }
    }
}

/** Gives [requester] focus as soon as the dialog is on screen. */
@Composable
private fun InitialFocus(requester: FocusRequester) {
    LaunchedEffect(Unit) { delay(60); runCatching { requester.requestFocus() } }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    DialogCard(560.dp, onDismiss) {
        val focus = remember { FocusRequester() }
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RhButton(tr("Cancel"), onDismiss, Modifier.focusRequester(focus))
            RhButton(confirm, onConfirm, primary = true)
        }
        InitialFocus(focus)
    }
}

@Composable
private fun OptionRow(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FocusSurface(onClick, modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp), container = RH.SurfaceHi, focusedContainer = Color(0xFF383838), focusedScale = 1.01f) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
        )
    }
}

@Composable
fun ChoiceDialog(title: String, options: List<String>, onDismiss: () -> Unit, onChoose: (Int) -> Unit) {
    DialogCard(560.dp, onDismiss) {
        val focus = remember { FocusRequester() }
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(options) { index, label ->
                OptionRow(label, { onChoose(index) }, if (index == 0) Modifier.focusRequester(focus) else Modifier)
            }
        }
        InitialFocus(focus)
    }
}

private val english = listOf("1234567890", "qwertyuiop", "asdfghjkl", "zxcvbnm", "-_.,()&'!:")
private val arabic = listOf("1234567890", "ضصثقفغعهخحجد", "شسيبلاتنمكط", "ئءؤرىةوزظذ", "أإآ-_.,()")

/**
 * On-screen keyboard for controller players. A physical keyboard types into the same field.
 * [done] is what the Start button and Enter on the Done key do.
 */
@Composable
fun Keyboard(value: String, onChange: (String) -> Unit, first: FocusRequester, doneLabel: String, onDone: () -> Unit) {
    val hub = LocalInput.current
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
    var arabicKeys by remember { mutableStateOf(I18n.language == AppLanguage.ARABIC) }
    var upper by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val typing = Typing(
            type = { change(current + it) },
            delete = { change(current.dropLast(1)) },
            done = { done() },
        )
        hub.typing.add(typing)
        onDispose { hub.typing.remove(typing) }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            val rows = if (arabicKeys) arabic else english
            rows.forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    row.forEachIndexed { i, c ->
                        val label = if (upper && !arabicKeys) c.uppercase() else c.toString()
                        Key(label, if (r == 1 && i == 0) Modifier.focusRequester(first) else Modifier) { change(current + label) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Key(if (arabicKeys) "ABC" else "عربي", width = 64.dp) { arabicKeys = !arabicKeys }
                Key("⇧", width = 52.dp) { upper = !upper }
                Key(tr("Space"), width = 150.dp) { change(current + " ") }
                Key("⌫", width = 64.dp) { change(current.dropLast(1)) }
                Key(tr("Clear"), width = 70.dp) { change("") }
                Key(doneLabel, width = 100.dp) { done() }
            }
        }
    }
}

@Composable
private fun Key(label: String, modifier: Modifier = Modifier, width: Dp = 36.dp, onClick: () -> Unit) {
    FocusSurface(onClick, modifier.size(width, 34.dp), shape = RoundedCornerShape(8.dp), container = RH.SurfaceHi, focusedContainer = Color.White, focusedContentColor = Color.Black, ring = false) {
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.align(Alignment.Center), maxLines = 1)
    }
}

@Composable
fun TextDialog(title: String, initial: String, hint: String? = null, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    DialogCard(600.dp, onDismiss) {
        val focus = remember { FocusRequester() }
        var value by remember { mutableStateOf(initial) }
        Text(title, style = MaterialTheme.typography.headlineSmall)
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = RH.TextDim)
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().background(RH.Bg, RoundedCornerShape(8.dp)).border(2.dp, Color.White, RoundedCornerShape(8.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                "$value▏",
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                maxLines = 2,
            )
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Keyboard(value, { value = it }, focus, tr("Save")) { onConfirm(value) }
        }
        Spacer(Modifier.height(12.dp))
        RhButton(tr("Cancel"), onDismiss)
        InitialFocus(focus)
    }
}

/** Controller-friendly folder picker: drives, then folders, then "Use this folder". */
@Composable
fun FolderDialog(title: String, initial: String, onDismiss: () -> Unit, onChoose: (File) -> Unit) {
    DialogCard(640.dp, onDismiss) {
        val focus = remember { FocusRequester() }
        var folder by remember { mutableStateOf(File(initial).takeIf { initial.isNotBlank() && it.isDirectory }) }
        val current = folder
        val children = remember(current) {
            if (current == null) File.listRoots().orEmpty().toList()
            else current.listFiles { f -> f.isDirectory && !f.isHidden && !f.name.startsWith('$') }
                .orEmpty().sortedBy { it.name.lowercase() }
        }
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(
            current?.slashPath() ?: tr("Drives"),
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
            color = RH.TextDim,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (current != null) {
                RhButton(tr("Use this folder"), { onChoose(current) }, primary = true)
                RhButton(tr("Up"), { folder = current.parentFile })
            }
            RhButton(tr("Cancel"), onDismiss, Modifier.focusRequester(focus))
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(children) { _, child ->
                OptionRow(child.name.ifEmpty { child.path }, { folder = child })
            }
        }
        // The focused folder row disappears when moving to another folder, so take focus again.
        LaunchedEffect(current) { delay(60); runCatching { focus.requestFocus() } }
    }
}
