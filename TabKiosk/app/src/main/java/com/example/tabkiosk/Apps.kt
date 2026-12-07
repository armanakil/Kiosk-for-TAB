package com.example.tabkiosk

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable

data class AppItem(val pkg: String, val label: String, val icon: Drawable)

object Apps {

    /** Every installed app that has a launcher icon, except this kiosk app itself. */
    fun launchable(ctx: Context): List<AppItem> {
        val pm = ctx.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(query, 0)
            .distinctBy { it.activityInfo.packageName }
            .filter { it.activityInfo.packageName != ctx.packageName }
            .map { AppItem(it.activityInfo.packageName, it.loadLabel(pm).toString(), it.loadIcon(pm)) }
            .sortedBy { it.label.lowercase() }
    }

    /** Only the apps the admin has selected (and that are still installed). */
    fun allowed(ctx: Context): List<AppItem> {
        val allowed = Prefs.allowedApps(ctx)
        return launchable(ctx).filter { it.pkg in allowed }
    }

    fun launch(ctx: Context, pkg: String) {
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
    }
}
