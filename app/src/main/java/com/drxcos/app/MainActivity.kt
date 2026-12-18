package com.drxcos.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

private val Background = Color(0xFF090610)
private val SurfaceDark = Color(0xFF191222)
private val Purple = Color(0xFFB56CFF)
private val Muted = Color(0xFFAAA2B8)

class MainActivity : ComponentActivity() {
    private var discordProfile by mutableStateOf<DiscordProfile?>(null)
    private var discordMessage by mutableStateOf("Not connected")
    private var connecting by mutableStateOf(false)
    private var testMessage by mutableStateOf("Not tested yet")
    private var profileUpdateMessage by mutableStateOf("Edit your display name and apply it to Discord.")
    private var updatingProfile by mutableStateOf(false)
    private var testing by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DiscordOAuth.initialize(applicationContext)
        setContent {
            DrxcosDiscordApp(
                profile = discordProfile,
                connectionMessage = discordMessage,
                connecting = connecting,
                testMessage = testMessage,
                testing = testing,
                profileUpdateMessage = profileUpdateMessage,
                updatingProfile = updatingProfile,
                onUpdateProfile = { updateProfile(it) },
                onReconnect = { DiscordOAuth.disconnect(); discordProfile = null; connectDiscord() },
                onConnect = { connectDiscord() },
                onDisconnect = {
                    DiscordOAuth.disconnect()
                    discordProfile = null
                    discordMessage = "Not connected"
                    testMessage = "Not tested yet"
                },
                onTest = { runConnectionTest() }
            )
        }
        val callbackUri = intent?.data
        if (callbackUri != null) handleDiscordCallback(callbackUri) else restoreDiscordSession()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.let { handleDiscordCallback(it) }
    }

    private fun restoreDiscordSession() {
        connecting = true
        discordMessage = "Restoring saved Discord connection…"
        DiscordOAuth.restoreSession { result ->
            runOnUiThread {
                result.fold(
                    onSuccess = {
                        discordProfile = it
                        discordMessage = "Connected to Discord"
                        testMessage = "Saved session restored successfully."
                    },
                    onFailure = {
                        discordProfile = null
                        discordMessage = if (it.message?.contains("No saved Discord session") == true) {
                            "Not connected"
                        } else {
                            it.message ?: "Couldn't restore Discord session. Reconnect."
                        }
                    }
                )
                connecting = false
            }
        }
    }

    private fun connectDiscord() {
        connecting = true
        discordMessage = "Opening Discord authorization…"
        try {
            startActivity(DiscordOAuth.authorizationIntent(this))
        } catch (error: Exception) {
            connecting = false
            discordMessage = "Couldn't open Discord authorization. Check that a browser is installed."
        }
    }

    private fun handleDiscordCallback(uri: android.net.Uri) {
        connecting = true
        val handled = DiscordOAuth.handleCallback(uri) { result ->
            runOnUiThread {
                result.fold(
                    onSuccess = {
                        discordProfile = it
                        discordMessage = "Connected to Discord"
                        testMessage = "Ready to test the Discord API."
                    },
                    onFailure = {
                        discordProfile = null
                        discordMessage = it.message ?: "Connection failed"
                    }
                )
                connecting = false
            }
        }
        if (!handled) connecting = false
    }

    private fun updateProfile(name: String) {
        updatingProfile = true
        profileUpdateMessage = "Updating your Discord display name…"
        ProfileUpdaterPlugin.updateDisplayName(name) { result ->
            runOnUiThread {
                result.fold(
                    onSuccess = {
                        discordProfile = it
                        profileUpdateMessage = "UPDATED — Discord display name is now ${it.displayName}."
                    },
                    onFailure = { profileUpdateMessage = "NOT UPDATED — ${it.message ?: "Profile update failed"}" }
                )
                updatingProfile = false
            }
        }
    }

    private fun runConnectionTest() {
        testing = true
        testMessage = "Checking Discord API…"
        DiscordConnectionTestPlugin.run { result ->
            runOnUiThread {
                result.fold(
                    onSuccess = { testMessage = "PASS — Discord returned your account: $it" },
                    onFailure = { testMessage = "FAILED — ${it.message ?: "Discord API check failed"}" }
                )
                testing = false
            }
        }
    }
}

@Composable
private fun DrxcosDiscordApp(
    profile: DiscordProfile?,
    connectionMessage: String,
    connecting: Boolean,
    testMessage: String,
    testing: Boolean,
    profileUpdateMessage: String,
    updatingProfile: Boolean,
    onUpdateProfile: (String) -> Unit,
    onReconnect: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onTest: () -> Unit
) {
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Purple,
        secondary = Color(0xFFDBB2FF),
        background = Background,
        surface = SurfaceDark
    )) {
        Surface(Modifier.fillMaxSize(), color = Background) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text("DRXCOS", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("DISCORD COMPANION", color = Purple, fontSize = 11.sp, letterSpacing = 3.sp)
                Column(
                    Modifier.fillMaxWidth().background(
                        Brush.linearGradient(listOf(Color(0xFF38204D), SurfaceDark)),
                        RoundedCornerShape(22.dp)
                    ).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Discord connection", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Link your Discord account and verify the official Discord API connection.", color = Muted, fontSize = 13.sp)
                }
                Text("ACCOUNT", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                if (profile != null) {
                    Row(
                        Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(18.dp)).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (profile.avatarUrl != null) {
                            AsyncImage(profile.avatarUrl, contentDescription = "Discord avatar", modifier = Modifier.size(56.dp).background(Color(0xFF302044), CircleShape))
                        } else {
                            Box(Modifier.size(56.dp).background(Color(0xFF302044), CircleShape), contentAlignment = Alignment.Center) {
                                Text(profile.displayName.take(1).uppercase(), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(profile.displayName, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("@${profile.username}", color = Muted, fontSize = 12.sp)
                            Text("CONNECTED", color = Color(0xFF8BE0AE), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF8BE0AE))
                    }
                    OutlinedButton(onClick = onReconnect, modifier = Modifier.fillMaxWidth()) { Text("Reconnect with profile permission") }
                    OutlinedButton(onClick = onDisconnect, modifier = Modifier.fillMaxWidth()) { Text("Disconnect Discord") }
                } else {
                    Text(connectionMessage, color = Muted, fontSize = 13.sp)
                    Button(
                        onClick = onConnect,
                        enabled = !connecting,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Purple)
                    ) {
                        Icon(Icons.Default.Link, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (connecting) "Waiting for Discord…" else "Connect Discord")
                    }
                }
                Text("PLUGIN 01 • PERSONAL PROFILE UPDATER", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                var editedDisplayName by remember(profile?.id, profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
                Column(
                    Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(18.dp)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Discord display name", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("Change the display name shown on your Discord profile. This does not change your unique @username.", color = Muted, fontSize = 12.sp)
                    OutlinedTextField(
                        value = editedDisplayName,
                        onValueChange = { editedDisplayName = it.take(32) },
                        enabled = profile != null && !updatingProfile,
                        label = { Text("New display name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUpdateProfile(editedDisplayName) },
                        enabled = profile != null && !updatingProfile && editedDisplayName.trim().isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Purple)
                    ) { Text(if (updatingProfile) "Updating…" else "Update Discord profile") }
                    Text(profileUpdateMessage, color = if (profileUpdateMessage.startsWith("UPDATED")) Color(0xFF8BE0AE) else Muted, fontSize = 12.sp)
                    if (profile == null) Text("Connect Discord to use this plugin.", color = Muted, fontSize = 11.sp)
                }
                Text("CONNECTION DIAGNOSTIC", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Column(
                    Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(18.dp)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Discord API Connection Test", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Icon(Icons.Default.Refresh, null, tint = Purple)
                    }
                    Text("Checks the Discord API using your securely saved session and refreshes it when needed.", color = Muted, fontSize = 12.sp)
                    Button(
                        onClick = onTest,
                        enabled = profile != null && !testing,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Purple)
                    ) { Text(if (testing) "Testing…" else "Run connection test") }
                    Text(testMessage, color = if (testMessage.startsWith("PASS")) Color(0xFF8BE0AE) else Muted, fontSize = 12.sp)
                }
                Text("OAuth2 PKCE • encrypted refresh session • Android Keystore", color = Muted, fontSize = 10.sp)
                Text("DRXCOS is a companion app, not a modified Discord client.", color = Muted, fontSize = 10.sp)
            }
        }
    }
}
