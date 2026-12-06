package com.islandone.overlay

import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.islandone.cutout.CutoutProvider
import com.islandone.data.IslandSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Владеет окном островка (TYPE_APPLICATION_OVERLAY).
 *
 * Схема размеров окна: в компактном режиме окно ровно равно капсуле, поэтому пустая область
 * не перехватывает касания приложений под ним. При раскрытии окно сначала увеличивается,
 * затем Compose анимирует капсулу. После сворачивания окно снова уменьшается.
 *
 * Геометрия камеры определяется один раз при показе: первое окно («пробное») перекрывает
 * центр верхней кромки экрана и получает DisplayCutout через WindowInsets.
 */
class IslandWindowController(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val uiState = MutableStateFlow(IslandUiState())

    private var settings = IslandSettings()
    private var view: ComposeView? = null
    private var owner: OverlayLifecycleOwner? = null
    private var params: WindowManager.LayoutParams? = null
    private var cutoutOnScreen: Rect? = null
    private var probed = false
    private var windowExpanded = false
    private var wantShown = false

    private val autoCollapseRunnable = Runnable { collapse() }
    private val settleRunnable = Runnable { onCollapseSettled() }
    private val probeFallbackRunnable = Runnable {
        if (view != null && !probed) {
            probed = true
            computeAndApply()
        }
    }

    private val density: Float get() = context.resources.displayMetrics.density
    private val screenWidthPx: Int get() = context.resources.displayMetrics.widthPixels

    val isShown: Boolean get() = view != null

    /**
     * Применяет настройки и при необходимости показывает островок.
     * Возвращает false, если системa не позволила добавить окно.
     */
    fun update(newSettings: IslandSettings): Boolean {
        settings = newSettings
        wantShown = true
        if (view == null) {
            return if (isLandscape()) true else attach()
        }
        if (probed) computeAndApply()
        return true
    }

    fun stop() {
        wantShown = false
        detach()
    }

    fun onConfigurationChanged() {
        if (!wantShown) return
        detach()
        if (!isLandscape()) attach()
    }

    private fun isLandscape(): Boolean =
        context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private fun attach(): Boolean {
        val d = density
        val lifecycleOwner = OverlayLifecycleOwner().also { it.start() }

        val lp = WindowManager.LayoutParams(
            min((PROBE_WIDTH_DP * d).roundToInt(), screenWidthPx),
            (PROBE_HEIGHT_DP * d).roundToInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = 0
            layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            title = "IslandOne"
        }

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setContent {
                val st by uiState.collectAsState()
                IslandContent(
                    state = st,
                    onToggle = { toggle() },
                    onCollapseSettled = { onCollapseSettled() },
                )
            }
            setOnApplyWindowInsetsListener { _, insets ->
                onInsets(insets)
                insets
            }
            setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) collapse()
                false
            }
        }

        return try {
            windowManager.addView(composeView, lp)
            view = composeView
            owner = lifecycleOwner
            params = lp
            probed = false
            cutoutOnScreen = null
            windowExpanded = false
            uiState.value = IslandUiState()
            handler.postDelayed(probeFallbackRunnable, PROBE_FALLBACK_MS)
            true
        } catch (e: Exception) {
            runCatching { composeView.disposeComposition() }
            lifecycleOwner.destroy()
            false
        }
    }

    private fun detach() {
        handler.removeCallbacks(autoCollapseRunnable)
        handler.removeCallbacks(settleRunnable)
        handler.removeCallbacks(probeFallbackRunnable)
        view?.let { v ->
            runCatching { v.disposeComposition() }
            runCatching { windowManager.removeViewImmediate(v) }
        }
        owner?.destroy()
        view = null
        owner = null
        params = null
        probed = false
        cutoutOnScreen = null
        windowExpanded = false
        uiState.value = IslandUiState()
    }

    private fun onInsets(insets: WindowInsets) {
        if (probed) return
        val lp = params ?: return
        probed = true
        val windowLeft = (screenWidthPx - lp.width) / 2
        val rects = insets.displayCutout?.boundingRects.orEmpty()
        cutoutOnScreen = CutoutProvider.pickTopCutout(rects, windowLeft, (MAX_CUTOUT_TOP_DP * density).toInt())
        handler.post { computeAndApply() }
    }

    private fun computeAndApply() {
        if (view == null) return
        val d = density
        val geo = CutoutProvider.resolve(settings, cutoutOnScreen, d, screenWidthPx)
        val maxWidthDp = screenWidthPx / d - 16f
        uiState.update {
            it.copy(
                ready = true,
                geometry = geo,
                expandedWidthDp = min(EXPANDED_WIDTH_DP, maxWidthDp),
                expandedHeightDp = geo.compactHeightDp + EXPANDED_EXTRA_HEIGHT_DP,
                cornerRadiusDp = settings.cornerRadiusDp.toFloat(),
                color = settings.colorArgb,
            )
        }
        layoutWindow()
    }

    private fun layoutWindow() {
        val lp = params ?: return
        val v = view ?: return
        val s = uiState.value
        val d = density
        val widthDp = if (windowExpanded) s.expandedWidthDp else s.geometry.compactWidthDp
        val heightDp = if (windowExpanded) s.expandedHeightDp else s.geometry.compactHeightDp
        lp.width = ceil(widthDp * d).toInt()
        lp.height = ceil(heightDp * d).toInt()
        lp.x = s.geometry.centerOffsetPx
        lp.y = (s.geometry.topDp * d).roundToInt()
        if (v.isAttachedToWindow) {
            runCatching { windowManager.updateViewLayout(v, lp) }
        }
    }

    private fun toggle() {
        if (uiState.value.expanded) collapse() else expand()
    }

    private fun expand() {
        if (!uiState.value.ready || uiState.value.expanded) return
        handler.removeCallbacks(settleRunnable)
        windowExpanded = true
        layoutWindow()
        uiState.update { it.copy(expanded = true) }
        handler.removeCallbacks(autoCollapseRunnable)
        if (settings.autoCollapseSeconds > 0) {
            handler.postDelayed(autoCollapseRunnable, settings.autoCollapseSeconds * 1000L)
        }
    }

    private fun collapse() {
        if (!uiState.value.expanded) return
        handler.removeCallbacks(autoCollapseRunnable)
        uiState.update { it.copy(expanded = false) }
        // Подстраховка, если Compose не сообщил об окончании анимации.
        handler.removeCallbacks(settleRunnable)
        handler.postDelayed(settleRunnable, SETTLE_FALLBACK_MS)
    }

    private fun onCollapseSettled() {
        if (view == null || uiState.value.expanded || !windowExpanded) return
        windowExpanded = false
        layoutWindow()
    }

    private companion object {
        const val PROBE_WIDTH_DP = 340f
        const val PROBE_HEIGHT_DP = 60f
        const val PROBE_FALLBACK_MS = 700L
        const val SETTLE_FALLBACK_MS = 900L
        const val EXPANDED_WIDTH_DP = 340f
        const val EXPANDED_EXTRA_HEIGHT_DP = 84f
        const val MAX_CUTOUT_TOP_DP = 120f
    }
}
