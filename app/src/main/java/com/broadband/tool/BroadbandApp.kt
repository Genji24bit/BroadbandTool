package com.broadband.tool

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import com.broadband.tool.data.MemoDatabase

class BroadbandApp : Application() {

    val database: MemoDatabase by lazy {
        MemoDatabase.getInstance(this)
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        // 应用保存的主题设置
        applySavedTheme()

        // 全局未捕获异常处理 - 防止任何未捕获的崩溃
        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            try {
                val stackTrace = throwable.stackTraceToString()
                android.util.Log.e("BroadbandApp", "未捕获异常: $stackTrace")

                // 检测崩溃循环：连续崩溃3次以上则清除扫描历史数据库
                try {
                    val prefs = getSharedPreferences("crash_prefs", Context.MODE_PRIVATE)
                    val lastTime = prefs.getLong("last_crash_time", 0)
                    val count = prefs.getInt("crash_count", 0)
                    val now = System.currentTimeMillis()
                    val newCount = if (now - lastTime < 5000) count + 1 else 1
                    prefs.edit()
                        .putLong("last_crash_time", now)
                        .putInt("crash_count", newCount)
                        .apply()

                    if (newCount >= 3) {
                        // 清除崩溃计数并清理数据库（可能是损坏的数据导致循环崩溃）
                        prefs.edit().putInt("crash_count", 0).apply()
                        // 删除数据库文件，让Room重建
                        val dbFile = getDatabasePath("broadband_memo_db")
                        if (dbFile?.exists() == true) {
                            dbFile.delete()
                            android.util.Log.w("BroadbandApp", "检测到崩溃循环，已删除数据库")
                        }
                    }
                } catch (_: Throwable) {}

                // 显示友好的错误提示
                Toast.makeText(
                    this@BroadbandApp,
                    "发生异常，应用将重启",
                    Toast.LENGTH_LONG
                ).show()
            } catch (_: Throwable) {}

            // 重启主Activity尝试恢复
            try {
                val intent = packageManager.getLaunchIntentForPackage(packageName)
                intent?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                Thread.sleep(500) // 等待Toast显示
                startActivity(intent)
            } catch (_: Throwable) {}

            // 杀死当前进程
            Process.killProcess(Process.myPid())
            System.exit(1)
        }
    }

    companion object {
        lateinit var instance: BroadbandApp
            private set

        fun applySavedTheme() {
            try {
                val prefs = instance.getSharedPreferences("settings", Context.MODE_PRIVATE)
                val mode = prefs.getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
                AppCompatDelegate.setDefaultNightMode(mode)
            } catch (_: Exception) {}
        }
    }
}
