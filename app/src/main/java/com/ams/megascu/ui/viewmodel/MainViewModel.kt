package com.ams.megascu.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ams.megascu.BuildConfig
import com.ams.megascu.MegasApplication
import com.ams.megascu.data.db.PlanStatusEntity
import com.ams.megascu.data.ussd.UssdBatchReport
import com.ams.megascu.data.ussd.UssdStatusSync
import com.ams.megascu.data.ussd.UssdResult
import com.ams.megascu.data.ussd.EtecsaUssdParser
import com.ams.megascu.data.ussd.SimOperatorUtils
import com.ams.megascu.data.ussd.UssdCallback
import com.ams.megascu.data.ussd.UssdExecutor
import com.ams.megascu.service.EtecsaMonitoringService
import com.ams.megascu.utils.GitHubUpdateChecker
import com.ams.megascu.utils.UpdateCheckResult
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi

sealed interface UssdUiState {
    object Idle : UssdUiState
    data class Executing(val code: String, val title: String? = null) : UssdUiState
    data class Success(val code: String, val rawResponse: String, val message: String, val title: String? = null) : UssdUiState
    data class Error(val code: String, val errorMessage: String, val title: String? = null) : UssdUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MegasApplication
    private val repository = app.repository
    val ussdExecutor = UssdExecutor(application)

    private val _selectedSimSlot = MutableStateFlow(1)
    val selectedSimSlot: StateFlow<Int> = _selectedSimSlot

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val planStatus: StateFlow<PlanStatusEntity?> = _selectedSimSlot
        .flatMapLatest { slot -> repository.getPlanStatus(slot) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing

    val smsAlertsEnabled: StateFlow<Boolean> = repository.smsAlertsEnabled
    val dailyLimitAlertsEnabled: StateFlow<Boolean> = repository.dailyLimitAlertsEnabled
    val dataThresholdAlertEnabled: StateFlow<Boolean> = repository.dataThresholdAlertEnabled
    val dataThresholdPercent: StateFlow<Int> = repository.dataThresholdPercent
    val expirationAlertDays: StateFlow<Int> = repository.expirationAlertDays
    val secondExpirationAlertEnabled: StateFlow<Boolean> = repository.secondExpirationAlertEnabled
    val secondExpirationAlertDays: StateFlow<Int> = repository.secondExpirationAlertDays
    val rechargeAlertEnabled: StateFlow<Boolean> = repository.rechargeAlertEnabled
    val onboardingComplete: StateFlow<Boolean> = repository.onboardingComplete
    val coachMarkCompleted: StateFlow<Boolean> = repository.coachMarkCompleted
    val isDarkTheme: StateFlow<Boolean> = repository.isDarkTheme
    val themeMode: StateFlow<String> = repository.themeMode
    val isAmoledMode: StateFlow<Boolean> = repository.isAmoledMode
    val syncIntervalHours: StateFlow<Int> = repository.syncIntervalHours
    val lowDataThresholdMb: StateFlow<Long> = repository.lowDataThresholdMb
    val useMonospaceFont: StateFlow<Boolean> = repository.useMonospaceFont
    val isSimpleMode: StateFlow<Boolean> = repository.isSimpleMode
    val useAlternativeUsageEstimator: StateFlow<Boolean> = repository.useAlternativeUsageEstimator
    val useDynamicColors: StateFlow<Boolean> = repository.useDynamicColors
    val disableBlurEffects: StateFlow<Boolean> = repository.disableBlurEffects
    val paletteStyle: StateFlow<String> = repository.paletteStyle
    val dualSimEnabled: StateFlow<Boolean> = repository.dualSimEnabled
    private val _detectedSims = MutableStateFlow<List<com.ams.megascu.data.ussd.SimOperatorDetails>>(emptyList())
    val detectedSims: StateFlow<List<com.ams.megascu.data.ussd.SimOperatorDetails>> = _detectedSims
    private var lastAutomaticSimWarning: String? = null

    private val _pendingAction = MutableStateFlow<String?>(null)
    val pendingAction: StateFlow<String?> = _pendingAction

    val securityEnabled: StateFlow<Boolean> = repository.securityEnabled
    val securityPin: StateFlow<String> = repository.securityPin
    val biometricsEnabled: StateFlow<Boolean> = repository.biometricsEnabled
    val protectionScope: StateFlow<String> = repository.protectionScope

    val quickActionCode: StateFlow<String> = repository.quickActionCode
    val quickActionLabel: StateFlow<String> = repository.quickActionLabel

    fun setQuickAction(code: String, label: String) = repository.setQuickAction(code, label)

    fun setSecurityEnabled(enabled: Boolean) = repository.setSecurityEnabled(enabled)
    fun setSecurityPin(pin: String) = repository.setSecurityPin(pin)
    fun setBiometricsEnabled(enabled: Boolean) = repository.setBiometricsEnabled(enabled)
    fun setProtectionScope(scope: String) = repository.setProtectionScope(scope)


    val usageHistory = _selectedSimSlot
        .flatMapLatest { slot -> repository.getUsageHistory(slot) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val smsLogs = _selectedSimSlot
        .flatMapLatest { slot -> repository.getSmsLogs(slot) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _ussdState = MutableStateFlow<UssdUiState>(UssdUiState.Idle)
    val ussdState: StateFlow<UssdUiState> = _ussdState

    private val _isIndividualQueryRunning = MutableStateFlow(false)
    val isIndividualQueryRunning: StateFlow<Boolean> = _isIndividualQueryRunning

    val isAnyUssdRunning: StateFlow<Boolean> = kotlinx.coroutines.flow.combine(
        _isRefreshing,
        _isIndividualQueryRunning
    ) { refreshing, individual ->
        refreshing || individual
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = false
    )

    private val _missingSimAlertSlot = MutableStateFlow<Int?>(null)
    val missingSimAlertSlot: StateFlow<Int?> = _missingSimAlertSlot

    private val _nonCubacelSimAlert = MutableStateFlow<com.ams.megascu.data.ussd.SimOperatorDetails?>(null)
    val nonCubacelSimAlert: StateFlow<com.ams.megascu.data.ussd.SimOperatorDetails?> = _nonCubacelSimAlert

    private fun isConfirmedNonCubacel(details: com.ams.megascu.data.ussd.SimOperatorDetails): Boolean {
        if (details.isCubacel || details.isPendingInfo || details.isAbsent) return false
        val name = details.operatorName.trim().lowercase()
        if (name.isEmpty() ||
            name.startsWith("sim no disponible") ||
            name.startsWith("operadora desconocida") ||
            name.startsWith("obteniendo información") ||
            name.startsWith("sim ausente") ||
            name.startsWith("sim") ||
            name.startsWith("slot") ||
            name.startsWith("card") ||
            name.contains("unknown")
        ) {
            return false
        }
        return true
    }

    fun selectSimSlot(slot: Int, context: android.content.Context? = null): Boolean {
        if (_isRefreshing.value || _isIndividualQueryRunning.value || ussdExecutor.isBusy()) return false
        val appContext = context ?: getApplication()
        val details = com.ams.megascu.data.ussd.SimOperatorUtils.checkSimOperator(appContext, slot, ussdExecutor.isEmulator())
        val isAvailable = com.ams.megascu.data.ussd.SimOperatorUtils.isSimSlotAvailable(appContext, slot, ussdExecutor.isEmulator())
        if (!isAvailable && details.isAbsent) {
            _missingSimAlertSlot.value = slot
            return false
        }
        if (!details.isCubacel && isConfirmedNonCubacel(details)) {
            _nonCubacelSimAlert.value = details
        } else {
            _nonCubacelSimAlert.value = null
        }
        _selectedSimSlot.value = slot
        refreshMidnightDaysOffline()
        return true
    }

    fun dismissMissingSimAlert() {
        _missingSimAlertSlot.value = null
    }

    fun checkSimOperatorCompatibility(simSlot: Int): Boolean {
        if (ussdExecutor.isEmulator()) return true
        val details = com.ams.megascu.data.ussd.SimOperatorUtils.checkSimOperator(getApplication(), simSlot, ussdExecutor.isEmulator())
        if (!details.isCubacel) {
            if (isConfirmedNonCubacel(details)) {
                _nonCubacelSimAlert.value = details
                return false
            }
            _nonCubacelSimAlert.value = null
            return true
        }
        _nonCubacelSimAlert.value = null
        return true
    }

    fun dismissNonCubacelAlert() {
        _nonCubacelSimAlert.value = null
    }

    init {
        checkDailyLimitAlert()
        refreshMidnightDaysOffline()
    }

    fun refreshMidnightDaysOffline() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                repository.checkAndUpdateMidnightDays()
            } catch (e: Exception) {
                android.util.Log.e("MegasCU", "Unhandled exception", e)
            }
        }
    }

    fun checkDailyLimitAlert() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            com.ams.megascu.service.DailyLimitAlertManager.checkAndNotify(getApplication())
        }
    }

    fun toggleDailyLimitAlerts(enabled: Boolean) {
        repository.setDailyLimitAlertsEnabled(enabled)
        if (enabled) {
            checkDailyLimitAlert()
        }
    }

    fun toggleDataThresholdAlerts(enabled: Boolean) {
        repository.setDataThresholdAlertEnabled(enabled)
        if (enabled) {
            checkDailyLimitAlert()
        }
    }

    fun setDataThresholdPercent(percent: Int) {
        repository.setDataThresholdPercent(percent)
        checkDailyLimitAlert()
    }

    fun setExpirationAlertDays(days: Int) {
        repository.setExpirationAlertDays(days)
        checkDailyLimitAlert()
    }

    fun setSecondExpirationAlertEnabled(enabled: Boolean) {
        repository.setSecondExpirationAlertEnabled(enabled)
        checkDailyLimitAlert()
    }

    fun setSecondExpirationAlertDays(days: Int) {
        repository.setSecondExpirationAlertDays(days)
        checkDailyLimitAlert()
    }

    fun toggleRechargeAlerts(enabled: Boolean) {
        repository.setRechargeAlertEnabled(enabled)
    }

    fun setPendingAction(action: String?) {
        _pendingAction.value = action
    }

    fun clearPendingAction() {
        _pendingAction.value = null
    }

    fun resetOnboarding() {
        repository.resetOnboarding()
    }

    fun resetAllSettings() {
        repository.resetAllSettings()
    }

    fun toggleSimpleMode(enabled: Boolean) {
        repository.setSimpleMode(enabled)
    }

    fun toggleDarkTheme(enabled: Boolean) {
        repository.setDarkTheme(enabled)
    }

    fun setThemeMode(mode: String) {
        repository.setThemeMode(mode)
    }

    fun setAmoledMode(enabled: Boolean) {
        repository.setAmoledMode(enabled)
    }

    private val _easterEggAmoledActive = MutableStateFlow(false)
    val easterEggAmoledActive: StateFlow<Boolean> = _easterEggAmoledActive

    fun setEasterEggAmoledActive(active: Boolean) {
        _easterEggAmoledActive.value = active
    }


    fun setSyncIntervalHours(hours: Int) {
        repository.setSyncIntervalHours(hours)
    }

    fun setLowDataThresholdMb(thresholdMb: Long) {
        repository.setLowDataThresholdMb(thresholdMb)
    }

    fun toggleDynamicColors(enabled: Boolean) {
        repository.setUseDynamicColors(enabled)
    }

    fun setDisableBlurEffects(disabled: Boolean) {
        repository.setDisableBlurEffects(disabled)
    }

    fun setUseAlternativeUsageEstimator(enabled: Boolean) {
        repository.setUseAlternativeUsageEstimator(enabled)
    }

    fun setPaletteStyle(style: String) {
        repository.setPaletteStyle(style)
    }

    fun toggleMonospaceFont(enabled: Boolean) {
        repository.setUseMonospaceFont(enabled)
    }

    /** Called on resume and subscription changes; never switches SIM during an active USSD. */
    fun refreshDetectedSims(): Boolean {
        if (_isRefreshing.value || _isIndividualQueryRunning.value || ussdExecutor.isBusy()) return false
        val context = getApplication<Application>()
        val emulator = ussdExecutor.isEmulator()
        if (!emulator && !com.ams.megascu.utils.PermissionUtils.hasPhoneStatePermission(context)) {
            _detectedSims.value = emptyList()
            return true
        }
        val details = (1..2).map { SimOperatorUtils.checkSimOperator(context, it, emulator) }
        _detectedSims.value = details
        val first = details[0]
        val second = details[1]
        val secondAvailable = SimOperatorUtils.isSimSlotAvailable(context, 2, emulator)
        if (!secondAvailable && (second.isPendingInfo || !second.isAbsent)) return false
        if (repository.dualSimEnabled.value != secondAvailable) repository.setDualSimEnabled(secondAvailable)
        if (!secondAvailable && _selectedSimSlot.value == 2) {
            _selectedSimSlot.value = 1
            _missingSimAlertSlot.value = 2
            refreshMidnightDaysOffline()
        } else if (secondAvailable && first.isAbsent && _selectedSimSlot.value == 1) {
            _selectedSimSlot.value = 2
            refreshMidnightDaysOffline()
        }
        val warning = details.firstOrNull { isConfirmedNonCubacel(it) }
        val warningKey = warning?.let {
            "${it.simSlot}:${SimOperatorUtils.getSubscriptionIdForSlot(context, it.simSlot)}:${it.operatorName}"
        }
        if (warningKey != null && warningKey != lastAutomaticSimWarning && _nonCubacelSimAlert.value == null) {
            _nonCubacelSimAlert.value = warning
        }
        lastAutomaticSimWarning = warningKey
        return details.none { it.isPendingInfo }
    }

    fun toggleDualSim(enabled: Boolean, context: android.content.Context? = null) {
        if (enabled) {
            val appContext = context ?: getApplication()
            val sim2Available = com.ams.megascu.data.ussd.SimOperatorUtils.isSimSlotAvailable(appContext, 2, ussdExecutor.isEmulator())
            if (!sim2Available) {
                repository.setDualSimEnabled(false)
                _missingSimAlertSlot.value = 2
                return
            }
            repository.setDualSimEnabled(true)
            val detailsSim2 = com.ams.megascu.data.ussd.SimOperatorUtils.checkSimOperator(appContext, 2, ussdExecutor.isEmulator())
            if (!detailsSim2.isCubacel && isConfirmedNonCubacel(detailsSim2)) {
                _nonCubacelSimAlert.value = detailsSim2
            } else {
                _nonCubacelSimAlert.value = null
            }
        } else {
            repository.setDualSimEnabled(false)
            _selectedSimSlot.value = 1
        }
    }

    fun executePurchaseUssd(code: String, simSlot: Int = _selectedSimSlot.value) {
        if (!checkSimOperatorCompatibility(simSlot)) {
            return
        }
        if (_isRefreshing.value || _isIndividualQueryRunning.value || ussdExecutor.isBusy()) {
            android.widget.Toast.makeText(
                getApplication(),
                "Hay una consulta USSD en progreso. Por favor, espera a que finalice.",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            return
        }
        ussdExecutor.executePurchaseUssd(code, simSlot)
    }

    fun executeUssdQuery(code: String, title: String? = null, simSlot: Int = _selectedSimSlot.value, useSimulationIfError: Boolean = true, silent: Boolean = false, showLoading: Boolean = true) {
        if (!checkSimOperatorCompatibility(simSlot)) {
            return
        }
        if (_isRefreshing.value || _isIndividualQueryRunning.value || ussdExecutor.isBusy()) {
            if (!silent) {
                android.widget.Toast.makeText(
                    getApplication(),
                    "Hay una consulta USSD en progreso. Por favor, espera a que finalice.",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
            return
        }
        _isIndividualQueryRunning.value = true
        viewModelScope.launch {
            try {
                if (!silent && showLoading) _ussdState.value = UssdUiState.Executing(code, title)
                val sync = UssdStatusSync(app, ussdExecutor)
                if (code == "vigencia_special") {
                    val report = sync.run(UssdBatchReport.STATUS_CODES, simSlot)
                    if (!silent) {
                        _ussdState.value = if (report.isComplete) {
                            UssdUiState.Success(code, "Vigencia consultada", report.message(simSlot), title)
                        } else UssdUiState.Error(code, report.message(simSlot), title)
                    }
                    if (!report.isComplete) showRefreshResult(report, simSlot)
                } else {
                    when (val result = sync.query(code, simSlot)) {
                        is UssdResult.Success -> if (!silent) {
                            _ussdState.value = UssdUiState.Success(code, result.response, result.response, title)
                        }
                        is UssdResult.Error -> if (!silent) {
                            _ussdState.value = UssdUiState.Error(code, result.message, title)
                        }
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                if (!silent) _ussdState.value = UssdUiState.Idle
                throw cancelled
            } catch (error: Exception) {
                if (!silent) _ussdState.value = UssdUiState.Error(code, "No se pudo completar la consulta.", title)
                android.util.Log.e("MegasCU", "Consulta fallida", error)
            } finally {
                _isIndividualQueryRunning.value = false
            }
        }
    }

    fun processAndSaveUssdResponse(code: String, responseText: String, isSimulated: Boolean = false, silent: Boolean = false, title: String? = null, simSlot: Int = _selectedSimSlot.value) {
        viewModelScope.launch {
            val parsed = EtecsaUssdParser.parseUssdResponse(responseText, code)
            repository.saveParsedData(parsed, responseText, simSlot = simSlot, recordDataSample = code == "*222*328#")
            if (!silent) {
                val successMsg = if (isSimulated) {
                    "Simulado (SIM $simSlot):\n$responseText"
                } else {
                    responseText
                }
                _ussdState.value = UssdUiState.Success(code, responseText, successMsg, title)
            }
        }
    }

    fun toggleSmsAlerts(enabled: Boolean) {
        viewModelScope.launch {
            repository.setSmsAlertsEnabled(enabled)
            if (!enabled) {
                EtecsaMonitoringService.stopAlert(app)
            } else {
                // Not generating SMS alert because date is not standard
            }
        }
    }

    fun simulateIncomingSms(smsText: String, simSlot: Int = _selectedSimSlot.value) {
        viewModelScope.launch {
            val extractedDate = EtecsaUssdParser.parseEtecsaSms(smsText)
            val subId = SimOperatorUtils.getSubscriptionIdForSlot(app, simSlot)
            repository.logInterceptedSms("Cubacel-ETECSA", smsText, extractedDate, simSlot = simSlot, subscriptionId = subId)
        }
    }

    fun dismissUssdDialog() {
        _ussdState.value = UssdUiState.Idle
    }

    private var refreshJob: kotlinx.coroutines.Job? = null

    fun refreshAllStatus(simSlot: Int = _selectedSimSlot.value) {
        if (!checkSimOperatorCompatibility(simSlot)) {
            return
        }
        if (_isRefreshing.value || _isIndividualQueryRunning.value || ussdExecutor.isBusy()) {
            android.widget.Toast.makeText(
                getApplication(),
                "Hay una consulta USSD en curso. Por favor, espera a que finalice.",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            return
        }
        refreshJob?.cancel()
        _isRefreshing.value = true
        refreshJob = viewModelScope.launch {
            try {
                val sync = UssdStatusSync(app, ussdExecutor)
                val report = sync.run(UssdBatchReport.STATUS_CODES, simSlot)
                // Retry failures once; a valid zero balance is not a failed query.
                for (code in report.failedCodes()) {
                    delay(1000L)
                    report.record(code, sync.query(code, simSlot))
                }
                showRefreshResult(report, simSlot)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                android.widget.Toast.makeText(app, "No se completó la actualización de SIM $simSlot.", android.widget.Toast.LENGTH_LONG).show()
                android.util.Log.e("MegasCU", "Actualización incompleta", error)
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private fun showRefreshResult(report: UssdBatchReport, simSlot: Int) {
        android.widget.Toast.makeText(app, report.message(simSlot),
            if (report.isComplete) android.widget.Toast.LENGTH_SHORT else android.widget.Toast.LENGTH_LONG).show()
    }

    fun completeOnboarding() {
        repository.setOnboardingComplete()
    }

    fun completeCoachMark() {
        repository.setCoachMarkCompleted(true)
    }

    fun restartCoachMark() {
        repository.setCoachMarkCompleted(false)
    }

    private val _updateCheckResult = MutableStateFlow<UpdateCheckResult?>(null)
    val updateCheckResult: StateFlow<UpdateCheckResult?> = _updateCheckResult

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate

    private val _hasPendingUpdateBadge = MutableStateFlow(false)
    val hasPendingUpdateBadge: StateFlow<Boolean> = _hasPendingUpdateBadge

    init {
        refreshPendingUpdateBadge()
    }

    fun refreshPendingUpdateBadge() {
        val prefs = app.getSharedPreferences("megas_prefs", android.content.Context.MODE_PRIVATE)
        val isAvailable = prefs.getBoolean(GitHubUpdateChecker.PREF_UPDATE_AVAILABLE, false)
        val latestCode = prefs.getInt(GitHubUpdateChecker.PREF_UPDATE_VERSION_CODE, 0)
        val latestName = prefs.getString(GitHubUpdateChecker.PREF_UPDATE_VERSION_NAME, "") ?: ""

        val isNewer = isAvailable && latestName.isNotBlank() && GitHubUpdateChecker.isVersionNewer(
            remoteTag = latestName,
            remoteReleaseName = latestName,
            remoteCode = latestCode,
            currentCode = BuildConfig.VERSION_CODE,
            currentName = BuildConfig.VERSION_NAME
        )

        // Limpiar preferencias residuales de versiones anteriores si ya estamos en una versión igual o superior
        if (!isNewer && isAvailable) {
            prefs.edit()
                .putBoolean(GitHubUpdateChecker.PREF_UPDATE_AVAILABLE, false)
                .remove(GitHubUpdateChecker.PREF_UPDATE_VERSION_NAME)
                .remove(GitHubUpdateChecker.PREF_UPDATE_VERSION_CODE)
                .apply()
        }

        _hasPendingUpdateBadge.value = isNewer
    }

    /**
     * Realiza una comprobación silenciosa en background con el servidor de GitHub al iniciar la app.
     * Si detecta una nueva versión disponible, despliega automáticamente el diálogo de actualización
     * y emite la notificación del sistema.
     */
    fun checkUpdatesSilentlyOnLaunch() {
        viewModelScope.launch {
            try {
                val prefs = app.getSharedPreferences("megas_prefs", android.content.Context.MODE_PRIVATE)
                val checkOnLaunch = prefs.getBoolean(GitHubUpdateChecker.PREF_CHECK_UPDATES_ON_LAUNCH, true)
                val autoCheck = prefs.getBoolean(GitHubUpdateChecker.PREF_AUTO_UPDATE_CHECK, true)
                if (!checkOnLaunch || !autoCheck) {
                    refreshPendingUpdateBadge()
                    return@launch
                }

                val result = GitHubUpdateChecker.checkForUpdates(app)
                if (result.isSuccess && result.isUpdateAvailable) {
                    val dismissed = prefs.getString(GitHubUpdateChecker.PREF_UPDATE_DISMISSED_VERSION, "")
                    if (result.latestVersionName != dismissed) {
                        _updateCheckResult.value = result
                        com.ams.megascu.service.UpdateNotificationHelper.sendUpdateNotification(
                            context = app,
                            versionName = result.latestVersionName,
                            changelog = result.changelog,
                            apkUrl = result.apkDownloadUrl
                        )
                    }
                }
            } catch (e: Exception) {
                // Comprobación silenciosa: no se interrumpe la navegación del usuario ante fallos de red
            } finally {
                refreshPendingUpdateBadge()
            }
        }
    }

    fun checkForAppUpdates(force: Boolean = false) {
        viewModelScope.launch {
            val prefs = app.getSharedPreferences("megas_prefs", android.content.Context.MODE_PRIVATE)
            val autoCheck = prefs.getBoolean(GitHubUpdateChecker.PREF_AUTO_UPDATE_CHECK, true)
            if (!force && !autoCheck) {
                refreshPendingUpdateBadge()
                return@launch
            }

            val lastCheck = prefs.getLong(GitHubUpdateChecker.PREF_LAST_UPDATE_CHECK_TIME, 0L)
            val now = System.currentTimeMillis()
            // If not forced, only query network if more than 24h passed
            if (!force && (now - lastCheck < 24 * 60 * 60 * 1000L)) {
                // If there is already a saved update available and not dismissed
                val isAvailable = prefs.getBoolean(GitHubUpdateChecker.PREF_UPDATE_AVAILABLE, false)
                val versionName = prefs.getString(GitHubUpdateChecker.PREF_UPDATE_VERSION_NAME, "") ?: ""
                val versionCode = prefs.getInt(GitHubUpdateChecker.PREF_UPDATE_VERSION_CODE, 0)
                val dismissed = prefs.getString(GitHubUpdateChecker.PREF_UPDATE_DISMISSED_VERSION, "")
                val isStrictlyNewer = isAvailable && versionName.isNotBlank() && GitHubUpdateChecker.isVersionNewer(
                    remoteTag = versionName,
                    remoteReleaseName = versionName,
                    remoteCode = versionCode,
                    currentCode = BuildConfig.VERSION_CODE,
                    currentName = BuildConfig.VERSION_NAME
                )
                if (isStrictlyNewer && versionName != dismissed) {
                    _updateCheckResult.value = UpdateCheckResult(
                        isSuccess = true,
                        isUpdateAvailable = true,
                        latestVersionName = versionName,
                        latestVersionCode = versionCode,
                        releaseTitle = prefs.getString(GitHubUpdateChecker.PREF_UPDATE_TITLE, "") ?: "",
                        changelog = prefs.getString(GitHubUpdateChecker.PREF_UPDATE_CHANGELOG, "") ?: "",
                        apkDownloadUrl = prefs.getString(GitHubUpdateChecker.PREF_UPDATE_APK_URL, null),
                        releaseHtmlUrl = prefs.getString(GitHubUpdateChecker.PREF_UPDATE_RELEASE_URL, "") ?: "",
                        sha256Checksum = prefs.getString(GitHubUpdateChecker.PREF_UPDATE_SHA256, null)
                    )
                }
                refreshPendingUpdateBadge()
                return@launch
            }

            _isCheckingUpdate.value = true
            val result = GitHubUpdateChecker.checkForUpdates(app)
            _isCheckingUpdate.value = false
            if (result.isSuccess && result.isUpdateAvailable) {
                val dismissed = prefs.getString(GitHubUpdateChecker.PREF_UPDATE_DISMISSED_VERSION, "")
                if (force || result.latestVersionName != dismissed) {
                    _updateCheckResult.value = result
                }
            } else if (force) {
                _updateCheckResult.value = result
            }
            refreshPendingUpdateBadge()
        }
    }

    fun dismissUpdateDialog() {
        val currentResult = _updateCheckResult.value
        if (currentResult != null && currentResult.isUpdateAvailable) {
            val prefs = app.getSharedPreferences("megas_prefs", android.content.Context.MODE_PRIVATE)
            prefs.edit().putString(GitHubUpdateChecker.PREF_UPDATE_DISMISSED_VERSION, currentResult.latestVersionName).apply()
        }
        _updateCheckResult.value = null
        refreshPendingUpdateBadge()
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            try {
                val prefs = app.getSharedPreferences("megas_prefs", android.content.Context.MODE_PRIVATE)
                prefs.edit().putBoolean("pref_force_emulator_mode", false).apply()
            } catch (e: Exception) {
                // ignore
            }
        }
    }
}
