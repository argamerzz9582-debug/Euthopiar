package com.cinemo.app.plugin

import android.content.Context
import android.util.Log
import com.cinemo.core.BuildConfig
import com.cinemo.core.model.PluginManifest
import com.cinemo.core.js.isValidJsPluginCode
import com.cinemo.core.js.network.httpRequestRaw
import com.cinemo.data.sync.supabase.SupabaseSyncManager
import com.cinemo.data.sync.supabase.AdminRoleVerifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@Serializable
data class GlobalPluginRecord(
    val id: String,
    val name: String,
    val description: String = "",
    val version: String,
    val manifest: JsonElement,
    val enabled: Boolean,
    @SerialName("updated_at") val updatedAt: String? = null
)

internal fun catalogIdsToDisable(previouslyManagedIds: Set<String>, fetched: List<GlobalPluginRecord>): Set<String> {
    val enabledIds = fetched.asSequence().filter { it.enabled }.map { it.id }.toSet()
    return (previouslyManagedIds - enabledIds) + fetched.filterNot { it.enabled }.map { it.id }
}

/** RLS-backed public catalog plus authenticated admin CRUD and a Phoenix-protocol Realtime listener. */
class GlobalPluginCatalogRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("cinemo_global_plugin_catalog", Context.MODE_PRIVATE)
    private val auth = SupabaseSyncManager.getInstance(appContext)
    private val adminVerifier = AdminRoleVerifier.getInstance(appContext)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()
    private val realtimeClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()
    private val _records = MutableStateFlow(loadCache())
    val records: StateFlow<List<GlobalPluginRecord>> = _records.asStateFlow()
    private val listening = AtomicBoolean(false)
    @Volatile private var realtimeJob: Job? = null
    @Volatile private var socket: WebSocket? = null
    @Volatile private var heartbeatJob: Job? = null
    private val ref = AtomicInteger(0)

    private val baseUrl get() = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val tableUrl get() = "$baseUrl/rest/v1/global_plugins?select=id,name,description,version,manifest,enabled,updated_at&order=updated_at.desc"

    private fun loadCache(): List<GlobalPluginRecord> = runCatching {
        json.decodeFromString<List<GlobalPluginRecord>>(prefs.getString(CACHE_KEY, "[]") ?: "[]")
    }.getOrDefault(emptyList())

    private fun storeCache(items: List<GlobalPluginRecord>) {
        _records.value = items
        prefs.edit().putString(CACHE_KEY, json.encodeToString(items)).apply()
    }

    suspend fun refresh(): Result<List<GlobalPluginRecord>> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                val token = auth.tokenAuthenticator.getValidAccessToken()
                val request = Request.Builder()
                    .url(tableUrl)
                    .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .apply { if (!token.isNullOrBlank()) header("Authorization", "Bearer $token") }
                    .get().build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) error("Catalog refresh failed (HTTP ${response.code}).")
                    val body = response.body?.string().orEmpty()
                    val fetched = json.decodeFromString<List<GlobalPluginRecord>>(body)
                    storeCache(fetched)
                    reconcileDisabled(fetched)
                    Result.success(fetched)
                }
            }.getOrElse { error -> Result.failure(error) }
        }
    }

    suspend fun upsert(record: GlobalPluginRecord): Result<Unit> = withContext(Dispatchers.IO) {
        if (!adminVerifier.isAdmin()) return@withContext Result.failure(SecurityException("Admin role could not be verified by Supabase."))
        runCatching {
            require(record.id.matches(Regex("[A-Za-z0-9_-]{1,100}"))) { "Plugin ID must use letters, numbers, underscore, or hyphen." }
            require(record.name.isNotBlank() && record.name.length <= 160) { "Plugin name is required and must be at most 160 characters." }
            val token = auth.tokenAuthenticator.getValidAccessToken() ?: error("Sign in again to publish plugins.")
            val payload = """{"id":${json.encodeToString(record.id)},"name":${json.encodeToString(record.name)},"description":${json.encodeToString(record.description)},"version":${json.encodeToString(record.version)},"manifest":${json.encodeToString(record.manifest)},"enabled":${record.enabled}}"""
            val request = Request.Builder()
                .url("$baseUrl/rest/v1/global_plugins?on_conflict=id")
                .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                .header("Authorization", "Bearer $token")
                .header("Content-Type", "application/json")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Publish failed (HTTP ${response.code}): ${response.body?.string().orEmpty()}")
            }
            refresh().getOrThrow()
            Unit
        }
    }

    /** Import the same repository manifest used by Plugins & Add-ons and publish its public JS plugins. */
    suspend fun publishRepositoryManifest(manifestUrl: String): Result<Int> = withContext(Dispatchers.IO) {
        if (!adminVerifier.isAdmin()) {
            return@withContext Result.failure(SecurityException("Admin role could not be verified by Supabase."))
        }
        runCatching {
            val url = manifestUrl.trim()
            require(url.startsWith("https://", ignoreCase = true)) { "Use an HTTPS plugin manifest URL." }
            val parsedUrl = URI(url)
            val sourcePlugins = if (parsedUrl.path.orEmpty().endsWith(".js", ignoreCase = true)) {
                val id = parsedUrl.path.orEmpty().substringAfterLast('/').substringBeforeLast('.')
                    .replace(Regex("[^A-Za-z0-9_-]"), "_").lowercase()
                require(id.isNotBlank()) { "Could not derive a plugin ID from this JavaScript URL." }
                listOf(
                    PluginManifest(
                        id = id,
                        name = id.replace('-', ' ').replace('_', ' ').replaceFirstChar { it.uppercase() },
                        version = 1,
                        versionName = "1",
                        author = "Imported plugin",
                        siteUrl = parsedUrl.resolve(".").toString(),
                        description = "Imported from a JavaScript plugin URL.",
                        className = "js:$id",
                        downloadUrl = url
                    )
                )
            } else {
                PluginRepositoryService.getInstance(appContext).fetchRepositoryStrict(url).plugins
            }.filterNot { it.isAdultPlugin }

            require(sourcePlugins.isNotEmpty()) { "No public plugins found in this manifest." }
            require(sourcePlugins.size <= 50) { "Import one manifest with no more than 50 public plugins at a time." }
            require(sourcePlugins.map { it.id }.distinct().size == sourcePlugins.size) {
                "The manifest contains duplicate plugin IDs. Fix the manifest and retry."
            }

            val prepared = sourcePlugins.map { source ->
                require(source.id.matches(Regex("[A-Za-z0-9_-]{1,100}"))) { "Invalid plugin ID: ${source.id}" }
                require(source.name.isNotBlank() && source.name.length <= 160) { "Invalid plugin name for ${source.id}." }
                val base = URI(source.siteUrl.takeIf { it.isNotBlank() } ?: url).resolve(".")
                val relativeUrl = source.downloadUrl?.trim().takeUnless { it.isNullOrBlank() } ?: "${source.id}.js"
                val downloadUrl = base.resolve(relativeUrl).normalize().toString()
                require(downloadUrl.startsWith("https://", ignoreCase = true)) {
                    "${source.name} must use an HTTPS JavaScript download URL."
                }
                val response = httpRequestRaw(
                    "GET", downloadUrl,
                    mapOf("Cache-Control" to "no-cache, no-store, must-revalidate", "Pragma" to "no-cache"),
                    "", followRedirects = true
                )
                require(response.url.startsWith("https://", ignoreCase = true)) {
                    "${source.name} redirected away from HTTPS."
                }
                require(response.status in 200..299 && response.body.isNotBlank() && isValidJsPluginCode(response.body)) {
                    "Could not fetch a valid JavaScript plugin for ${source.name}."
                }
                val hash = MessageDigest.getInstance("SHA-256")
                    .digest(response.body.toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it.toInt() and 0xff) }
                val publishedManifest = source.copy(
                    siteUrl = source.siteUrl.ifBlank { base.toString() },
                    versionName = source.versionName.ifBlank { source.version.toString() },
                    downloadUrl = downloadUrl,
                    sha256 = hash,
                    isEnabled = true
                )
                GlobalPluginRecord(
                    id = publishedManifest.id,
                    name = publishedManifest.name,
                    description = publishedManifest.description,
                    version = publishedManifest.versionName,
                    manifest = json.parseToJsonElement(json.encodeToString(publishedManifest)),
                    enabled = true
                )
            }

            // Fetch and validate all scripts before publishing any catalog row.
            prepared.forEach { upsert(it).getOrThrow() }
            prepared.size
        }
    }

    suspend fun setEnabled(id: String, enabled: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        if (!adminVerifier.isAdmin()) return@withContext Result.failure(SecurityException("Admin role could not be verified by Supabase."))
        runCatching {
            val token = auth.tokenAuthenticator.getValidAccessToken() ?: error("Sign in again to manage the catalog.")
            val request = Request.Builder()
                .url("$baseUrl/rest/v1/global_plugins?id=eq.${URLEncoder.encode(id, "UTF-8")}")
                .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                .header("Authorization", "Bearer $token")
                .header("Content-Type", "application/json")
                .patch("""{"enabled":$enabled}""".toRequestBody(JSON_MEDIA_TYPE))
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Catalog update failed (HTTP ${response.code}).")
            }
            refresh().getOrThrow()
            Unit
        }
    }

    suspend fun delete(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!adminVerifier.isAdmin()) return@withContext Result.failure(SecurityException("Admin role could not be verified by Supabase."))
        runCatching {
            val token = auth.tokenAuthenticator.getValidAccessToken() ?: error("Sign in again to manage the catalog.")
            val request = Request.Builder()
                .url("$baseUrl/rest/v1/global_plugins?id=eq.${URLEncoder.encode(id, "UTF-8")}")
                .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Catalog delete failed (HTTP ${response.code}).")
            }
            refresh().getOrThrow()
            Unit
        }
    }

    /** Starts one authenticated channel. A fresh catalog fetch on reconnect reconciles missed deletes. */
    @Synchronized
    fun startRealtime() {
        listening.set(true)
        if (realtimeJob?.isActive == true) return
        realtimeJob = ioScope.launch {
            while (listening.get()) {
                try {
                    val token = auth.tokenAuthenticator.getValidAccessToken()
                    val encodedKey = URLEncoder.encode(BuildConfig.SUPABASE_ANON_KEY, "UTF-8")
                    val wsUrl = baseUrl.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://") +
                        "/realtime/v1/websocket?apikey=$encodedKey&vsn=1.0.0"
                    val disconnected = kotlinx.coroutines.CompletableDeferred<Unit>()
                    val listener = object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: Response) {
                            socket = webSocket
                            val joinRef = ref.incrementAndGet().toString()
                            val payload = buildString {
                                append("{\"topic\":\"realtime:public:global_plugins\",\"event\":\"phx_join\",\"payload\":")
                                append("{\"config\":{\"broadcast\":{\"ack\":false,\"self\":false},\"presence\":{\"key\":\"\"},\"postgres_changes\":[{\"event\":\"UPDATE\",\"schema\":\"public\",\"table\":\"global_plugin_catalog_revision\"}]}")
                                if (!token.isNullOrBlank()) append(",\"access_token\":${json.encodeToString(token)}")
                                append("},\"ref\":\"$joinRef\"}")
                            }
                            webSocket.send(payload)
                            heartbeatJob?.cancel()
                            heartbeatJob = ioScope.launch {
                                while (listening.get()) {
                                    delay(25_000L)
                                    val heartbeatRef = ref.incrementAndGet().toString()
                                    if (!webSocket.send("{\"topic\":\"phoenix\",\"event\":\"heartbeat\",\"payload\":{},\"ref\":\"$heartbeatRef\"}")) break
                                }
                            }
                        }

                        override fun onMessage(webSocket: WebSocket, text: String) {
                            if (text.contains("postgres_changes")) ioScope.launch { refresh() }
                            val joinRejected = Regex("\"status\"\\s*:\\s*\"error\"", RegexOption.IGNORE_CASE).containsMatchIn(text)
                            if (text.contains("phx_error") || text.contains("phx_close") || joinRejected) {
                                ioScope.launch { refresh() }
                                webSocket.close(1011, "Realtime channel rejected or closed")
                            }
                        }

                        override fun onMessage(webSocket: WebSocket, bytes: ByteString) = Unit
                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            Log.w(TAG, "Realtime connection ended: ${t.message}")
                            heartbeatJob?.cancel()
                            disconnected.complete(Unit)
                        }
                        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                            heartbeatJob?.cancel()
                            disconnected.complete(Unit)
                        }
                    }
                    val request = Request.Builder().url(wsUrl).build()
                    socket = realtimeClient.newWebSocket(request, listener)
                    disconnected.await()
                    heartbeatJob?.cancel()
                    socket?.close(1000, "reconnect")
                    socket = null
                    if (listening.get()) refresh()
                } catch (e: Exception) {
                    Log.w(TAG, "Realtime reconnecting after failure: ${e.message}")
                }
                delay(RECONNECT_MS)
            }
        }
    }

    @Synchronized
    fun stopRealtime() {
        listening.set(false)
        heartbeatJob?.cancel()
        socket?.close(1000, "app backgrounded")
        socket = null
    }

    private fun reconcileDisabled(fetched: List<GlobalPluginRecord>) {
        val knownIds = prefs.getStringSet(MANAGED_IDS_KEY, emptySet()).orEmpty()
        val nextManagedIds = (knownIds + fetched.map { it.id }).toSet()
        val enabledRecords = fetched.filter { it.enabled }
        val activeManifests = enabledRecords.asSequence()
            .mapNotNull { record -> recordToManifest(record)?.takeIf { manifest -> manifest.id == record.id } }
            .filter { manifest ->
                val url = manifest.downloadUrl.orEmpty()
                val sha256 = manifest.sha256.orEmpty()
                url.isNotBlank() && sha256.matches(Regex("[0-9a-fA-F]{64}")) && (
                    url.startsWith("https://", true) ||
                        (!url.startsWith("http://", true) && manifest.siteUrl.startsWith("https://", true))
                    )
            }
            .toList()
        val validActiveIds = activeManifests.map { it.id }.toSet()
        val toDisable = catalogIdsToDisable(knownIds, fetched) +
            (enabledRecords.map { it.id }.toSet() - validActiveIds)
        ioScope.launch {
            PluginRepositoryService.getInstance(appContext)
                .reconcileGlobalCatalog(activeManifests, toDisable)
        }
        prefs.edit().putStringSet(MANAGED_IDS_KEY, nextManagedIds).apply()
    }

    fun refreshOnResume() {
        ioScope.launch { refresh() }
        startRealtime()
    }

    fun recordToManifest(record: GlobalPluginRecord): PluginManifest? = runCatching {
        json.decodeFromJsonElement(PluginManifest.serializer(), record.manifest)
    }.getOrNull()

    companion object {
        private const val TAG = "GlobalPluginCatalog"
        private const val CACHE_KEY = "records_json"
        private const val MANAGED_IDS_KEY = "managed_ids"
        private const val RECONNECT_MS = 4_000L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        @Volatile private var instance: GlobalPluginCatalogRepository? = null

        fun getInstance(context: Context): GlobalPluginCatalogRepository = instance ?: synchronized(this) {
            instance ?: GlobalPluginCatalogRepository(context).also { instance = it }
        }
    }
}

