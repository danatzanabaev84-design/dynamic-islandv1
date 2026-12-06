package com.islandone.data

data class IslandSettings(
    val enabled: Boolean = false,
    val autoStartOnBoot: Boolean = false,
    val autoCutout: Boolean = true,
    val compactWidthDp: Int = 124,
    val compactHeightDp: Int = 34,
    val offsetYDp: Int = 0,
    val cornerRadiusDp: Int = 28,
    val colorArgb: Int = DEFAULT_COLOR,
    val autoCollapseSeconds: Int = 5,
) {
    companion object {
        val DEFAULT_COLOR: Int = 0xFF000000.toInt()

        val WIDTH_RANGE = 90..200
        val HEIGHT_RANGE = 24..60
        val OFFSET_RANGE = -10..20
        val CORNER_RANGE = 12..40
        val COLLAPSE_RANGE = 0..15

        val COLOR_PRESETS: List<Int> = listOf(
            0xFF000000.toInt(),
            0xFF1C1C1E.toInt(),
            0xFF0B1B3A.toInt(),
            0xFF3A0B1B.toInt(),
        )
    }
}
