package com.drxcos.app

/** First user-facing plugin: update the signed-in account's Discord display name. */
object ProfileUpdaterPlugin {
    fun updateDisplayName(name: String, callback: (Result<DiscordProfile>) -> Unit) {
        DiscordOAuth.updateGlobalName(name, callback)
    }
}
