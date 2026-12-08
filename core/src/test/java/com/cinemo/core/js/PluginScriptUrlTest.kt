package com.cinemo.core.js

import org.junit.Assert.assertEquals
import org.junit.Test

class PluginScriptUrlTest {
    @Test
    fun resolvesNestedScriptPathsRelativeToManifestDirectory() {
        assertEquals(
            "https://example.com/plugins/main/providers/site.js",
            resolveRepositoryScriptUrl("https://example.com/plugins/main/manifest.json", "providers/site.js")
        )
    }

    @Test
    fun preservesAbsoluteScriptUrls() {
        assertEquals(
            "https://cdn.example.com/site.js",
            resolveRepositoryScriptUrl("https://example.com/plugins/manifest.json", "https://cdn.example.com/site.js")
        )
    }

    @Test
    fun resolvesRootRelativeScriptPaths() {
        assertEquals(
            "https://example.com/providers/site.js",
            resolveRepositoryScriptUrl("https://example.com/plugins/main/manifest.json", "/providers/site.js")
        )
    }
}
