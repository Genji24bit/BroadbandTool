package com.broadband.tool.utils

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.core.content.getSystemService

/**
 * WiFi连接工具类
 * 支持 Android 5~14 各版本的WiFi连接
 *
 * 策略:
 * - API 33+ (Android 13+): WifiNetworkSuggestion + 打开WiFi设置页面
 * - API 29-32 (Android 10-12): WifiNetworkSpecifier (自动连接)
 * - API < 29: WifiManager 传统方式
 */
object WifiConnector {

    private const val TAG = "WifiConnector"

    fun connectToWifi(
        context: Context,
        ssid: String,
        password: String,
        callback: WifiConnectionCallback
    ) {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                connectWithSuggestion(context, ssid, password, callback)
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                connectWithSpecifier(context, ssid, password, callback)
            }
            else -> {
                connectLegacy(context, ssid, password, callback)
            }
        }
    }

    /**
     * 打开系统WiFi设置页面（通用保底方案）
     */
    fun openWifiSettings(context: Context) {
        try {
            context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (e: Exception) {
            Log.e(TAG, "无法打开WiFi设置", e)
        }
    }

    // ==================== Android 13+ (API 33+) ====================
    private fun connectWithSuggestion(
        context: Context,
        ssid: String,
        password: String,
        callback: WifiConnectionCallback
    ) {
        try {
            val wifiManager = context.getSystemService<WifiManager>()
            if (wifiManager == null) {
                callback.onError("无法获取WiFi服务"); return
            }

            // 添加网络建议
            val suggestion = WifiNetworkSuggestion.Builder()
                .setSsid(ssid)
                .setWpa2Passphrase(password)
                .setIsAppInteractionRequired(true) // 提示用户交互
                .build()

            val suggestionsList = listOf(suggestion)
            val status = wifiManager.addNetworkSuggestions(suggestionsList)

            if (status != WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS) {
                // 建议失败，提示打开WiFi设置手动连接
                callback.onNeedUserAction(ssid)
                return
            }

            // 等待连接结果（建议方式需要用户从通知栏确认）
            callback.onNeedUserAction(ssid)

        } catch (e: Exception) {
            Log.e(TAG, "Suggestion error", e)
            callback.onError("连接失败: ${e.localizedMessage ?: "未知错误"}")
        }
    }

    // ==================== Android 10-12 (API 29-32) ====================
    private fun connectWithSpecifier(
        context: Context,
        ssid: String,
        password: String,
        callback: WifiConnectionCallback
    ) {
        try {
            val connectivityManager = context.getSystemService<ConnectivityManager>()
            if (connectivityManager == null) {
                callback.onError("无法获取网络服务"); return
            }

            val specifier = WifiNetworkSpecifier.Builder()
                .setSsid(ssid)
                .setWpa2Passphrase(password)
                .build()

            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .setNetworkSpecifier(specifier)
                .build()

            val networkCallback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    super.onAvailable(network)
                    Log.d(TAG, "WiFi connected: $ssid")
                    // 绑定进程到该网络以确保流量走此WiFi
                    connectivityManager.bindProcessToNetwork(network)
                    callback.onConnected(ssid)
                }

                override fun onUnavailable() {
                    super.onUnavailable()
                    Log.e(TAG, "WiFi unavailable: $ssid")
                    callback.onError("WiFi连接失败，请检查密码或稍后重试")
                }

                override fun onLost(network: Network) {
                    super.onLost(network)
                    Log.d(TAG, "WiFi lost: $ssid")
                    callback.onDisconnected()
                }
            }

            connectivityManager.requestNetwork(request, networkCallback, 30_000)

            // 30秒超时自动取消（比requestNetwork的超时稍长）
            Handler(Looper.getMainLooper()).postDelayed({
                try { connectivityManager.unregisterNetworkCallback(networkCallback) } catch (_: Exception) {}
            }, 35_000)

        } catch (e: Exception) {
            Log.e(TAG, "Specifier error", e)
            callback.onError("连接失败: ${e.localizedMessage ?: "未知错误"}")
        }
    }

    // ==================== Android 9及以下 ====================
    private fun connectLegacy(
        context: Context,
        ssid: String,
        password: String,
        callback: WifiConnectionCallback
    ) {
        try {
            val wifiManager = context.getSystemService<WifiManager>()
            if (wifiManager == null) {
                callback.onError("无法获取WiFi服务"); return
            }

            if (!wifiManager.isWifiEnabled) {
                wifiManager.isWifiEnabled = true
            }

            // 移除旧配置防冲突
            removeExistingConfig(wifiManager, ssid)

            val config = WifiConfiguration().apply {
                SSID = "\"$ssid\""
                preSharedKey = "\"$password\""
                allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK)
                allowedProtocols.set(WifiConfiguration.Protocol.RSN)
                allowedProtocols.set(WifiConfiguration.Protocol.WPA)
                allowedAuthAlgorithms.set(WifiConfiguration.AuthAlgorithm.OPEN)
                allowedPairwiseCiphers.set(WifiConfiguration.PairwiseCipher.CCMP)
                allowedPairwiseCiphers.set(WifiConfiguration.PairwiseCipher.TKIP)
                allowedGroupCiphers.set(WifiConfiguration.GroupCipher.CCMP)
                allowedGroupCiphers.set(WifiConfiguration.GroupCipher.TKIP)
                status = WifiConfiguration.Status.ENABLED
            }

            val netId = wifiManager.addNetwork(config)
            if (netId == -1) {
                callback.onError("添加网络失败，可能密码格式不正确"); return
            }

            wifiManager.saveConfiguration()

            if (wifiManager.enableNetwork(netId, true)) {
                // 等待几秒确认连接成功
                Handler(Looper.getMainLooper()).postDelayed({
                    val info = wifiManager.connectionInfo
                    val currentSsid = info?.ssid?.removeSurrounding("\"") ?: ""
                    if (currentSsid == ssid) {
                        callback.onConnected(ssid)
                    } else {
                        callback.onError("连接超时，请检查密码")
                    }
                }, 3000)
            } else {
                callback.onError("连接网络失败")
            }

        } catch (e: Exception) {
            Log.e(TAG, "Legacy error", e)
            callback.onError("连接失败: ${e.localizedMessage ?: "未知错误"}")
        }
    }

    /**
     * 移除已保存的同名WiFi配置（避免冲突）
     */
    private fun removeExistingConfig(wifiManager: WifiManager, ssid: String) {
        try {
            val configuredNetworks = wifiManager.configuredNetworks ?: return
            for (config in configuredNetworks) {
                val savedSsid = config.SSID?.removeSurrounding("\"") ?: ""
                if (savedSsid == ssid) {
                    wifiManager.removeNetwork(config.networkId)
                    wifiManager.saveConfiguration()
                    Log.d(TAG, "已移除旧配置: $ssid")
                    break
                }
            }
        } catch (_: Exception) {}
    }

    // ==================== 回调接口 ====================

    interface WifiConnectionCallback {
        /** WiFi连接成功 */
        fun onConnected(ssid: String)

        /** 连接失败 */
        fun onError(message: String)

        /** WiFi断开 */
        fun onDisconnected() {}

        /**
         * Android 12+ 需要用户从系统通知中确认连接
         * 提示用户查看通知或打开WiFi设置
         */
        fun onNeedUserAction(ssid: String) {}
    }
}
