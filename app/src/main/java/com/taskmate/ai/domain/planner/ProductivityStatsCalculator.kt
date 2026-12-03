package com.taskmate.ai.domain.planner

import com.taskmate.ai.data.local.entity.TaskEntity
import com.taskmate.ai.domain.model.TaskStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class ProductivityStats(
    val totalTasks: Int,
    val completedTasks: Int,
    val activeTasks: Int,
    val overdueTasks: Int,
    val todayTotal: Int,
    val todayCompleted: Int,
    val dailyCompletionRatePercent: Int,
    val weeklyCompletedCount: Int,
    val totalEstimatedMinutes: Int,
    val totalActualMinutes: Int,
    val mostPostponedTasks: List<TaskEntity>
)

object ProductivityStatsCalculator {

    fun calculate(
        tasks: List<TaskEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis()
    ): ProductivityStats {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val weekAgo = today.minusDays(6)

        val completed = tasks.filter { it.status == TaskStatus.COMPLETED }
        val active = tasks.filter { it.status != TaskStatus.COMPLETED && it.status != TaskStatus.CANCELLED }
        val overdue = active.filter { task ->
            val target = task.deadlineAtMillis ?: task.scheduledAtMillis
            target != null && target < nowMillis
        }

        val todayTasks = tasks.filter { task ->
            val ref = task.scheduledAtMillis ?: task.deadlineAtMillis ?: task.createdAtMillis
            val date = Instant.ofEpochMilli(ref).atZone(zoneId).toLocalDate()
            date == today && task.status != TaskStatus.CANCELLED
        }
        val todayCompleted = todayTasks.count { it.status == TaskStatus.COMPLETED }
        val rate = if (todayTasks.isEmpty()) 0 else (todayCompleted * 100) / todayTasks.size

        val weeklyCompleted = completed.count { task ->
            val doneMillis = task.completedAtMillis ?: task.updatedAtMillis
            val date = Instant.ofEpochMilli(doneMillis).atZone(zoneId).toLocalDate()
            !date.isBefore(weekAgo) && !date.isAfter(today)
        }

        val estTotal = tasks.filter { it.status != TaskStatus.CANCELLED }.sumOf { it.estimatedMinutes }
        val actualTotal = tasks.sumOf { it.actualMinutesSpent }
        val postponed = tasks.filter { it.postponeCount > 0 }.sortedByDescending { it.postponeCount }.take(5)

        return ProductivityStats(
            totalTasks = tasks.size,
            completedTasks = completed.size,
            activeTasks = active.size,
            overdueTasks = overdue.size,
            todayTotal = todayTasks.size,
            todayCompleted = todayCompleted,
            dailyCompletionRatePercent = rate,
            weeklyCompletedCount = weeklyCompleted,
            totalEstimatedMinutes = estTotal,
            totalActualMinutes = actualTotal,
            mostPostponedTasks = postponed
        )
    }

    fun tasksForDate(
        tasks: List<TaskEntity>,
        date: LocalDate,
        zoneId: ZoneId
    ): List<TaskEntity> {
        return tasks.filter { task ->
            val ref = task.scheduledAtMillis ?: task.deadlineAtMillis ?: return@filter false
            Instant.ofEpochMilli(ref).atZone(zoneId).toLocalDate() == date
        }.sortedBy { it.scheduledAtMillis ?: it.deadlineAtMillis }
    }
}
