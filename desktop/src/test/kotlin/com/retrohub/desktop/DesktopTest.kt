package com.retrohub.desktop

import com.retrohub.desktop.platform.GameDiscovery
import com.retrohub.desktop.platform.Launcher
import com.retrohub.desktop.platform.RetroArch
import com.retrohub.tv.detect.Discovery
import com.retrohub.tv.i18n.AppLanguage
import com.retrohub.tv.i18n.I18n
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DesktopTest {
    @Test fun netplayAddressesAreChecked() {
        val parse = com.retrohub.tv.saves.Netplay.Companion::parseAddress
        assertTrue(parse("192.168.1.5") == "192.168.1.5")
        assertTrue(parse(" my-pc.local:6000 ") == "my-pc.local|6000")
        assertTrue(parse("fe80::1:2") == "fe80::1:2")
        // Nothing that RetroArch could read as another option.
        assertTrue(parse("--menu") == null && parse("a b") == null && parse("") == null)
    }

    @Test fun netplayDoesNotReplaceTheAutoSave() {
        val netplay = com.retrohub.tv.saves.Netplay.Host(public = false)
        val text = com.retrohub.tv.saves.Netplay.adjustConfig(Launcher.appendConfigText(null, null, autoLoad = false, exitCombo = 7), netplay)
        assertTrue(text.contains("savestate_auto_save = \"false\""))
        assertTrue(!text.contains("savestate_auto_save = \"true\""))
        assertTrue(text.contains("netplay_public_announce = \"false\""))
    }


    @Test fun launchSettingsAreNeverSavedIntoTheUsersConfig() {
        val text = Launcher.appendConfigText(File("saves"), File("states"), autoLoad = false, exitCombo = 7)
        assertTrue(text.contains("config_save_on_exit = \"false\""))
        assertTrue(text.contains("savestate_auto_load = \"false\""))
        assertTrue(text.contains("input_quit_gamepad_combo = \"7\""))
        assertTrue(text.contains("quit_press_twice = \"false\""))
        assertFalse(text.contains("#include"))
    }

    @Test fun withoutProfileSavesRetroArchKeepsItsOwnFolders() {
        val text = Launcher.appendConfigText(null, null, autoLoad = true, exitCombo = 0)
        assertFalse(text.contains("savefile_directory"))
        assertFalse(text.contains("savestate_auto"))
        assertTrue(text.contains("config_save_on_exit = \"false\""))
    }

    @Test fun androidCoreNamesMapToWindowsCores() {
        assertEquals("mupen64plus_next", RetroArch.windowsCoreId("mupen64plus_next_gles3"))
        assertEquals("pcsx_rearmed", RetroArch.windowsCoreId("pcsx_rearmed"))
        assertEquals("snes9x", Discovery.coreNameFromPath("C:/RetroArch/cores/snes9x_libretro.dll"))
    }

    @Test fun installedCoreWinsOverTheRecommendation() {
        assertEquals("swanstation", RetroArch.chooseCore("Sony - PlayStation", null, listOf("swanstation")))
        assertEquals("pcsx_rearmed", RetroArch.chooseCore("Sony - PlayStation", null, emptyList()))
        assertEquals("mednafen_psx", RetroArch.chooseCore("Sony - PlayStation", "mednafen_psx", listOf("mednafen_psx", "pcsx_rearmed")))
    }

    @Test fun retroArchRelativePathsResolveAgainstItsFolder() {
        val root = File("C:/RetroArch-Win64")
        assertEquals(File(root, "cores"), RetroArch.resolve(":\\cores", root))
        assertEquals(File("D:/roms"), RetroArch.resolve("D:/roms", root))
        assertEquals(null, RetroArch.resolve("default", root))
    }

    @Test fun onlyArchiveMembersAreSplitAtHash() {
        assertEquals("D:\\roms\\a.zip", GameDiscovery.fileOnDisk("D:\\roms\\a.zip#a.nes"))
        assertEquals("D:\\roms\\Game #2.sfc", GameDiscovery.fileOnDisk("D:\\roms\\Game #2.sfc"))
    }

    /** Every tr()/trCount() in the Windows app must have an Arabic translation. */
    @Test fun everyStringHasAnArabicTranslation() {
        val literal = Regex(""""((?:[^"\\]|\\.)*)"""")
        val trCall = Regex("""(?<![\w.])tr\(\s*("(?:[^"\\]|\\.)*"(?:\s*\+\s*"(?:[^"\\]|\\.)*")*)""")
        val countCall = Regex("""(?<![\w.])trCount\([^,"]+,\s*"((?:[^"\\]|\\.)*)",\s*"((?:[^"\\]|\\.)*)"""")
        fun unescape(s: String) = s.replace("\\\"", "\"").replace("\\$", "$").replace("\\\\", "\\")

        val sources = File("src/main/kotlin").walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue(sources.isNotEmpty())
        val missing = LinkedHashSet<String>()
        for (file in sources) {
            val text = file.readText()
            trCall.findAll(text).forEach { m ->
                val key = literal.findAll(m.groupValues[1]).joinToString("") { unescape(it.groupValues[1]) }
                if (I18n.lookup(key, AppLanguage.ARABIC) == key) missing += key
            }
            countCall.findAll(text).forEach { m ->
                val one = unescape(m.groupValues[1])
                val other = unescape(m.groupValues[2])
                if (I18n.plural(5, one, other, AppLanguage.ARABIC) == other.replace("{0}", "5")) missing += "plural: $other"
            }
        }
        assertTrue("Missing Arabic translations:\n" + missing.joinToString("\n"), missing.isEmpty())
    }
}
