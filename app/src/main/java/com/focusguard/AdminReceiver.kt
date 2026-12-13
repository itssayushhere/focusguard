package com.focusguard

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** While active, Android won't uninstall FocusGuard until it is deactivated (which the guard pauses). */
class AdminReceiver : DeviceAdminReceiver() {
    // Shown by Android in the "deactivate?" confirmation.
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        "Are you sure? You turned this on so that a weak moment couldn't undo your progress."

    companion object {
        fun component(c: Context) = ComponentName(c, AdminReceiver::class.java)
    }
}
