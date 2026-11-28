package eu.kanade.tachiyomi.network.interceptor

import android.app.Activity
import android.app.Application
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import logcat.LogPriority
import logcat.logcat
import java.lang.ref.WeakReference

/**
 * Keeps a weak reference to the resumed activity so background WebViews (the Cloudflare challenge
 * solve) can be attached to a real window.
 *
 * A WebView that is never added to a view hierarchy does not render, and Cloudflare's managed
 * challenge handshake stalls without rendering signals: the solve then times out even on devices
 * where the very same challenge passes in a visible WebView.
 */
object CurrentActivityTracker : Application.ActivityLifecycleCallbacks {

    @Volatile
    private var resumed: WeakReference<Activity>? = null

    fun install(application: Application) {
        application.registerActivityLifecycleCallbacks(this)
    }

    val current: Activity?
        get() = resumed?.get()

    override fun onActivityResumed(activity: Activity) {
        resumed = WeakReference(activity)
    }

    override fun onActivityPaused(activity: Activity) {
        if (resumed?.get() === activity) {
            resumed = null
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityStarted(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) {
        if (resumed?.get() === activity) {
            resumed = null
        }
        runCatching { detachHiddenWebViewHost(activity) }
    }
}

/**
 * Container inserted at index 0 of an activity's DecorView (behind the app's content root) to host
 * background WebViews that must stay attached to a live window to render frames (Cloudflare
 * challenges, WebView fetch bridge).
 *
 * A top-most opaque [shieldView] covers all WebView children so that even if the activity content
 * above has transient transparent regions (loading placeholders, frosted glass tabs, transitions),
 * the WebView pixels never bleed through.
 */
internal class HiddenWebViewHost(context: Context) : FrameLayout(context) {

    internal val shieldView: View = View(context).apply {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        elevation = 0f
        translationZ = 0f
        setBackgroundColor(Color.BLACK)
    }

    private var isCleaningUp = false

    init {
        isClickable = false
        isFocusable = false
        isFocusableInTouchMode = false
        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            importantForAutofill = IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        }
        fitsSystemWindows = false
        setOnApplyWindowInsetsListener { _, insets -> insets }
        elevation = 0f
        translationZ = 0f
        addView(
            shieldView,
            LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = false

    override fun onViewRemoved(child: View?) {
        super.onViewRemoved(child)
        if (child !== shieldView && !isCleaningUp) {
            val hasWebViews = (0 until childCount).any { getChildAt(it) !== shieldView }
            if (!hasWebViews) {
                isCleaningUp = true
                (parent as? ViewGroup)?.removeView(this)
                isCleaningUp = false
            }
        }
    }

    internal fun updateShieldColor(activity: Activity) {
        shieldView.setBackgroundColor(resolveOpaqueShieldColor(activity))
    }

    internal fun detachAllAndRemoveFromParent() {
        isCleaningUp = true
        try {
            for (i in childCount - 1 downTo 0) {
                val child = getChildAt(i)
                if (child !== shieldView) {
                    removeViewAt(i)
                }
            }
            (parent as? ViewGroup)?.removeView(this)
        } finally {
            isCleaningUp = false
        }
    }
}

private fun resolveOpaqueShieldColor(activity: Activity): Int {
    val decorBg = activity.window?.decorView?.background
    if (decorBg is ColorDrawable && decorBg.alpha == 255) {
        return decorBg.color or 0xFF000000.toInt()
    }
    val typedValue = TypedValue()
    if (activity.theme?.resolveAttribute(android.R.attr.windowBackground, typedValue, true) == true) {
        if (typedValue.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT) {
            return typedValue.data or 0xFF000000.toInt()
        }
    }
    return Color.BLACK
}

private fun isActivityWindowOpaque(activity: Activity): Boolean {
    val theme = activity.theme ?: return true
    val attrs = intArrayOf(
        android.R.attr.windowIsTranslucent,
        android.R.attr.windowIsFloating,
        android.R.attr.windowNoDisplay,
    )
    val ta = theme.obtainStyledAttributes(attrs)
    return try {
        val isTranslucent = ta.getBoolean(0, false)
        val isFloating = ta.getBoolean(1, false)
        val noDisplay = ta.getBoolean(2, false)
        !isTranslucent && !isFloating && !noDisplay
    } finally {
        ta.recycle()
    }
}

private fun findHiddenWebViewHost(decorView: ViewGroup): HiddenWebViewHost? {
    for (i in 0 until decorView.childCount) {
        val child = decorView.getChildAt(i)
        if (child is HiddenWebViewHost) {
            return child
        }
    }
    return null
}

private fun detachHiddenWebViewHost(activity: Activity) {
    val decorView = activity.window?.decorView as? ViewGroup ?: return
    findHiddenWebViewHost(decorView)?.detachAllAndRemoveFromParent()
}

/**
 * Attaches [webView] behind the resumed activity's content inside a shielded [HiddenWebViewHost]
 * and reports whether it happened.
 *
 * Cloudflare's managed challenge only completes in a WebView that actually renders: an unattached
 * one never draws a frame, so the handshake stalls until the solve timeout while the same
 * challenge passes in a visible WebView. Placing [webView] at index 0 of the DecorView behind an
 * opaque shield and the app's content root lets Chromium draw normally at full alpha without ever
 * bleeding through transparent tabs, dialogs, or loading placeholders, and without capturing touches
 * or focus. Without a resumed opaque activity the WebView stays unattached and the caller keeps
 * the previous, detached behaviour.
 */
fun attachWebViewToWindow(webView: WebView): Boolean {
    val activity = CurrentActivityTracker.current ?: return false
    if (activity.isFinishing || activity.isDestroyed) return false
    if (!isActivityWindowOpaque(activity)) return false
    val decorView = activity.window?.decorView as? FrameLayout ?: return false
    return runCatching {
        val host = findHiddenWebViewHost(decorView) ?: HiddenWebViewHost(decorView.context).also {
            decorView.addView(
                it,
                0,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        host.updateShieldColor(activity)
        if (decorView.indexOfChild(host) != 0) {
            decorView.removeView(host)
            decorView.addView(
                host,
                0,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }

        if (webView.parent === host) {
            val webViewIdx = host.indexOfChild(webView)
            val shieldIdx = host.indexOfChild(host.shieldView)
            if (webViewIdx > shieldIdx) {
                host.removeView(webView)
                host.addView(
                    webView,
                    0,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    ),
                )
            }
            return true
        }

        detachWebViewFromWindow(webView)
        webView.alpha = 1f
        webView.elevation = 0f
        webView.translationZ = 0f
        webView.isClickable = false
        webView.isFocusable = false
        webView.isFocusableInTouchMode = false
        webView.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        host.addView(
            webView,
            0,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        true
    }.onFailure { error ->
        logcat(TAG, LogPriority.WARN) { "Failed to attach WebView to the activity window: $error" }
    }.getOrDefault(false)
}

/**
 * Detaches [webView] from its parent [HiddenWebViewHost] (or any parent ViewGroup).
 * When the last WebView leaves a [HiddenWebViewHost], the host removes itself from the DecorView.
 */
fun detachWebViewFromWindow(webView: WebView) {
    runCatching {
        (webView.parent as? ViewGroup)?.removeView(webView)
    }.onFailure { error ->
        logcat(TAG, LogPriority.WARN) { "Failed to detach WebView from window: $error" }
    }
}

private const val TAG = "CFWebView"
