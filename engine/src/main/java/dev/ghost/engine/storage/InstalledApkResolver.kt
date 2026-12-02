package dev.ghost.engine.storage

import android.content.Context
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves the APK files of an installed package through [PackageManager].
 *
 * Only real files reported by the platform are returned; nothing is guessed from
 * a package name.
 */
@Singleton
class InstalledApkResolver @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun resolve(packageName: String): Result<List<File>> {
        val info = try {
            context.packageManager.getApplicationInfo(packageName, 0)
        } catch (e: PackageManager.NameNotFoundException) {
            return Result.failure(e)
        }

        val apks = buildList {
            add(File(info.sourceDir))
            info.splitSourceDirs?.forEach { add(File(it)) }
        }.filter { it.isFile }

        return if (apks.isEmpty()) {
            Result.failure(
                IOException("Package $packageName reports no readable APK on this device")
            )
        } else {
            Result.success(apks)
        }
    }
}
