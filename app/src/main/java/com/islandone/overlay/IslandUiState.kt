package com.islandone.overlay

import com.islandone.cutout.IslandGeometry

data class IslandUiState(
    val ready: Boolean = false,
    val expanded: Boolean = false,
    val geometry: IslandGeometry = IslandGeometry(124f, 34f, 0f, 0),
    val expandedWidthDp: Float = 340f,
    val expandedHeightDp: Float = 118f,
    val cornerRadiusDp: Float = 28f,
    val color: Int = 0xFF000000.toInt(),
)
