package com.example

import com.example.data.logic.HttpUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class HttpUtilsTest {

    @Test
    fun parseSafeHttpUrl_allowsHttpAndHttps() {
        assertEquals("https", HttpUtils.parseSafeHttpUrl("https://example.com/path").protocol)
        assertEquals("http", HttpUtils.parseSafeHttpUrl("http://example.com").protocol)
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseSafeHttpUrl_rejectsFileScheme() {
        HttpUtils.parseSafeHttpUrl("file:///etc/passwd")
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseSafeHttpUrl_rejectsFtpScheme() {
        HttpUtils.parseSafeHttpUrl("ftp://example.com/file")
    }

    @Test(expected = java.net.MalformedURLException::class)
    fun parseSafeHttpUrl_rejectsJavascriptScheme() {
        HttpUtils.parseSafeHttpUrl("javascript:alert(1)")
    }
}
