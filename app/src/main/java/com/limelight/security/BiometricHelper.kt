package com.limelight.security

import android.content.Context
import androidx.biometric.BiometricManager

object BiometricHelper {
    const val AUTHENTICATORS: Int =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK

    /** 设备是否支持并已录入可用的生物识别。 */
    fun canAuthenticate(context: Context): Boolean {
        return try {
            BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) ==
                BiometricManager.BIOMETRIC_SUCCESS
        } catch (t: Throwable) {
            false
        }
    }
}
