package com.limelight.security

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import java.lang.ref.WeakReference

/**
 * 应用锁控制器。
 *
 * 通过 [Application.ActivityLifecycleCallbacks] 统计处于 started 状态的 Activity 数量：
 * 当数量从 1 变为 0 时说明 App 整体进入后台，此时置为锁定；
 * 之后再有任何 Activity 回到前台（onResume）就弹出 [LockActivity]。
 *
 * 进程启动时由 [AppLockProvider] 调用 [init]，不依赖修改 Application。
 */
object AppLockController {
    private const val LOCK_DELAY_MS = 300L

    @Volatile
    private var initialized = false

    @Volatile
    private var locked = false

    @Volatile
    private var showingLock = false

    @Volatile
    private var pipActive = false

    @Volatile
    private var pipActivityRef: WeakReference<Activity>? = null

    private var startedCount = 0

    private var applicationRef: Application? = null

    private var lastStoppedActivity: WeakReference<Activity>? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    // 延迟锁定，避免 Activity 重建或任务切换瞬间的 started 数量为 0 造成误锁
    private val pendingLock = Runnable { performLock() }

    @JvmStatic
    fun init(application: Application) {
        if (initialized) {
            return
        }
        initialized = true
        applicationRef = application

        // 进程被回收后重新启动时，沿用上次的锁定状态，避免通过杀进程绕过。
        locked = AppLockPrefs.isLocked(application) && AppLockPrefs.isEnabled(application)

        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                if (activity is LockActivity) {
                    showingLock = true
                }
            }

            override fun onActivityStarted(activity: Activity) {
                startedCount++
                mainHandler.removeCallbacks(pendingLock)
            }

            override fun onActivityResumed(activity: Activity) {
                if (activity is LockActivity) {
                    return
                }

                // 画中画小窗可见时不弹锁屏
                if (isActivityInPip(activity)) {
                    if (locked) {
                        unlock(activity)
                    }
                    return
                }

                if (!AppLockPrefs.isEnabled(activity)) {
                    if (locked) {
                        unlock(activity)
                    }
                    return
                }

                if (locked) {
                    showLock(activity)
                }
            }

            override fun onActivityPaused(activity: Activity) {
            }

            override fun onActivityStopped(activity: Activity) {
                if (startedCount > 0) {
                    startedCount--
                }
                if (startedCount == 0 && activity !is LockActivity) {
                    lastStoppedActivity = WeakReference(activity)
                    mainHandler.removeCallbacks(pendingLock)
                    mainHandler.postDelayed(pendingLock, LOCK_DELAY_MS)
                }
            }

            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {
            }

            override fun onActivityDestroyed(activity: Activity) {
                if (activity is LockActivity) {
                    showingLock = false
                }
            }
        })
    }

    /** 由 Game 的画中画回调通知。 */
    @JvmStatic
    fun setPipActive(activity: Activity, active: Boolean) {
        pipActivityRef = if (active) WeakReference(activity) else null
        pipActive = active
    }

    /** 不带 Activity 引用时的兼容入口。 */
    @JvmStatic
    fun setPipActive(active: Boolean) {
        if (!active) {
            pipActivityRef = null
        }
        pipActive = active
    }

    @JvmStatic
    fun isLocked(): Boolean = locked

    @JvmStatic
    fun unlock(context: Context) {
        locked = false
        AppLockPrefs.setLocked(context, false)
    }

    /** LockActivity 解锁成功后调用。 */
    @JvmStatic
    fun unlockByLockScreen(context: Context) {
        unlock(context)
    }

    private fun performLock() {
        if (startedCount != 0) {
            return
        }
        val application = applicationRef ?: return
        if (!AppLockPrefs.isEnabled(application)) {
            return
        }
        val activity = lastStoppedActivity?.get()
        if (activity != null && isActivityInPip(activity)) {
            return
        }
        if (isPipActive()) {
            return
        }
        if (!locked) {
            locked = true
            AppLockPrefs.setLocked(application, true)
        }
    }

    private fun showLock(activity: Activity) {
        if (showingLock || activity.isFinishing) {
            return
        }
        showingLock = true
        val intent = Intent(activity, LockActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        try {
            activity.startActivity(intent)
        } catch (t: Throwable) {
            showingLock = false
        }
    }

    private fun isPipActive(): Boolean {
        val ref = pipActivityRef
        if (ref != null) {
            val activity = ref.get()
            if (activity == null || activity.isDestroyed) {
                // 画中画 Activity 已销毁，清理状态，避免一直不锁定
                pipActivityRef = null
                pipActive = false
                return false
            }
            return isActivityInPip(activity)
        }
        return pipActive
    }

    private fun isActivityInPip(activity: Activity): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return false
        }
        return runCatching { activity.isInPictureInPictureMode }.getOrDefault(false)
    }
}
