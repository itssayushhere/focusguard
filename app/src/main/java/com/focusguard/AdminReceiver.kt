package com.focusguard

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.UserManager

/** While active, Android won't uninstall FocusGuard until it is deactivated (which the guard pauses). */
class AdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) = lockDown(context)

    // Shown by Android in the "deactivate?" confirmation.
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        "Are you sure? You turned this on so that a weak moment couldn't undo your progress."

    companion object {
        fun component(c: Context) = ComponentName(c, AdminReceiver::class.java)

        fun isOwner(c: Context) = c.getSystemService(DevicePolicyManager::class.java).isDeviceOwnerApp(c.packageName)

        /**
         * Device owner (set once over adb) can't be deactivated from Settings: uninstall is refused everywhere,
         * adb included, and safe mode (which starts the phone without FocusGuard) is turned off. Idempotent.
         */
        fun lockDown(c: Context) {
            if (!isOwner(c)) return
            val dpm = c.getSystemService(DevicePolicyManager::class.java)
            dpm.setUninstallBlocked(component(c), c.packageName, true)
            dpm.addUserRestriction(component(c), UserManager.DISALLOW_SAFE_BOOT)
        }

        /** Undo lockDown and give up device owner; only offered while a pause is running. */
        fun release(c: Context) {
            if (!isOwner(c)) return
            val dpm = c.getSystemService(DevicePolicyManager::class.java)
            dpm.setUninstallBlocked(component(c), c.packageName, false)
            dpm.clearUserRestriction(component(c), UserManager.DISALLOW_SAFE_BOOT)
            @Suppress("DEPRECATION") dpm.clearDeviceOwnerApp(c.packageName)
        }
    }
}
