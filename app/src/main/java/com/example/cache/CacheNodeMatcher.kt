package com.example.cache

/**
 * Pure Kotlin, unit-testable safety matcher for Accessibility node labels across OEMs and languages.
 *
 * Strictly enforces that ONLY "Clear cache" actions can ever be tapped, and NEVER
 * "Clear data", "Clear storage", "Clear all data", "Uninstall", or "Force stop".
 */
object CacheNodeMatcher {

    // Any node text or contentDescription containing any of these tokens is strictly forbidden.
    private val FORBIDDEN_TOKENS = listOf(
        // English
        "clear data",
        "clear storage",
        "clear all",
        "erase",
        "delete data",
        "manage space",
        "uninstall",
        "force stop",
        "disable",
        "all data",
        "user data",
        "app data",
        "storage data",
        // German
        "daten löschen",
        "speicher löschen",
        "speicherplatz verwalten",
        "deinstallieren",
        "stopp erzwingen",
        // French
        "effacer les données",
        "supprimer les données",
        "effacer l'espace",
        "gérer l'espace",
        "désinstaller",
        "forcer l'arrêt",
        // Spanish
        "borrar datos",
        "borrar almacenamiento",
        "liberar espacio",
        "administrar espacio",
        "desinstalar",
        "forzar detención",
        // Portuguese
        "limpar dados",
        "limpar armazenamento",
        "gerenciar espaço",
        "desinstalar",
        "forçar parada",
        // Italian
        "cancella dati",
        "cancella spazio",
        "disinstalla",
        "termina",
        // Dutch
        "gegevens wissen",
        "opslag wissen",
        "verwijderen",
        "gedwongen stoppen",
        // Bengali
        "ডেটা মুছুন",
        "ডেটা সাফ",
        "স্টোরেজ মুছুন",
        "আনইনস্টল",
        "জোর করে বন্ধ",
        // Hindi
        "डेटा साफ़",
        "डेटा मिटाएं",
        "स्टोरेज साफ़",
        "अनइंस्टॉल",
        "फ़ोर्स स्टॉप",
        // Arabic
        "مسح البيانات",
        "مسح التخزين",
        "إلغاء التثبيت",
        "إيقاف إجباري",
        // Russian
        "очистить данные",
        "стереть данные",
        "удалить",
        "остановить",
        // Chinese
        "清除数据",
        "清除全部数据",
        "删除数据",
        "卸载",
        "强行停止",
        // Japanese
        "データを消去",
        "ストレージを消去",
        "アンインストール",
        "強制停止",
        // Korean
        "데이터 삭제",
        "저장공간 삭제",
        "설치 삭제",
        "강제 중지",
        // Turkish
        "verileri temizle",
        "verileri sil",
        "depolamayı temizle",
        "kaldır",
        "durmaya zorla",
        // Indonesian
        "hapus data",
        "hapus penyimpanan",
        "copot pemasangan",
        "paksa berhenti",
    )

    // Safe exact / normalized labels for "Clear cache" buttons across OEMs and languages.
    private val CLEAR_CACHE_LABELS = listOf(
        "clear cache",
        "clear the cache",
        "clean cache",
        "delete cache",
        "empty cache",
        "wipe cache",
        "cache leeren",
        "cache löschen",
        "vider le cache",
        "effacer le cache",
        "borrar caché",
        "borrar cache",
        "eliminar caché",
        "limpiar caché",
        "limpar cache",
        "svuota cache",
        "cancella cache",
        "cache wissen",
        "cache legen",
        "wyczyść pamięć podręczną",
        "очистить кэш",
        "очистить кеш",
        "очистити кеш",
        "مسح ذاكرة التخزين المؤقت",
        "مسح الذاكرة المؤقتة",
        "مسح التخزين المؤقت",
        "ক্যাশে মুছুন",
        "ক্যাশে সাফ করুন",
        "ক্যাশ মুছুন",
        "ক্যাশ পরিষ্কার",
        "कैश साफ़ करें",
        "कैश साफ करें",
        "कैश हटाएं",
        "清除缓存",
        "清理缓存",
        "清除快取",
        "キャッシュを削除",
        "キャッシュを消去",
        "キャッシュをクリア",
        "캐시 삭제",
        "캐시 지우기",
        "önbelleği temizle",
        "hapus cache",
        "bersihkan cache",
        "xóa bộ nhớ đệm",
        "xoá bộ nhớ đệm",
        "ล้างแคช",
    )

    // Labels for navigating from App Info -> Storage / Storage & Cache screen.
    private val STORAGE_SECTION_LABELS = listOf(
        "storage & cache",
        "storage and cache",
        "storage usage",
        "storage",
        "internal storage",
        "speicher & cache",
        "speicher",
        "stockage et cache",
        "stockage",
        "almacenamiento y caché",
        "almacenamiento",
        "armazenamento e cache",
        "armazenamento",
        "spazio di archiviazione e cache",
        "spazio di archiviazione",
        "archiviazione",
        "opslag en cache",
        "opslag",
        "pamięć",
        "хранилище и кэш",
        "хранилище",
        "память",
        "التخزين وذاكرة التخزين المؤقت",
        "مكان التخزين",
        "التخزين",
        "স্টোরেজ ও ক্যাশে",
        "স্টোরেজ এবং ক্যাশে",
        "স্টোরেজ",
        "स्टोरेज और कैश",
        "स्टोरेज",
        "存储和缓存",
        "存储",
        "儲存空間和快取",
        "ストレージとキャッシュ",
        "ストレージ",
        "저장공간 및 캐시",
        "저장공간",
        "depolama ve önbellek",
        "depolama",
        "penyimpanan & cache",
        "penyimpanan",
        "bộ nhớ và bộ nhớ đệm",
        "bộ nhớ",
        "ที่เก็บข้อมูลและแคช",
        "ที่เก็บข้อมูล",
    )

    fun normalize(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim().lowercase().replace(Regex("\\s+"), " ")
    }

    /**
     * Returns true ONLY if the text/description unambiguously identifies a Clear Cache button
     * and does NOT contain any forbidden data/storage/uninstall keyword.
     */
    fun isSafeClearCacheAction(text: String?, contentDescription: String? = null): Boolean {
        val candidates = listOf(normalize(text), normalize(contentDescription)).filter { it.isNotEmpty() }
        if (candidates.isEmpty()) return false

        // Reject if EITHER text or description contains ANY forbidden token.
        if (candidates.any { c -> FORBIDDEN_TOKENS.any { token -> c.contains(token) } }) {
            return false
        }

        // Also reject generic suspicious standalone words when paired with clear/delete actions.
        val genericDangerWords = listOf(
            "data", "storage", "daten", "données", "datos", "dados", "dati", "gegevens",
            "ডেটা", "ডাটা", "डेटा", "数据", "データ", "데이터", "veri", "البيانات",
        )
        if (candidates.any { c -> genericDangerWords.any { w -> c.contains(w) } }) {
            return false
        }

        return candidates.any { c ->
            CLEAR_CACHE_LABELS.any { label ->
                c == label || (c.startsWith(label) && c.length <= label.length + 12)
            }
        }
    }

    /**
     * Returns true if the node text/description identifies the "Storage" / "Storage & cache"
     * row inside an app's App Info screen.
     */
    fun isStorageSectionLabel(text: String?, contentDescription: String? = null): Boolean {
        val candidates = listOf(normalize(text), normalize(contentDescription)).filter { it.isNotEmpty() }
        if (candidates.isEmpty()) return false
        // Never treat a "Clear storage" / "Uninstall" / "Force stop" button as the Storage navigation row.
        if (candidates.any { c -> FORBIDDEN_TOKENS.any { token -> c.contains(token) } }) {
            return false
        }
        if (candidates.any { c ->
                c.contains("clear") || c.contains("erase") || c.contains("delete") ||
                    c.contains("borrar") || c.contains("limpar") || c.contains("effacer") ||
                    c.contains("löschen") || c.contains("মুছুন") || c.contains("साफ़") ||
                    c.contains("清除") || c.contains("消去") || c.contains("삭제")
            }
        ) {
            return false
        }
        return candidates.any { c ->
            STORAGE_SECTION_LABELS.any { label ->
                c == label || (c.startsWith(label) && c.length <= label.length + 24)
            }
        }
    }

    /**
     * Returns true if visible node texts/descriptions plausibly match the target app's App Info
     * screen, helping prevent interacting with an unrelated Settings screen.
     */
    fun matchesAppInfoContext(visibleLabels: Iterable<String>, targetAppName: String): Boolean {
        val target = normalize(targetAppName)
        if (target.isEmpty()) return false
        return visibleLabels.any { raw ->
            val label = normalize(raw)
            label.isNotEmpty() && (label == target || label.contains(target))
        }
    }

    /**
     * Guard restricting automated taps strictly to known Android/OEM Settings packages.
     */
    fun isSettingsPackage(packageName: String?): Boolean {
        val pkg = packageName?.lowercase() ?: return false
        return pkg == "com.android.settings" ||
            pkg.startsWith("com.android.settings.") ||
            pkg == "com.miui.securitycenter" ||
            pkg == "com.coloros.safecenter" ||
            pkg == "com.oplus.safecenter" ||
            pkg == "com.samsung.android.lool" ||
            pkg == "com.vivo.permissionmanager" ||
            pkg.endsWith(".settings")
    }
}
