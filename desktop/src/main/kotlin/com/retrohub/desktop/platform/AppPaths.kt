package com.retrohub.desktop.platform

import java.io.File

/** Everything RetroHub writes lives in %APPDATA%\RetroHubTV (RETROHUB_HOME overrides it, for testing). */
object AppPaths {
    val home: File = (System.getenv("RETROHUB_HOME")?.takeIf { it.isNotBlank() }?.let { File(it) }
        ?: File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "RetroHubTV"))
        .apply { mkdirs() }

    val database get() = File(home, "retrohub.db")
    val settings get() = File(home, "settings.properties")
    val art get() = File(home, "art")
    val rdb get() = File(home, "rdb")
    val profiles get() = File(home, "profiles")
    val retroArchLog get() = File(home, "retroarch.log")

    fun profileDir(profileId: Long) = File(profiles, profileId.toString())
    fun statesDir(profileId: Long) = File(profileDir(profileId), "states")
    fun savesDir(profileId: Long) = File(profileDir(profileId), "saves")
}

/** RetroHub stores game paths with forward slashes on every platform. */
fun File.slashPath(): String = absoluteFile.invariantSeparatorsPath
