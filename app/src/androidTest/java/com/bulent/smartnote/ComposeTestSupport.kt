package com.bulent.smartnote

import android.app.UiAutomation
import android.content.Context
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.test.platform.app.InstrumentationRegistry

/**
 * Cihaz ekranı kapanınca (ör. 120 sn ekran zaman aşımı) ActivityScenario etkinliği
 * oluştursa bile Compose ağacı görünmüyor ve testler "No compose hierarchies" ile düşüyor.
 * Her testten önce ekranı uyandırıp kilidi açıyor ve Compose içeriğini bekliyoruz; böylece
 * tam paket uzun sürse de testler cihazın uyku durumuna bağlı kalmıyor.
 */
private var screenWakeLock: PowerManager.WakeLock? = null

/** Test sınıfı boyunca ekranı açık tutar; böylece tam paket çalışırken cihaz uykuya dönmez. */
internal fun keepScreenOnForTests(context: Context) {
    if (screenWakeLock?.isHeld == true) return
    @Suppress("DEPRECATION")
    screenWakeLock = context.getSystemService(PowerManager::class.java)
        .newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "smartnote:instrumentation",
        )
        .apply { acquire(30 * 60 * 1000L) }
}

internal fun releaseScreenWakeLock() {
    runCatching {
        screenWakeLock?.let { wakeLock -> if (wakeLock.isHeld) wakeLock.release() }
    }
    screenWakeLock = null
}

internal fun wakeDeviceAndUnlock() {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    runShell(automation, "input keyevent KEYCODE_WAKEUP")
    // Uyandırma komutu ekranı açmadan kilidi kapatmaya çalışırsak kilit ekranı kalabilir.
    Thread.sleep(300)
    runShell(automation, "wm dismiss-keyguard")
}

internal fun ComposeTestRule.waitForTag(tag: String, timeoutMillis: Long = 10_000) {
    waitUntil(timeoutMillis) {
        runCatching {
            onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }.getOrDefault(false)
    }
}

private fun runShell(automation: UiAutomation, command: String) {
    runCatching {
        ParcelFileDescriptor.AutoCloseInputStream(
            automation.executeShellCommand(command),
        ).use { it.readBytes() }
    }
}
