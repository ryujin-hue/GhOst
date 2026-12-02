package dev.ghost.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.ghost.core.database.dao.InstanceDao
import dev.ghost.core.database.mapper.toDomain
import dev.ghost.core.datastore.SettingsRepository
import dev.ghost.core.model.Instance
import dev.ghost.core.model.InstanceGroup
import dev.ghost.core.model.InstanceStatus
import dev.ghost.engine.EngineManager
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val instances: List<Instance> = emptyList(),
    val groups: List<InstanceGroup> = emptyList(),
    val runningCount: Int = 0,
    val crashedCount: Int = 0,
    val isLoading: Boolean = true
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val instanceDao: InstanceDao,
    private val engineManager: EngineManager,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> =
        combine(instanceDao.observeAll(), settingsRepository.settings) { entities, _ ->
            val instances = entities.map { it.toDomain() }
            DashboardUiState(
                instances = instances,
                groups = instances.mapNotNull { instance ->
                    instance.groupId?.let { InstanceGroup(id = it, name = "Kumpulan ${it}") }
                }.distinct(),
                runningCount = instances.count { it.status == InstanceStatus.RUNNING },
                crashedCount = instances.count { it.status == InstanceStatus.CRASHED },
                isLoading = false
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DashboardUiState()
        )

    fun start(instance: Instance) {
        viewModelScope.launch { engineManager.start(instance) }
    }

    fun stop(instance: Instance) {
        viewModelScope.launch { engineManager.stop(instance, force = true) }
    }

    fun startAll() {
        viewModelScope.launch {
            engineManager.stopAll(emptyList())
            uiState.value.instances
                .filter { !it.status.isActive }
                .forEach { engineManager.start(it) }
        }
    }

    fun stopAll() {
        viewModelScope.launch {
            engineManager.stopAll(uiState.value.instances.filter { it.status.isActive })
        }
    }

    fun togglePinned(instance: Instance) {
        viewModelScope.launch { instanceDao.setPinned(instance.id, !instance.pinned) }
    }

    fun startGroup(groupId: Long) {
        viewModelScope.launch {
            uiState.value.instances
                .filter { it.groupId == groupId && !it.status.isActive }
                .forEach { engineManager.start(it) }
        }
    }

    fun stopGroup(groupId: Long) {
        viewModelScope.launch {
            engineManager.stopAll(
                uiState.value.instances.filter { it.groupId == groupId && it.status.isActive }
            )
        }
    }
}
