package com.king.kalarm.features.pomodoro.domain.model

import kotlin.time.Instant

/** Một phiên tập trung đã hoàn thành. */
data class FocusSession(val id: Long, val finishedAt: Instant, val minutes: Int)
