package com.smartmonitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.content.ContextCompat
import java.io.FileInputStream

/**
 * جدار ناري محلي: التطبيقات الممنوعة فقط تُوجَّه إلى واجهة VPN،
 * وتُقرأ حزمها وتُهمل (لا تُمرَّر لأي مكان)، فينقطع إنترنتها.
 * باقي التطبيقات لا تمر عبر الـ VPN إطلاقاً ولا تتأثر.
 */
class FirewallService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    private var reader: Thread? = null
    private lateinit var cm: ConnectivityManager
    private var callbacksRegistered = false

    @Volatile private var wifiUp = false
    @Volatile private var mobileUp = false

    // ملاحظة: NetworkRequest.Builder يضيف NOT_VPN افتراضياً،
    // فلا تتأثر المراقبة بشبكة الـ VPN التي ننشئها نحن.
    private val wifiCb = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(n: Network) { wifiUp = true; rebuild() }
        override fun onLost(n: Network) { wifiUp = false; rebuild() }
    }
    private val mobileCb = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(n: Network) { mobileUp = true; rebuild() }
        override fun onLost(n: Network) { mobileUp = false; rebuild() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            shutdown()
            return START_NOT_STICKY
        }
        goForeground()
        if (!callbacksRegistered) {
            cm = getSystemService(ConnectivityManager::class.java)
            cm.registerNetworkCallback(request(NetworkCapabilities.TRANSPORT_WIFI), wifiCb)
            cm.registerNetworkCallback(request(NetworkCapabilities.TRANSPORT_CELLULAR), mobileCb)
            callbacksRegistered = true
        }
        rebuild()
        return START_STICKY
    }

    private fun request(transport: Int) = NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .addTransportType(transport)
        .build()

    /** 0 = بيانات فقط، 1 = واي فاي فقط، 2 = الاثنان، 3 = بدون إنترنت */
    private fun shouldBlock(mode: Int): Boolean = when (mode) {
        3 -> true
        0 -> wifiUp          // "بيانات فقط" وهناك واي فاي متصل => ممنوع
        1 -> !wifiUp         // "واي فاي فقط" ولا يوجد واي فاي => ممنوع
        else -> false
    }

    @Synchronized
    private fun rebuild() {
        val rules = getSharedPreferences("rules", Context.MODE_PRIVATE).all
        val blocked = rules.filter { (_, v) -> v is Int && shouldBlock(v) }.keys

        val b = Builder()
            .setSession("المراقب الذكي")
            .addAddress("10.0.0.2", 32)
            .addAddress("fd00::2", 128)
            .addRoute("0.0.0.0", 0)
            .addRoute("::", 0)

        var added = 0
        for (pkg in blocked) {
            try { b.addAllowedApplication(pkg); added++ }
            catch (e: PackageManager.NameNotFoundException) { }
        }
        // مهم: إذا لم نضف أي تطبيق، فإن الـ VPN يلتقط كل التطبيقات!
        // لذلك نضيف تطبيقنا نفسه (لا يستخدم الإنترنت) ليبقى الجميع بلا تأثير.
        if (added == 0) b.addAllowedApplication(packageName)

        val newTun = b.establish()
        if (newTun == null) {
            report("تعذر تشغيل الـ VPN: أوقف أي VPN آخر ثم أعد تشغيل المفتاح")
            return
        }
        val old = tun
        val oldReader = reader
        tun = newTun
        reader = Thread { drain(newTun) }.also { it.start() }
        // نغلق القديم بعد إنشاء الجديد لتفادي ثغرة زمنية
        runCatching { old?.close() }
        oldReader?.interrupt()
        val wifi = if (wifiUp) "متصل" else "غير متصل"
        val mob = if (mobileUp) "متصل" else "غير متصل"
        report("واي فاي: $wifi • بيانات: $mob • محظور الآن: $added تطبيق")
    }

    private fun report(text: String) {
        getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("status", text).apply()
        getSystemService(NotificationManager::class.java).notify(1, buildNotification(text))
    }

    /** نقرأ الحزم ونهملها = حظر. */
    private fun drain(fd: ParcelFileDescriptor) {
        val input = FileInputStream(fd.fileDescriptor)
        val buf = ByteArray(32767)
        try { while (input.read(buf) >= 0) { /* drop */ } } catch (e: Exception) { }
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("fw", "الجدار الناري", NotificationManager.IMPORTANCE_LOW)
        )
        val n = buildNotification("الجدار الناري يعمل")
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
        else startForeground(1, n)
    }

    private fun buildNotification(text: String): Notification =
        Notification.Builder(this, "fw")
            .setContentTitle("المراقب الذكي")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()

    private fun shutdown() {
        if (callbacksRegistered) {
            runCatching { cm.unregisterNetworkCallback(wifiCb) }
            runCatching { cm.unregisterNetworkCallback(mobileCb) }
            callbacksRegistered = false
        }
        runCatching { tun?.close() }
        tun = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {   // المستخدم أوقف الـ VPN من إعدادات النظام
        setEnabled(this, false)
        shutdown()
    }

    override fun onDestroy() { shutdown(); super.onDestroy() }

    companion object {
        const val ACTION_STOP = "com.smartmonitor.STOP"

        fun status(ctx: Context): String =
            ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("status", "") ?: ""

        fun isEnabled(ctx: Context) =
            ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("fw", false)

        private fun setEnabled(ctx: Context, on: Boolean) =
            ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putBoolean("fw", on).apply()

        fun enable(ctx: Context) {
            setEnabled(ctx, true)
            ContextCompat.startForegroundService(ctx, Intent(ctx, FirewallService::class.java))
        }

        fun disable(ctx: Context) {
            setEnabled(ctx, false)
            ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().remove("status").apply()
            ctx.startService(Intent(ctx, FirewallService::class.java).setAction(ACTION_STOP))
        }

        /** تُستدعى عند تغيير اختيار أي تطبيق. */
        fun refresh(ctx: Context) {
            if (isEnabled(ctx))
                ContextCompat.startForegroundService(ctx, Intent(ctx, FirewallService::class.java))
        }
    }
}
