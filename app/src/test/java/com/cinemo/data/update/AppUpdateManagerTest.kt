package com.cinemo.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {
    @Test
    fun releaseEndpointsPointAtThePublishedRepository() {
        assertEquals(
            "https://api.github.com/repos/argamerzz9582-debug/Euthopiar/releases/latest",
            AppUpdateConfig.GITHUB_LATEST_API_URL
        )
        assertEquals(
            "https://api.github.com/repos/argamerzz9582-debug/Euthopiar/releases",
            AppUpdateConfig.GITHUB_ALL_RELEASES_API_URL
        )
    }

    @Test
    fun comparesPatchVersionsNumerically() {
        assertTrue(isRemoteVersionNewer("1.7.9", "v1.7.10"))
        assertFalse(isRemoteVersionNewer("1.7.10", "v1.7.9"))
        assertFalse(isRemoteVersionNewer("1.7.10", "v1.7.10"))
    }

    @Test
    fun stableReleaseSupersedesInstalledPrerelease() {
        assertTrue(isRemoteVersionNewer("1.8.0-beta.2", "v1.8.0"))
    }
}
