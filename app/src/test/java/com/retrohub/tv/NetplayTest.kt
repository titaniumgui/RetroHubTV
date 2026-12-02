package com.retrohub.tv

import com.retrohub.tv.saves.Netplay
import com.retrohub.tv.saves.ProfileConfig
import org.junit.Assert.assertTrue
import org.junit.Test

class NetplayTest {
    private val base = ProfileConfig.build("/s", "/t", autoLoad = true, includeConfig = "/user.cfg")

    @Test fun hostingSettingsComeBeforeTheUsersConfig() {
        val lines = Netplay.adjustConfig(base, Netplay.Host(public = false), "Sam").trim().lines()
        assertTrue("savestate_auto_save = \"false\"" in lines)
        assertTrue("savestate_auto_save = \"true\"" !in lines)
        assertTrue("netplay_nickname = \"Sam\"" in lines)
        assertTrue("netplay_public_announce = \"false\"" in lines)
        assertTrue(lines.last().startsWith("#include"))
    }

    @Test fun joiningFillsInTheAddress() {
        val text = Netplay.adjustConfig(base, Netplay.Join(Netplay.parseAddress("10.0.0.5:6000")!!))
        assertTrue(text.contains("netplay_ip_address = \"10.0.0.5\""))
        assertTrue(text.contains("netplay_ip_port = \"6000\""))
    }
}
