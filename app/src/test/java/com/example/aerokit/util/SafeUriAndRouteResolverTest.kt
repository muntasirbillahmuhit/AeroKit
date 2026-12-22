package com.example.aerokit.util

import com.example.aerokit.ui.navigation.AeroRouteResolver
import com.example.aerokit.ui.navigation.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeUriAndRouteResolverTest {

    @Test
    fun isSafeExternalUri_allowsExpectedSchemes() {
        assertTrue(isSafeExternalUri("https://example.com/path"))
        assertTrue(isSafeExternalUri("  HTTP://EXAMPLE.COM "))
        assertTrue(isSafeExternalUri("mailto:support@example.com"))
        assertTrue(isSafeExternalUri("tel:+15551234567"))
        assertTrue(isSafeExternalUri("geo:37.7749,-122.4194"))
        assertTrue(isSafeExternalUri("sms:+15551234567"))
    }

    @Test
    fun isSafeExternalUri_blocksUnsafeOrMalformedUris() {
        assertFalse(isSafeExternalUri(null))
        assertFalse(isSafeExternalUri(""))
        assertFalse(isSafeExternalUri("   "))
        assertFalse(isSafeExternalUri("javascript:alert(1)"))
        assertFalse(isSafeExternalUri("file:///etc/passwd"))
        assertFalse(isSafeExternalUri("content://com.example.provider/secret"))
        assertFalse(isSafeExternalUri("intent://scan/#Intent;scheme=zxing;end"))
        assertFalse(isSafeExternalUri("data:text/html,<h1>x</h1>"))
        assertFalse(isSafeExternalUri("example.com/no-scheme"))
        assertFalse(isSafeExternalUri(":missing-scheme"))
    }

    @Test
    fun resolveSafeNavigationRoute_acceptsValidStaticCategoryAndConverterRoutes() {
        assertEquals(Screen.Settings.route, AeroRouteResolver.resolveSafeNavigationRoute("settings"))
        assertEquals(Screen.SettingsAppearance.route, AeroRouteResolver.resolveSafeNavigationRoute("settings/appearance"))
        assertEquals(Screen.SettingsGeneral.route, AeroRouteResolver.resolveSafeNavigationRoute("settings/general"))
        assertEquals(Screen.SettingsTools.route, AeroRouteResolver.resolveSafeNavigationRoute("settings/tools"))
        assertEquals(Screen.SettingsStorage.route, AeroRouteResolver.resolveSafeNavigationRoute("settings/storage"))
        assertEquals(Screen.SettingsAbout.route, AeroRouteResolver.resolveSafeNavigationRoute("settings/about"))
        assertEquals(Screen.Flashlight.route, AeroRouteResolver.resolveSafeNavigationRoute("  ${Screen.Flashlight.route}  "))
        assertEquals(Screen.CategoryTools.createRoute("sensors"), AeroRouteResolver.resolveSafeNavigationRoute("category/sensors"))
        assertEquals("converter?tab=temperature", AeroRouteResolver.resolveSafeNavigationRoute("converter?tab=TEMPERATURE"))
    }

    @Test
    fun resolveSafeNavigationRoute_fallsBackToHomeForInvalidTargets() {
        assertEquals(Screen.Home.route, AeroRouteResolver.resolveSafeNavigationRoute(null))
        assertEquals(Screen.Home.route, AeroRouteResolver.resolveSafeNavigationRoute(""))
        assertEquals(Screen.Home.route, AeroRouteResolver.resolveSafeNavigationRoute("unknown/route"))
        assertEquals(Screen.Home.route, AeroRouteResolver.resolveSafeNavigationRoute("category/does_not_exist"))
        assertEquals(Screen.Home.route, AeroRouteResolver.resolveSafeNavigationRoute("converter?tab=invalid"))
    }
}
