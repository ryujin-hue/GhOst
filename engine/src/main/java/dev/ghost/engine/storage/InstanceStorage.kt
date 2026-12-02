package dev.ghost.engine.storage

import java.io.File
import java.io.IOException

/**
 * Owns the on-disk sandbox of every virtual instance.
 *
 * Layout (root is app-private storage, so no runtime permission is needed):
 * ```
 * <root>/<instanceId>/apk/base.apk
 * <root>/<instanceId>/data/files
 * <root>/<instanceId>/data/cache
 * <root>/<instanceId>/data/code_cache
 * <root>/<instanceId>/data/shared_prefs
 * ```
 * The engine redirects the guest process to this tree, which is what keeps two
 * clones of the same package from sharing state.
 */
class InstanceStorage(private val rootDir: File) {

    /** Directory that holds every instance sandbox. */
    val root: File get() = rootDir

    /** Sandbox root of one instance. */
    fun instanceDir(instanceId: Long): File = File(rootDir, instanceId.toString())

    /** Directory that holds the base and split APKs of one instance. */
    fun apkDir(instanceId: Long): File = File(instanceDir(instanceId), APK_DIR)

    /** Data directory handed to the guest process as its private storage. */
    fun dataDir(instanceId: Long): File = File(instanceDir(instanceId), DATA_DIR)

    /**
     * Creates the sandbox tree for [instanceId].
     *
     * @throws IOException when any directory cannot be created.
     */
    fun provision(instanceId: Long): File {
        val dir = instanceDir(instanceId)
        SANDBOX_DIRECTORIES.forEach { relative ->
            val target = if (relative.isEmpty()) dir else File(dir, relative)
            if (!target.isDirectory && !target.mkdirs() && !target.isDirectory) {
                throw IOException("Cannot create sandbox directory: ${target.absolutePath}")
            }
        }
        return dir
    }

    /**
     * Copies an installed APK (base or split) into the sandbox.
     *
     * @return the copied file.
     * @throws IOException when the source is not a readable file or the copy fails.
     */
    fun copyApk(instanceId: Long, source: File): File {
        if (!source.isFile) {
            throw IOException("APK source is not a file: ${source.absolutePath}")
        }
        val target = File(apkDir(instanceId), source.name)
        source.copyTo(target, overwrite = true)
        return target
    }

    /**
     * Deletes the whole sandbox of [instanceId].
     *
     * @return true when the sandbox no longer exists.
     */
    fun delete(instanceId: Long): Boolean {
        val dir = instanceDir(instanceId)
        if (!dir.exists()) return true
        return dir.deleteRecursively()
    }

    /** Total bytes occupied by the sandbox of [instanceId]. */
    fun sizeBytes(instanceId: Long): Long {
        val dir = instanceDir(instanceId)
        if (!dir.exists()) return 0L
        return dir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    companion object {
        private const val APK_DIR = "apk"
        private const val DATA_DIR = "data"

        private val SANDBOX_DIRECTORIES = listOf(
            "",
            APK_DIR,
            "$DATA_DIR/files",
            "$DATA_DIR/cache",
            "$DATA_DIR/code_cache",
            "$DATA_DIR/shared_prefs"
        )
    }
}
