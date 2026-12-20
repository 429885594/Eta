package io.github.mangi.eta.agent.inspect

import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

internal object AppInspectPolicy {
    val STANDARD_ACTIONS: Set<String> = setOf("view_tree", "extract_list")
    val ADVANCED_ACTIONS: Set<String> = setOf("inspect_object", "find_instances")
    val ALL_ACTIONS: Set<String> = STANDARD_ACTIONS + ADVANCED_ACTIONS

    // 本 fork（android12-root）按用户决定移除了 eta-flat 内置的金融/密码管理器包名黑名单；
    // 仅保留用户自定义黑名单。密码字段脱敏、敏感鉴权字段过滤与 FLAG_SECURE 默认拦截保持不变。

    private val PASSWORD_FIELD_KEYS = setOf(
        "password",
        "passwd",
        "pwd",
        "pin_code",
        "pincode",
        "passcode",
        "passphrase",
    )

    private val SENSITIVE_FIELD_FRAGMENTS = listOf(
        "password",
        "passwd",
        "pwd",
        "token",
        "access_token",
        "refresh_token",
        "cookie",
        "secret",
        "authorization",
        "auth_header",
        "session_id",
        "sessionid",
        "private_key",
        "credential",
        "access_key",
        "secret_key",
        "api_key",
        "apikey",
        "id_card",
        "bank_card",
        "cvv",
        "pin_code",
    )

    sealed interface Decision {
        data object Allow : Decision
        data class Reject(val code: String, val message: String) : Decision
    }

    fun isPackageBlocked(packageName: String?, config: AppInspectConfig): Boolean {
        val normalized = packageName?.trim().orEmpty()
        if (normalized.isEmpty()) return false
        return normalized in config.customBlockedPackages
    }

    fun evaluateAction(
        config: AppInspectConfig,
        rootAvailable: Boolean,
        action: String,
        targetPackage: String?,
    ): Decision {
        if (!config.enabled) {
            return Decision.Reject(
                code = "APP_INSPECT_DISABLED",
                message = "应用运行时透视未开启，请先在设置页启用该功能",
            )
        }
        if (!rootAvailable) {
            return Decision.Reject(
                code = "ROOT_REQUIRED",
                message = "应用运行时透视需要 Root 权限（process_vm_readv / 只读内存访问）",
            )
        }
        if (action !in ALL_ACTIONS) {
            return Decision.Reject(
                code = "INVALID_ARGUMENT",
                message = "不支持的透视动作：$action",
            )
        }
        if (action in ADVANCED_ACTIONS && config.effectiveTier != AppInspectTier.ADVANCED) {
            return Decision.Reject(
                code = "ADVANCED_TIER_REQUIRED",
                message = "动作 $action 属于高级透视档；需在设置页确认风险并切换至高级档后方可使用",
            )
        }
        if (isPackageBlocked(targetPackage, config)) {
            return Decision.Reject(
                code = "SENSITIVE_PACKAGE_BLOCKED",
                message = "目标应用（$targetPackage）在用户自定义黑名单中，已拒绝透视",
            )
        }
        return Decision.Allow
    }

    fun redactJson(root: JSONObject, redactSensitiveFields: Boolean): JSONObject {
        val copy = JSONObject(root.toString())
        redactObjectInPlace(copy, redactSensitiveFields)
        return copy
    }

    private fun redactObjectInPlace(obj: JSONObject, redactSensitiveFields: Boolean) {
        val keys = obj.keys().asSequence().toList()
        for (key in keys) {
            val lower = key.lowercase(Locale.ROOT)
            val value = obj.opt(key)
            if (isAlwaysPasswordKey(lower)) {
                if (value != null && value != JSONObject.NULL) {
                    obj.put(key, "[REDACTED_PASSWORD]")
                }
                continue
            }
            if (redactSensitiveFields && isSensitiveKey(lower)) {
                if (value != null && value != JSONObject.NULL) {
                    obj.put(key, "[REDACTED]")
                }
                continue
            }
            when (value) {
                is JSONObject -> redactObjectInPlace(value, redactSensitiveFields)
                is JSONArray -> redactArrayInPlace(value, redactSensitiveFields)
            }
        }
    }

    private fun redactArrayInPlace(arr: JSONArray, redactSensitiveFields: Boolean) {
        for (i in 0 until arr.length()) {
            when (val elem = arr.opt(i)) {
                is JSONObject -> redactObjectInPlace(elem, redactSensitiveFields)
                is JSONArray -> redactArrayInPlace(elem, redactSensitiveFields)
            }
        }
    }

    private fun isAlwaysPasswordKey(lowerKey: String): Boolean =
        lowerKey in PASSWORD_FIELD_KEYS || lowerKey.endsWith("_password")

    private fun isSensitiveKey(lowerKey: String): Boolean {
        if (lowerKey in setOf("url", "image_url", "cover", "cover_url", "avatar", "pic", "pic_url")) {
            return false
        }
        return SENSITIVE_FIELD_FRAGMENTS.any { lowerKey.contains(it) }
    }
}
