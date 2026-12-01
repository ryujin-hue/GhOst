package dev.ghost.core.model

/**
 * Status satu instance aplikasi maya.
 */
enum class InstanceStatus {
    /** Instance belum pernah dijalankan atau telah dihentikan secara normal. */
    STOPPED,

    /** Proses sedang dimuatkan (install/launch dalam progress). */
    STARTING,

    /** Proses virtual hidup dan boleh menerima input. */
    RUNNING,

    /** Instance sedang dihentikan. */
    STOPPING,

    /** Proses mati tanpa keluar yang normal (crash / OOM kill). */
    CRASHED,

    /** Instance digantung oleh pengguna (live view direndam). */
    SUSPENDED;

    val isActive: Boolean
        get() = this == STARTING || this == RUNNING || this == STOPPING
}

/**
 * Kumpulan / tag instance (contoh: Work, Social, Testing).
 */
data class InstanceGroup(
    val id: Long = 0,
    val name: String,
    val colorArgb: Int = 0x7C4DFF,
    val sortOrder: Int = 0
)

/**
 * Satu instance aplikasi maya di dalam ruang virtual.
 *
 * @param id id tempatan (Room).
 * @param packageName pakej aplikasi yang di-clone.
 * @param userHandle pengguna maya dalam enjin virtual (0 = pengguna asal).
 * @param cloneIndex nombor clone ke-n bagi pakej yang sama.
 * @param dataDir direktori data terasing untuk instance ini.
 */
data class Instance(
    val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val userHandle: Int,
    val cloneIndex: Int,
    val status: InstanceStatus = InstanceStatus.STOPPED,
    val groupId: Long? = null,
    val displayName: String,
    val dataDir: String,
    val createdAt: Long,
    val lastStartedAt: Long? = null,
    val lastStoppedAt: Long? = null,
    val crashCount: Int = 0,
    val autoRestart: Boolean = true,
    val maxAutoRestarts: Int = 3,
    val pinned: Boolean = false,
    val isLocked: Boolean = false
) {
    val uniqueName: String
        get() = if (cloneIndex == 0) displayName else "$displayName (#$cloneIndex)"
}
