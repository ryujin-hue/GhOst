package dev.ghost.feature.instances

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.ghost.core.database.dao.AppInfoDao
import dev.ghost.core.database.dao.InstanceDao
import dev.ghost.core.database.entity.AppInfoEntity
import dev.ghost.core.database.entity.InstanceEntity
import dev.ghost.core.model.InstanceStatus
import dev.ghost.core.util.TimeProvider
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InstalledApp(
    val packageName: String,
    val label: String,
    val cloneCount: Int,
    val isRunning: Boolean
)

@HiltViewModel
class InstancesViewModel @Inject constructor(
    private val appInfoDao: AppInfoDao,
    private val instanceDao: InstanceDao,
    private val timeProvider: TimeProvider
) : ViewModel() {

    val apps: StateFlow<List<InstalledApp>> =
        appInfoDao.observeAll()
            .map { entities ->
                entities.map { entity ->
                    val clones = instanceDao.getByPackage(entity.packageName)
                    InstalledApp(
                        packageName = entity.packageName,
                        label = entity.label,
                        cloneCount = clones.size,
                        isRunning = clones.any { it.status == InstanceStatus.RUNNING }
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun registerApp(entity: AppInfoEntity) {
        viewModelScope.launch { appInfoDao.upsert(entity) }
    }

    fun clone(packageName: String, appLabel: String, dataDir: String) {
        viewModelScope.launch {
            val nextIndex = (instanceDao.maxCloneIndex(packageName) ?: -1) + 1
            instanceDao.upsert(
                InstanceEntity(
                    packageName = packageName,
                    appLabel = appLabel,
                    userHandle = nextIndex,
                    cloneIndex = nextIndex,
                    status = InstanceStatus.STOPPED,
                    groupId = null,
                    displayName = if (nextIndex == 0) appLabel else "$appLabel (#$nextIndex)",
                    dataDir = dataDir,
                    createdAt = timeProvider.nowMillis(),
                    lastStartedAt = null,
                    lastStoppedAt = null,
                    crashCount = 0,
                    autoRestart = true,
                    maxAutoRestarts = 3,
                    pinned = false,
                    isLocked = false
                )
            )
        }
    }
}
