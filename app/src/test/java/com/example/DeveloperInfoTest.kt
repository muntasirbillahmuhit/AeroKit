package com.example

import com.example.ui.screens.DeveloperInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI

class DeveloperInfoTest {

    @Test
    fun developerIdentity_matchesRequiredFields() {
        assertEquals("MD. Muntasir Billah Muhit", DeveloperInfo.NAME)
        assertEquals("Android App Developer", DeveloperInfo.ROLE)
    }

    @Test
    fun githubUrl_isValidHttpsGitHubProfileUri() {
        val url = DeveloperInfo.GITHUB_URL
        assertEquals("https://github.com/muntasirbillahmuhit", url)
        val uri = URI(url)
        assertEquals("https", uri.scheme)
        assertEquals("github.com", uri.host)
        assertEquals("/muntasirbillahmuhit", uri.path)
        assertTrue(uri.query == null)
    }
}
