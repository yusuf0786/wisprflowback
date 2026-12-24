package com.wisprflowback.app.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.os.PowerManager
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.content.ContextCompat
import com.wisprflowback.app.BuildConfig
import com.wisprflowback.app.di.appContainer
import com.wisprflowback.app.service.stt.TextInjector
import com.wisprflowback.app.service.tts.ReadScope
import com.wisprflowback.app.service.tts.ScreenTextExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Core AccessibilityService that detects:
 * 1) Whether an editable text field currently has focus
 * 2) Whether the soft keyboard (IME window) is visible
 * 3) Foreground package name (enforcing the user's excluded apps list)
 * 4) Screen-off / idle safeguard to pause unnecessary processing
 *
 * Exposes safe helpers to inject dictated text into the focused field and to
 * extract readable screen content for Text-to-Speech.
 */
class WisprAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var excludedPackages: Set<String> = emptySet()

    @Volatile
    private var isScreenInteractive: Boolean = true

    private var lastFocusedEditableNode: AccessibilityNodeInfo? = null
    private var currentForegroundPackage: String? = null

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    OverlayControllerState.updateFocus {
                        it.copy(
                            isScreenInteractive = false,
                            isKeyboardVisible = false,
                            isEditableFocused = false
                        )
                    }
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    isScreenInteractive = true
                    OverlayControllerState.updateFocus { it.copy(isScreenInteractive = true) }
                    evaluateCurrentState()
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this

        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isScreenInteractive = powerManager?.isInteractive ?: true

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            screenStateReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        scope.launch {
            appContainer.settingsRepository.preferences.collectLatest { prefs ->
                excludedPackages = prefs.excludedPackages
                evaluateCurrentState()
            }
        }

        OverlayControllerState.updateFocus {
            it.copy(
                isAccessibilityConnected = true,
                isScreenInteractive = isScreenInteractive
            )
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "onServiceConnected interactive=$isScreenInteractive")
        }
        evaluateCurrentState()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!isScreenInteractive || event == null) return
        if (BuildConfig.DEBUG && event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            Log.d(TAG, "onAccessibilityEvent type=${event.eventType} pkg=${event.packageName}")
        }

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
                val pkg = event.packageName?.toString()
                if (!pkg.isNullOrBlank() && pkg != packageName && !isSystemUiOrImePackage(pkg)) {
                    currentForegroundPackage = pkg
                }
                evaluateCurrentState()
            }
            AccessibilityEvent.TYPE_VIEW_FOCUSED,
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                val source = event.source
                if (source != null && source.isEditable) {
                    lastFocusedEditableNode = source
                    val pkg = source.packageName?.toString()
                    if (!pkg.isNullOrBlank() && !isSystemUiOrImePackage(pkg)) {
                        currentForegroundPackage = pkg
                    }
                }
                evaluateCurrentState()
            }
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                // Only re-check IME visibility when focus snapshot might have changed.
                val snapshot = OverlayControllerState.focus.value
                if (snapshot.isEditableFocused || snapshot.isKeyboardVisible) {
                    evaluateCurrentState()
                }
            }
        }
    }

    override fun onInterrupt() {
        OverlayControllerState.updateFocus {
            it.copy(isEditableFocused = false, isKeyboardVisible = false)
        }
    }

    override fun onDestroy() {
        instance = null
        OverlayControllerState.updateFocus {
            FocusSnapshot(isAccessibilityConnected = false)
        }
        runCatching { unregisterReceiver(screenStateReceiver) }
        scope.cancel()
        super.onDestroy()
    }

    private fun evaluateCurrentState() {
        if (!isScreenInteractive) return

        val interactiveWindows = runCatching { windows.orEmpty() }.getOrDefault(emptyList())
        var keyboardVisible = false
        var keyboardTopPx = -1
        var appWindowPkg: String? = null

        for (window in interactiveWindows) {
            when (window.type) {
                AccessibilityWindowInfo.TYPE_INPUT_METHOD -> {
                    val rect = Rect()
                    window.getBoundsInScreen(rect)
                    if (rect.height() > 100) {
                        keyboardVisible = true
                        keyboardTopPx = rect.top
                    }
                }
                AccessibilityWindowInfo.TYPE_APPLICATION -> {
                    if (window.isActive || window.isFocused) {
                        appWindowPkg = window.root?.packageName?.toString()
                    }
                }
            }
        }

        val root = runCatching { rootInActiveWindow }.getOrNull()
        val focusedInput = runCatching { root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }.getOrNull()
        val resolvedEditable = when {
            focusedInput != null && focusedInput.isEditable -> focusedInput
            lastFocusedEditableNode != null && runCatching {
                lastFocusedEditableNode?.refresh() == true &&
                    lastFocusedEditableNode?.isEditable == true &&
                    lastFocusedEditableNode?.isFocused == true
            }.getOrDefault(false) -> lastFocusedEditableNode
            else -> null
        }

        if (resolvedEditable != null) {
            lastFocusedEditableNode = resolvedEditable
        }

        val activePkg = appWindowPkg
            ?: root?.packageName?.toString()
            ?: resolvedEditable?.packageName?.toString()
            ?: currentForegroundPackage

        val isSelfApp = activePkg == packageName
        val isExcluded = activePkg != null && (activePkg in excludedPackages || isLauncherPackage(activePkg))
        val isEditableFocused = resolvedEditable != null && !isSelfApp

        val fieldBounds = if (resolvedEditable != null) {
            Rect().also { runCatching { resolvedEditable.getBoundsInScreen(it) } }
        } else {
            null
        }

        OverlayControllerState.updateFocus {
            it.copy(
                isAccessibilityConnected = true,
                isScreenInteractive = isScreenInteractive,
                isEditableFocused = isEditableFocused,
                isKeyboardVisible = keyboardVisible,
                activePackageName = activePkg,
                isExcludedApp = isExcluded,
                focusedFieldBounds = fieldBounds,
                keyboardTopPx = keyboardTopPx
            )
        }
    }

    fun injectDictatedText(text: String): Boolean {
        val root = runCatching { rootInActiveWindow }.getOrNull()
        val focused = runCatching { root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }.getOrNull()
            ?.takeIf { it.isEditable }
            ?: lastFocusedEditableNode?.takeIf {
                runCatching { it.refresh() && it.isEditable }.getOrDefault(false)
            }
        return TextInjector.injectIntoNode(this, focused, text)
    }

    fun extractForegroundScreenText(scope: ReadScope = ReadScope.VISIBLE_ONLY): String {
        val interactiveWindows = runCatching { windows.orEmpty() }.getOrDefault(emptyList())
        val appWindowRoot = interactiveWindows
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .sortedByDescending { if (it.isActive || it.isFocused) 1 else 0 }
            .mapNotNull { runCatching { it.root }.getOrNull() }
            .firstOrNull { rootNode ->
                rootNode.packageName?.toString() != packageName && rootNode.childCount > 0
            }

        val activeRoot = runCatching { rootInActiveWindow }.getOrNull()
            ?.takeIf { it.packageName?.toString() != packageName }

        val root = (appWindowRoot ?: activeRoot)?.also { runCatching { it.refresh() } }
        if (BuildConfig.DEBUG) {
            Log.d(
                "TTS_DEBUG",
                "extractForegroundScreenText scope=$scope rootPkg=${root?.packageName} " +
                    "childCount=${root?.childCount} windows=${interactiveWindows.size}"
            )
        }
        val dm = resources.displayMetrics
        val keyboardTopPx = OverlayControllerState.focus.value.keyboardTopPx
        return ScreenTextExtractor.extractReadableText(
            root = root,
            scope = scope,
            screenWidth = dm.widthPixels,
            screenHeight = dm.heightPixels,
            keyboardTopPx = keyboardTopPx
        )
    }

    private fun isSystemUiOrImePackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return lower == "com.android.systemui" ||
            lower.contains("inputmethod") ||
            lower.contains("gboard") ||
            lower.contains("swiftkey") ||
            lower.contains("honeyboard")
    }

    private fun isLauncherPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return lower.contains("launcher") && !lower.contains("browser")
    }

    companion object {
        private const val TAG = "A11Y_DEBUG"

        @Volatile
        var instance: WisprAccessibilityService? = null
            private set
    }
}
