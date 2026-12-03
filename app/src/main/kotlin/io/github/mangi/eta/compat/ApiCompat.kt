package io.github.mangi.eta.compat

import android.annotation.SuppressLint
import android.app.Service
import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.content.ComponentName
import android.os.Build
import android.os.Handler

/**
 * Android 12 (API 31/32) 兼容层：33/34 引入的重载与常量统一从这里走，
 * 低版本退回旧 API，避免 NoSuchMethodError / NoSuchFieldError。
 */
@Suppress("DEPRECATION")
@SuppressLint("UnspecifiedRegisterReceiverFlag", "WrongConstant")
object ApiCompat {
    private val atLeast33 get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    private val atLeast34 get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    fun getPackageInfo(pm: PackageManager, pkg: String, flags: Int): PackageInfo =
        if (atLeast33) pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
        else pm.getPackageInfo(pkg, flags)

    fun getApplicationInfo(pm: PackageManager, pkg: String, flags: Int): ApplicationInfo =
        if (atLeast33) pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(flags.toLong()))
        else pm.getApplicationInfo(pkg, flags)

    fun getServiceInfo(pm: PackageManager, component: ComponentName, flags: Int): ServiceInfo =
        if (atLeast33) pm.getServiceInfo(component, PackageManager.ComponentInfoFlags.of(flags.toLong()))
        else pm.getServiceInfo(component, flags)

    fun queryIntentActivities(pm: PackageManager, intent: Intent, flags: Int): List<ResolveInfo> =
        if (atLeast33) pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
        else pm.queryIntentActivities(intent, flags)

    fun queryIntentServices(pm: PackageManager, intent: Intent, flags: Int): List<ResolveInfo> =
        if (atLeast33) pm.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
        else pm.queryIntentServices(intent, flags)

    /** RECEIVER_NOT_EXPORTED 是 33 才有的；12 上动态注册默认不对外，直接走旧重载。 */
    fun registerNotExported(context: Context, receiver: BroadcastReceiver, filter: IntentFilter) {
        if (atLeast33) context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else context.registerReceiver(receiver, filter)
    }

    fun registerNotExported(
        context: Context,
        receiver: BroadcastReceiver,
        filter: IntentFilter,
        permission: String?,
        handler: Handler?,
    ) {
        if (atLeast33) context.registerReceiver(receiver, filter, permission, handler, Context.RECEIVER_NOT_EXPORTED)
        else context.registerReceiver(receiver, filter, permission, handler)
    }

    /** specialUse 类型是 34 才有的；12 上不带类型启动前台服务。 */
    fun startForegroundSpecialUse(service: Service, id: Int, notification: Notification) {
        if (atLeast34) service.startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else service.startForeground(id, notification)
    }

    const val EXTRA_IS_SENSITIVE_COMPAT = "android.content.extra.IS_SENSITIVE"
}

@Suppress("DEPRECATION")
@SuppressLint("UnspecifiedRegisterReceiverFlag")
object ApiCompatExtra {
    fun registerExported(
        context: Context,
        receiver: BroadcastReceiver,
        filter: IntentFilter,
        permission: String?,
        handler: Handler?,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, permission, handler, Context.RECEIVER_EXPORTED)
        } else {
            // 12 上动态注册默认可被外部发送，靠 permission 把关。
            context.registerReceiver(receiver, filter, permission, handler)
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : android.os.Parcelable> getParcelable(bundle: android.os.Bundle, key: String, clazz: Class<T>): T? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) bundle.getParcelable(key, clazz)
        else bundle.getParcelable<android.os.Parcelable>(key) as T?

    /**
     * Bundle.getParcelableArrayList(key, Class) 是 API 33（TIRAMISU）才有的类型化重载。
     * 安卓 12（31/32）只有已废弃的单参版本，直接调类型化版会 NoSuchMethodError 崩溃。
     */
    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    fun <T : android.os.Parcelable> getParcelableArrayList(
        bundle: android.os.Bundle,
        key: String,
        clazz: Class<T>,
    ): ArrayList<T>? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) bundle.getParcelableArrayList(key, clazz)
        else bundle.getParcelableArrayList<T>(key)

    /** 安卓 12 没有逐窗口截图（takeScreenshotOfWindow 是 34），截图一律走 root screencap。 */
    val supportsWindowScreenshot: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    val supportsBackInvoked: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
}
