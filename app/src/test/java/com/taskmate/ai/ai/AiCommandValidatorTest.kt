package com.taskmate.ai.ai

import com.taskmate.ai.ai.model.AssistantIntentType
import com.taskmate.ai.ai.model.GeminiStructuredAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AiCommandValidatorTest {

    private val dhaka = ZoneId.of("Asia/Dhaka")
    private val nowZdt = ZonedDateTime.of(2026, 12, 3, 20, 0, 0, 0, dhaka)

    @Test
    fun acceptsValidFutureGeminiReminder() {
        val action = GeminiStructuredAction(
            action = "create_reminder",
            title = "ইংরেজি পড়া",
            isoDateTime = "2026-12-04T08:00:00+06:00",
            priority = "HIGH"
        )
        val res = AiCommandValidator.validateGeminiAction(action, dhaka, nowZdt)
        assertTrue(res is ValidatedAiCommand.ReadyDraft)
        val draft = (res as ValidatedAiCommand.ReadyDraft).draft
        assertEquals(AssistantIntentType.CREATE_REMINDER, draft.intentType)
        assertEquals("ইংরেজি পড়া", draft.title)
    }

    @Test
    fun rejectsPastTimestampFromGemini() {
        val action = GeminiStructuredAction(
            action = "create_reminder",
            title = "পুরনো কাজ",
            isoDateTime = "2026-12-03T18:00:00+06:00"
        )
        val res = AiCommandValidator.validateGeminiAction(action, dhaka, nowZdt)
        assertTrue(res is ValidatedAiCommand.Rejected)
    }

    @Test
    fun requiresConfirmationForCancelIntent() {
        val action = GeminiStructuredAction(
            action = "cancel_reminder",
            targetTaskQuery = "ওষুধ খাওয়া"
        )
        val res = AiCommandValidator.validateGeminiAction(action, dhaka, nowZdt)
        assertTrue(res is ValidatedAiCommand.ReadyDraft)
        assertTrue((res as ValidatedAiCommand.ReadyDraft).draft.requiresConfirmation)
    }
}
