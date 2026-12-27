package eu.kanade.tachiyomi.data.backup

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.graphics.BitmapFactory
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.test.PersistingPreferenceStore
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.spyk
import io.mockk.unmockkStatic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.addSingleton
import uy.kohesive.injekt.api.fullType
import java.util.concurrent.atomic.AtomicLong

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class BackupNotifierConcurrencyTest {

    private lateinit var application: Application

    @Before
    fun setup() {
        mockkStatic(BitmapFactory::class)
        every { BitmapFactory.decodeResource(any(), any()) } returns null
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        every { any<Context>().stringResource(any()) } returns "test"
        every { any<Context>().stringResource(any(), *anyVararg()) } returns "test"
        every { any<Context>().pluralStringResource(any(), any()) } returns "test"
        every { any<Context>().pluralStringResource(any(), any(), *anyVararg()) } returns "test"

        application = spyk(RuntimeEnvironment.getApplication()) {
            every { getColor(any()) } returns 0
        }
        Injekt.addSingleton(fullType<SecurityPreferences>(), SecurityPreferences(PersistingPreferenceStore()))
    }

    @After
    fun tearDown() {
        unmockkStatic(BitmapFactory::class)
        unmockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
    }

    @Test
    fun `parallel showRestoreProgress calls are thread-safe`(): Unit = runBlocking {
        val nowMs = AtomicLong(0L)
        val notifier = BackupNotifier(
            context = application,
            clockMs = { nowMs.addAndGet(10L) },
            minProgressNotifyIntervalMs = 200L,
        )

        coroutineScope {
            repeat(4) { workerId ->
                launch(Dispatchers.Default) {
                    repeat(300) { step ->
                        notifier.showRestoreProgress(
                            content = "worker-$workerId-step-$step",
                            progress = step + 1,
                            maxAmount = 1200,
                            sync = false,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `showRestoreProgress throttles intermediate updates using clockMs`() {
        var nowMs = 0L
        val notifier = BackupNotifier(
            context = application,
            clockMs = { nowMs },
            minProgressNotifyIntervalMs = 200L,
        )
        val shadowNotificationManager = shadowOf(application.getSystemService(NotificationManager::class.java))

        notifier.showRestoreProgress(content = "step 1", progress = 1, maxAmount = 100)
        shadowNotificationManager.getNotification(Notifications.ID_RESTORE_PROGRESS)
            .extras.getCharSequence(Notification.EXTRA_TEXT) shouldBe "step 1"

        nowMs = 50L
        notifier.showRestoreProgress(content = "step 2", progress = 2, maxAmount = 100)
        shadowNotificationManager.getNotification(Notifications.ID_RESTORE_PROGRESS)
            .extras.getCharSequence(Notification.EXTRA_TEXT) shouldBe "step 1"

        nowMs = 200L
        notifier.showRestoreProgress(content = "step 3", progress = 3, maxAmount = 100)
        shadowNotificationManager.getNotification(Notifications.ID_RESTORE_PROGRESS)
            .extras.getCharSequence(Notification.EXTRA_TEXT) shouldBe "step 3"

        nowMs = 250L
        notifier.showRestoreProgress(content = "done", progress = 100, maxAmount = 100)
        shadowNotificationManager.getNotification(Notifications.ID_RESTORE_PROGRESS)
            .extras.getCharSequence(Notification.EXTRA_TEXT) shouldBe "done"
    }
}
