package com.king.kalarm.features.alarm.data.mapper

import com.king.kalarm.features.alarm.data.local.AlarmEntity
import com.king.kalarm.features.alarm.domain.model.Alarm
import com.king.kalarm.features.alarm.domain.model.AlarmSchedule
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime

/* Chuyển đổi giữa hình dạng trong database (Entity) và hình dạng trong nghiệp vụ (Alarm). */

fun Alarm.toEntity(): AlarmEntity {
    // `as?` là ép kiểu an toàn: không đúng kiểu thì ra null thay vì crash.
    val after = schedule as? AlarmSchedule.After
    val at = schedule as? AlarmSchedule.At
    return AlarmEntity(
        id = id,
        label = label,
        afterMinutes = after?.duration?.inWholeMinutes,
        minuteOfDay = at?.time?.let { it.hour * 60 + it.minute },
        repeatDaysMask = at?.repeatDays.orEmpty().fold(0) { mask, day -> mask or (1 shl day.ordinal) },
        triggerAtMillis = triggerAt?.toEpochMilliseconds(),
    )
}

fun AlarmEntity.toDomain(): Alarm = Alarm(
    id = id,
    label = label,
    schedule = if (afterMinutes != null) {
        AlarmSchedule.After(afterMinutes.minutes)
    } else {
        val minutes = checkNotNull(minuteOfDay) { "Báo thức $id không có giờ hẹn" }
        AlarmSchedule.At(
            time = LocalTime(minutes / 60, minutes % 60),
            repeatDays = DayOfWeek.entries.filter { repeatDaysMask and (1 shl it.ordinal) != 0 }.toSet(),
        )
    },
    triggerAt = triggerAtMillis?.let(Instant::fromEpochMilliseconds),
)
