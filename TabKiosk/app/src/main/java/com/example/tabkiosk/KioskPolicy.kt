package com.example.tabkiosk

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.UserManager

/**
 * All the "hard" enforcement. Everything here needs the app to be Device Owner;
 * without it the calls are skipped and the app is only a plain launcher.
 */
object KioskPolicy {

    private fun dpm(c: Context) = c.getSystemService(DevicePolicyManager::class.java)
    private fun admin(c: Context) = ComponentName(c, KioskAdminReceiver::class.java)

    fun isDeviceOwner(c: Context): Boolean = dpm(c).isDeviceOwnerApp(c.packageName)

    /** Re-applies every policy from the saved settings. Safe to call repeatedly. */
    @Suppress("DEPRECATION")
    fun apply(c: Context) {
        if (!isDeviceOwner(c)) return
        val dpm = dpm(c)
        val admin = admin(c)

        // 1. Only the kiosk itself + admin-selected apps may run in lock-task mode.
        val packages = Prefs.allowedApps(c) + c.packageName
        dpm.setLockTaskPackages(admin, packages.toTypedArray())

        // 2. Lock-task UI: Home button only. No status bar / notifications / quick settings
        //    (that is what stops a user pulling down the hotspot toggle), no recents, no power menu.
        dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_HOME)

        // 2b. Turn the status bar off completely: the notification panel and quick settings
        //     cannot be dragged down from the top, in the kiosk or in any allowed app.
        runCatching { dpm.setStatusBarDisabled(admin, true) }

        // 3. Hotspot / tethering block (admin can switch this in the admin screen).
        setRestriction(c, UserManager.DISALLOW_CONFIG_TETHERING, Prefs.blockHotspot(c))

        // 4. Other things a kiosk should not allow.
        setRestriction(c, UserManager.DISALLOW_SAFE_BOOT, true)
        setRestriction(c, UserManager.DISALLOW_ADD_USER, true)
        setRestriction(c, UserManager.DISALLOW_FACTORY_RESET, true)

        // 5. Make this app the default HOME launcher, permanently (no chooser, survives reboot).
        val home = IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addCategory(Intent.CATEGORY_DEFAULT)
        }
        dpm.addPersistentPreferredActivity(admin, home, ComponentName(c, MainActivity::class.java))

        // 6. No lock screen to get stuck on after reboot.
        runCatching { dpm.setKeyguardDisabled(admin, true) }
    }

    /** Undo everything and give up device ownership (used by "Remove kiosk mode"). */
    @Suppress("DEPRECATION")
    fun release(c: Context) {
        if (!isDeviceOwner(c)) return
        val dpm = dpm(c)
        val admin = admin(c)
        runCatching { dpm.clearPackagePersistentPreferredActivities(admin, c.packageName) }
        listOf(
            UserManager.DISALLOW_CONFIG_TETHERING,
            UserManager.DISALLOW_SAFE_BOOT,
            UserManager.DISALLOW_ADD_USER,
            UserManager.DISALLOW_FACTORY_RESET
        ).forEach { runCatching { dpm.clearUserRestriction(admin, it) } }
        runCatching { dpm.setLockTaskPackages(admin, emptyArray()) }
        runCatching { dpm.setKeyguardDisabled(admin, false) }
        runCatching { dpm.setStatusBarDisabled(admin, false) }
        runCatching { dpm.clearDeviceOwnerApp(c.packageName) }
    }

    private fun setRestriction(c: Context, key: String, on: Boolean) {
        val dpm = dpm(c)
        val admin = admin(c)
        if (on) dpm.addUserRestriction(admin, key) else dpm.clearUserRestriction(admin, key)
    }
}
