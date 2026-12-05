package com.smartmonitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService

/** يعيد تشغيل الجدار الناري بعد إقلاع الهاتف إذا كان مفعّلاً. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED &&
            FirewallService.isEnabled(ctx) &&
            VpnService.prepare(ctx) == null   // الموافقة على VPN ما زالت قائمة
        ) FirewallService.enable(ctx)
    }
}
