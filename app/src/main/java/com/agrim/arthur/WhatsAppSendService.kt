package com.agrim.arthur

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

// Taps WhatsApp's Send button, but only for ~20 seconds after Arthur opened a chat.
class WhatsAppSendService : AccessibilityService() {

    companion object {
        @Volatile
        private var armedAt = 0L

        fun arm() {
            armedAt = SystemClock.elapsedRealtime()
        }

        private fun disarm() {
            armedAt = 0L
        }

        private fun armed(): Boolean =
            armedAt != 0L && SystemClock.elapsedRealtime() - armedAt < 20_000
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!armed()) return
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString() ?: return
        if (!pkg.startsWith("com.whatsapp")) return
        val send = findSend(root) ?: return
        if (send.performAction(AccessibilityNodeInfo.ACTION_CLICK)) disarm()
    }

    private fun findSend(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        for (id in listOf("com.whatsapp:id/send", "com.whatsapp.w4b:id/send")) {
            val n = root.findAccessibilityNodeInfosByViewId(id).firstOrNull()
            if (n != null) return n
        }
        return root.findAccessibilityNodeInfosByText("Send").firstOrNull { it.isClickable }
    }

    override fun onInterrupt() {}
}
