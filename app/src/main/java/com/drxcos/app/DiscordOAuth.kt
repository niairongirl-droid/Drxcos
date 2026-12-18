package com.drxcos.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

data class DiscordProfile(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String?
)

object DiscordOAuth {
    private const val APP_ID = "1583622459087654935"
    private const val REDIRECT_URI = "discord-$APP_ID:/authorize/callback"
    private var pendingState: String? = null
    private var pendingVerifier: String? = null
    @Volatile private var activeAccessToken: String? = null

    fun disconnect() {
        activeAccessToken = null
        pendingState = null
        pendingVerifier = null
    }

    fun authorizationIntent(context: Context): Intent {
        val random = SecureRandom()
        val verifierBytes = ByteArray(32).also(random::nextBytes)
        val verifier = Base64.encodeToString(verifierBytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val stateBytes = ByteArray(24).also(random::nextBytes)
        val state = Base64.encodeToString(stateBytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val challengeBytes = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        val challenge = Base64.encodeToString(challengeBytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        pendingState = state
        pendingVerifier = verifier
        val url = Uri.parse("https://discord.com/oauth2/authorize").buildUpon()
            .appendQueryParameter("client_id", APP_ID)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("scope", "identify")
            .appendQueryParameter("state", state)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .build()
        return Intent(Intent.ACTION_VIEW, url)
    }

    fun handleCallback(uri: Uri, callback: (Result<DiscordProfile>) -> Unit): Boolean {
        if (uri.scheme != "discord-$APP_ID") return false
        val expectedState = pendingState
        val verifier = pendingVerifier
        pendingState = null
        pendingVerifier = null
        if (expectedState == null || verifier == null || uri.getQueryParameter("state") != expectedState) {
            callback(Result.failure(IllegalStateException("Sign-in could not be verified. Please try again.")))
            return true
        }
        if (uri.getQueryParameter("error") != null) {
            callback(Result.failure(IllegalStateException("Discord sign-in was cancelled or denied.")))
            return true
        }
        val code = uri.getQueryParameter("code")
        if (code.isNullOrBlank()) {
            callback(Result.failure(IllegalStateException("Discord did not return an authorization code.")))
            return true
        }
        Thread {
            val result = try {
                val form = listOf(
                    "client_id" to APP_ID,
                    "grant_type" to "authorization_code",
                    "code" to code,
                    "redirect_uri" to REDIRECT_URI,
                    "code_verifier" to verifier
                ).joinToString("&") { (key, value) -> "${enc(key)}=${enc(value)}" }
                val tokenConnection = (URL("https://discord.com/api/v10/oauth2/token").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    connectTimeout = 15000
                    readTimeout = 15000
                }
                tokenConnection.outputStream.use { it.write(form.toByteArray(Charsets.UTF_8)) }
                val tokenStatus = tokenConnection.responseCode
                val tokenBody = (if (tokenStatus in 200..299) tokenConnection.inputStream else tokenConnection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                tokenConnection.disconnect()
                if (tokenStatus !in 200..299) throw IllegalStateException("Discord rejected the token exchange.")
                val accessToken = JSONObject(tokenBody).getString("access_token")
                activeAccessToken = accessToken
                val user = fetchCurrentUser(accessToken)
                Result.success(user)
            } catch (error: Exception) {
                activeAccessToken = null
                Result.failure<DiscordProfile>(error)
            }
            callback(result)
        }.start()
        return true
    }

    fun testCurrentConnection(callback: (Result<String>) -> Unit) {
        val token = activeAccessToken
        if (token.isNullOrBlank()) {
            callback(Result.failure(IllegalStateException("Connect Discord first.")))
            return
        }
        Thread {
            val result = try {
                val user = fetchCurrentUser(token)
                Result.success("@${user.username}")
            } catch (error: Exception) {
                Result.failure<String>(error)
            }
            callback(result)
        }.start()
    }

    private fun fetchCurrentUser(accessToken: String): DiscordProfile {
        val connection = (URL("https://discord.com/api/v10/users/@me").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $accessToken")
            connectTimeout = 15000
            readTimeout = 15000
        }
        val status = connection.responseCode
        val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        connection.disconnect()
        if (status !in 200..299) throw IllegalStateException("Discord profile request failed (HTTP $status). Reconnect if your session expired.")
        val user = JSONObject(body)
        val userId = user.getString("id")
        val username = user.optString("username", "Discord user")
        val displayName = user.optString("global_name").ifBlank { username }
        val avatarHash = user.optString("avatar").takeIf { it.isNotBlank() && it != "null" }
        val avatarUrl = avatarHash?.let { "https://cdn.discordapp.com/avatars/$userId/$it.png?size=128" }
        return DiscordProfile(userId, username, displayName, avatarUrl)
    }

    private fun enc(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
}
