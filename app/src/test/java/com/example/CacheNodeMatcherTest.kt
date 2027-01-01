package com.example

import com.example.cache.CacheNodeMatcher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CacheNodeMatcherTest {

    @Test
    fun isSafeClearCacheAction_allowsClearCacheVariants() {
        val allowed = listOf(
            "Clear cache",
            "CLEAR CACHE",
            "Clear the cache",
            "Clean cache",
            "Delete cache",
            "Cache leeren",
            "Vider le cache",
            "Borrar caché",
            "Limpar cache",
            "Svuota cache",
            "Очистить кэш",
            "مسح ذاكرة التخزين المؤقت",
            "ক্যাশে মুছুন",
            "कैश साफ़ करें",
            "清除缓存",
            "キャッシュを削除",
            "캐시 삭제",
            "Önbelleği temizle",
            "Hapus cache",
            "Xóa bộ nhớ đệm",
        )
        allowed.forEach { label ->
            assertTrue("Expected '$label' to be allowed", CacheNodeMatcher.isSafeClearCacheAction(label))
        }
    }

    @Test
    fun isSafeClearCacheAction_strictlyRejectsDataStorageUninstallAndForceStop() {
        val forbidden = listOf(
            "Clear data",
            "Clear storage",
            "Clear all data",
            "Manage space",
            "Erase data",
            "Delete data",
            "Uninstall",
            "Force stop",
            "Disable",
            "Clear cache and data",
            "Daten löschen",
            "Speicher löschen",
            "Deinstallieren",
            "Effacer les données",
            "Désinstaller",
            "Borrar datos",
            "Borrar almacenamiento",
            "Limpar dados",
            "Cancella dati",
            "Gegevens wissen",
            "ডেটা মুছুন",
            "স্টোরেজ মুছুন",
            "ডাটা সাফ",
            "डेटा साफ़ करें",
            "स्टोरेज साफ़ करें",
            "مسح البيانات",
            "Очистить данные",
            "清除数据",
            "データを消去",
            "데이터 삭제",
            "Verileri temizle",
            "Hapus data",
        )
        forbidden.forEach { label ->
            assertFalse("Expected '$label' to be strictly REJECTED", CacheNodeMatcher.isSafeClearCacheAction(label))
        }

        // Reject if contentDescription contains forbidden keyword even when text says "Clear cache"
        assertFalse(CacheNodeMatcher.isSafeClearCacheAction("Clear cache", "Clear storage and data"))
    }

    @Test
    fun isStorageSectionLabel_matchesStorageAndRejectsClearStorage() {
        assertTrue(CacheNodeMatcher.isStorageSectionLabel("Storage"))
        assertTrue(CacheNodeMatcher.isStorageSectionLabel("Storage & cache"))
        assertTrue(CacheNodeMatcher.isStorageSectionLabel("Storage usage"))
        assertTrue(CacheNodeMatcher.isStorageSectionLabel("Internal storage"))
        assertTrue(CacheNodeMatcher.isStorageSectionLabel("Speicher & Cache"))
        assertTrue(CacheNodeMatcher.isStorageSectionLabel("Almacenamiento"))
        assertTrue(CacheNodeMatcher.isStorageSectionLabel("স্টোরেজ ও ক্যাশে"))

        assertFalse(CacheNodeMatcher.isStorageSectionLabel("Clear storage"))
        assertFalse(CacheNodeMatcher.isStorageSectionLabel("Borrar almacenamiento"))
        assertFalse(CacheNodeMatcher.isStorageSectionLabel("Clear cache"))
        assertFalse(CacheNodeMatcher.isStorageSectionLabel("Delete storage"))
        assertFalse(CacheNodeMatcher.isStorageSectionLabel("Speicher löschen"))
    }

    @Test
    fun isSettingsPackage_allowsKnownSettingsAndRejectsArbitraryApps() {
        assertTrue(CacheNodeMatcher.isSettingsPackage("com.android.settings"))
        assertTrue(CacheNodeMatcher.isSettingsPackage("com.android.settings.intelligence"))
        assertTrue(CacheNodeMatcher.isSettingsPackage("com.miui.securitycenter"))
        assertTrue(CacheNodeMatcher.isSettingsPackage("com.oplus.safecenter"))
        assertTrue(CacheNodeMatcher.isSettingsPackage("com.samsung.android.lool"))
        assertTrue(CacheNodeMatcher.isSettingsPackage("com.custom.oem.settings"))

        assertFalse(CacheNodeMatcher.isSettingsPackage(null))
        assertFalse(CacheNodeMatcher.isSettingsPackage("com.example.randomapp"))
        assertFalse(CacheNodeMatcher.isSettingsPackage("com.tools.aerokit"))
    }

    @Test
    fun isStorageSectionLabel_rejectsUninstallAndForceStop() {
        assertFalse(CacheNodeMatcher.isStorageSectionLabel("Force stop"))
        assertFalse(CacheNodeMatcher.isStorageSectionLabel("Uninstall"))
        assertFalse(CacheNodeMatcher.isStorageSectionLabel("Clear data"))
        assertFalse(CacheNodeMatcher.isStorageSectionLabel("Manage space"))
    }

    @Test
    fun matchesAppInfoContext_matchesTargetAppAndRejectsUnrelatedSettings() {
        val targetLabels = listOf("App info", "My Notes", "Storage & cache", "Permissions")
        assertTrue(CacheNodeMatcher.matchesAppInfoContext(targetLabels, "My Notes"))
        assertTrue(CacheNodeMatcher.matchesAppInfoContext(targetLabels, "my notes"))

        val unrelatedSettings = listOf("Settings", "Network & internet", "Display", "Storage")
        assertFalse(CacheNodeMatcher.matchesAppInfoContext(unrelatedSettings, "My Notes"))
        assertFalse(CacheNodeMatcher.matchesAppInfoContext(targetLabels, ""))
    }
}
