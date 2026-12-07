package com.cinemo.data.sync.supabase

import android.content.Context
import com.cinemo.core.BuildConfig
import com.cinemo.data.preferences.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Result of checking role against Supabase's authenticated user endpoint. */
enum class AdminVerification { ADMIN, NON_ADMIN, NO_SESSION, UNVERIFIED }

internal fun roleResultFromVerifiedUser(
    body: String,
    expectedUserId: String,
    json: Json = Json { ignoreUnknownKeys = true }
): AdminVerification = runCatching {
    val root = json.parseToJsonElement(body).jsonObject
    val serverUserId = root["id"]?.jsonPrimitive?.contentOrNull
    if (serverUserId != expectedUserId) return@runCatching AdminVerification.UNVERIFIED
    val serverRole = root["app_metadata"]?.jsonObject?.get("role")?.jsonPrimitive?.contentOrNull
    if (serverRole == "admin") AdminVerification.ADMIN else AdminVerification.NON_ADMIN
}.getOrDefault(AdminVerification.UNVERIFIED)

/** Server-verifies the signed-in Supabase user before allowing admin-only app operations. */
class AdminRoleVerifier private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = PreferencesRepository.getInstance(appContext)
    private val auth = SupabaseSyncManager.getInstance(appContext)
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()

    @Volatile private var cachedToken: String? = null
    @Volatile private var cachedAtMs: Long = 0L
    @Volatile private var cachedResult: AdminVerification = AdminVerification.UNVERIFIED

    suspend fun isAdmin(): Boolean {
        val result = verifyRole()
        if (result == AdminVerification.NON_ADMIN) {
            // A confirmed non-admin who attempts an admin-only operation is denied and signed out.
            auth.signOut()
            invalidate()
        }
        return result == AdminVerification.ADMIN
    }

    suspend fun verifyRole(): AdminVerification = lock.withLock {
        val session = preferences.supabaseSession.firstOrNull() ?: return@withLock AdminVerification.NO_SESSION
        if (session.accessToken == cachedToken && System.currentTimeMillis() - cachedAtMs < CACHE_MS) {
            return@withLock cachedResult
        }
        val validToken = auth.tokenAuthenticator.getValidAccessToken()
            ?: return@withLock AdminVerification.UNVERIFIED
        val refreshed = preferences.supabaseSession.firstOrNull()
            ?: return@withLock AdminVerification.NO_SESSION
        if (refreshed.userId != session.userId || validToken.isBlank()) return@withLock AdminVerification.UNVERIFIED

        val result = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url("${BuildConfig.SUPABASE_URL.trimEnd('/')}/auth/v1/user")
                    .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .header("Authorization", "Bearer $validToken")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use AdminVerification.UNVERIFIED
                    roleResultFromVerifiedUser(response.body?.string().orEmpty(), refreshed.userId, json)
                }
            }.getOrDefault(AdminVerification.UNVERIFIED)
        }
        if (result != AdminVerification.UNVERIFIED) {
            cachedToken = validToken
            cachedAtMs = System.currentTimeMillis()
            cachedResult = result
        }
        result
    }

    fun invalidate() {
        cachedToken = null
        cachedAtMs = 0L
        cachedResult = AdminVerification.UNVERIFIED
    }

    companion object {
        const val ADMIN_ROLE = "admin"
        private const val CACHE_MS = 15_000L
        @Volatile private var instance: AdminRoleVerifier? = null

        fun getInstance(context: Context): AdminRoleVerifier = instance ?: synchronized(this) {
            instance ?: AdminRoleVerifier(context).also { instance = it }
        }
    }
}
