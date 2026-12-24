package com.wisprflowback.app.service

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.wisprflowback.app.core.model.OverlaySize
import com.wisprflowback.app.ui.overlay.OverlayBubbleContent
import com.wisprflowback.app.ui.theme.WisprFlowBackTheme
import kotlin.math.roundToInt

/**
 * Manages the system overlay WindowManager view hosting our Jetpack Compose
 * floating bubble. Handles:
 * - Bottom-right default placement above the soft keyboard
 * - Auto-repositioning so the bubble doesn't overlap the keyboard or focused input field
 * - Remembering the user's last dragged position
 */
class OverlayWindowManager(
    private val context: Context,
    private val callbacks: Callbacks
) : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    interface Callbacks {
        fun onBubbleTap()
        fun onStartDictation()
        fun onStopDictation()
        fun onCancelDictation()
        fun onStartReadAloud()
        fun onStartReadFullThread()
        fun onToggleTtsPause()
        fun onSkipTtsNext()
        fun onCycleTtsSpeed()
        fun onStopTts()
        fun onCollapse()
        fun onPositionSaved(x: Int, y: Int)
    }

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    private var composeView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isAttached = false
    private var isAnimating = false

    private var uiState by mutableStateOf(OverlayUiState())
    private var bubbleSize by mutableStateOf(OverlaySize.NORMAL)
    private var savedX: Int = -1
    private var savedY: Int = -1

    init {
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(Bundle())
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
    }

    fun updateState(newState: OverlayUiState) {
        uiState = newState
    }

    fun updatePreferences(size: OverlaySize, posX: Int, posY: Int) {
        bubbleSize = size
        savedX = posX
        savedY = posY
    }

    fun showOrReposition(focus: FocusSnapshot) {
        if (!isAttached) {
            attachView(focus)
        } else {
            repositionSafely(focus)
        }
    }

    fun hide() {
        val view = composeView ?: return
        if (isAttached) {
            runCatching { windowManager.removeView(view) }
            isAttached = false
        }
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
    }

    fun destroy() {
        hide()
        composeView = null
        layoutParams = null
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        store.clear()
    }

    private fun attachView(focus: FocusSnapshot) {
        val params = createLayoutParams(focus)
        layoutParams = params

        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@OverlayWindowManager)
            setViewTreeViewModelStoreOwner(this@OverlayWindowManager)
            setViewTreeSavedStateRegistryOwner(this@OverlayWindowManager)
            setContent {
                WisprFlowBackTheme {
                    OverlayBubbleContent(
                        state = uiState,
                        bubbleSize = bubbleSize,
                        onBubbleTap = callbacks::onBubbleTap,
                        onStartDictation = callbacks::onStartDictation,
                        onStopDictation = callbacks::onStopDictation,
                        onCancelDictation = callbacks::onCancelDictation,
                        onStartReadAloud = callbacks::onStartReadAloud,
                        onStartReadFullThread = callbacks::onStartReadFullThread,
                        onAnimatingChanged = { animating -> setAnimationHardwareLayer(animating) },
                        onToggleTtsPause = callbacks::onToggleTtsPause,
                        onSkipTtsNext = callbacks::onSkipTtsNext,
                        onCycleTtsSpeed = callbacks::onCycleTtsSpeed,
                        onStopTts = callbacks::onStopTts,
                        onCollapse = callbacks::onCollapse,
                        onDragDelta = { dx, dy -> handleDrag(dx, dy) },
                        onDragEnd = {
                            this@OverlayWindowManager.layoutParams?.let { lp ->
                                savedX = lp.x
                                savedY = lp.y
                                callbacks.onPositionSaved(lp.x, lp.y)
                            }
                        }
                    )
                }
            }
        }

        val added = runCatching {
            windowManager.addView(view, params)
            true
        }.getOrDefault(false)

        if (added) {
            composeView = view
            isAttached = true
            lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        }
    }

    private fun createLayoutParams(focus: FocusSnapshot): WindowManager.LayoutParams {
        val (screenW, screenH) = screenSize()
        val density = context.resources.displayMetrics.density
        val marginPx = (14 * density).roundToInt()
        val bubblePx = (bubbleSize.dp * density).roundToInt()

        val initial = OverlayPositionCalculator.computeInitialPosition(
            screenWidth = screenW,
            screenHeight = screenH,
            bubblePx = bubblePx,
            marginPx = marginPx,
            savedX = savedX,
            savedY = savedY,
            keyboardTopPx = focus.keyboardTopPx,
            focusedField = focus.focusedFieldBounds?.let {
                OverlayPositionCalculator.Bounds(it.top, it.bottom)
            }
        )

        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initial.x
            y = initial.y
        }
    }

    private fun setAnimationHardwareLayer(animating: Boolean) {
        if (isAnimating == animating) return
        isAnimating = animating
        composeView?.setLayerType(
            if (animating) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE,
            null
        )
    }

    private fun repositionSafely(focus: FocusSnapshot) {
        // Never trigger WindowManager relayout mid-animation (avoids frame drops/jitter).
        if (isAnimating) return
        val view = composeView ?: return
        val params = layoutParams ?: return
        val (_, screenH) = screenSize()
        val density = context.resources.displayMetrics.density
        val marginPx = (14 * density).roundToInt()
        val bubblePx = (bubbleSize.dp * density).roundToInt()

        val safeY = OverlayPositionCalculator.resolveSafeY(
            desiredY = if (savedY >= 0) savedY else params.y,
            screenHeight = screenH,
            bubblePx = bubblePx,
            marginPx = marginPx,
            keyboardTopPx = focus.keyboardTopPx,
            focusedField = focus.focusedFieldBounds?.let {
                OverlayPositionCalculator.Bounds(it.top, it.bottom)
            }
        )
        if (safeY != params.y) {
            params.y = safeY
            runCatching { windowManager.updateViewLayout(view, params) }
        }
    }

    private fun handleDrag(dx: Float, dy: Float) {
        val view = composeView ?: return
        val params = layoutParams ?: return
        val (screenW, screenH) = screenSize()
        val density = context.resources.displayMetrics.density
        val bubblePx = (bubbleSize.dp * density).roundToInt()

        val next = OverlayPositionCalculator.clampDrag(
            currentX = params.x,
            currentY = params.y,
            dx = dx,
            dy = dy,
            screenWidth = screenW,
            screenHeight = screenH,
            bubblePx = bubblePx
        )
        params.x = next.x
        params.y = next.y
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun screenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getMetrics(dm)
            dm.widthPixels to dm.heightPixels
        }
    }
}
