package io.newmanventures.forma

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

internal data class AppEntry(val title: String, val component: ComponentName) {
    val key: String = component.flattenToString()
    val normalizedTitle: String = AppSearch.normalize(title)
    val normalizedPackage: String = AppSearch.normalize(component.packageName)
}

internal class InstalledApps(private val context: Context) {
    @Suppress("DEPRECATION")
    fun load(): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val matches = if (android.os.Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else pm.queryIntentActivities(intent, 0)
        return matches.mapNotNull { match ->
            val activity = match.activityInfo ?: return@mapNotNull null
            if (activity.packageName == context.packageName) return@mapNotNull null
            AppEntry(match.loadLabel(pm).toString(), ComponentName(activity.packageName, activity.name))
        }.distinctBy { it.key }.sortedWith(compareBy(AppEntry::normalizedTitle, AppEntry::key))
    }

    fun search(apps: List<AppEntry>, rawQuery: String): List<AppEntry> {
        val query = AppSearch.normalize(rawQuery)
        if (query.isEmpty()) return apps
        return apps.mapNotNull { item ->
            AppSearch.rank(query, item.normalizedTitle, item.normalizedPackage)?.let { it to item }
        }.sortedBy { it.first }.map { it.second }
    }
}
