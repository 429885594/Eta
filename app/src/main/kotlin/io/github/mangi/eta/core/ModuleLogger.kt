package io.github.mangi.eta.core

import android.util.Log
import io.github.libxposed.api.XposedModule

internal class ModuleLogger private constructor(
    private val module: XposedModule,
    private val scope: String?,
    private val logThrottle: LogThrottle
) : AgentLogger {

    constructor(module: XposedModule) : this(module, null, LogThrottle())

    fun scoped(childScope: String): ModuleLogger {
        require(childScope.isNotBlank()) { "日志作用域不能为空" }
        val combinedScope = scope?.let { "$it/$childScope" } ?: childScope
        return ModuleLogger(module, combinedScope, logThrottle)
    }

    override fun debug(message: () -> String) {
        val text = format(message())
        module.log(Log.DEBUG, ModuleConfig.TAG, text)
        mirror(Log.DEBUG, text, null)
    }

    override fun info(message: String) {
        val text = format(message)
        module.log(Log.INFO, ModuleConfig.TAG, text)
        mirror(Log.INFO, text, null)
    }

    override fun warn(message: String) {
        val text = format(message)
        module.log(Log.WARN, ModuleConfig.TAG, text)
        mirror(Log.WARN, text, null)
    }

    fun warnThrottled(
        key: String,
        windowMs: Long = ModuleConfig.HOT_PATH_LOG_WINDOW_MS,
        message: () -> String
    ) {
        if (logThrottle.shouldLog(scopedThrottleKey("warn", key), windowMs)) {
            warn(message())
        }
    }

    override fun error(message: String, throwable: Throwable?) {
        val text = format(message)
        if (throwable == null) {
            module.log(Log.ERROR, ModuleConfig.TAG, text)
        } else {
            module.log(Log.ERROR, ModuleConfig.TAG, text, throwable)
        }
        mirror(Log.ERROR, text, throwable)
    }

    /**
     * 同时写一份到 logcat（tag=Eta）。部分宿主（如 Vector）的 module.log 不落盘，
     * 有了这份就能直接 `logcat -s Eta` 验证 Hook 安装与触发。
     */
    private fun mirror(priority: Int, text: String, throwable: Throwable?) {
        runCatching {
            val body = if (throwable == null) text else text + "\n" + Log.getStackTraceString(throwable)
            Log.println(priority, ModuleConfig.TAG, body)
        }
    }

    fun errorThrottled(
        key: String,
        throwable: Throwable? = null,
        windowMs: Long = ModuleConfig.HOT_PATH_LOG_WINDOW_MS,
        message: () -> String
    ) {
        if (!logThrottle.shouldLog(scopedThrottleKey("error", key), windowMs)) return
        error(message(), throwable)
    }

    private fun scopedThrottleKey(level: String, key: String): String =
        scope?.let { "$level:$it:$key" } ?: "$level:$key"

    private fun format(message: String): String =
        scope?.let { "[$it] $message" } ?: message
}
