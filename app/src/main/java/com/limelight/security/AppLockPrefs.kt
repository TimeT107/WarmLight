package com.limelight.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * 应用锁的本地存储。
 *
 * PIN 不以明文保存：每次设置 PIN 时生成 16 字节随机 salt，
 * 存储 salt 与 SHA-256(salt + PIN) 的 Base64 结果。
 */
object AppLockPrefs {
    private const val PREFS_NAME = "app_lock_prefs"

    private const val KEY_ENABLED = "enabled"
    private const val KEY_BIOMETRIC = "biometric"
    private const val KEY_SALT = "pin_salt"
    private const val KEY_HASH = "pin_hash"
    private const val KEY_LOCKED = "locked"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isPinFormatValid(pin: String): Boolean =
        pin.length == 6 && pin.all { it in '0'..'9' }

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, false)

    fun isBiometricEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BIOMETRIC, false)

    fun hasPin(context: Context): Boolean =
        prefs(context).getString(KEY_HASH, null) != null &&
            prefs(context).getString(KEY_SALT, null) != null

    fun setEnabled(context: Context, enabled: Boolean) {
        if (enabled) {
            // 必须先设置 PIN，避免出现无法解锁的锁屏
            if (!hasPin(context)) {
                return
            }
            prefs(context).edit().putBoolean(KEY_ENABLED, true).apply()
        } else {
            // 关闭应用锁时清除 PIN、生物识别开关与锁定状态
            prefs(context).edit().clear().apply()
        }
    }

    fun setBiometricEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BIOMETRIC, enabled).apply()
    }

    /** 保存 6 位 PIN，成功返回 true。 */
    fun setPin(context: Context, pin: String): Boolean {
        if (!isPinFormatValid(pin)) {
            return false
        }
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val hash = hashPin(salt, pin)
        prefs(context).edit()
            .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
        return true
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        if (!isPinFormatValid(pin)) {
            return false
        }
        val p = prefs(context)
        val salt = p.getString(KEY_SALT, null) ?: return false
        val hash = p.getString(KEY_HASH, null) ?: return false
        val expected = runCatching { Base64.decode(hash, Base64.NO_WRAP) }.getOrNull() ?: return false
        val saltBytes = runCatching { Base64.decode(salt, Base64.NO_WRAP) }.getOrNull() ?: return false
        return MessageDigest.isEqual(expected, hashPin(saltBytes, pin))
    }

    fun isLocked(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LOCKED, false)

    fun setLocked(context: Context, locked: Boolean) {
        prefs(context).edit().putBoolean(KEY_LOCKED, locked).apply()
    }

    private fun hashPin(salt: ByteArray, pin: String): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        digest.update(pin.toByteArray(Charsets.UTF_8))
        return digest.digest()
    }
}
