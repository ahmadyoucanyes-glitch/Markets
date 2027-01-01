package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.di.AppContainer
import com.example.domain.engine.ReferenceScenario
import com.example.domain.engine.ScenarioVerificationReport
import com.example.domain.model.DomainResult
import com.example.domain.model.ReportType
import com.example.domain.model.StoreSnapshot
import com.example.domain.model.UserRole
import com.example.domain.repository.PortStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class MarketsUiState(
    val snapshot: StoreSnapshot,
    val scenarioReport: ScenarioVerificationReport? = null,
    val portStatuses: List<PortStatus> = emptyList(),
    val reportSpecs: List<ReportType> = emptyList(),
    val backupStatusLabel: String = "",
    val recoveryWarningMessage: String? = null,
    val feedbackMessage: String? = null,
    val isFeedbackError: Boolean = false,
)

class MarketsViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MarketsUiState(
            snapshot = container.storeStateRepository.snapshot.value,
            portStatuses = container.portStatuses,
            reportSpecs = container.reportsRepository.getReportSpecs(),
            backupStatusLabel = container.backupService.lastSuccessfulBackupLabel(),
            recoveryWarningMessage = container.storeStateRepository.recoveryWarningMessage.value,
        ),
    )
    val uiState: StateFlow<MarketsUiState> = _uiState.asStateFlow()

    fun toggleRole() {
        val nextRole = if (container.authService.currentRole() == UserRole.OWNER) {
            UserRole.CASHIER
        } else {
            UserRole.OWNER
        }
        when (val result = container.authService.switchRole(nextRole)) {
            is DomainResult.Success -> {
                syncSnapshot(
                    feedback = "تم التبديل إلى صلاحية ${nextRole.titleAr}.",
                    isError = false,
                )
            }
            is DomainResult.Error -> {
                syncSnapshot(feedback = result.error.messageAr, isError = true)
            }
        }
    }

    fun resetDemoData() {
        container.storeStateRepository.resetDemoData()
        _uiState.update {
            it.copy(
                snapshot = container.storeStateRepository.snapshot.value,
                scenarioReport = null,
                feedbackMessage = "تمت إعادة ضبط البيانات إلى الأرصدة الافتتاحية المرجعية.",
                isFeedbackError = false,
            )
        }
    }

    fun runReferenceScenario() {
        val previousRole = container.authService.currentRole()
        // Section 6 includes owner withdrawal and shortage approval, so execute as OWNER
        if (previousRole != UserRole.OWNER) {
            container.authService.switchRole(UserRole.OWNER)
        }
        val result = ReferenceScenario.execute(
            storeRepo = container.storeStateRepository,
            inventoryRepo = container.inventoryRepository,
            salesRepo = container.salesRepository,
            customersRepo = container.customersRepository,
            returnsRepo = container.returnsRepository,
            purchasesRepo = container.purchasesRepository,
            cashboxRepo = container.cashboxRepository,
            shiftsRepo = container.shiftsRepository,
            approveShortageAsLoss = true,
        )
        when (result) {
            is DomainResult.Success -> {
                val report = result.value
                val passedCount = report.checks.count { it.matched }
                _uiState.update {
                    it.copy(
                        snapshot = container.storeStateRepository.snapshot.value,
                        scenarioReport = report,
                        feedbackMessage = if (report.allPassed) {
                            "نجح سيناريو اليوم الكامل: مطابقة $passedCount/${report.checks.size} بند وتوازن الميزانية."
                        } else {
                            "اكتمل السيناريو مع فروقات: $passedCount/${report.checks.size}."
                        },
                        isFeedbackError = !report.allPassed,
                    )
                }
            }
            is DomainResult.Error -> {
                syncSnapshot(feedback = result.error.messageAr, isError = true)
            }
        }
    }

    fun triggerSimulatedBackup() {
        when (val result = container.backupService.createBackup()) {
            is DomainResult.Success -> {
                _uiState.update {
                    it.copy(
                        backupStatusLabel = container.backupService.lastSuccessfulBackupLabel(),
                        feedbackMessage = result.value,
                        isFeedbackError = false,
                    )
                }
            }
            is DomainResult.Error -> {
                syncSnapshot(feedback = result.error.messageAr, isError = true)
            }
        }
    }

    fun dismissRecoveryWarning() {
        container.storeStateRepository.dismissRecoveryWarning()
        _uiState.update { it.copy(recoveryWarningMessage = null) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null, isFeedbackError = false) }
    }

    private fun syncSnapshot(feedback: String? = null, isError: Boolean = false) {
        _uiState.update {
            it.copy(
                snapshot = container.storeStateRepository.snapshot.value,
                feedbackMessage = feedback,
                isFeedbackError = isError,
            )
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MarketsViewModel(container) as T
                }
            }
    }
}
