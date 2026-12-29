package com.king.kalarm.rewards

import com.king.kalarm.features.rewards.ui.component.segmentAt
import com.king.kalarm.features.rewards.ui.component.targetRotation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WheelMathTest {
    @Test
    fun `quay xong thi kim chi dung o da chon`() {
        for (count in 2..12) {
            for (index in 0 until count) {
                for (current in listOf(0f, 37f, 359f)) {
                    for (offset in listOf(0.15f, 0.5f, 0.85f)) {
                        val target = targetRotation(current, index, count, offset, turns = 6)
                        assertEquals(index, segmentAt(target, count), "count=$count current=$current offset=$offset")
                        assertTrue(target - current >= 6 * 360f, "phải quay ít nhất 6 vòng")
                    }
                }
            }
        }
    }
}
