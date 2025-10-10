package beta.healthmonitor.ui.memory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import beta.healthmonitor.data.memory.MemoryCategory
import beta.healthmonitor.data.memory.MemoryManager
import beta.healthmonitor.data.memory.MemoryUsageSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class MemoryViewModel @Inject constructor(
    private val memoryManager: MemoryManager
) : ViewModel() {

    val usage: StateFlow<MemoryUsageSnapshot> = memoryManager
        .observeUsage()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MemoryUsageSnapshot.empty()
        )

    fun clearAll() {
        memoryManager.clearAll()
    }

    fun clear(category: MemoryCategory) {
        memoryManager.clear(category)
    }
}
