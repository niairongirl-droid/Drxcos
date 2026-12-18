package com.drxcos.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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

private val Background = Color(0xFF090711)
private val SurfaceDark = Color(0xFF171322)
private val Purple = Color(0xFF9B5CFF)
private val Muted = Color(0xFFAAA2B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DrxcosApp() }
    }
}

private enum class Screen(val label: String) {
    Home("Home"), Modules("Modules"), Themes("Themes"), Profile("Profile")
}

@Composable
private fun DrxcosApp() {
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
                Screen.Home -> HomeScreen(Modifier.padding(padding))
                Screen.Modules -> ModulesScreen(Modifier.padding(padding))
                Screen.Themes -> ThemesScreen(Modifier.padding(padding))
                Screen.Profile -> ProfileScreen(Modifier.padding(padding))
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
private fun HomeScreen(modifier: Modifier = Modifier) {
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
                Text("VERSION 0.1.0 • EARLY BUILD", color = Color(0xFFC18AFF), fontSize = 10.sp)
            }
        }
        SectionTitle("QUICK ACCESS")
        FeatureCard(Icons.Default.Extension, "Modules", "Explore planned add-ons and tools")
        FeatureCard(Icons.Default.Palette, "Themes", "Choose the look of your workspace")
        FeatureCard(Icons.Default.AutoAwesome, "Activity Studio", "Design and preview activity cards")
        SectionTitle("CONNECTION")
        InfoCard("Discord connection", "Not connected yet. Sign-in will use Discord's official authorization flow.")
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
        InfoCard("Module system", "These switches control the local demo interface. Connected Discord features will be added after the official authorization flow is configured.")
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
private fun ProfileScreen(modifier: Modifier = Modifier) {
    Page(modifier) {
        PageHeading("Profile", "Discord account features will appear here.")
        InfoCard("Account status", "Not connected")
        InfoCard("Discord application", "Application ID: ${BuildConfig.DISCORD_APPLICATION_ID}")
        InfoCard("Next step", "OAuth sign-in is not active yet. The redirect URI and official authorization flow must be configured before connecting an account.")
        InfoCard("Security", "DRXCOS will use Discord OAuth2 and supported public APIs. It will never ask for your Discord password or user token. Keep the Client Secret private and out of the APK.")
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
