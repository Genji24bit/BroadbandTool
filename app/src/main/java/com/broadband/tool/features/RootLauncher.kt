package com.broadband.tool.features

import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Root 权限启动器 —— 通过 su 命令直接启动和装维 APP 内部功能页面
 */
object RootLauncher {

    private const val PACKAGE = "com.ztesoft.union.gs"

    // 各项功能对应的 Activity（从APK Manifest中提取的明确名称）
    const val ACTIVITY_SPLASH = "$PACKAGE.com.ztesoft.union.activities.AppSplash"
    const val ACTIVITY_ALARM = "$PACKAGE.com.ztesoft.csdp.activities.alarmInfo.AlarmInfoQueryActivity"
    const val ACTIVITY_GATEWAY = "$PACKAGE.com.ztesoft.csdp.activities.gansu.IntelligentGatewayActivity"
    const val ACTIVITY_CHANGE_MODEM = "$PACKAGE.com.ztesoft.csdp.activities.changeModem.OnLineChageModemActivity"

    /**
     * 通过 Root 启动和装维的 Activity
     */
    private fun launchByRoot(activityClass: String): Boolean {
        return try {
            val cmd = "su -c 'am start -n com.ztesoft.union.gs/$activityClass'"
            val process = Runtime.getRuntime().exec(cmd)
            val exitCode = process.waitFor()
            exitCode == 0
        } catch (e: Exception) {
            false
        }
    }

    /**
     * 通过标准 Intent 启动和装维主界面（非 Root 备用方案）
     */
    private fun launchByIntent(context: Context): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(PACKAGE)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }

    /**
     * 启动和装维某个功能页面
     * @param context 上下文
     * @param activityClass 目标 Activity 完整类名
     * @param featureName 功能名称（用于 Toast 提示）
     */
    fun launch(context: Context, activityClass: String, featureName: String) {
        // 先检查是否安装了和装维
        val installed = try {
            context.packageManager.getPackageInfo(PACKAGE, 0)
            true
        } catch (e: Exception) {
            false
        }

        if (!installed) {
            Toast.makeText(context, "未安装和装维APP，请先安装", Toast.LENGTH_LONG).show()
            return
        }

        // 优先用 Root 方式启动指定 Activity
        val rootSuccess = launchByRoot(activityClass)
        if (rootSuccess) return

        // Root 失败，尝试启动主界面
        val intentSuccess = launchByIntent(context)
        if (intentSuccess) {
            Toast.makeText(context, "已打开和装维（无Root权限），请在APP内使用$featureName", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(context, "启动失败，请确认已安装和装维APP", Toast.LENGTH_LONG).show()
        }
    }
}
