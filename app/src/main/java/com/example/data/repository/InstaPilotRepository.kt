package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.ai.CaptionAiRepository
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.instagram.InstagramPublishResult
import com.example.data.instagram.InstagramPublisherAdapter
import com.example.model.AppNotification
import com.example.model.AutomationConfig
import com.example.model.AutomationStatus
import com.example.model.CaptionLanguage
import com.example.model.CaptionStyle
import com.example.model.IgConnectionMode
import com.example.model.IgTokenStatus
import com.example.model.NotificationType
import com.example.model.PublishLog
import com.example.model.PublishLogStatus
import com.example.model.Reel
import com.example.model.ReelStatus
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar

data class AutomationExecutionReport(
    val success: Boolean,
    val title: String,
    val detail: String,
    val simulated: Boolean
)

class InstaPilotRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun reelsCollection(uid: String) =
        db.collection("users").document(uid).collection("reels")

    private fun logsCollection(uid: String) =
        db.collection("users").document(uid).collection("publish_logs")

    private fun configDoc(uid: String) =
        db.collection("users").document(uid).collection("config").document("automation")

    private fun notificationsCollection(uid: String) =
        db.collection("users").document(uid).collection("notifications")

    fun observeReels(uid: String): Flow<List<Reel>> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "User mismatch while observing reels." }
        emitAll(
            reelsCollection(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Reel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, "users/$uid/reels", uid)
                    throw error
                }
        )
    }

    fun observePublishLogs(uid: String): Flow<List<PublishLog>> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "User mismatch while observing publish logs." }
        emitAll(
            logsCollection(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PublishLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.scheduledAtEpochMs }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, "users/$uid/publish_logs", uid)
                    throw error
                }
        )
    }

    fun observeAutomationConfig(uid: String): Flow<AutomationConfig> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "User mismatch while observing config." }
        emitAll(
            configDoc(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        AutomationConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: AutomationConfig(userId = uid)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, "users/$uid/config/automation", uid)
                    throw error
                }
        )
    }

    fun observeNotifications(uid: String): Flow<List<AppNotification>> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "User mismatch while observing notifications." }
        emitAll(
            notificationsCollection(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AppNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, "users/$uid/notifications", uid)
                    throw error
                }
        )
    }

    private fun logStreamError(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    suspend fun ensureWorkspaceInitialized(): Result<Unit> {
        var path = "users/unknown/config/automation"
        return try {
            val uid = requireUserId()
            val cfgRef = configDoc(uid)
            path = cfgRef.path
            val existingCfg = cfgRef.get().await()
            if (!existingCfg.exists()) {
                seedDemoWorkspaceInternal(uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun loadDemoSampleData(): Result<Unit> {
        return try {
            val uid = requireUserId()
            seedDemoWorkspaceInternal(uid, forceAddSamples = true)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/demo_seed")
            Result.failure(e)
        }
    }

    private suspend fun seedDemoWorkspaceInternal(uid: String, forceAddSamples: Boolean = false) {
        val now = System.currentTimeMillis()
        val nextRun = computeNextDailyRunEpochMs(18, 30)

        val cfgRef = configDoc(uid)
        val cfgSnap = cfgRef.get().await()
        if (!cfgSnap.exists()) {
            val defaultConfig = AutomationConfig(
                userId = uid,
                automationStatus = AutomationStatus.PAUSED.name,
                automationEnabled = false,
                dailyPostHour = 18L,
                dailyPostMinute = 30L,
                dailyReelQuantity = 1L,
                defaultLanguage = CaptionLanguage.ENGLISH.displayName,
                defaultCaptionStyle = CaptionStyle.VIRAL_HOOK.displayName,
                hashtagCount = 10L,
                avoidRepetitiveCaptions = true,
                notifyOnPublish = true,
                notifyOnFailure = true,
                notifyOnEmptyQueue = true,
                notifyOnTokenExpiry = true,
                igConnectionMode = IgConnectionMode.DEMO_MODE.name,
                igHandle = "@instapilot.demo",
                igAccountName = "InstaPilot Studio (Demo)",
                igFollowersCount = 14850L,
                igTokenStatus = IgTokenStatus.DEMO_ACTIVE.name,
                nextRunEpochMs = nextRun
            )
            cfgRef.set(defaultConfig.toCreateMap(uid)).await()
        }

        val existingReels = reelsCollection(uid).limit(1).get().await()
        if (existingReels.isEmpty || forceAddSamples) {
            val demoReels = listOf(
                Reel(
                    userId = uid,
                    title = "Minimalist Creator Desk Tour 2026",
                    description = "Ambient violet & blue LED desk transformation with ultrawide workflow tips.",
                    category = "Tech & AI",
                    status = ReelStatus.PENDING.name,
                    videoUri = "demo://sample_tech",
                    fileName = "desk_tour_4k.mp4",
                    durationSec = 24L,
                    fileSizeMb = 18.4,
                    thumbnailResKey = "img_reel_tech",
                    demoAsset = true
                ),
                Reel(
                    userId = uid,
                    title = "Tokyo Midnight Rain Cinematic Walk",
                    description = "Neon city reflections shot on gimbal in Shinjuku for travel aesthetics.",
                    category = "Travel",
                    status = ReelStatus.PENDING.name,
                    videoUri = "demo://sample_travel",
                    fileName = "tokyo_rain_reel.mp4",
                    durationSec = 19L,
                    fileSizeMb = 15.2,
                    thumbnailResKey = "img_reel_travel",
                    demoAsset = true
                ),
                Reel(
                    userId = uid,
                    title = "3 AI Tools Saving Creators 10 Hours/Week",
                    description = "Quick breakdown of automated scripting, B-roll tagging, and daily scheduling.",
                    category = "Education",
                    status = ReelStatus.SCHEDULED.name,
                    videoUri = "demo://sample_tech",
                    fileName = "ai_tools_creators.mp4",
                    durationSec = 32L,
                    fileSizeMb = 22.1,
                    thumbnailResKey = "img_reel_tech",
                    aiCaption = "Stop editing until 2 AM. These 3 AI workflows automate your entire Reel pipeline so you only focus on shooting.",
                    aiHashtags = listOf("#aitools", "#creatorworkflow", "#reelsgrowth", "#instapilot", "#productivity"),
                    captionLanguage = CaptionLanguage.ENGLISH.displayName,
                    captionStyle = CaptionStyle.VIRAL_HOOK.displayName,
                    scheduledForEpochMs = nextRun,
                    demoAsset = true
                ),
                Reel(
                    userId = uid,
                    title = "Late Night Coding & Coffee Ritual",
                    description = "Lo-fi developer night routine with subtle purple monitor glow.",
                    category = "Lifestyle",
                    status = ReelStatus.PUBLISHED.name,
                    videoUri = "demo://sample_travel",
                    fileName = "night_coding_ritual.mp4",
                    durationSec = 16L,
                    fileSizeMb = 11.7,
                    thumbnailResKey = "img_reel_travel",
                    aiCaption = "Quiet hours hit different when your daily Reel pipeline is already running on autopilot.",
                    aiHashtags = listOf("#devlife", "#nightroutine", "#buildinpublic", "#codingreels"),
                    captionLanguage = CaptionLanguage.ENGLISH.displayName,
                    captionStyle = CaptionStyle.MINIMAL.displayName,
                    publishedAtEpochMs = now - 86_400_000L,
                    demoAsset = true
                )
            )

            demoReels.forEach { reel ->
                reelsCollection(uid).document().set(reel.toCreateMap(uid)).await()
            }

            if (!forceAddSamples) {
                val sampleLog = PublishLog(
                    userId = uid,
                    reelId = "sample_published_1",
                    reelTitle = "Late Night Coding & Coffee Ritual",
                    thumbnailResKey = "img_reel_travel",
                    videoUri = "demo://sample_travel",
                    caption = "Quiet hours hit different when your daily Reel pipeline is already running on autopilot.",
                    hashtags = listOf("#devlife", "#nightroutine", "#buildinpublic", "#codingreels"),
                    status = PublishLogStatus.PUBLISHED.name,
                    simulated = true,
                    instagramMediaId = "demo_ig_904218",
                    scheduledAtEpochMs = now - 86_400_000L,
                    executedAtEpochMs = now - 86_400_000L
                )
                logsCollection(uid).document().set(sampleLog.toCreateMap(uid)).await()

                val welcomeNotif = AppNotification(
                    userId = uid,
                    type = NotificationType.SYSTEM.name,
                    title = "Demo Mode Ready",
                    message = "Sample Reels loaded. Upload your own MP4s, generate Gemini captions, or test a simulated daily publish.",
                    read = false,
                    simulated = true
                )
                notificationsCollection(uid).document().set(welcomeNotif.toCreateMap(uid)).await()
            }
        }
    }

    suspend fun addReel(
        title: String,
        description: String,
        category: String,
        videoUri: String,
        fileName: String,
        durationSec: Long,
        fileSizeMb: Double
    ): Result<String> {
        var path = "users/unknown/reels"
        return try {
            val uid = requireUserId()
            val docRef = reelsCollection(uid).document()
            path = docRef.path
            val reel = Reel(
                userId = uid,
                title = title.trim().ifBlank { fileName.substringBeforeLast('.') },
                description = description.trim(),
                category = category.trim().ifBlank { "General" },
                status = ReelStatus.PENDING.name,
                videoUri = videoUri,
                fileName = fileName,
                durationSec = durationSec,
                fileSizeMb = fileSizeMb,
                demoAsset = false
            )
            docRef.set(reel.toCreateMap(uid)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReelDetails(
        reel: Reel,
        newTitle: String,
        newDescription: String,
        newCategory: String
    ): Result<Unit> {
        var path = "users/unknown/reels/${reel.id}"
        return try {
            val uid = requireUserId()
            require(reel.id.isNotBlank()) { "Reel ID required" }
            val docRef = reelsCollection(uid).document(reel.id)
            path = docRef.path
            docRef.update(
                mapOf(
                    "title" to newTitle.trim().take(120).ifBlank { "Untitled Reel" },
                    "description" to newDescription.trim().take(1000),
                    "category" to newCategory.trim().take(60).ifBlank { "General" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun replaceReelVideo(
        reelId: String,
        videoUri: String,
        fileName: String,
        durationSec: Long,
        fileSizeMb: Double
    ): Result<Unit> {
        var path = "users/unknown/reels/$reelId"
        return try {
            val uid = requireUserId()
            require(reelId.isNotBlank()) { "Reel ID required" }
            val docRef = reelsCollection(uid).document(reelId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "videoUri" to videoUri.take(1000),
                    "fileName" to fileName.trim().take(200).ifBlank { "reel.mp4" },
                    "durationSec" to durationSec.coerceIn(0L, 3600L),
                    "fileSizeMb" to fileSizeMb.coerceIn(0.0, 2048.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveReelCaption(
        reelId: String,
        caption: String,
        hashtags: List<String>,
        language: CaptionLanguage,
        style: CaptionStyle,
        markAsScheduled: Boolean = false,
        scheduledForEpochMs: Long? = null
    ): Result<Unit> {
        var path = "users/unknown/reels/$reelId"
        return try {
            val uid = requireUserId()
            require(reelId.isNotBlank()) { "Reel ID required" }
            val docRef = reelsCollection(uid).document(reelId)
            path = docRef.path
            val updates = mutableMapOf<String, Any>(
                "aiCaption" to caption.trim().take(2200),
                "aiHashtags" to hashtags.take(30),
                "captionLanguage" to language.displayName,
                "captionStyle" to style.displayName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (markAsScheduled) {
                updates["status"] = ReelStatus.SCHEDULED.name
                updates["scheduledForEpochMs"] = (scheduledForEpochMs ?: System.currentTimeMillis()).coerceAtLeast(0L)
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReel(reelId: String): Result<Unit> {
        var path = "users/unknown/reels/$reelId"
        return try {
            val uid = requireUserId()
            require(reelId.isNotBlank()) { "Reel ID required" }
            val docRef = reelsCollection(uid).document(reelId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAutomationConfig(updated: AutomationConfig): Result<Unit> {
        var path = "users/unknown/config/automation"
        return try {
            val uid = requireUserId()
            val cfgRef = configDoc(uid)
            path = cfgRef.path
            val snap = cfgRef.get().await()
            if (!snap.exists()) {
                cfgRef.set(updated.copy(userId = uid).toCreateMap(uid)).await()
            } else {
                val updates = mutableMapOf<String, Any?>(
                    "automationStatus" to updated.parsedAutomationStatus.name,
                    "automationEnabled" to updated.automationEnabled,
                    "dailyPostHour" to updated.dailyPostHour.coerceIn(0L, 23L),
                    "dailyPostMinute" to updated.dailyPostMinute.coerceIn(0L, 59L),
                    "dailyReelQuantity" to updated.dailyReelQuantity.coerceIn(1L, 5L),
                    "defaultLanguage" to updated.parsedLanguage.displayName,
                    "defaultCaptionStyle" to updated.parsedStyle.displayName,
                    "hashtagCount" to updated.hashtagCount.coerceIn(3L, 30L),
                    "avoidRepetitiveCaptions" to updated.avoidRepetitiveCaptions,
                    "notifyOnPublish" to updated.notifyOnPublish,
                    "notifyOnFailure" to updated.notifyOnFailure,
                    "notifyOnEmptyQueue" to updated.notifyOnEmptyQueue,
                    "notifyOnTokenExpiry" to updated.notifyOnTokenExpiry,
                    "igConnectionMode" to updated.parsedConnectionMode.name,
                    "igHandle" to updated.igHandle?.take(64),
                    "igAccountName" to updated.igAccountName?.take(80),
                    "igFollowersCount" to updated.igFollowersCount?.coerceAtLeast(0L),
                    "igTokenStatus" to updated.parsedTokenStatus.name,
                    "lastRunEpochMs" to updated.lastRunEpochMs?.coerceAtLeast(0L),
                    "lastRunResult" to updated.lastRunResult?.take(200),
                    "nextRunEpochMs" to updated.nextRunEpochMs?.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                @Suppress("UNCHECKED_CAST")
                cfgRef.update(updates as Map<String, Any>).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setAutomationStatus(status: AutomationStatus): Result<Unit> {
        var path = "users/unknown/config/automation"
        return try {
            val uid = requireUserId()
            val cfgRef = configDoc(uid)
            path = cfgRef.path
            cfgRef.update(
                mapOf(
                    "automationStatus" to status.name,
                    "automationEnabled" to (status == AutomationStatus.ACTIVE),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var path = "users/unknown/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val ref = notificationsCollection(uid).document(notificationId)
            path = ref.path
            ref.update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(notifications: List<AppNotification>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            notifications.filter { !it.read && it.id.isNotBlank() }.forEach { notif ->
                val ref = notificationsCollection(uid).document(notif.id)
                batch.update(
                    ref,
                    mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/notifications")
            Result.failure(e)
        }
    }

    suspend fun addNotification(
        type: NotificationType,
        title: String,
        message: String,
        simulated: Boolean,
        relatedReelId: String? = null
    ): Result<Unit> {
        var path = "users/unknown/notifications"
        return try {
            val uid = requireUserId()
            val docRef = notificationsCollection(uid).document()
            path = docRef.path
            val notification = AppNotification(
                userId = uid,
                type = type.name,
                title = title,
                message = message,
                read = false,
                simulated = simulated,
                relatedReelId = relatedReelId
            )
            docRef.set(notification.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Executes one full Daily Automation cycle:
     * 1. Checks Instagram connection & token status.
     * 2. Picks the oldest unused PENDING or SCHEDULED reel (NEVER a PUBLISHED reel).
     * 3. Generates non-repetitive caption & hashtags with Gemini if missing.
     * 4. Calls InstagramPublisherAdapter (Demo Mode or future Meta Graph API).
     * 5. Records permanent PublishLog + updates Reel status + emits Notification.
     */
    suspend fun executeAutomationCycle(
        captionAi: CaptionAiRepository,
        instagramAdapter: InstagramPublisherAdapter,
        manualTrigger: Boolean
    ): Result<AutomationExecutionReport> {
        return try {
            val uid = requireUserId()
            val configSnap = configDoc(uid).get().await()
            val config = configSnap.toObject(
                AutomationConfig::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: AutomationConfig(userId = uid)

            if (!manualTrigger && config.parsedAutomationStatus != AutomationStatus.ACTIVE) {
                return Result.success(
                    AutomationExecutionReport(
                        success = false,
                        title = "Automation Paused",
                        detail = "Daily scheduler skipped because automation is ${config.parsedAutomationStatus.label}.",
                        simulated = true
                    )
                )
            }

            if (config.parsedConnectionMode == IgConnectionMode.NOT_CONNECTED ||
                config.parsedTokenStatus == IgTokenStatus.EXPIRED
            ) {
                val reason = if (config.parsedTokenStatus == IgTokenStatus.EXPIRED) {
                    "Instagram connection expired. Reconnect your account to publish."
                } else {
                    "Instagram account is not connected. Enable Demo Mode or connect Meta API."
                }
                if (config.notifyOnTokenExpiry) {
                    addNotification(
                        type = NotificationType.CONNECTION_EXPIRED,
                        title = "Instagram Connection Required",
                        message = reason,
                        simulated = config.parsedConnectionMode == IgConnectionMode.DEMO_MODE
                    )
                }
                configDoc(uid).update(
                    mapOf(
                        "lastRunEpochMs" to System.currentTimeMillis(),
                        "lastRunResult" to reason.take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success(
                    AutomationExecutionReport(
                        success = false,
                        title = "Connection Required",
                        detail = reason,
                        simulated = true
                    )
                )
            }

            val allReels = reelsCollection(uid).get().await()
                .toObjects(Reel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            // Strictly select an unused Reel (SCHEDULED or PENDING) — NEVER PUBLISHED!
            val nextReel = allReels
                .filter { it.parsedStatus == ReelStatus.SCHEDULED || it.parsedStatus == ReelStatus.PENDING }
                .sortedWith(
                    compareBy<Reel> { if (it.parsedStatus == ReelStatus.SCHEDULED) 0 else 1 }
                        .thenBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                )
                .firstOrNull()

            if (nextReel == null) {
                val msg = "No pending Reels remaining in your library. Upload new MP4 videos to keep daily automation running."
                if (config.notifyOnEmptyQueue) {
                    addNotification(
                        type = NotificationType.NO_PENDING_REELS,
                        title = "No Pending Reels Left",
                        message = msg,
                        simulated = config.parsedConnectionMode == IgConnectionMode.DEMO_MODE
                    )
                }
                configDoc(uid).update(
                    mapOf(
                        "lastRunEpochMs" to System.currentTimeMillis(),
                        "lastRunResult" to "Skipped: No pending Reels in queue",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success(
                    AutomationExecutionReport(
                        success = false,
                        title = "Queue Empty",
                        detail = msg,
                        simulated = config.parsedConnectionMode == IgConnectionMode.DEMO_MODE
                    )
                )
            }

            // Collect recent captions to prevent repetition
            val recentLogs = logsCollection(uid).get().await()
                .toObjects(PublishLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.scheduledAtEpochMs }
            val recentCaptions = if (config.avoidRepetitiveCaptions) {
                recentLogs.map { it.caption }.filter { it.isNotBlank() }.take(5)
            } else {
                emptyList()
            }

            var finalCaption = nextReel.aiCaption?.takeIf { it.isNotBlank() }
            var finalHashtags = nextReel.aiHashtags?.takeIf { it.isNotEmpty() }

            if (finalCaption == null || finalHashtags == null) {
                val aiResult = captionAi.generateCaptionForReel(
                    reel = nextReel,
                    language = config.parsedLanguage,
                    style = config.parsedStyle,
                    hashtagCount = config.hashtagCount.toInt(),
                    recentCaptionsToAvoid = recentCaptions
                )
                aiResult.onSuccess { generated ->
                    finalCaption = generated.caption
                    finalHashtags = generated.hashtags
                }.onFailure { err ->
                    val errMsg = err.localizedMessage ?: "Gemini caption generation failed."
                    recordFailure(uid, nextReel, config, "", emptyList(), errMsg)
                    return Result.success(
                        AutomationExecutionReport(
                            success = false,
                            title = "AI Caption Generation Failed",
                            detail = errMsg,
                            simulated = config.parsedConnectionMode == IgConnectionMode.DEMO_MODE
                        )
                    )
                }
            }

            val captionText = finalCaption.orEmpty()
            val hashtagList = finalHashtags.orEmpty()
            val now = System.currentTimeMillis()
            val nextRun = computeNextDailyRunEpochMs(
                config.dailyPostHour.toInt(),
                config.dailyPostMinute.toInt()
            )

            return when (val pubResult = instagramAdapter.publishReel(nextReel, captionText, hashtagList, config)) {
                is InstagramPublishResult.Success -> {
                    reelsCollection(uid).document(nextReel.id).update(
                        mapOf(
                            "aiCaption" to captionText.take(2200),
                            "aiHashtags" to hashtagList.take(30),
                            "captionLanguage" to config.parsedLanguage.displayName,
                            "captionStyle" to config.parsedStyle.displayName,
                            "status" to ReelStatus.PUBLISHED.name,
                            "publishedAtEpochMs" to now,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()

                    val log = PublishLog(
                        userId = uid,
                        reelId = nextReel.id,
                        reelTitle = nextReel.title,
                        thumbnailResKey = nextReel.thumbnailResKey,
                        videoUri = nextReel.videoUri,
                        caption = captionText,
                        hashtags = hashtagList,
                        status = PublishLogStatus.PUBLISHED.name,
                        simulated = pubResult.simulated,
                        instagramMediaId = pubResult.mediaId,
                        scheduledAtEpochMs = nextReel.scheduledForEpochMs ?: now,
                        executedAtEpochMs = now
                    )
                    logsCollection(uid).document().set(log.toCreateMap(uid)).await()

                    val resultSummary = if (pubResult.simulated) {
                        "Demo Published: ${nextReel.title} (${pubResult.mediaId})"
                    } else {
                        "Published: ${nextReel.title} (${pubResult.mediaId})"
                    }
                    configDoc(uid).update(
                        mapOf(
                            "lastRunEpochMs" to now,
                            "lastRunResult" to resultSummary.take(200),
                            "nextRunEpochMs" to nextRun,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()

                    if (config.notifyOnPublish) {
                        addNotification(
                            type = NotificationType.PUBLISHED,
                            title = if (pubResult.simulated) "Demo Reel Published" else "Reel Published to Instagram",
                            message = "${nextReel.title} was posted (${pubResult.permalinkHint}).",
                            simulated = pubResult.simulated,
                            relatedReelId = nextReel.id
                        )
                    }

                    Result.success(
                        AutomationExecutionReport(
                            success = true,
                            title = if (pubResult.simulated) "Demo Publish Succeeded" else "Reel Published",
                            detail = "${nextReel.title} • ${pubResult.permalinkHint}",
                            simulated = pubResult.simulated
                        )
                    )
                }

                is InstagramPublishResult.Failure -> {
                    recordFailure(uid, nextReel, config, captionText, hashtagList, pubResult.reason)
                    Result.success(
                        AutomationExecutionReport(
                            success = false,
                            title = "Publishing Failed",
                            detail = pubResult.reason,
                            simulated = config.parsedConnectionMode == IgConnectionMode.DEMO_MODE
                        )
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/automation_cycle")
            Result.failure(e)
        }
    }

    private suspend fun recordFailure(
        uid: String,
        reel: Reel,
        config: AutomationConfig,
        caption: String,
        hashtags: List<String>,
        reason: String
    ) {
        val now = System.currentTimeMillis()
        reelsCollection(uid).document(reel.id).update(
            mapOf(
                "status" to ReelStatus.FAILED.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val log = PublishLog(
            userId = uid,
            reelId = reel.id,
            reelTitle = reel.title,
            thumbnailResKey = reel.thumbnailResKey,
            videoUri = reel.videoUri,
            caption = caption,
            hashtags = hashtags,
            status = PublishLogStatus.FAILED.name,
            simulated = config.parsedConnectionMode == IgConnectionMode.DEMO_MODE,
            errorMessage = reason.take(500),
            scheduledAtEpochMs = now,
            executedAtEpochMs = now
        )
        logsCollection(uid).document().set(log.toCreateMap(uid)).await()

        configDoc(uid).update(
            mapOf(
                "lastRunEpochMs" to now,
                "lastRunResult" to "Failed: ${reason.take(180)}",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        if (config.notifyOnFailure) {
            addNotification(
                type = NotificationType.FAILED,
                title = "Reel Publishing Failed",
                message = "${reel.title}: $reason",
                simulated = config.parsedConnectionMode == IgConnectionMode.DEMO_MODE,
                relatedReelId = reel.id
            )
        }
    }

    companion object {
        fun computeNextDailyRunEpochMs(hour: Int, minute: Int): Long {
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
                set(Calendar.MINUTE, minute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis <= System.currentTimeMillis()) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            return cal.timeInMillis
        }
    }
}
