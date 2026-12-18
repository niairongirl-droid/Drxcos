package com.drxcos.app

/**
 * First real DRXCOS test plugin.
 * Verifies the active OAuth session by calling Discord's official current-user endpoint.
 */
object DiscordConnectionTestPlugin {
    fun run(callback: (Result<String>) -> Unit) {
        DiscordOAuth.testCurrentConnection(callback)
    }
}
