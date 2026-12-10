package com.school.tv

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AutoInstallService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val root = rootInActiveWindow ?: return
        val pkg = event?.packageName?.toString() ?: ""
        if (!pkg.contains("packageinstaller")) return

        val keywords = listOf("تثبيت", "تحديث", "Install", "Update", "موافق", "OK", "فتح", "Open")
        for (word in keywords) {
            val nodes = root.findAccessibilityNodeInfosByText(word)
            for (node in nodes) {
                if (clickNodeOrParent(node)) return
            }
        }
    }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo?): Boolean {
        var current = node
        var depth = 0
        while (current != null && depth < 4) {
            if (current.isClickable && current.isEnabled) {
                return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            current = current.parent
            depth++
        }
        return false
    }

    override fun onInterrupt() {}
}
