package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ReelStatus(val label: String) {
    PENDING("Pending"),
    SCHEDULED("Scheduled"),
    PUBLISHED("Published"),
    FAILED("Failed");

    companion object {
        fun fromRaw(raw: String?): ReelStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PublishLogStatus(val label: String) {
    SCHEDULED("Scheduled"),
    PUBLISHED("Published"),
    FAILED("Failed");

    companion object {
        fun fromRaw(raw: String?): PublishLogStatus =
            entries.firstOrNull { it.name == raw } ?: SCHEDULED
    }
}

enum class AutomationStatus(val label: String) {
    ACTIVE("Active"),
    PAUSED("Paused"),
    STOPPED("Stopped");

    companion object {
        fun fromRaw(raw: String?): AutomationStatus =
            entries.firstOrNull { it.name == raw } ?: PAUSED
    }
}

enum class CaptionLanguage(val displayName: String) {
    ENGLISH("English"),
    HINDI("Hindi"),
    HINGLISH("Hinglish");

    companion object {
        fun fromRaw(raw: String?): CaptionLanguage =
            entries.firstOrNull { it.displayName.equals(raw, ignoreCase = true) } ?: ENGLISH
    }
}

enum class CaptionStyle(val displayName: String, val hint: String) {
    VIRAL_HOOK("Viral Hook", "Scroll-stopping opener + curiosity gap"),
    STORYTELLING("Storytelling", "Narrative flow with emotional payoff"),
    ENGAGING("Engaging", "Conversational question to drive comments"),
    MINIMAL("Minimal", "Clean, punchy aesthetic 1-2 lines"),
    EDUCATIONAL("Educational", "Actionable micro-tips & value breakdown");

    companion object {
        fun fromRaw(raw: String?): CaptionStyle =
            entries.firstOrNull { it.displayName.equals(raw, ignoreCase = true) } ?: VIRAL_HOOK
    }
}

enum class IgConnectionMode(val label: String) {
    NOT_CONNECTED("Not Connected"),
    DEMO_MODE("Demo Mode (Simulated)"),
    META_GRAPH_API("Meta Graph API");

    companion object {
        fun fromRaw(raw: String?): IgConnectionMode =
            entries.firstOrNull { it.name == raw } ?: NOT_CONNECTED
    }
}

enum class IgTokenStatus(val label: String) {
    UNCONFIGURED("Unconfigured"),
    DEMO_ACTIVE("Demo Active"),
    VALID("Valid"),
    EXPIRED("Expired");

    companion object {
        fun fromRaw(raw: String?): IgTokenStatus =
            entries.firstOrNull { it.name == raw } ?: UNCONFIGURED
    }
}

enum class NotificationType(val label: String) {
    PUBLISHED("Published"),
    FAILED("Failed"),
    NO_PENDING_REELS("Queue Empty"),
    CONNECTION_EXPIRED("Connection Expired"),
    SYSTEM("System");

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

@Keep
@IgnoreExtraProperties
data class Reel(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Tech & AI",
    val status: String = ReelStatus.PENDING.name,
    val videoUri: String = "",
    val fileName: String = "reel.mp4",
    val durationSec: Long = 0L,
    val fileSizeMb: Double = 0.0,
    val thumbnailResKey: String? = null,
    val aiCaption: String? = null,
    val aiHashtags: List<String>? = null,
    val captionLanguage: String? = null,
    val captionStyle: String? = null,
    val scheduledForEpochMs: Long? = null,
    val publishedAtEpochMs: Long? = null,
    val demoAsset: Boolean = false,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: ReelStatus get() = ReelStatus.fromRaw(status)

    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "title" to title.trim().take(120).ifBlank { "Untitled Reel" },
            "description" to description.trim().take(1000),
            "category" to category.trim().take(60).ifBlank { "General" },
            "status" to ReelStatus.fromRaw(status).name,
            "videoUri" to videoUri.take(1000),
            "fileName" to fileName.trim().take(200).ifBlank { "reel.mp4" },
            "durationSec" to durationSec.coerceIn(0L, 3600L),
            "fileSizeMb" to fileSizeMb.coerceIn(0.0, 2048.0),
            "thumbnailResKey" to thumbnailResKey?.take(80),
            "aiCaption" to aiCaption?.take(2200),
            "aiHashtags" to aiHashtags?.take(30),
            "captionLanguage" to captionLanguage?.let { CaptionLanguage.fromRaw(it).displayName },
            "captionStyle" to captionStyle?.take(40),
            "scheduledForEpochMs" to scheduledForEpochMs?.coerceAtLeast(0L),
            "publishedAtEpochMs" to publishedAtEpochMs?.coerceAtLeast(0L),
            "demoAsset" to demoAsset,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class PublishLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reelId: String = "",
    val reelTitle: String = "",
    val thumbnailResKey: String? = null,
    val videoUri: String? = null,
    val caption: String = "",
    val hashtags: List<String> = emptyList(),
    val status: String = PublishLogStatus.SCHEDULED.name,
    val simulated: Boolean = true,
    val instagramMediaId: String? = null,
    val errorMessage: String? = null,
    val scheduledAtEpochMs: Long = 0L,
    val executedAtEpochMs: Long? = null,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: PublishLogStatus get() = PublishLogStatus.fromRaw(status)

    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "reelId" to reelId.take(128),
            "reelTitle" to reelTitle.trim().take(120).ifBlank { "Untitled Reel" },
            "thumbnailResKey" to thumbnailResKey?.take(80),
            "videoUri" to videoUri?.take(1000),
            "caption" to caption.take(2200),
            "hashtags" to hashtags.take(30),
            "status" to PublishLogStatus.fromRaw(status).name,
            "simulated" to simulated,
            "instagramMediaId" to instagramMediaId?.take(128),
            "errorMessage" to errorMessage?.take(500),
            "scheduledAtEpochMs" to scheduledAtEpochMs.coerceAtLeast(0L),
            "executedAtEpochMs" to executedAtEpochMs?.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class AutomationConfig(
    @DocumentId val id: String = "automation",
    val userId: String = "",
    val automationStatus: String = AutomationStatus.PAUSED.name,
    val automationEnabled: Boolean = false,
    val dailyPostHour: Long = 18L,
    val dailyPostMinute: Long = 30L,
    val dailyReelQuantity: Long = 1L,
    val defaultLanguage: String = CaptionLanguage.ENGLISH.displayName,
    val defaultCaptionStyle: String = CaptionStyle.VIRAL_HOOK.displayName,
    val hashtagCount: Long = 12L,
    val avoidRepetitiveCaptions: Boolean = true,
    val notifyOnPublish: Boolean = true,
    val notifyOnFailure: Boolean = true,
    val notifyOnEmptyQueue: Boolean = true,
    val notifyOnTokenExpiry: Boolean = true,
    val igConnectionMode: String = IgConnectionMode.DEMO_MODE.name,
    val igHandle: String? = "@instapilot.demo",
    val igAccountName: String? = "InstaPilot Demo Creator",
    val igFollowersCount: Long? = 14200L,
    val igTokenStatus: String = IgTokenStatus.DEMO_ACTIVE.name,
    val lastRunEpochMs: Long? = null,
    val lastRunResult: String? = null,
    val nextRunEpochMs: Long? = null,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedAutomationStatus: AutomationStatus get() = AutomationStatus.fromRaw(automationStatus)
    val parsedConnectionMode: IgConnectionMode get() = IgConnectionMode.fromRaw(igConnectionMode)
    val parsedTokenStatus: IgTokenStatus get() = IgTokenStatus.fromRaw(igTokenStatus)
    val parsedLanguage: CaptionLanguage get() = CaptionLanguage.fromRaw(defaultLanguage)
    val parsedStyle: CaptionStyle get() = CaptionStyle.fromRaw(defaultCaptionStyle)

    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "automationStatus" to AutomationStatus.fromRaw(automationStatus).name,
            "automationEnabled" to automationEnabled,
            "dailyPostHour" to dailyPostHour.coerceIn(0L, 23L),
            "dailyPostMinute" to dailyPostMinute.coerceIn(0L, 59L),
            "dailyReelQuantity" to dailyReelQuantity.coerceIn(1L, 5L),
            "defaultLanguage" to CaptionLanguage.fromRaw(defaultLanguage).displayName,
            "defaultCaptionStyle" to defaultCaptionStyle.take(40).ifBlank { "Viral Hook" },
            "hashtagCount" to hashtagCount.coerceIn(3L, 30L),
            "avoidRepetitiveCaptions" to avoidRepetitiveCaptions,
            "notifyOnPublish" to notifyOnPublish,
            "notifyOnFailure" to notifyOnFailure,
            "notifyOnEmptyQueue" to notifyOnEmptyQueue,
            "notifyOnTokenExpiry" to notifyOnTokenExpiry,
            "igConnectionMode" to IgConnectionMode.fromRaw(igConnectionMode).name,
            "igHandle" to igHandle?.take(64),
            "igAccountName" to igAccountName?.take(80),
            "igFollowersCount" to igFollowersCount?.coerceAtLeast(0L),
            "igTokenStatus" to IgTokenStatus.fromRaw(igTokenStatus).name,
            "lastRunEpochMs" to lastRunEpochMs?.coerceAtLeast(0L),
            "lastRunResult" to lastRunResult?.take(200),
            "nextRunEpochMs" to nextRunEpochMs?.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = NotificationType.SYSTEM.name,
    val title: String = "",
    val message: String = "",
    val read: Boolean = false,
    val simulated: Boolean = false,
    val relatedReelId: String? = null,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: NotificationType get() = NotificationType.fromRaw(type)

    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "type" to NotificationType.fromRaw(type).name,
            "title" to title.trim().take(120).ifBlank { "Notification" },
            "message" to message.trim().take(500).ifBlank { "Update from InstaPilot AI" },
            "read" to read,
            "simulated" to simulated,
            "relatedReelId" to relatedReelId?.take(128),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

object ReelCategories {
    val defaultCategories = listOf(
        "Tech & AI",
        "Travel",
        "Fitness",
        "Business",
        "Education",
        "Lifestyle",
        "Comedy"
    )
}
