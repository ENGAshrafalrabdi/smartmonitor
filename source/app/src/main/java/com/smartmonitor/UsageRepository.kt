package com.smartmonitor

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppUsage(
    val pkg: String,
    val name: String,
    val icon: ImageBitmap?,
    val wifi: Long,
    val mobile: Long
) { val total get() = wifi + mobile }

object UsageRepository {

    fun hasPermission(ctx: Context): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun bytes(nsm: NetworkStatsManager, type: Int, uid: Int, from: Long, to: Long): Long {
        var total = 0L
        try {
            val stats = nsm.queryDetailsForUid(type, null, from, to, uid)
            val b = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(b)
                total += b.rxBytes + b.txBytes
            }
            stats.close()
        } catch (e: Exception) { }
        return total
    }

    suspend fun load(ctx: Context, from: Long, to: Long): List<AppUsage> =
        withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val nsm = ctx.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
            pm.getInstalledApplications(0)
                .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
                .map { app ->
                    AppUsage(
                        pkg = app.packageName,
                        name = pm.getApplicationLabel(app).toString(),
                        icon = runCatching {
                            pm.getApplicationIcon(app).toBitmap(96, 96).asImageBitmap()
                        }.getOrNull(),
                        wifi = bytes(nsm, ConnectivityManager.TYPE_WIFI, app.uid, from, to),
                        mobile = bytes(nsm, ConnectivityManager.TYPE_MOBILE, app.uid, from, to)
                    )
                }
                .sortedByDescending { it.total }
        }

    // ---- حفظ اختيار المستخدم (يُستخدم لاحقاً في الجدار الناري) ----
    // 0 = بيانات الهاتف فقط، 1 = واي فاي فقط، 2 = الاثنان، 3 = بدون إنترنت
    fun getMode(ctx: Context, pkg: String): Int =
        ctx.getSharedPreferences("rules", Context.MODE_PRIVATE).getInt(pkg, 2)

    fun setMode(ctx: Context, pkg: String, mode: Int) =
        ctx.getSharedPreferences("rules", Context.MODE_PRIVATE).edit().putInt(pkg, mode).apply()
}

fun formatBytes(b: Long): String = when {
    b >= 1L shl 30 -> "%.2f GB".format(b / (1L shl 30).toDouble())
    b >= 1L shl 20 -> "%.1f MB".format(b / (1L shl 20).toDouble())
    b >= 1L shl 10 -> "%.0f KB".format(b / (1L shl 10).toDouble())
    else -> "$b B"
}
