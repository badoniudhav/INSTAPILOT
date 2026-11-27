package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.CaptionAiRepository
import com.example.data.ai.GeneratedCaptionResult
import com.example.data.ai.VideoFrameExtractor
import com.example.data.instagram.ApiConfigurationStatus
import com.example.data.instagram.InstagramPublisherAdapter
import com.example.data.repository.AutomationExecutionReport
import com.example.data.repository.InstaPilotRepository
import com.example.model.AppNotification
import com.example.model.AutomationConfig
import com.example.model.AutomationStatus
import com.example.model.CaptionLanguage
import com.example.model.CaptionStyle
import com.example.model.IgConnectionMode
import com.example.model.IgTokenStatus
import com.example.model.NotificationType
import com.example.model.PublishLog
import com.example.model.Reel
import com.example.model.UiState
import com.example.scheduler.DailyAutomationScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CaptionDraftState(
    val selectedReelId: String = "",
    val captionText: String = "",
    val hashtags: List<String> = emptyList(),
    val visualSummary: String = "",
    val analyzedFramesCount: Int = 0,
    val language: CaptionLanguage = CaptionLanguage.ENGLISH,
    val style: CaptionStyle = CaptionStyle.VIRAL_HOOK,
    val hashtagCount: Int = 10,
    val isGenerating: Boolean = false,
    val error: String? = null
)

class InstaPilotViewModel(
    private val repository: InstaPilotRepository,
    private val captionAi: CaptionAiRepository,
    private val instagramAdapter: InstagramPublisherAdapter,
    val frameExtractor: VideoFrameExtractor,
    private val scheduler: DailyAutomationScheduler,
    private val currentUserId: String
) : ViewModel() {

    val reelsState: StateFlow<UiState<List<Reel>>> = repository.observeReels(currentUserId)
        .map<List<Reel>, UiState<List<Reel>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError("observeReels", error)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val logsState: StateFlow<UiState<List<PublishLog>>> = repository.observePublishLogs(currentUserId)
        .map<List<PublishLog>, UiState<List<PublishLog>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError("observePublishLogs", error)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val configState: StateFlow<UiState<AutomationConfig>> = repository.observeAutomationConfig(currentUserId)
        .map<AutomationConfig, UiState<AutomationConfig>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError("observeConfig", error)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val notificationsState: StateFlow<UiState<List<AppNotification>>> = repository.observeNotifications(currentUserId)
        .map<List<AppNotification>, UiState<List<AppNotification>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError("observeNotifications", error)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    private val _captionDraft = MutableStateFlow(CaptionDraftState())
    val captionDraft: StateFlow<CaptionDraftState> = _captionDraft.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _lastAutomationReport = MutableStateFlow<AutomationExecutionReport?>(null)
    val lastAutomationReport: StateFlow<AutomationExecutionReport?> = _lastAutomationReport.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureWorkspaceInitialized()
                .onFailure { err ->
                    Log.e(TAG, "Workspace init failed", err)
                    _statusBanner.value = err.localizedMessage ?: "Failed to initialize workspace"
                }
        }
    }

    private fun unwrapFirestoreError(tag: String, error: Throwable): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Firestore stream error [$tag]", rootError)
        return UiState.Error(rootError.localizedMessage ?: "Firestore sync error")
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun describeInstagramApi(config: AutomationConfig): ApiConfigurationStatus =
        instagramAdapter.describeApiReadiness(config)

    fun importVideos(uris: List<Uri>, category: String) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            var successCount = 0
            var failureMsg: String? = null
            for (uri in uris) {
                try {
                    val meta = frameExtractor.importPickedVideo(uri)
                    val title = meta.fileName.substringBeforeLast('.')
                        .replace('_', ' ')
                        .replace('-', ' ')
                        .trim()
                        .ifBlank { "New Reel" }
                    repository.addReel(
                        title = title,
                        description = "Uploaded from device library",
                        category = category,
                        videoUri = meta.persistedUri,
                        fileName = meta.fileName,
                        durationSec = meta.durationSec,
                        fileSizeMb = meta.fileSizeMb
                    ).onSuccess {
                        successCount++
                    }.onFailure { err ->
                        failureMsg = err.localizedMessage
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failureMsg = e.localizedMessage
                }
            }
            _isBusy.value = false
            _statusBanner.value = when {
                successCount > 0 && failureMsg == null -> "Added $successCount Reel(s) to your library"
                successCount > 0 -> "Added $successCount Reel(s). Some failed: $failureMsg"
                else -> failureMsg ?: "Could not import selected video(s)"
            }
        }
    }

    fun replaceReelVideo(reelId: String, uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val meta = frameExtractor.importPickedVideo(uri)
                repository.replaceReelVideo(
                    reelId = reelId,
                    videoUri = meta.persistedUri,
                    fileName = meta.fileName,
                    durationSec = meta.durationSec,
                    fileSizeMb = meta.fileSizeMb
                ).onSuccess {
                    _statusBanner.value = "Replaced video with ${meta.fileName}"
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to replace video"
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateReelDetails(reel: Reel, title: String, description: String, category: String) {
        viewModelScope.launch {
            repository.updateReelDetails(reel, title, description, category)
                .onSuccess { _statusBanner.value = "Reel updated" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun deleteReel(reelId: String) {
        viewModelScope.launch {
            repository.deleteReel(reelId)
                .onSuccess { _statusBanner.value = "Reel deleted" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun selectReelForCaptionStudio(reel: Reel, config: AutomationConfig) {
        _captionDraft.value = CaptionDraftState(
            selectedReelId = reel.id,
            captionText = reel.aiCaption.orEmpty(),
            hashtags = reel.aiHashtags.orEmpty(),
            language = reel.captionLanguage?.let { CaptionLanguage.fromRaw(it) } ?: config.parsedLanguage,
            style = reel.captionStyle?.let { CaptionStyle.fromRaw(it) } ?: config.parsedStyle,
            hashtagCount = config.hashtagCount.toInt().coerceIn(3, 30)
        )
    }

    fun updateCaptionDraft(
        captionText: String? = null,
        hashtags: List<String>? = null,
        language: CaptionLanguage? = null,
        style: CaptionStyle? = null,
        hashtagCount: Int? = null
    ) {
        val current = _captionDraft.value
        _captionDraft.value = current.copy(
            captionText = captionText ?: current.captionText,
            hashtags = hashtags ?: current.hashtags,
            language = language ?: current.language,
            style = style ?: current.style,
            hashtagCount = hashtagCount ?: current.hashtagCount,
            error = null
        )
    }

    fun generateAiCaption(reel: Reel, recentCaptions: List<String>, avoidRepetition: Boolean) {
        viewModelScope.launch {
            val draft = _captionDraft.value
            _captionDraft.value = draft.copy(
                selectedReelId = reel.id,
                isGenerating = true,
                error = null
            )
            val result: Result<GeneratedCaptionResult> = captionAi.generateCaptionForReel(
                reel = reel,
                language = draft.language,
                style = draft.style,
                hashtagCount = draft.hashtagCount,
                recentCaptionsToAvoid = if (avoidRepetition) recentCaptions else emptyList()
            )
            result.onSuccess { generated ->
                _captionDraft.value = _captionDraft.value.copy(
                    captionText = generated.caption,
                    hashtags = generated.hashtags,
                    visualSummary = generated.visualSummary,
                    analyzedFramesCount = generated.analyzedFramesCount,
                    isGenerating = false,
                    error = null
                )
            }.onFailure { err ->
                _captionDraft.value = _captionDraft.value.copy(
                    isGenerating = false,
                    error = err.localizedMessage ?: "Gemini generation failed"
                )
            }
        }
    }

    fun saveCaptionToReel(reelId: String, scheduleForQueue: Boolean, config: AutomationConfig) {
        val draft = _captionDraft.value
        if (draft.captionText.isBlank()) {
            _statusBanner.value = "Write or generate a caption before saving."
            return
        }
        val nextRunMs = InstaPilotRepository.computeNextDailyRunEpochMs(
            config.dailyPostHour.toInt(),
            config.dailyPostMinute.toInt()
        )
        viewModelScope.launch {
            repository.saveReelCaption(
                reelId = reelId,
                caption = draft.captionText,
                hashtags = draft.hashtags,
                language = draft.language,
                style = draft.style,
                markAsScheduled = scheduleForQueue,
                scheduledForEpochMs = if (scheduleForQueue) nextRunMs else null
            ).onSuccess {
                _statusBanner.value = if (scheduleForQueue) {
                    "Caption saved & Reel queued for next scheduled post"
                } else {
                    "Caption saved to Reel"
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to save caption"
            }
        }
    }

    fun setAutomationStatus(status: AutomationStatus, config: AutomationConfig) {
        viewModelScope.launch {
            val nextRunMs = scheduler.scheduleDailyWindow(
                enabled = status == AutomationStatus.ACTIVE,
                hour = config.dailyPostHour.toInt(),
                minute = config.dailyPostMinute.toInt()
            )
            val updated = config.copy(
                automationStatus = status.name,
                automationEnabled = status == AutomationStatus.ACTIVE,
                nextRunEpochMs = nextRunMs
            )
            repository.updateAutomationConfig(updated)
                .onSuccess { _statusBanner.value = "Automation ${status.label}" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Status update failed" }
        }
    }

    fun updateConfig(updated: AutomationConfig, reschedule: Boolean = false) {
        viewModelScope.launch {
            val nextRunMs = if (reschedule) {
                scheduler.scheduleDailyWindow(
                    enabled = updated.automationEnabled && updated.parsedAutomationStatus == AutomationStatus.ACTIVE,
                    hour = updated.dailyPostHour.toInt(),
                    minute = updated.dailyPostMinute.toInt()
                )
            } else {
                updated.nextRunEpochMs
            }
            repository.updateAutomationConfig(updated.copy(nextRunEpochMs = nextRunMs))
                .onSuccess { _statusBanner.value = "Settings saved" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to save settings" }
        }
    }

    fun runAutomationCycleNow() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.executeAutomationCycle(
                captionAi = captionAi,
                instagramAdapter = instagramAdapter,
                manualTrigger = true
            ).onSuccess { report ->
                _lastAutomationReport.value = report
                _statusBanner.value = "${report.title}: ${report.detail}"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Automation cycle failed"
            }
            _isBusy.value = false
        }
    }

    fun connectDemoInstagram(config: AutomationConfig) {
        val updated = config.copy(
            igConnectionMode = IgConnectionMode.DEMO_MODE.name,
            igHandle = "@instapilot.demo",
            igAccountName = "InstaPilot Studio (Demo)",
            igFollowersCount = 14850L,
            igTokenStatus = IgTokenStatus.DEMO_ACTIVE.name
        )
        updateConfig(updated)
    }

    fun disconnectInstagram(config: AutomationConfig) {
        val updated = config.copy(
            igConnectionMode = IgConnectionMode.NOT_CONNECTED.name,
            igHandle = null,
            igAccountName = null,
            igFollowersCount = null,
            igTokenStatus = IgTokenStatus.UNCONFIGURED.name,
            automationStatus = AutomationStatus.PAUSED.name,
            automationEnabled = false
        )
        updateConfig(updated, reschedule = true)
    }

    fun simulateConnectionExpired(config: AutomationConfig) {
        viewModelScope.launch {
            val updated = config.copy(igTokenStatus = IgTokenStatus.EXPIRED.name)
            repository.updateAutomationConfig(updated)
            repository.addNotification(
                type = NotificationType.CONNECTION_EXPIRED,
                title = "Instagram Session Expired",
                message = "Your access token expired. Reconnect Demo Mode or refresh OAuth token to resume publishing.",
                simulated = true
            )
            _statusBanner.value = "Simulated expired token alert created"
        }
    }

    fun selectMetaGraphApiMode(config: AutomationConfig) {
        val updated = config.copy(
            igConnectionMode = IgConnectionMode.META_GRAPH_API.name,
            igTokenStatus = IgTokenStatus.UNCONFIGURED.name
        )
        updateConfig(updated)
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun markAllNotificationsRead(notifications: List<AppNotification>) {
        viewModelScope.launch {
            repository.markAllNotificationsRead(notifications)
                .onSuccess { _statusBanner.value = "All notifications marked read" }
        }
    }

    fun loadDemoSamples() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.loadDemoSampleData()
                .onSuccess { _statusBanner.value = "Demo sample Reels added to your library" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to add demo samples" }
            _isBusy.value = false
        }
    }

    private companion object {
        const val TAG = "InstaPilotVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
