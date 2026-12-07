package com.cinemo.app.plugin

import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class GlobalPluginCatalogRepositoryTest {
    @Test
    fun disablesPreviouslyManagedRowsNowMissingOrDisabled() {
        val records = listOf(
            GlobalPluginRecord("enabled-now", "Enabled", version = "1", manifest = JsonPrimitive("{}"), enabled = true),
            GlobalPluginRecord("disabled-now", "Disabled", version = "1", manifest = JsonPrimitive("{}"), enabled = false)
        )
        assertEquals(
            setOf("deleted-before-refresh", "disabled-now"),
            catalogIdsToDisable(setOf("enabled-now", "disabled-now", "deleted-before-refresh"), records)
        )
    }

    @Test
    fun doesNotDeactivateAnyPluginWhenNoKnownRecordsWereRemoved() {
        val records = listOf(
            GlobalPluginRecord("plugin-a", "A", version = "1", manifest = JsonPrimitive("{}"), enabled = true)
        )
        assertEquals(emptySet<String>(), catalogIdsToDisable(setOf("plugin-a"), records))
    }
}
