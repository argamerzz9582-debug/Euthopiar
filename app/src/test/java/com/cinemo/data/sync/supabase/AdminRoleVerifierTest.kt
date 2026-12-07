package com.cinemo.data.sync.supabase

import org.junit.Assert.assertEquals
import org.junit.Test

class AdminRoleVerifierTest {
    @Test
    fun acceptsOnlyServerAppMetadataAdminRoleForExpectedUser() {
        val result = roleResultFromVerifiedUser(
            """{"id":"user-1","app_metadata":{"role":"admin"},"user_metadata":{"role":"admin"}}""",
            "user-1"
        )
        assertEquals(AdminVerification.ADMIN, result)
    }

    @Test
    fun ignoresUserMetadataRoleAndRejectsNormalAccounts() {
        val result = roleResultFromVerifiedUser(
            """{"id":"user-1","app_metadata":{},"user_metadata":{"role":"admin"}}""",
            "user-1"
        )
        assertEquals(AdminVerification.NON_ADMIN, result)
    }

    @Test
    fun refusesMismatchedIdentityAndMalformedServerResponses() {
        assertEquals(
            AdminVerification.UNVERIFIED,
            roleResultFromVerifiedUser("""{"id":"different","app_metadata":{"role":"admin"}}""", "user-1")
        )
        assertEquals(AdminVerification.UNVERIFIED, roleResultFromVerifiedUser("not-json", "user-1"))
    }
}
