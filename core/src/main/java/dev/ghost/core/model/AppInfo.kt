package dev.ghost.core.model

/**
 * Metadata aplikasi yang dipasang pada peranti (sumber: PackageManager).
 */
data class AppInfo(
    val packageName: String,
    val label: String,
    val versionName: String? = null,
    val versionCode: Long = 0L,
    val minSdk: Int = 0,
    val targetSdk: Int = 0,
    val nativeAbis: List<String> = emptyList(),
    val isSystemApp: Boolean = false,
    val installedAt: Long = 0L,
    val iconPath: String? = null
) {
    /**
     * Samaran Android 16 KB: aplikasi yang hanya mengandungi pustaka 32-bit
     * tidak boleh dijalankan pada peranti 64-bit berpage 16 KB.
     */
    val supports16KbPageSize: Boolean
        get() = nativeAbis.isEmpty() || nativeAbis.any { abi ->
            abi == "arm64-v8a" || abi == "x86_64" || abi == "riscv64"
        }
}
