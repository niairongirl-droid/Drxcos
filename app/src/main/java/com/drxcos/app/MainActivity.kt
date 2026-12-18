package com.drxcos.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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

private val Background = Color(0xFF090711)
private val SurfaceDark = Color(0xFF171322)
private val Purple = Color(0xFF9B5CFF)
private val Muted = Color(0xFFAAA2B8)

class MainActivity : ComponentActivity() {
    private var discordProfile by mutableStateOf<DiscordProfile?>(null)
    private var discordMessage by mutableStateOf("Not connected")
    private var connecting by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DrxcosApp(
                discordProfile = discordProfile,
                discordMessage = discordMessage,
                connecting = connecting,
                onConnectDiscord = { connectDiscord() },
                onDisconnectDiscord = {
                    discordProfile = null
                    discordMessage = "Not connected"
                }
            )
        }
        intent?.data?.let { handleDiscordCallback(it) }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.let { handleDiscordCallback(it) }
    }

    private fun connectDiscord() {
        connecting = true
        try {
            startActivity(DiscordOAuth.authorizationIntent(this))
        } catch (error: Exception) {
            connecting = false
            discordMessage = "Couldn't open Discord authorization."
        }
    }

    private fun handleDiscordCallback(uri: android.net.Uri) {
        connecting = true
        val handled = DiscordOAuth.handleCallback(uri) { result ->
            runOnUiThread {
                result.fold(
                    onSuccess = {
                        discordProfile = it
                        discordMessage = "Connected"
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
}

private enum class Screen(val label: String) {
    Home("Home"), Modules("Modules"), Themes("Themes"), Profile("Profile")
}

@Composable
private fun DrxcosApp(
    discordProfile: DiscordProfile?,
    discordMessage: String,
    connecting: Boolean,
    onConnectDiscord: () -> Unit,
    onDisconnectDiscord: () -> Unit
) {
    var selected by remember { mutableStateOf(Screen.Home) }
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Background,
            surface = SurfaceDark,
            primary = Purple,
            secondary = Color(0xFFC18AFF)
        )
    ) {
        Scaffold(
            containerColor = Background,
            bottomBar = {
                NavigationBar(containerColor = SurfaceDark, contentColor = Purple) {
                    Screen.entries.forEach { screen ->
                        val icon = when (screen) {
                            Screen.Home -> Icons.Default.Home
                            Screen.Modules -> Icons.Default.Extension
                            Screen.Themes -> Icons.Default.Palette
                            Screen.Profile -> Icons.Default.Person
                        }
                        NavigationBarItem(
                            selected = selected == screen,
                            onClick = { selected = screen },
                            icon = { Icon(icon, contentDescription = screen.label) },
                            label = { Text(screen.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Purple,
                                selectedTextColor = Color.White,
                                indicatorColor = Color(0xFF302044),
                                unselectedIconColor = Muted,
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }
        ) { padding ->
            when (selected) {
                Screen.Home -> HomeScreen(Modifier.padding(padding), discordProfile, discordMessage)
                Screen.Modules -> ModulesScreen(Modifier.padding(padding))
                Screen.Themes -> ThemesScreen(Modifier.padding(padding))
                Screen.Profile -> ProfileScreen(
                    Modifier.padding(padding), discordProfile, discordMessage, connecting,
                    onConnectDiscord, onDisconnectDiscord
                )
            }
        }
    }
}

@Composable
private fun Page(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxSize().background(Background).padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content
    )
}

@Composable
private fun HomeScreen(modifier: Modifier = Modifier, profile: DiscordProfile?, message: String) {
    Page(modifier) {
        Text("DRXCOS", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black)
        Text("YOUR DISCORD COMPANION", color = Purple, fontSize = 11.sp, letterSpacing = 2.sp)
        Box(
            Modifier.fillMaxWidth().background(
                Brush.linearGradient(listOf(Color(0xFF392052), Color(0xFF171322))),
                RoundedCornerShape(24.dp)
            ).padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("WELCOME TO DRXCOS", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("A customizable Discord companion built for your setup.", color = Muted)
                Text("VERSION 0.2.0 • EARLY BUILD", color = Color(0xFFC18AFF), fontSize = 10.sp)
            }
        }
        SectionTitle("QUICK ACCESS")
        FeatureCard(Icons.Default.Extension, "Modules", "Explore planned add-ons and tools")
        FeatureCard(Icons.Default.Palette, "Themes", "Choose the look of your workspace")
        FeatureCard(Icons.Default.AutoAwesome, "Activity Studio", "Design and preview activity cards")
        SectionTitle("DISCORD ACCOUNT")
        if (profile != null) DiscordAccountCard(profile)
        else InfoCard("Discord connection", if (message == "Not connected") "Connect Discord from the Profile tab." else message)
    }
}

@Composable
private fun ModulesScreen(modifier: Modifier = Modifier) {
    var profileTools by remember { mutableStateOf(true) }
    var activityStudio by remember { mutableStateOf(true) }
    var chatUtilities by remember { mutableStateOf(false) }
    Page(modifier) {
        PageHeading("Modules", "Turn workspace features on or off.")
        ModuleToggle("Profile tools", "Profile layout and customization previews", profileTools) { profileTools = it }
        ModuleToggle("Activity Studio", "Create and preview activity cards", activityStudio) { activityStudio = it }
        ModuleToggle("Chat utilities", "A home for supported Discord API features", chatUtilities) { chatUtilities = it }
        InfoCard("Module system", "These are local feature switches. Future integrations will use supported Discord APIs; this app does not modify the official Discord app.")
    }
}

@Composable
private fun ModuleToggle(title: String, subtitle: String, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
        Switch(checked = enabled, onCheckedChange = onChange)
    }
}

@Composable
private fun ThemesScreen(modifier: Modifier = Modifier) {
    var active by remember { mutableStateOf("Midnight Purple") }
    Page(modifier) {
        PageHeading("Themes", "Pick a visual style.")
        listOf("Midnight Purple", "Obsidian", "Violet Glow").forEach { name ->
            Row(
                Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(16.dp))
                    .clickable { active = name }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(38.dp).background(
                    Brush.linearGradient(listOf(Purple, Color(0xFF241333))),
                    RoundedCornerShape(12.dp)
                ))
                Spacer(Modifier.width(12.dp))
                Text(name, color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (active == name) Icon(Icons.Default.CheckCircle, null, tint = Purple)
            }
        }
        Text("Selected: $active", color = Muted)
    }
}

@Composable
private fun ProfileScreen(
    modifier: Modifier = Modifier,
    profile: DiscordProfile?,
    message: String,
    connecting: Boolean,
    onConnectDiscord: () -> Unit,
    onDisconnectDiscord: () -> Unit
) {
    Page(modifier) {
        PageHeading("Profile", "Your linked Discord account.")
        if (profile != null) DiscordAccountCard(profile) else InfoCard("Account status", message)
        if (profile == null) {
            Button(
                onClick = onConnectDiscord,
                enabled = !connecting,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Purple)
            ) { Text(if (connecting) "Waiting for Discord..." else "Connect Discord") }
        } else {
            OutlinedButton(
                onClick = onDisconnectDiscord,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF8A9A))
            ) { Text("Disconnect") }
        }
        InfoCard("Discord application", "Application ID: ${BuildConfig.DISCORD_APPLICATION_ID}")
        InfoCard("Permissions", "DRXCOS requests only identify to read your basic Discord profile.")
        InfoCard("Security", "OAuth2 uses PKCE. The access token is held in memory only and is not written to storage.")
    }
}

@Composable
private fun DiscordAccountCard(profile: DiscordProfile) {
    Row(
        Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(18.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (profile.avatarUrl != null) {
            AsyncImage(
                model = profile.avatarUrl,
                contentDescription = "Discord profile picture",
                modifier = Modifier.size(58.dp).background(Color(0xFF302044), CircleShape)
            )
        } else {
            Box(Modifier.size(58.dp).background(Color(0xFF302044), CircleShape), contentAlignment = Alignment.Center) {
                Text(profile.displayName.take(1).uppercase(), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(profile.displayName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("@${profile.username}", color = Muted, fontSize = 12.sp)
            Text("DISCORD CONNECTED", color = Color(0xFF8BE0AE), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PageHeading(title: String, subtitle: String) {
    Text(title, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
    Text(subtitle, color = Muted)
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, color = Purple, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
}

@Composable
private fun FeatureCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Row(
        Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Purple, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
        Text(body, color = Muted, fontSize = 13.sp)
    }
}
