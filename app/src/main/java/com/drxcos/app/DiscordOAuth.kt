package com.drxcos.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class DiscordProfile(val id: String, val username: String, val displayName: String, val avatarUrl: String?)
private data class StoredDiscordSession(val accessToken: String, val refreshToken: String, val expiresAtMillis: Long)

object DiscordOAuth {
    private const val APP_ID = "1583622459087654935"
    private const val REDIRECT_URI = "discord-$APP_ID:/authorize/callback"
    private const val PREFS = "drxco_secure_session"
    private const val SESSION_KEY = "encrypted_session"
    private const val KEY_ALIAS = "drxco_discord_session_key"
    private const val TOKEN_URL = "https://discord.com/api/v10/oauth2/token"
    private const val USER_URL = "https://discord.com/api/v10/users/@me"
    private var appContext: Context? = null
    private var pendingState: String? = null
    private var pendingVerifier: String? = null
    @Volatile private var activeSession: StoredDiscordSession? = null

    fun initialize(context: Context) { appContext = context.applicationContext }

    @Synchronized fun disconnect() {
        activeSession = null
        pendingState = null
        pendingVerifier = null
        clearStoredSession()
    }

    fun restoreSession(callback: (Result<DiscordProfile>) -> Unit) {
        Thread {
            val result = try {
                val stored = readEncryptedSession()
                    ?: throw IllegalStateException("No saved Discord session. Connect Discord to begin.")
                val valid = if (stored.expiresAtMillis <= System.currentTimeMillis() + 60_000L) refreshSession(stored) else stored
                activeSession = valid
                if (valid !== stored) saveEncryptedSession(valid)
                Result.success(fetchCurrentUser(valid.accessToken))
            } catch (error: Exception) {
                if (error.message?.contains("No saved Discord session") != true) {
                    clearStoredSession()
                    activeSession = null
                }
                Result.failure<DiscordProfile>(error)
            }
            callback(result)
        }.start()
    }

    fun authorizationIntent(context: Context): Intent {
        initialize(context)
        val random = SecureRandom()
        val verifier = Base64.encodeToString(ByteArray(32).also(random::nextBytes), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val state = Base64.encodeToString(ByteArray(24).also(random::nextBytes), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val challengeBytes = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        val challenge = Base64.encodeToString(challengeBytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        pendingState = state
        pendingVerifier = verifier
        val url = Uri.parse("https://discord.com/oauth2/authorize").buildUpon()
            .appendQueryParameter("client_id", APP_ID)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("scope", "identify account.global_name.update")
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
                val form = listOf("client_id" to APP_ID, "grant_type" to "authorization_code", "code" to code,
                    "redirect_uri" to REDIRECT_URI, "code_verifier" to verifier)
                    .joinToString("&") { (key, value) -> "${enc(key)}=${enc(value)}" }
                val session = sessionFromTokenResponse(postTokenForm(form))
                saveEncryptedSession(session)
                activeSession = session
                Result.success(fetchCurrentUser(session.accessToken))
            } catch (error: Exception) {
                activeSession = null
                Result.failure<DiscordProfile>(error)
            }
            callback(result)
        }.start()
        return true
    }

    fun testCurrentConnection(callback: (Result<String>) -> Unit) {
        Thread {
            val result = try {
                val session = ensureValidSession()
                val user = try { fetchCurrentUser(session.accessToken) }
                catch (error: Exception) {
                    if (error.message?.contains("HTTP 401") == true) {
                        val refreshed = refreshSession(session)
                        activeSession = refreshed
                        saveEncryptedSession(refreshed)
                        fetchCurrentUser(refreshed.accessToken)
                    } else throw error
                }
                Result.success("@${user.username}")
            } catch (error: Exception) { Result.failure<String>(error) }
            callback(result)
        }.start()
    }


    fun updateGlobalName(name: String, callback: (Result<DiscordProfile>) -> Unit) {
        Thread {
            val result = try {
                val cleaned = name.trim()
                require(cleaned.length in 1..32) { "Display name must be between 1 and 32 characters." }
                val session = ensureValidSession()
                val connection = (URL("https://discord.com/api/v10/users/@me/account").openConnection() as HttpURLConnection).apply {
                    requestMethod = "PATCH"
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer ${session.accessToken}")
                    setRequestProperty("Content-Type", "application/json")
                    connectTimeout = 15000
                    readTimeout = 15000
                }
                val payload = JSONObject().put("global_name", cleaned).toString()
                connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val body = (if (status in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
                connection.disconnect()
                if (status == 401) throw IllegalStateException("Discord session expired. Reconnect and try again.")
                if (status == 403 || status == 404) throw IllegalStateException("Discord did not allow profile editing for this authorization. Reconnect and approve the profile-update permission; if it is still denied, this feature is unavailable for the app.")
                if (status !in 200..299) throw IllegalStateException("Discord profile update failed (HTTP $status).")
                val updated = JSONObject(body)
                val user = fetchCurrentUser(session.accessToken)
                Result.success(user.copy(displayName = updated.optString("global_name").ifBlank { cleaned }))
            } catch (error: Exception) {
                Result.failure<DiscordProfile>(error)
            }
            callback(result)
        }.start()
    }

    private fun ensureValidSession(): StoredDiscordSession {
        val current = activeSession ?: readEncryptedSession() ?: throw IllegalStateException("Connect Discord first.")
        val valid = if (current.expiresAtMillis <= System.currentTimeMillis() + 60_000L) refreshSession(current) else current
        activeSession = valid
        if (valid !== current) saveEncryptedSession(valid)
        return valid
    }

    private fun refreshSession(old: StoredDiscordSession): StoredDiscordSession {
        if (old.refreshToken.isBlank()) throw IllegalStateException("Discord session expired. Reconnect Discord.")
        val form = listOf("client_id" to APP_ID, "grant_type" to "refresh_token", "refresh_token" to old.refreshToken)
            .joinToString("&") { (key, value) -> "${enc(key)}=${enc(value)}" }
        return sessionFromTokenResponse(postTokenForm(form))
    }

    private fun sessionFromTokenResponse(json: JSONObject): StoredDiscordSession {
        val access = json.optString("access_token")
        val refresh = json.optString("refresh_token")
        val expiresIn = json.optLong("expires_in", 0L)
        if (access.isBlank() || refresh.isBlank() || expiresIn <= 0L)
            throw IllegalStateException("Discord did not return a valid refreshable session. Reconnect Discord.")
        return StoredDiscordSession(access, refresh, System.currentTimeMillis() + expiresIn * 1000L)
    }

    private fun postTokenForm(form: String): JSONObject {
        val connection = (URL(TOKEN_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connectTimeout = 15000
            readTimeout = 15000
        }
        connection.outputStream.use { it.write(form.toByteArray(Charsets.UTF_8)) }
        val status = connection.responseCode
        val body = (if (status in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        connection.disconnect()
        if (status !in 200..299) throw IllegalStateException(
            if (status == 400 || status == 401) "Discord could not refresh this session. Reconnect Discord."
            else "Discord token request failed (HTTP $status).")
        return JSONObject(body)
    }

    private fun fetchCurrentUser(accessToken: String): DiscordProfile {
        val connection = (URL(USER_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $accessToken")
            connectTimeout = 15000
            readTimeout = 15000
        }
        val status = connection.responseCode
        val body = (if (status in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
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

    private fun saveEncryptedSession(session: StoredDiscordSession) {
        val context = appContext ?: throw IllegalStateException("Secure storage is not initialized.")
        val json = JSONObject().apply {
            put("access", session.accessToken); put("refresh", session.refreshToken); put("expires", session.expiresAtMillis)
        }.toString()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(json.toByteArray(Charsets.UTF_8))
        val encoded = Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
        check(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(SESSION_KEY, encoded).commit()) {
            "Could not save the encrypted Discord session."
        }
    }

    private fun readEncryptedSession(): StoredDiscordSession? {
        val context = appContext ?: return null
        val encoded = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(SESSION_KEY, null) ?: return null
        return try {
            val packed = Base64.decode(encoded, Base64.NO_WRAP)
            require(packed.size > 12) { "Invalid encrypted session." }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, packed.copyOfRange(0, 12)))
            val json = JSONObject(String(cipher.doFinal(packed.copyOfRange(12, packed.size)), Charsets.UTF_8))
            StoredDiscordSession(json.getString("access"), json.getString("refresh"), json.getLong("expires"))
        } catch (error: Exception) {
            clearStoredSession()
            null
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    private fun clearStoredSession() {
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.remove(SESSION_KEY)?.apply()
    }

    private fun enc(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
}
