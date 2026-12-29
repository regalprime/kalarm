package com.king.kalarm.features.rewards.ui.component

/*
 * Toán của vòng quay. Ô 0 bắt đầu ở đỉnh (chỗ kim chỉ), các ô xếp theo chiều kim đồng hồ.
 * Tách khỏi phần vẽ để test được.
 */

/** Ô đang nằm dưới kim khi bánh xe đã xoay [rotation] độ theo chiều kim đồng hồ. */
internal fun segmentAt(rotation: Float, count: Int): Int {
    // Xoay bánh xe tới R độ thì điểm nằm dưới kim là -R trên bánh xe.
    val angle = (-rotation).mod(360f)
    return (angle / (360f / count)).toInt().coerceAtMost(count - 1)
}

/**
 * Góc cần xoay tới để kim dừng ở ô [index], sau ít nhất [turns] vòng tính từ [current].
 *
 * @param offset vị trí dừng trong ô: 0 là mép đầu, 0.5 là giữa, 1 là mép cuối.
 */
internal fun targetRotation(current: Float, index: Int, count: Int, offset: Float, turns: Int): Float {
    val stopAt = -(index + offset) * (360f / count)
    return current + turns * 360f + (stopAt - current).mod(360f)
}
