package dev.ghost.feature.instances

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.ghost.core.database.dao.AppInfoDao
import dev.ghost.core.database.dao.InstanceDao
import dev.ghost.core.database.entity.AppInfoEntity
import dev.ghost.core.database.entity.InstanceEntity
import dev.ghost.core.database.mapper.toDomain
import dev.ghost.core.model.DiscordEventType
import dev.ghost.core.model.InstanceStatus
import dev.ghost.core.util.TimeProvider
import dev.ghost.discord.DiscordNotificationDispatcher
import dev.ghost.engine.storage.InstanceProvisioner
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val timeProvider: TimeProvider,
    private val dispatcher: DiscordNotificationDispatcher,
    private val provisioner: InstanceProvisioner
) : ViewModel() {

    private val _errors = MutableStateFlow<String?>(null)
    val errors: StateFlow<String?> = _errors.asStateFlow()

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

    fun dismissError() {
        _errors.value = null
    }

    /**
     * Creates a real instance: the row is inserted first so the sandbox can be
     * keyed by its id, then the base and split APKs are copied into app-private
     * storage. If provisioning fails the row is rolled back, so the list never
     * shows an instance that has no data behind it.
     */
    fun clone(packageName: String, appLabel: String) {
        viewModelScope.launch {
            val nextIndex = (instanceDao.maxCloneIndex(packageName) ?: -1) + 1
            val entity = InstanceEntity(
                packageName = packageName,
                appLabel = appLabel,
                userHandle = nextIndex,
                cloneIndex = nextIndex,
                status = InstanceStatus.STOPPED,
                groupId = null,
                displayName = if (nextIndex == 0) appLabel else "$appLabel (#$nextIndex)",
                dataDir = "",
                createdAt = timeProvider.nowMillis(),
                lastStartedAt = null,
                lastStoppedAt = null,
                crashCount = 0,
                autoRestart = true,
                maxAutoRestarts = 3,
                pinned = false,
                isLocked = false
            )
            val id = instanceDao.upsert(entity)

            provisioner.provision(id, packageName).fold(
                onSuccess = { sandbox ->
                    instanceDao.update(entity.copy(id = id, dataDir = sandbox.absolutePath))
                    instanceDao.getById(id)?.toDomain()?.let { clone ->
                        dispatcher.notify(
                            type = DiscordEventType.APP_CLONED,
                            instance = clone,
                            appLabel = clone.displayName
                        )
                    }
                },
                onFailure = { error ->
                    instanceDao.deleteById(id)
                    _errors.value = error.message ?: "Cannot create instance storage"
                }
            )
        }
    }
}
