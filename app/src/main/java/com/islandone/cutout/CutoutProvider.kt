package com.islandone.cutout

import android.graphics.Rect
import com.islandone.data.IslandSettings
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Итоговая геометрия компактной капсулы.
 * Размеры в dp, горизонтальное смещение от центра экрана в пикселях.
 */
data class IslandGeometry(
    val compactWidthDp: Float,
    val compactHeightDp: Float,
    val topDp: Float,
    val centerOffsetPx: Int,
)

object CutoutProvider {

    private const val MARGIN_DP = 4f

    /**
     * Выбирает вырез в верхней части экрана.
     * [rects] приходят в координатах окна, [windowLeftPx] переводит их в координаты экрана.
     */
    fun pickTopCutout(rects: List<Rect>, windowLeftPx: Int, maxTopPx: Int): Rect? =
        rects
            .map { Rect(it.left + windowLeftPx, it.top, it.right + windowLeftPx, it.bottom) }
            .filter { it.width() > 0 && it.height() > 0 && it.top <= maxTopPx }
            .minByOrNull { it.top }

    fun resolve(
        settings: IslandSettings,
        cutoutOnScreen: Rect?,
        density: Float,
        screenWidthPx: Int,
    ): IslandGeometry {
        if (settings.autoCutout && cutoutOnScreen != null) {
            val cutoutWidthDp = cutoutOnScreen.width() / density
            val topDp = max(0f, cutoutOnScreen.top / density - MARGIN_DP)
            val bottomDp = cutoutOnScreen.bottom / density + MARGIN_DP
            return IslandGeometry(
                compactWidthDp = max(settings.compactWidthDp.toFloat(), cutoutWidthDp + 4 * MARGIN_DP),
                compactHeightDp = bottomDp - topDp,
                topDp = max(0f, topDp + settings.offsetYDp),
                centerOffsetPx = (cutoutOnScreen.exactCenterX() - screenWidthPx / 2f).roundToInt(),
            )
        }
        return IslandGeometry(
            compactWidthDp = settings.compactWidthDp.toFloat(),
            compactHeightDp = settings.compactHeightDp.toFloat(),
            topDp = max(0f, settings.offsetYDp.toFloat()),
            centerOffsetPx = 0,
        )
    }
}
