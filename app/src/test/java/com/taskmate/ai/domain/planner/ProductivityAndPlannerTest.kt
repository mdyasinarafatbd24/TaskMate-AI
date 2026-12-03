package com.taskmate.ai.domain.planner

import com.taskmate.ai.data.local.entity.TaskEntity
import com.taskmate.ai.domain.model.TaskPriority
import com.taskmate.ai.domain.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ProductivityAndPlannerTest {

    private val dhaka = ZoneId.of("Asia/Dhaka")

    @Test
    fun calculatesStatsAndOverlapsCorrectly() {
        val now = ZonedDateTime.of(2026, 12, 3, 20, 0, 0, 0, dhaka).toInstant().toEpochMilli()
        val tomorrow9 = ZonedDateTime.of(2026, 12, 4, 9, 0, 0, 0, dhaka).toInstant().toEpochMilli()
        val tomorrow930 = ZonedDateTime.of(2026, 12, 4, 9, 30, 0, 0, dhaka).toInstant().toEpochMilli()

        val tasks = listOf(
            TaskEntity(
                id = "1",
                title = "সম্পন্ন কাজ",
                createdAtMillis = now - 3600_000L,
                scheduledAtMillis = now - 1800_000L,
                status = TaskStatus.COMPLETED,
                completedAtMillis = now - 600_000L,
                estimatedMinutes = 30,
                actualMinutesSpent = 25
            ),
            TaskEntity(
                id = "2",
                title = "মেয়াদোত্তীর্ণ কাজ",
                createdAtMillis = now - 7200_000L,
                scheduledAtMillis = now - 3600_000L,
                status = TaskStatus.PLANNED,
                postponeCount = 2
            ),
            TaskEntity(
                id = "3",
                title = "আগামীকাল কাজ ১",
                createdAtMillis = now,
                scheduledAtMillis = tomorrow9,
                estimatedMinutes = 60,
                priority = TaskPriority.HIGH
            ),
            TaskEntity(
                id = "4",
                title = "আগামীকাল কাজ ২",
                createdAtMillis = now,
                scheduledAtMillis = tomorrow930,
                estimatedMinutes = 30
            )
        )

        val stats = ProductivityStatsCalculator.calculate(tasks, dhaka, now)
        assertEquals(4, stats.totalTasks)
        assertEquals(1, stats.completedTasks)
        assertEquals(1, stats.overdueTasks)
        assertEquals(25, stats.totalActualMinutes)
        assertEquals(1, stats.mostPostponedTasks.size)

        val plan = DailyPlannerEngine.buildPlan(tasks, dhaka, now)
        assertEquals(1, plan.overlappingTaskPairs.size)
        assertEquals(2, plan.tomorrowTasks.size)
    }
}
