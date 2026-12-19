package com.greensoft.callrecorder

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class CallAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Presence of an active AccessibilityService allows microphone/call capture
        // while the device is locked or another dialer UI is in the foreground.
    }

    override fun onInterrupt() {}
}
