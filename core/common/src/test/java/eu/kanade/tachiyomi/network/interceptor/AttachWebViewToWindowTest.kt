package eu.kanade.tachiyomi.network.interceptor

import android.app.Activity
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class AttachWebViewToWindowTest {

    private val trackedActivities = mutableListOf<Activity>()

    @After
    fun tearDown() {
        trackedActivities.forEach { CurrentActivityTracker.onActivityDestroyed(it) }
        trackedActivities.clear()
    }

    private fun buildResumedActivity(themeResId: Int? = null): Activity {
        val controller = Robolectric.buildActivity(TestHostActivity::class.java)
        val activity = controller.get()
        if (themeResId != null) {
            activity.setTheme(themeResId)
        }
        controller.setup()
        CurrentActivityTracker.onActivityResumed(activity)
        trackedActivities.add(activity)
        return activity
    }

    private fun findHosts(decorView: ViewGroup): List<HiddenWebViewHost> {
        return (0 until decorView.childCount)
            .map { decorView.getChildAt(it) }
            .filterIsInstance<HiddenWebViewHost>()
    }

    @Test
    fun `attaches hidden webview behind activity content with opaque shield on top`() {
        val activity = buildResumedActivity()
        val decorView = activity.window.decorView as FrameLayout
        val webView = WebView(ApplicationProvider.getApplicationContext<Context>())

        val attached = attachWebViewToWindow(webView)
        attached shouldBe true

        decorView.childCount shouldBe 2
        val host = decorView.getChildAt(0).shouldBeInstanceOf<HiddenWebViewHost>()
        (decorView.indexOfChild(host) < decorView.indexOfChild(decorView.getChildAt(1))) shouldBe true

        host.indexOfChild(webView) shouldBe 0
        host.indexOfChild(host.shieldView) shouldBe host.childCount - 1
        (host.indexOfChild(webView) < host.indexOfChild(host.shieldView)) shouldBe true

        val shieldBg = host.shieldView.background.shouldBeInstanceOf<ColorDrawable>()
        shieldBg.alpha shouldBe 255

        val downEvent = MotionEvent.obtain(
            SystemClock.uptimeMillis(),
            SystemClock.uptimeMillis(),
            MotionEvent.ACTION_DOWN,
            0f,
            0f,
            0,
        )
        try {
            host.dispatchTouchEvent(downEvent) shouldBe false
        } finally {
            downEvent.recycle()
        }
        host.descendantFocusability shouldBe ViewGroup.FOCUS_BLOCK_DESCENDANTS
        webView.alpha shouldBe 1f
    }

    @Test
    fun `detaching last webview removes host container from decorView`() {
        val activity = buildResumedActivity()
        val decorView = activity.window.decorView as FrameLayout
        val appContext = ApplicationProvider.getApplicationContext<Context>()
        val first = WebView(appContext)
        val second = WebView(appContext)

        attachWebViewToWindow(first) shouldBe true
        attachWebViewToWindow(second) shouldBe true

        val host = findHosts(decorView).single()
        (host.indexOfChild(first) < host.indexOfChild(host.shieldView)) shouldBe true
        (host.indexOfChild(second) < host.indexOfChild(host.shieldView)) shouldBe true

        detachWebViewFromWindow(first)
        first.parent shouldBe null
        findHosts(decorView).size shouldBe 1

        detachWebViewFromWindow(second)
        second.parent shouldBe null
        findHosts(decorView).size shouldBe 0
    }

    @Test
    fun `direct parent removeView also auto-removes empty host container`() {
        val activity = buildResumedActivity()
        val decorView = activity.window.decorView as FrameLayout
        val webView = WebView(ApplicationProvider.getApplicationContext<Context>())

        attachWebViewToWindow(webView) shouldBe true
        findHosts(decorView).size shouldBe 1

        (webView.parent as ViewGroup).removeView(webView)
        webView.parent shouldBe null
        findHosts(decorView).size shouldBe 0
    }

    @Test
    fun `onActivityDestroyed detaches hidden host and webview`() {
        val activity = buildResumedActivity()
        val decorView = activity.window.decorView as FrameLayout
        val webView = WebView(ApplicationProvider.getApplicationContext<Context>())

        attachWebViewToWindow(webView) shouldBe true
        findHosts(decorView).size shouldBe 1

        CurrentActivityTracker.onActivityDestroyed(activity)
        webView.parent shouldBe null
        findHosts(decorView).size shouldBe 0
        CurrentActivityTracker.current shouldBe null
    }

    @Test
    fun `skips translucent and finishing activities`() {
        val translucent = buildResumedActivity(android.R.style.Theme_Translucent_NoTitleBar)
        val translucentDecor = translucent.window.decorView as FrameLayout
        val appContext = ApplicationProvider.getApplicationContext<Context>()
        val webView = WebView(appContext)

        attachWebViewToWindow(webView) shouldBe false
        webView.parent shouldBe null
        findHosts(translucentDecor).size shouldBe 0

        val opaque = buildResumedActivity()
        val opaqueDecor = opaque.window.decorView as FrameLayout
        opaque.finish()

        attachWebViewToWindow(webView) shouldBe false
        webView.parent shouldBe null
        findHosts(opaqueDecor).size shouldBe 0
    }

    @Test
    fun `re-attaching same webview is idempotent`() {
        val activity = buildResumedActivity()
        val decorView = activity.window.decorView as FrameLayout
        val webView = WebView(ApplicationProvider.getApplicationContext<Context>())

        attachWebViewToWindow(webView) shouldBe true
        attachWebViewToWindow(webView) shouldBe true

        val host = findHosts(decorView).single()
        host.childCount shouldBe 2
        host.indexOfChild(webView) shouldBe 0
        host.indexOfChild(host.shieldView) shouldBe 1
    }

    class TestHostActivity : Activity() {
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            setContentView(FrameLayout(this))
        }
    }
}
