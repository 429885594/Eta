package io.github.mangi.eta.data.repository

import android.app.LocaleConfig
import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/** 应用内语言依赖 LocaleManager/LocaleConfig（API 33）；安卓 12 上跟随系统语言，选择不可用。 */
class LanguageSettingsRepository(context: Context) {
    private val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    private val localeManager: LocaleManager? =
        if (supported) context.applicationContext.getSystemService(LocaleManager::class.java) else null

    val supportedLocales: List<Locale> =
        if (supported) {
            LocaleConfig(context.applicationContext).supportedLocales
                ?.let { locales -> List(locales.size()) { locales[it] } }
                .orEmpty()
        } else {
            emptyList()
        }

    fun selectedLocale(): Locale? = localeManager?.applicationLocales
        ?.takeIf { !it.isEmpty }
        ?.get(0)

    fun selectLocale(locale: Locale?) {
        val manager = localeManager ?: return
        require(locale == null || locale in supportedLocales)
        val locales = if (locale == null) LocaleList.getEmptyLocaleList() else LocaleList(locale)
        // 系统统一保存应用语言并分发配置变更，避免与系统设置形成两份偏好。
        if (manager.applicationLocales != locales) {
            manager.applicationLocales = locales
        }
    }
}
