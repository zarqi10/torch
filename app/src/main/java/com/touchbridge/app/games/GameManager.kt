package com.touchbridge.app.games

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.touchbridge.app.model.GameAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Discovers launchable user-installed games and apps dynamically using PackageManager.
 * Filters out pure system apps so real games (such as EA SPORTS FC Mobile) appear first.
 */
class GameManager(private val context: Context) {

    suspend fun loadInstalledApps(): List<GameAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(intent, 0)

        resolveInfos
            .mapNotNull { ri ->
                val appInfo = ri.activityInfo.applicationInfo
                val pkg = ri.activityInfo.packageName
                if (pkg == context.packageName) return@mapNotNull null

                val label = ri.loadLabel(pm).toString()
                val isFcMobile = isLikelyFcMobile(pkg, label)
                val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                val isGameCategory = appInfo.category == ApplicationInfo.CATEGORY_GAME

                // Hide pure system apps unless categorized as a game or matching FC Mobile
                if (isSystemApp && !isGameCategory && !isFcMobile) {
                    return@mapNotNull null
                }

                val version = runCatching {
                    pm.getPackageInfo(pkg, 0).versionName ?: ""
                }.getOrDefault("")

                GameAppInfo(
                    packageName = pkg,
                    label = label,
                    isLikelyFcMobile = isFcMobile,
                    versionName = version
                )
            }
            .distinctBy { it.packageName }
            .sortedWith(
                compareByDescending<GameAppInfo> { it.isLikelyFcMobile }
                    .thenBy { it.label.lowercase() }
            )
    }

    fun launchGame(packageName: String): Result<Unit> = runCatching {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: throw IllegalStateException("No launch intent found for $packageName")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun isLikelyFcMobile(packageName: String, label: String): Boolean {
        val p = packageName.lowercase()
        val l = label.lowercase()
        return p.contains("fifamobile") ||
            p.contains("fcmobile") ||
            p.contains("ea.gp.fifa") ||
            l.contains("fc mobile") ||
            l.contains("ea sports fc")
    }
}
