package com.cinemo.app.plugin

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalPluginIntegrityTest {
    @Test
    fun acceptsOnlyExactSha256OfUtf8ScriptBytes() {
        val expected = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertTrue(isSha256Match(expected, "abc"))
        assertTrue(isSha256Match(expected.uppercase(), "abc"))
        assertFalse(isSha256Match(expected, "abc\n"))
        assertFalse(isSha256Match("not-a-hash", "abc"))
        assertFalse(isSha256Match(null, "abc"))
    }
}
