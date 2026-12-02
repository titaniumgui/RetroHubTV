package com.retrohub.tv.saves

/** How a game is played online, using RetroArch's own netplay. Shared by Android TV and Windows. */
sealed interface Netplay {
    /** [public] lists the session in RetroArch's lobby and goes through its relay server, so no port is opened. */
    data class Host(val public: Boolean) : Netplay

    /** [address] as returned by [parseAddress]. */
    data class Join(val address: String) : Netplay

    /** The player picks a session from RetroArch's own Netplay menu. */
    data object Browse : Netplay

    companion object {
        private val ADDRESS = Regex("[A-Za-z0-9\\[][A-Za-z0-9.\\-_:|=+/\\[\\]]*")

        /** "host", "host:port" or RetroArch's "host|port|session"; null if it can't be an address. */
        fun parseAddress(input: String): String? {
            val text = input.trim()
            if (!ADDRESS.matches(text)) return null
            // One colon separates a port; more than one is an IPv6 address.
            return if (text.count { it == ':' } == 1 && '|' !in text) text.replace(':', '|') else text
        }

        /**
         * Netplay starts from the beginning of the game and must not replace the player's own auto-save.
         */
        fun adjustConfig(config: String, netplay: Netplay, nickname: String = ""): String {
            val added = buildList {
                // Set both even when RetroHub didn't: the player's own config may have them on.
                add("savestate_auto_save" to "false")
                add("savestate_auto_load" to "false")
                val nick = nickname.filter { it.isLetterOrDigit() || it in " _-." }.trim()
                if (nick.isNotEmpty()) add("netplay_nickname" to nick)
                when (netplay) {
                    is Host -> {
                        add("netplay_public_announce" to netplay.public.toString())
                        add("netplay_use_mitm_server" to netplay.public.toString())
                    }
                    is Join -> {
                        add("netplay_ip_address" to netplay.address.substringBefore('|'))
                        netplay.address.split('|').getOrNull(1)?.let { add("netplay_ip_port" to it) }
                    }
                    Browse -> Unit
                }
            }
            val lines = config.trimEnd().lines().filterNot { it.startsWith("savestate_auto_") }
            // Before the #include, so these win over the player's own settings.
            val at = lines.indexOfFirst { it.startsWith("#include") }.takeIf { it >= 0 } ?: lines.size
            return (lines.take(at) + added.map { (k, v) -> "$k = \"$v\"" } + lines.drop(at)).joinToString("\n", postfix = "\n")
        }
    }
}
