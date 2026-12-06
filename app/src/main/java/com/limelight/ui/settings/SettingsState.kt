package com.limelight.ui.settings

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.preference.PreferenceManager
import android.view.Display
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.limelight.preferences.PreferenceConfiguration

object SettingsKeys {
    const val RESOLUTION = "list_resolution"
    const val FPS = "list_fps"
    const val BITRATE = "seekbar_bitrate_kbps"
    const val FRAME_PACING = "frame_pacing"
    const val UNLOCK_FPS = "checkbox_unlock_fps"
    const val HDR = "checkbox_enable_hdr"
    const val VIDEO_FORMAT = "video_format"
    const val FULL_RANGE = "checkbox_full_range"
    const val STRETCH = "checkbox_stretch_video"
    const val REDUCE_REFRESH_RATE = "checkbox_reduce_refresh_rate"
    const val PERF_OVERLAY = "checkbox_enable_perf_overlay"
    const val LATENCY_TOAST = "checkbox_enable_post_stream_toast"
    const val DISABLE_WARNINGS = "checkbox_disable_warnings"

    const val AUDIO_CONFIG = "list_audio_config"
    const val HOST_AUDIO = "checkbox_host_audio"
    const val AUDIO_FX = "checkbox_enable_audiofx"

    const val DEADZONE = "seekbar_deadzone"
    const val MULTI_CONTROLLER = "checkbox_multi_controller"
    const val USB_DRIVER = "checkbox_usb_driver"
    const val BIND_ALL_USB = "checkbox_usb_bind_all"
    const val MOUSE_EMULATION = "checkbox_mouse_emulation"
    const val ANALOG_SCROLLING = "analog_scrolling"
    const val MOUSE_NAV_BUTTONS = "checkbox_mouse_nav_buttons"
    const val VIBRATE_FALLBACK = "checkbox_vibrate_fallback"
    const val VIBRATE_STRENGTH = "seekbar_vibrate_fallback_strength"
    const val FLIP_FACE_BUTTONS = "checkbox_flip_face_buttons"
    const val TOUCHPAD_AS_MOUSE = "checkbox_gamepad_touchpad_as_mouse"
    const val MOTION_SENSORS = "checkbox_gamepad_motion_sensors"
    const val MOTION_FALLBACK = "checkbox_gamepad_motion_fallback"

    const val TOUCHSCREEN_TRACKPAD = "checkbox_touchscreen_trackpad"
    const val ABSOLUTE_MOUSE = "checkbox_absolute_mouse_mode"
    const val ONSCREEN_CONTROLLER = "checkbox_show_onscreen_controls"
    const val ONLY_L3R3 = "checkbox_only_show_L3R3"
    const val SHOW_GUIDE = "checkbox_show_guide_button"
    const val VIBRATE_OSC = "checkbox_vibrate_osc"
    const val OSC_OPACITY = "seekbar_osc_opacity"

    const val ENABLE_PIP = "checkbox_enable_pip"
    const val SMALL_ICONS = "checkbox_small_icon_mode"
    const val LANGUAGE = "list_languages"

    const val DEFAULT_RESOLUTION = "1280x720"
    const val DEFAULT_FPS = "60"
    const val DEFAULT_VIDEO_FORMAT = "auto"
    const val DEFAULT_FRAME_PACING = "latency"
    const val DEFAULT_AUDIO_CONFIG = "2"
    const val DEFAULT_ANALOG_SCROLLING = "right"
}

data class SettingOption(val label: String, val value: String)

class SettingsState(val context: Context) {
    private val prefs: SharedPreferences =
        PreferenceManager.getDefaultSharedPreferences(context)

    var version by mutableIntStateOf(0)
        private set

    fun bool(key: String, def: Boolean): Boolean {
        version
        return prefs.getBoolean(key, def)
    }

    fun int(key: String, def: Int): Int {
        version
        return prefs.getInt(key, def)
    }

    fun string(key: String, def: String): String {
        version
        return prefs.getString(key, def) ?: def
    }

    fun setBool(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
        version++
    }

    fun setInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
        version++
    }

    fun setString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
        version++
    }

    val resolutionOptions: List<SettingOption> by lazy {
        val options = mutableListOf(
            SettingOption("640 × 360 (360p)", PreferenceConfiguration.RES_360P),
            SettingOption("854 × 480 (480p)", PreferenceConfiguration.RES_480P),
            SettingOption("1280 × 720 (720p)", PreferenceConfiguration.RES_720P),
            SettingOption("1920 × 1080 (1080p)", PreferenceConfiguration.RES_1080P),
            SettingOption("2560 × 1440 (1440p)", PreferenceConfiguration.RES_1440P),
            SettingOption("3840 × 2160 (4K)", PreferenceConfiguration.RES_4K),
        )
        val native = nativeResolution()
        if (native != null) {
            options.add(SettingOption("原生 (${native.first} × ${native.second})", "${native.first}x${native.second}"))
        }
        options
    }

    val fpsOptions: List<SettingOption> by lazy {
        val options = mutableListOf(
            SettingOption("30 FPS", "30"),
            SettingOption("60 FPS", "60"),
            SettingOption("90 FPS", "90"),
            SettingOption("120 FPS", "120"),
            SettingOption("144 FPS", "144"),
        )
        val native = nativeFps()
        if (native != null && options.none { it.value == native.toString() }) {
            options.add(SettingOption("原生 ($native FPS)", native.toString()))
        }
        options
    }

    val videoFormatOptions = listOf(
        SettingOption("自动", "auto"),
        SettingOption("优先 AV1", "forceav1"),
        SettingOption("强制 HEVC (H.265)", "forceh265"),
        SettingOption("强制 H.264", "neverh265"),
    )

    val framePacingOptions = listOf(
        SettingOption("最低延迟", "latency"),
        SettingOption("均衡", "balanced"),
        SettingOption("锁定帧率", "cap-fps"),
        SettingOption("最大平滑度", "smoothness"),
    )

    val audioConfigOptions = listOf(
        SettingOption("立体声", "2"),
        SettingOption("5.1 环绕声", "51"),
        SettingOption("7.1 环绕声", "71"),
    )

    val analogScrollingOptions = listOf(
        SettingOption("关闭", "none"),
        SettingOption("右摇杆", "right"),
        SettingOption("左摇杆", "left"),
    )

    fun isHdrAvailable(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return false
        }
        if (PreferenceConfiguration.isShieldAtvFirmwareWithBrokenHdr()) {
            return false
        }
        return try {
            val display = context.getSystemService(Context.DISPLAY_SERVICE) as Display
            val caps = display.hdrCapabilities
            caps != null && caps.supportedHdrTypes.contains(Display.HdrCapabilities.HDR_TYPE_HDR10)
        } catch (e: Exception) {
            false
        }
    }

    fun setResolution(value: String) {
        val oldRes = prefs.getString(SettingsKeys.RESOLUTION, SettingsKeys.DEFAULT_RESOLUTION)
            ?: SettingsKeys.DEFAULT_RESOLUTION
        val fps = prefs.getString(SettingsKeys.FPS, SettingsKeys.DEFAULT_FPS)
            ?: SettingsKeys.DEFAULT_FPS
        val oldDefault = PreferenceConfiguration.getDefaultBitrate(oldRes, fps)
        val newDefault = PreferenceConfiguration.getDefaultBitrate(
            value,
            fps,
        )
        val current = prefs.getInt(SettingsKeys.BITRATE, 0)
        val editor = prefs.edit().putString(SettingsKeys.RESOLUTION, value)
        if (current == 0 || current == oldDefault) {
            editor.putInt(SettingsKeys.BITRATE, newDefault)
        }
        editor.apply()
        version++
    }

    fun setFps(value: String) {
        val res = prefs.getString(SettingsKeys.RESOLUTION, SettingsKeys.DEFAULT_RESOLUTION)
            ?: SettingsKeys.DEFAULT_RESOLUTION
        val oldFps = prefs.getString(SettingsKeys.FPS, SettingsKeys.DEFAULT_FPS)
            ?: SettingsKeys.DEFAULT_FPS
        val oldDefault = PreferenceConfiguration.getDefaultBitrate(res, oldFps)
        val newDefault = PreferenceConfiguration.getDefaultBitrate(res, value)
        val current = prefs.getInt(SettingsKeys.BITRATE, 0)
        val editor = prefs.edit().putString(SettingsKeys.FPS, value)
        if (current == 0 || current == oldDefault) {
            editor.putInt(SettingsKeys.BITRATE, newDefault)
        }
        editor.apply()
        version++
    }

    fun defaultBitrateKbps(): Int {
        val res = prefs.getString(SettingsKeys.RESOLUTION, SettingsKeys.DEFAULT_RESOLUTION)
            ?: SettingsKeys.DEFAULT_RESOLUTION
        val fps = prefs.getString(SettingsKeys.FPS, SettingsKeys.DEFAULT_FPS)
            ?: SettingsKeys.DEFAULT_FPS
        return PreferenceConfiguration.getDefaultBitrate(res, fps)
    }

    fun bitrateKbps(): Int {
        version
        val stored = prefs.getInt(SettingsKeys.BITRATE, 0)
        return if (stored == 0) defaultBitrateKbps() else stored
    }

    fun resetStreamingSettings() {
        PreferenceConfiguration.resetStreamingSettings(context)
        version++
    }

    private fun nativeResolution(): Pair<Int, Int>? {
        return try {
            val size = PreferenceConfiguration.getNativeResolution(context)
            size[0] to size[1]
        } catch (e: Exception) {
            null
        }
    }

    private fun nativeFps(): Int? {
        return try {
            val display = context.getSystemService(Context.DISPLAY_SERVICE) as Display
            val rate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                display.mode.refreshRate
            } else {
                @Suppress("DEPRECATION")
                display.refreshRate
            }
            Math.round(rate)
        } catch (e: Exception) {
            null
        }
    }
}
