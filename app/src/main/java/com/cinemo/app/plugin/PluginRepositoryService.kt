package com.cinemo.app.plugin

import android.content.Context
import android.net.Uri
import com.cinemo.core.js.JsPluginStorage
import com.cinemo.core.js.PluginScraper
import com.cinemo.core.js.toPluginManifest
import com.cinemo.core.model.PluginManifest
import com.cinemo.core.model.PluginRepositoryIndex
import com.cinemo.core.model.UniversalPlugin
import com.cinemo.core.registry.PluginRegistry
import com.cinemo.data.preferences.PreferencesRepository
import com.cinemo.data.sync.supabase.AdminRoleVerifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.net.URI
import java.security.MessageDigest

internal fun isSha256Match(expectedHash: String?, content: String): Boolean {
    val expected = expectedHash?.lowercase()?.takeIf { it.matches(Regex("[0-9a-f]{64}")) } ?: return false
    val actual = MessageDigest.getInstance("SHA-256")
        .digest(content.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    return MessageDigest.isEqual(expected.toByteArray(Charsets.US_ASCII), actual.toByteArray(Charsets.US_ASCII))
}

/**
 * Service managing JavaScript streaming provider plugins, repositories, and local script installations.
 */
class PluginRepositoryService(
    private val context: Context,
    private val registry: PluginRegistry = PluginRegistry.Default,
    private val preferencesRepository: PreferencesRepository = PreferencesRepository.getInstance(context)
) {
    private val storage = JsPluginStorage.getInstance(context)
    private val adminRoleVerifier = AdminRoleVerifier.getInstance(context)
    private val scope = CoroutineScope(Dispatchers.Default)

    private suspend fun canMutatePlugins(): Boolean = adminRoleVerifier.isAdmin()

    val installedPluginsFlow: StateFlow<List<PluginManifest>> = storage.scrapersFlow.map { scrapers ->
        scrapers.distinctBy { it.id }.map { it.toPluginManifest() }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val installedPublicPluginsFlow: Flow<List<PluginManifest>> = installedPluginsFlow.map { list ->
        list.filterNot { it.isAdultPlugin }
    }

    /**
     * Initializes installed JavaScript plugins from local storage on startup.
     */
    suspend fun initializePlugins() = withContext(Dispatchers.IO) {
        storage.initialize()
    }

    /**
     * Downloads and installs all plugins from a specific repository manifest URL.
     */
    suspend fun installAllFromRepo(repoUrl: String): Int =
        installAllFromRepoDetailed(repoUrl).getOrElse { -1 }

    suspend fun installAllFromRepoDetailed(repoUrl: String): Result<Int> = withContext(Dispatchers.IO) {
        if (!canMutatePlugins()) {
            return@withContext Result.failure(SecurityException("Only verified Cinemo admins can install plugins."))
        }
        try {
            storage.addRepository(repoUrl).map { installedManifest ->
                installedManifest.scrapers.size
            }
        } catch (e: Exception) {
            android.util.Log.e("PluginRepositoryService", "Failed to install all from repo $repoUrl", e)
            Result.failure(e)
        }
    }

    /**
     * Checks all configured repositories for plugin updates and automatically installs newer versions.
     */
    suspend fun checkAndAutoUpdatePlugins(installNewFromRepos: Boolean = false): Int = withContext(Dispatchers.IO) {
        // Background maintenance is passive: skip for normal accounts without ending their session.
        if (adminRoleVerifier.verifyRole() != com.cinemo.data.sync.supabase.AdminVerification.ADMIN) return@withContext 0
        try {
            val userRepoUrls = preferencesRepository.repositoryUrls.first()
            val updatedCount = storage.checkAndAutoUpdatePlugins(
                extraRepoUrls = userRepoUrls,
                installNewFromRepos = installNewFromRepos
            )
            updatedCount
        } catch (e: Exception) {
            android.util.Log.w("PluginRepositoryService", "Auto-update check failed: ${e.message}")
            0
        }
    }

    /**
     * Downloads and installs all plugins from all configured repositories.
     */
    suspend fun installAllPluginsFromRepositories(): Int = withContext(Dispatchers.IO) {
        if (!canMutatePlugins()) return@withContext 0
        val repoUrls = storage.repositoriesFlow.value.toSet()
        var count = 0
        for (repoUrl in repoUrls) {
            val c = installAllFromRepo(repoUrl)
            if (c > 0) count += c
        }
        count
    }

    /**
     * Retrieves all installed JavaScript plugins.
     */
    suspend fun getInstalledPlugins(): List<PluginManifest> = withContext(Dispatchers.IO) {
        storage.scrapersFlow.value.distinctBy { it.id }.map { it.toPluginManifest() }
    }

    suspend fun getInstalledPublicPlugins(): List<PluginManifest> = withContext(Dispatchers.IO) {
        getInstalledPlugins().filterNot { it.isAdultPlugin }
    }

    /**
     * Fetches a remote plugin repository manifest (e.g. manifest.json).
     */
    suspend fun fetchRepository(url: String): PluginRepositoryIndex = withContext(Dispatchers.IO) {
        val result = storage.fetchRepositoryManifest(url)
        if (result.isSuccess) {
            val repo = result.getOrThrow()
            return@withContext PluginRepositoryIndex(
                name = repo.name,
                description = repo.description ?: "",
                manifestVersion = 1,
                plugins = repo.scrapers.map { it.toPluginManifest(url) }
            )
        }
        getDefaultRepository()
    }

    /** Strict variant for admin publishing: never turn an invalid URL into an empty default repo. */
    suspend fun fetchRepositoryStrict(url: String): PluginRepositoryIndex = withContext(Dispatchers.IO) {
        require(url.startsWith("https://", ignoreCase = true)) { "Repository manifest must use HTTPS." }
        val repo = storage.fetchRepositoryManifest(url).getOrElse { throw it }
        PluginRepositoryIndex(
            name = repo.name,
            description = repo.description ?: "",
            manifestVersion = 1,
            plugins = repo.scrapers.map { it.toPluginManifest(url) }
        )
    }

    /** Downloads and installs a provider script, retaining the underlying failure for the UI. */
    suspend fun downloadAndInstallPluginDetailed(manifest: PluginManifest): Result<Unit> = withContext(Dispatchers.IO) {
        if (!canMutatePlugins()) {
            return@withContext Result.failure(SecurityException("Only verified Cinemo admins can install plugins."))
        }
        try {
            val configuredUrl = manifest.downloadUrl?.trim().orEmpty()
            val url = when {
                configuredUrl.startsWith("https://", ignoreCase = true) || configuredUrl.startsWith("http://", ignoreCase = true) -> configuredUrl
                manifest.siteUrl.isNotBlank() -> URI(manifest.siteUrl).resolve(configuredUrl.ifBlank { "${manifest.id}.js" }).toString()
                else -> error("${manifest.name} has no script download URL.")
            }
            require(url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) {
                "${manifest.name} has an invalid script URL."
            }
            val noCacheHeaders = mapOf("Cache-Control" to "no-cache, no-store, must-revalidate", "Pragma" to "no-cache")
            val response = com.cinemo.core.js.network.httpRequestRaw("GET", url, noCacheHeaders, "", followRedirects = true)
            if (url.startsWith("https://", ignoreCase = true) && !response.url.startsWith("https://", ignoreCase = true)) {
                error("${manifest.name} redirected to an insecure HTTP URL.")
            }
            if (response.status !in 200..299) {
                error("Could not download ${manifest.name} (HTTP ${response.status}).")
            }
            if (response.body.isBlank() || !com.cinemo.core.js.isValidJsPluginCode(response.body)) {
                error("The downloaded file for ${manifest.name} is empty or not a valid plugin script.")
            }
            storage.installScraper(
                id = manifest.id,
                name = manifest.name,
                version = manifest.versionName,
                repositoryUrl = manifest.siteUrl,
                description = manifest.description,
                filename = url,
                supportedTypes = manifest.supportedTypes,
                logo = manifest.iconUrl,
                code = response.body
            )
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("PluginRepositoryService", "Error installing plugin ${manifest.id}: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun downloadAndInstallPlugin(manifest: PluginManifest): Boolean =
        downloadAndInstallPluginDetailed(manifest).isSuccess

    /**
     * Installs a local JavaScript scraper (.js) selected by the user via file picker.
     */
    suspend fun installFromUri(uri: Uri): Result<PluginManifest> = withContext(Dispatchers.IO) {
        if (!canMutatePlugins()) {
            return@withContext Result.failure(SecurityException("Only verified Cinemo admins can import plugins."))
        }
        try {
            val content = context.contentResolver.openInputStream(uri)?.use {
                it.bufferedReader().readText()
            } ?: return@withContext Result.failure(Exception("Cannot open content stream from URI"))

            val fileName = uri.lastPathSegment ?: "plugin_${System.currentTimeMillis()}.js"
            val id = fileName.substringBeforeLast(".").replace(Regex("""[^a-zA-Z0-9_-]"""), "_").lowercase()
            val name = id.replaceFirstChar { it.uppercase() }

            val scraper = storage.installLocalScript(id, name, content)
            Result.success(scraper.toPluginManifest())
        } catch (e: Exception) {
            android.util.Log.e("PluginRepositoryService", "Failed to install from URI: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Uninstalls a JavaScript provider scraper by ID.
     */
    suspend fun uninstallPlugin(pluginId: String): Boolean = withContext(Dispatchers.IO) {
        if (!canMutatePlugins()) return@withContext false
        try {
            storage.deleteScraper(pluginId)
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Removes a repository, cascade-purging its installed plugins, files, and preferences atomically.
     */
    suspend fun removeRepository(repoUrl: String) = withContext(Dispatchers.IO) {
        if (!canMutatePlugins()) return@withContext
        try {
            storage.removeRepository(repoUrl)
            preferencesRepository.removeRepositoryUrl(repoUrl)
        } catch (e: Exception) {
            android.util.Log.e("PluginRepositoryService", "Failed to remove repository $repoUrl", e)
        }
    }

    /**
     * Toggles a plugin enabled/disabled state.
     */
    suspend fun setPluginEnabled(manifest: PluginManifest, enabled: Boolean) = withContext(Dispatchers.IO) {
        if (!canMutatePlugins()) return@withContext
        storage.toggleScraper(manifest.id, enabled)
        preferencesRepository.setPluginDisabled(manifest.name, !enabled)
    }

    /** Applies only server-published catalog state; ordinary users cannot invoke user-managed mutations. */
    suspend fun reconcileGlobalCatalog(activeManifests: List<PluginManifest>, disabledIds: Set<String>) = withContext(Dispatchers.IO) {
        disabledIds.forEach { pluginId ->
            val installed = storage.scrapersFlow.value.firstOrNull { it.globalCatalogId == pluginId } ?: return@forEach
            storage.toggleScraper(installed.id, false)
            preferencesRepository.setCatalogPluginDisabled(installed.name, true)
        }
        for (manifest in activeManifests) {
            if (manifest.id.isBlank()) continue
            val configuredDownloadUrl = manifest.downloadUrl?.takeIf { it.isNotBlank() } ?: continue
            try {
                var downloadUrl = configuredDownloadUrl
                if (!downloadUrl.startsWith("http", ignoreCase = true) && manifest.siteUrl.isNotBlank()) {
                    downloadUrl = manifest.siteUrl.substringBeforeLast("/") + "/" + downloadUrl
                }
                if (!downloadUrl.startsWith("https://", ignoreCase = true)) continue
                val response = com.cinemo.core.js.network.httpRequestRaw(
                    "GET", downloadUrl,
                    mapOf("Cache-Control" to "no-cache, no-store, must-revalidate", "Pragma" to "no-cache"),
                    "", followRedirects = true
                )
                if (response.status !in 200..299 || response.body.isBlank() || !com.cinemo.core.js.isValidJsPluginCode(response.body)) continue
                if (!isSha256Match(manifest.sha256, response.body)) continue
                storage.installScraper(
                    id = manifest.id,
                    name = manifest.name,
                    version = manifest.versionName,
                    repositoryUrl = manifest.siteUrl,
                    description = manifest.description,
                    filename = manifest.downloadUrl ?: "${manifest.id}.js",
                    supportedTypes = manifest.supportedTypes,
                    logo = manifest.iconUrl,
                    code = response.body,
                    globalCatalogId = manifest.id
                )
                val installed = storage.scrapersFlow.value.firstOrNull { it.globalCatalogId == manifest.id }
                if (installed != null) storage.toggleScraper(installed.id, true)
                preferencesRepository.setCatalogPluginDisabled(manifest.name, false)
            } catch (e: Exception) {
                android.util.Log.w("PluginRepositoryService", "Global plugin sync failed for ${manifest.id}: ${e.message}")
            }
        }
    }

    /**
     * Lazily checks if a plugin is registered in [PluginRegistry].
     */
    fun ensurePluginLoaded(pluginId: String): UniversalPlugin? {
        return registry.getPlugin(pluginId)
    }

    fun getDefaultRepository(): PluginRepositoryIndex {
        return PluginRepositoryIndex(
            name = "Community Plugin Repository",
            description = "Nuvio-style JavaScript Provider Repository",
            manifestVersion = 1,
            plugins = emptyList()
        )
    }

    companion object {
        const val OFFICIAL_REPO_URL: String = com.cinemo.core.js.OFFICIAL_CINEMO_REPO_URL
        const val DEFAULT_REPO_URL: String = OFFICIAL_REPO_URL
        const val SECONDARY_REPO_URL: String = "https://raw.githubusercontent.com/yoruix/nuvio-providers/refs/heads/main/manifest.json"
        const val TEST_EUPS_REPO_URL: String = DEFAULT_REPO_URL
        val DEFAULT_REPOS: Set<String> = emptySet()

        @Volatile
        private var instance: PluginRepositoryService? = null

        fun getInstance(context: Context): PluginRepositoryService {
            return instance ?: synchronized(this) {
                instance ?: PluginRepositoryService(context.applicationContext).also { instance = it }
            }
        }
    }
}
