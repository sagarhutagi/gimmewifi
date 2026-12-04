package com.campusconnect.ui.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.domain.models.ActivityEvent
import com.campusconnect.domain.models.ActivityEventType
import com.campusconnect.domain.models.ActivityResult
import com.campusconnect.domain.repositories.ActivityLogRepository
import com.campusconnect.domain.usecases.ExportDiagnosticsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ActivityFilter(val label: String) {
    ALL("All"),
    AUTH("Auth"),
    NETWORK("Network"),
    ERRORS("Errors"),
    SESSION("Session")
}

data class ActivityUiState(
    val selectedFilter: ActivityFilter = ActivityFilter.ALL,
    val events: List<ActivityEvent> = emptyList(),
    val selectedEvent: ActivityEvent? = null
)

@HiltViewModel
class ActivityViewModel @Inject constructor(
    private val activityLogRepository: ActivityLogRepository,
    private val exportDiagnosticsUseCase: ExportDiagnosticsUseCase
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(ActivityFilter.ALL)
    private val selectedEvent = MutableStateFlow<ActivityEvent?>(null)

    val uiState: StateFlow<ActivityUiState> = combine(
        activityLogRepository.observeAll(),
        selectedFilter,
        selectedEvent
    ) { allEvents, filter, detail ->
        val filtered = when (filter) {
            ActivityFilter.ALL -> allEvents
            ActivityFilter.AUTH -> allEvents.filter {
                it.eventType in setOf(
                    ActivityEventType.AUTHENTICATION_STARTED,
                    ActivityEventType.AUTHENTICATION_SUCCESS,
                    ActivityEventType.AUTHENTICATION_FAILED,
                    ActivityEventType.ACCOUNT_SWITCHED,
                    ActivityEventType.MANUAL_INTERVENTION_REQUIRED
                )
            }
            ActivityFilter.NETWORK -> allEvents.filter {
                it.eventType in setOf(
                    ActivityEventType.WIFI_CONNECTED,
                    ActivityEventType.WIFI_DISCONNECTED,
                    ActivityEventType.REGISTERED_NETWORK_DETECTED,
                    ActivityEventType.CAPTIVE_PORTAL_DETECTED
                )
            }
            ActivityFilter.ERRORS -> allEvents.filter {
                it.result == ActivityResult.FAILURE || it.result == ActivityResult.WARNING
            }
            ActivityFilter.SESSION -> allEvents.filter {
                it.eventType in setOf(
                    ActivityEventType.INTERNET_VERIFIED,
                    ActivityEventType.SESSION_EXPIRED,
                    ActivityEventType.RETRY_INITIATED
                )
            }
        }
        ActivityUiState(
            selectedFilter = filter,
            events = filtered,
            selectedEvent = detail
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ActivityUiState()
    )

    fun setFilter(filter: ActivityFilter) {
        selectedFilter.value = filter
    }

    fun selectEvent(event: ActivityEvent?) {
        selectedEvent.value = event
    }

    fun clearHistory() {
        viewModelScope.launch {
            activityLogRepository.clearAll()
        }
    }

    suspend fun buildDiagnosticsReport(): String = exportDiagnosticsUseCase.buildSanitizedReport()
}
