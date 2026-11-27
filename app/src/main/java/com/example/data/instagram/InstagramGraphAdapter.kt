package com.example.data.instagram

import com.example.model.AutomationConfig
import com.example.model.IgConnectionMode
import com.example.model.IgTokenStatus
import com.example.model.Reel
import kotlinx.coroutines.delay
import java.util.UUID

/**
 * Clean service adapter boundary so the official Meta Instagram Graph API
 * (OAuth + Container Upload -> Media Publish) can be plugged in later via a
 * secure backend endpoint without rebuilding the Android UI or automation core.
 *
 * SECURITY INVARIANTS:
 * - Never store Instagram passwords.
 * - Never use unofficial browser/WebView automation.
 * - Never embed Meta App Secrets in client APK code.
 */
interface InstagramPublisherAdapter {
    suspend fun publishReel(
        reel: Reel,
        caption: String,
        hashtags: List<String>,
        config: AutomationConfig
    ): InstagramPublishResult

    fun describeApiReadiness(config: AutomationConfig): ApiConfigurationStatus
}

sealed interface InstagramPublishResult {
    data class Success(
        val mediaId: String,
        val simulated: Boolean,
        val permalinkHint: String
    ) : InstagramPublishResult

    data class Failure(
        val reason: String,
        val isAuthExpired: Boolean = false
    ) : InstagramPublishResult
}

data class ApiConfigurationStatus(
    val mode: IgConnectionMode,
    val tokenStatus: IgTokenStatus,
    val metaAppConfigured: Boolean,
    val serverWebhookReady: Boolean,
    val summary: String,
    val endpointsPlanned: List<String>
)

class HybridInstagramAdapter : InstagramPublisherAdapter {

    override suspend fun publishReel(
        reel: Reel,
        caption: String,
        hashtags: List<String>,
        config: AutomationConfig
    ): InstagramPublishResult {
        val mode = config.parsedConnectionMode
        val tokenStatus = config.parsedTokenStatus

        if (mode == IgConnectionMode.NOT_CONNECTED) {
            return InstagramPublishResult.Failure(
                reason = "Instagram is not connected. Enable Demo Mode or link an official Meta Business account first.",
                isAuthExpired = false
            )
        }

        if (tokenStatus == IgTokenStatus.EXPIRED) {
            return InstagramPublishResult.Failure(
                reason = "Instagram access token has expired. Re-authorize your account to resume publishing.",
                isAuthExpired = true
            )
        }

        if (mode == IgConnectionMode.META_GRAPH_API) {
            // Official Meta Graph API is intentionally gated behind backend OAuth + Cloud Scheduler setup.
            return InstagramPublishResult.Failure(
                reason = "Official Meta Graph API backend credentials are not provisioned yet. Switch to Demo Mode to test simulated publishing.",
                isAuthExpired = false
            )
        }

        // Clearly labeled Demo Mode execution (never pretends to be a live Instagram API post)
        delay(900L)
        val demoMediaId = "demo_ig_${UUID.randomUUID().toString().take(8)}"
        return InstagramPublishResult.Success(
            mediaId = demoMediaId,
            simulated = true,
            permalinkHint = "Simulated Demo Post ($demoMediaId) — not sent to Instagram servers"
        )
    }

    override fun describeApiReadiness(config: AutomationConfig): ApiConfigurationStatus {
        val mode = config.parsedConnectionMode
        val tokenStatus = config.parsedTokenStatus
        val summary = when {
            mode == IgConnectionMode.NOT_CONNECTED ->
                "Account disconnected. Demo Mode is available for full workflow testing without Meta API keys."
            tokenStatus == IgTokenStatus.EXPIRED ->
                "Session expired. Reconnect Demo Mode or refresh OAuth token to resume daily automation."
            mode == IgConnectionMode.DEMO_MODE ->
                "Demo Mode active. Posts are simulated locally & logged in Firestore with simulated=true."
            else ->
                "Awaiting server-side Meta App ID & Business OAuth token exchange."
        }

        return ApiConfigurationStatus(
            mode = mode,
            tokenStatus = tokenStatus,
            metaAppConfigured = false,
            serverWebhookReady = false,
            summary = summary,
            endpointsPlanned = listOf(
                "POST /v21.0/{ig-user-id}/media (media_type=REELS)",
                "GET  /v21.0/{creation-id}?fields=status_code",
                "POST /v21.0/{ig-user-id}/media_publish"
            )
        )
    }
}
