package com.ultron.ai.integrations.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

data class InstalledApp(
    val label: String,
    val packageName: String
)

class AppCatalogHelper(private val context: Context) {

    fun getLaunchableApps(): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        return resolveInfos.mapNotNull { info ->
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
            val pkg = info.activityInfo?.packageName.orEmpty()
            if (label.isNotEmpty() && pkg.isNotEmpty()) InstalledApp(label, pkg) else null
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }

    fun searchApps(query: String): List<InstalledApp> {
        val q = query.trim().lowercase()
        val all = getLaunchableApps()
        if (q.isBlank()) return all.take(10)
        return all.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    fun findBestMatch(appQuery: String): InstalledApp? {
        val q = appQuery.trim().lowercase()
        if (q.isBlank()) return null
        val apps = getLaunchableApps()
        return apps.firstOrNull { it.label.lowercase() == q }
            ?: apps.firstOrNull { it.label.lowercase().startsWith(q) }
            ?: apps.firstOrNull { it.label.lowercase().contains(q) }
    }

    fun launchPackage(packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return true
    }
}
