package com.retrohub.desktop.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.retrohub.tv.data.ProfileEntity
import com.retrohub.tv.i18n.AppLanguage
import com.retrohub.tv.i18n.I18n
import com.retrohub.tv.i18n.tr
import com.retrohub.tv.ui.Screen

@Composable
fun ProfilesScreen(model: AppModel, screen: Screen.Profiles) {
    val profilesOrNull by model.profiles.collectAsState()
    val profiles = profilesOrNull.orEmpty()
    val settings by model.settings.collectAsState()
    var adding by remember { mutableStateOf(false) }
    var actionsFor by remember { mutableStateOf<ProfileEntity?>(null) }
    var renaming by remember { mutableStateOf<ProfileEntity?>(null) }
    var deleting by remember { mutableStateOf<ProfileEntity?>(null) }
    val memory = rememberFocus(model, screen.key, "p:${settings.currentProfileId}", profilesOrNull != null)

    Column(Modifier.fillMaxSize().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BrandMark()
        Spacer(Modifier.height(48.dp))
        Text(if (screen.manage) tr("Manage profiles") else tr("Who's playing?"), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(8.dp))
        Text(
            if (screen.manage) tr("Select a profile to rename, recolour or delete it.") else tr("Each profile keeps its own favourites, history and save games."),
            style = MaterialTheme.typography.bodyLarge, color = RH.TextDim,
        )
        Spacer(Modifier.height(36.dp))
        LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 40.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(36.dp, Alignment.CenterHorizontally)) {
            items(profiles, key = { it.id }) { p ->
                ProfileTile(p.name, Modifier.remembered(memory, "p:${p.id}"), p.id == settings.currentProfileId, { Avatar(p, 128.dp) }) {
                    if (screen.manage) actionsFor = p else model.selectProfile(p.id)
                }
            }
            item("add") {
                ProfileTile(tr("Add profile"), Modifier.remembered(memory, "add"), false, {
                    Box(Modifier.size(128.dp).border(2.dp, RH.Line, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = RH.TextDim, modifier = Modifier.size(36.dp))
                    }
                }) { adding = true }
            }
        }
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RhButton(
                if (screen.manage) tr("Done") else tr("Manage profiles"),
                { model.replaceTop(Screen.Profiles(manage = !screen.manage)) },
                Modifier.remembered(memory, "manage"),
            )
        }
    }

    if (adding) {
        TextDialog(tr("New profile"), "", tr("Name shown on the dashboard."), { adding = false }) { model.addProfile(it); adding = false }
    }
    actionsFor?.let { p ->
        ChoiceDialog(p.name, listOf(tr("Rename"), tr("Change colour"), tr("Delete")), { actionsFor = null }) { i ->
            actionsFor = null
            when (i) {
                0 -> renaming = p
                1 -> model.recolorProfile(p)
                2 -> deleting = p
            }
        }
    }
    renaming?.let { p ->
        TextDialog(tr("Rename profile"), p.name, null, { renaming = null }) { model.renameProfile(p, it); renaming = null }
    }
    deleting?.let { p ->
        ConfirmDialog(
            tr("Delete {0}?", p.name),
            tr("Removes this profile's favourites and play history. Its save files stay on storage in the RetroHub profiles folder."),
            tr("Delete"),
            { deleting = null },
        ) {
            model.deleteProfile(p)
            deleting = null
        }
    }
}

@Composable
private fun ProfileTile(name: String, modifier: Modifier, current: Boolean, avatar: @Composable () -> Unit, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FocusSurface(onClick, modifier, shape = CircleShape, container = Color.Transparent, focusedContainer = Color.Transparent, focusedScale = 1.08f) {
            Box(Modifier.padding(7.dp)) { avatar() }
        }
        Spacer(Modifier.height(10.dp))
        Text(name, style = MaterialTheme.typography.titleMedium)
        if (current) Text(tr("Current"), style = MaterialTheme.typography.labelSmall, color = RH.TextFaint)
    }
}

/** Shown before anything else on a fresh install, so its own text is in both languages. */
@Composable
fun LanguageScreen(model: AppModel) {
    val settings by model.settings.collectAsState()
    val chosen = AppLanguage.fromCode(settings.language)
    val memory = rememberFocus(model, "language", "lang:${(chosen ?: I18n.deviceLanguage()).code}")

    Column(Modifier.fillMaxSize().padding(top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BrandMark()
        Spacer(Modifier.height(56.dp))
        Text("Choose your language", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(6.dp))
        Text("اختر لغتك", style = MaterialTheme.typography.headlineMedium, color = RH.TextDim)
        Spacer(Modifier.height(44.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            AppLanguage.entries.forEach { lang ->
                FocusSurface({ model.chooseLanguage(lang) }, Modifier.remembered(memory, "lang:${lang.code}").size(300.dp, 168.dp), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(lang.nativeName, style = MaterialTheme.typography.headlineLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(lang.altName, style = MaterialTheme.typography.bodyLarge, color = RH.TextDim)
                        if (lang == chosen) Text("✓ " + tr("Current"), style = MaterialTheme.typography.labelMedium, color = RH.Ok)
                    }
                }
            }
        }
        Spacer(Modifier.height(40.dp))
        val hint = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content, textAlign = TextAlign.Center)
        Text("You can change this later in Settings.", style = hint, color = RH.TextFaint)
        Text("يمكنك تغييرها لاحقًا من الإعدادات.", style = hint, color = RH.TextFaint)
    }
}
