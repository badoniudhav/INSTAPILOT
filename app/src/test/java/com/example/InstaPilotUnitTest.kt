package com.example

import com.example.data.instagram.HybridInstagramAdapter
import com.example.data.instagram.InstagramPublishResult
import com.example.data.repository.InstaPilotRepository
import com.example.model.AppNotification
import com.example.model.AutomationConfig
import com.example.model.IgConnectionMode
import com.example.model.IgTokenStatus
import com.example.model.NotificationType
import com.example.model.PublishLog
import com.example.model.PublishLogStatus
import com.example.model.Reel
import com.example.model.ReelStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstaPilotUnitTest {

    @Test
    fun reelCreateMap_excludesIdAndNullFields() {
        val reel = Reel(
            id = "should_not_appear",
            userId = "user_1",
            title = "  AI Workflow Reel  ",
            description = "Quick demo",
            category = "Tech & AI",
            status = ReelStatus.PENDING.name,
            videoUri = "demo://sample_tech",
            fileName = "workflow.mp4",
            durationSec = 21L,
            fileSizeMb = 12.5,
            thumbnailResKey = null,
            aiCaption = null,
            demoAsset = true
        )
        val map = reel.toCreateMap("user_1")
        assertFalse(map.containsKey("id"))
        assertFalse(map.containsKey("thumbnailResKey"))
        assertFalse(map.containsKey("aiCaption"))
        assertEquals("AI Workflow Reel", map["title"])
        assertEquals(true, map["demoAsset"])
    }

    @Test
    fun hybridAdapter_demoModePublishesSimulated_notConnectedFails_expiredFails() = kotlinx.coroutines.runBlocking {
        val adapter = HybridInstagramAdapter()
        val reel = Reel(id = "r1", title = "Demo Reel")

        val demoResult = adapter.publishReel(
            reel = reel,
            caption = "Test caption",
            hashtags = listOf("#test"),
            config = AutomationConfig(
                igConnectionMode = IgConnectionMode.DEMO_MODE.name,
                igTokenStatus = IgTokenStatus.DEMO_ACTIVE.name
            )
        )
        assertTrue(demoResult is InstagramPublishResult.Success)
        assertTrue((demoResult as InstagramPublishResult.Success).simulated)

        val disconnectedResult = adapter.publishReel(
            reel = reel,
            caption = "Test caption",
            hashtags = listOf("#test"),
            config = AutomationConfig(
                igConnectionMode = IgConnectionMode.NOT_CONNECTED.name,
                igTokenStatus = IgTokenStatus.UNCONFIGURED.name
            )
        )
        assertTrue(disconnectedResult is InstagramPublishResult.Failure)

        val expiredResult = adapter.publishReel(
            reel = reel,
            caption = "Test caption",
            hashtags = listOf("#test"),
            config = AutomationConfig(
                igConnectionMode = IgConnectionMode.DEMO_MODE.name,
                igTokenStatus = IgTokenStatus.EXPIRED.name
            )
        )
        assertTrue(expiredResult is InstagramPublishResult.Failure)
        assertTrue((expiredResult as InstagramPublishResult.Failure).isAuthExpired)
    }

    @Test
    fun publishLogAndNotificationMaps_preserveFlagsAndFutureSchedule() {
        val log = PublishLog(
            id = "log_99",
            reelId = "r1",
            reelTitle = "Morning Reel",
            caption = "Hello world",
            hashtags = listOf("#reels"),
            status = PublishLogStatus.PUBLISHED.name,
            simulated = true,
            scheduledAtEpochMs = 1000L
        )
        val logMap = log.toCreateMap("u1")
        assertFalse(logMap.containsKey("id"))
        assertEquals(true, logMap["simulated"])

        val notif = AppNotification(
            id = "n1",
            type = NotificationType.PUBLISHED.name,
            title = "Published",
            message = "Success",
            read = false,
            simulated = true
        )
        val notifMap = notif.toCreateMap("u1")
        assertFalse(notifMap.containsKey("id"))
        assertEquals(false, notifMap["read"])

        val nextRun = InstaPilotRepository.computeNextDailyRunEpochMs(18, 30)
        assertTrue(nextRun > System.currentTimeMillis())
    }
}
