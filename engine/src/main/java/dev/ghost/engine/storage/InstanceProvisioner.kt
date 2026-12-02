package dev.ghost.engine.storage

import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Turns a package name into a provisioned instance sandbox.
 *
 * Provisioning is all-or-nothing: when an APK cannot be copied the partially
 * created sandbox is removed again, so a failed clone never leaves orphaned
 * data behind.
 */
@Singleton
class InstanceProvisioner @Inject constructor(
    private val storage: InstanceStorage,
    private val apkResolver: InstalledApkResolver
) {

    fun provision(instanceId: Long, packageName: String): Result<File> {
        val sandbox = try {
            storage.provision(instanceId)
        } catch (e: IOException) {
            return Result.failure(e)
        }

        val apks = apkResolver.resolve(packageName).getOrElse { error ->
            storage.delete(instanceId)
            return Result.failure(error)
        }

        return try {
            apks.forEach { storage.copyApk(instanceId, it) }
            Result.success(sandbox)
        } catch (e: IOException) {
            storage.delete(instanceId)
            Result.failure(e)
        } catch (e: SecurityException) {
            storage.delete(instanceId)
            Result.failure(e)
        }
    }

    fun release(instanceId: Long): Result<Unit> {
        if (storage.delete(instanceId)) return Result.success(Unit)
        return Result.failure(
            IOException("Cannot delete sandbox of instance $instanceId")
        )
    }

    fun usageBytes(instanceId: Long): Long = storage.sizeBytes(instanceId)
}
