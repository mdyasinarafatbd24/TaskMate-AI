package com.taskmate.ai.domain.planner

import com.taskmate.ai.data.local.entity.TaskEntity
import com.taskmate.ai.domain.model.TaskPriority
import com.taskmate.ai.domain.model.TaskStatus
import com.taskmate.ai.domain.util.BanglaDateTimeFormatter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

data class TimeSlotSuggestion(
    val startMillis: Long,
    val endMillis: Long,
    val labelBn: String
)

data class DailyPlanSummary(
    val targetDate: LocalDate,
    val incompleteTodayTasks: List<TaskEntity>,
    val tomorrowTasks: List<TaskEntity>,
    val overlappingTaskPairs: List<Pair<TaskEntity, TaskEntity>>,
    val freeSlots: List<TimeSlotSuggestion>,
    val prioritizedTopTasks: List<TaskEntity>,
    val breakSuggestionBn: String
)

object DailyPlannerEngine {

    fun buildPlan(
        allTasks: List<TaskEntity>,
        zoneId: ZoneId,
        nowMillis: Long = System.currentTimeMillis()
    ): DailyPlanSummary {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val tomorrow = today.plusDays(1)

        val active = allTasks.filter { it.status != TaskStatus.COMPLETED && it.status != TaskStatus.CANCELLED }

        val incompleteToday = active.filter { task ->
            val ref = task.scheduledAtMillis ?: task.deadlineAtMillis
            ref == null || !Instant.ofEpochMilli(ref).atZone(zoneId).toLocalDate().isAfter(today)
        }.sortedWith(compareByDescending<TaskEntity> { it.priority.sortRank }.thenBy { it.scheduledAtMillis ?: Long.MAX_VALUE })

        val tomorrowTasks = active.filter { task ->
            val ref = task.scheduledAtMillis ?: task.deadlineAtMillis ?: return@filter false
            Instant.ofEpochMilli(ref).atZone(zoneId).toLocalDate() == tomorrow
        }.sortedBy { it.scheduledAtMillis ?: it.deadlineAtMillis }

        val overlaps = mutableListOf<Pair<TaskEntity, TaskEntity>>()
        for (i in 0 until tomorrowTasks.size - 1) {
            val first = tomorrowTasks[i]
            val second = tomorrowTasks[i + 1]
            val firstStart = first.scheduledAtMillis ?: continue
            val secondStart = second.scheduledAtMillis ?: continue
            val firstEnd = firstStart + first.estimatedMinutes * 60_000L
            if (secondStart < firstEnd) {
                overlaps += first to second
            }
        }

        // Suggest 3 candidate free 60-minute slots tomorrow between 08:00 and 21:00
        val candidateHours = listOf(8, 10, 14, 16, 19, 20)
        val freeSlots = mutableListOf<TimeSlotSuggestion>()
        for (hour in candidateHours) {
            val slotStart = ZonedDateTime.of(tomorrow, LocalTime.of(hour, 0), zoneId).toInstant().toEpochMilli()
            val slotEnd = slotStart + 60 * 60_000L
            val conflicts = tomorrowTasks.any { t ->
                val tStart = t.scheduledAtMillis ?: return@any false
                val tEnd = tStart + t.estimatedMinutes * 60_000L
                tStart < slotEnd && tEnd > slotStart
            }
            if (!conflicts) {
                freeSlots += TimeSlotSuggestion(
                    startMillis = slotStart,
                    endMillis = slotEnd,
                    labelBn = "${BanglaDateTimeFormatter.formatTimeBn(slotStart, zoneId)} – ${BanglaDateTimeFormatter.formatTimeBn(slotEnd, zoneId)}"
                )
            }
            if (freeSlots.size >= 3) break
        }

        val prioritized = (incompleteToday + tomorrowTasks)
            .distinctBy { it.id }
            .sortedWith(compareByDescending<TaskEntity> {
                if (it.priority == TaskPriority.URGENT || it.priority == TaskPriority.HIGH) 1 else 0
            }.thenByDescending { it.priority.sortRank })
            .take(5)

        val totalMinutesTomorrow = tomorrowTasks.sumOf { it.estimatedMinutes }
        val breakMsg = when {
            totalMinutesTomorrow >= 240 -> "আগামীকাল প্রায় ${BanglaDateTimeFormatter.toBanglaNumber(totalMinutesTomorrow / 60)} ঘণ্টার কাজ আছে—প্রতি ৫০ মিনিট পর ১০ মিনিট বিরতি নিন।"
            tomorrowTasks.isEmpty() -> "আগামীকালের জন্য কোনো কাজ নির্ধারিত নেই। সকালের ফাঁকা সময়ে ২–৩টি জরুরি কাজ যোগ করে নিন।"
            else -> "আগামীকাল কাজের চাপ সহনীয়—দুটি বড় কাজের মাঝে অন্তত ১৫ মিনিট বিশ্রাম রাখুন।"
        }

        return DailyPlanSummary(
            targetDate = tomorrow,
            incompleteTodayTasks = incompleteToday,
            tomorrowTasks = tomorrowTasks,
            overlappingTaskPairs = overlaps,
            freeSlots = freeSlots,
            prioritizedTopTasks = prioritized,
            breakSuggestionBn = breakMsg
        )
    }
}
