package com.broadband.tool.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * WiFi 信息工具类 - 获取当前WiFi信息、扫描附近网络、信道分析
 */
object WifiInfoUtil {

    data class WifiDetail(
        val ssid: String,
        val bssid: String,
        val signalLevel: Int,       // 信号强度 (dBm)
        val frequency: Int,         // 频率 (MHz)
        val channel: Int,           // 信道号
        val is5GHz: Boolean,        // 是否5G频段
        val capabilities: String    // 加密方式
    )

    data class CurrentWifiInfo(
        val ssid: String = "未连接",
        val bssid: String = "",
        val rssi: Int = 0,
        val frequency: Int = 0,
        val channel: Int = 0,
        val is5GHz: Boolean = false,
        val ipAddress: String = "",
        val linkSpeed: Int = 0,     // Mbps
        val signalPercent: Int = 0  // 信号强度百分比
    )

    /**
     * 获取当前连接的WiFi信息
     */
    fun getCurrentWifiInfo(context: Context): CurrentWifiInfo {
        try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return CurrentWifiInfo()
            val connectivityManager = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return CurrentWifiInfo()

            val network = connectivityManager.activeNetwork ?: return CurrentWifiInfo()
            val caps = connectivityManager.getNetworkCapabilities(network) ?: return CurrentWifiInfo()

            if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                return CurrentWifiInfo()
            }

            val wifiInfo = wifiManager.connectionInfo ?: return CurrentWifiInfo()

            val ssid = wifiInfo.ssid?.removeSurrounding("\"") ?: "未知"
            val rssi = wifiInfo.rssi
            val freq = wifiInfo.frequency
            val ch = frequencyToChannel(freq)
            val is5G = is5GHz(freq)
            val ip = intToIp(wifiInfo.ipAddress)
            val speed = wifiInfo.linkSpeed
            val percent = calculateSignalPercent(rssi)

            return CurrentWifiInfo(
                ssid = ssid,
                bssid = wifiInfo.bssid ?: "",
                rssi = rssi,
                frequency = freq,
                channel = ch,
                is5GHz = is5G,
                ipAddress = ip,
                linkSpeed = speed,
                signalPercent = percent
            )
        } catch (e: Exception) {
            return CurrentWifiInfo()
        }
    }

    /**
     * 扫描附近的WiFi网络（需要位置权限）
     */
    fun getNearbyNetworks(context: Context): List<WifiDetail> {
        try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return emptyList()

            val results = wifiManager.scanResults ?: return emptyList()

            return results.map { result ->
                WifiDetail(
                    ssid = result.SSID ?: "隐藏网络",
                    bssid = result.BSSID ?: "",
                    signalLevel = result.level,
                    frequency = result.frequency,
                    channel = frequencyToChannel(result.frequency),
                    is5GHz = is5GHz(result.frequency),
                    capabilities = result.capabilities ?: ""
                )
            }.filter { it.ssid != "隐藏网络" && it.ssid.isNotBlank() }
                .sortedByDescending { it.signalLevel }
                .take(30) // 最多取30个
        } catch (e: Exception) {
            return emptyList()
        }
    }

    /**
     * 获取各信道上的网络数量（用于干扰分析）
     */
    fun getChannelDistribution(context: Context): Map<Int, List<WifiDetail>> {
        val networks = getNearbyNetworks(context)
        return networks.groupBy { it.channel }.mapValues { it.value.toList() }
            .toSortedMap()
    }

    /**
     * 获取5GHz信道列表
     */
    fun get5GHzChannels(): List<Int> = listOf(36, 40, 44, 48, 52, 56, 60, 64, 100, 104, 108, 112, 116, 120, 124, 128, 132, 136, 140, 149, 153, 157, 161, 165)

    /**
     * 获取2.4GHz信道列表
     */
    fun get24GHzChannels(): List<Int> = (1..13).toList()

    /**
     * 获取2.4GHz推荐信道（1、6、11互不干扰）
     */
    fun getRecommended24Channels(): List<Int> = listOf(1, 6, 11)

    /**
     * 计算信道干扰等级
     */
    fun getChannelCongestionLevel(channel: Int, distribution: Map<Int, List<WifiDetail>>): Int {
        // 2.4GHz信道有重叠干扰
        val overlapChannels = if (channel <= 13) {
            // 2.4GHz: 相邻信道有重叠
            (maxOf(1, channel - 2)..minOf(13, channel + 2)).toList()
        } else {
            // 5GHz: 基本无重叠
            listOf(channel)
        }

        var count = 0
        for (ch in overlapChannels) {
            count += distribution[ch]?.size ?: 0
        }
        return count
    }

    /**
     * 获取信号强度等级
     */
    fun getSignalLevelText(rssi: Int): String {
        return when {
            rssi >= -50 -> "非常好"
            rssi >= -67 -> "良好"
            rssi >= -70 -> "一般"
            rssi >= -80 -> "较弱"
            else -> "很差"
        }
    }

    /**
     * 获取信号强度颜色资源
     */
    fun getSignalLevelColor(rssi: Int): Int {
        return when {
            rssi >= -50 -> 0xFF4CAF50.toInt()  // 绿
            rssi >= -67 -> 0xFF8BC34A.toInt()  // 浅绿
            rssi >= -70 -> 0xFFFFC107.toInt()  // 黄
            rssi >= -80 -> 0xFFFF9800.toInt()  // 橙
            else -> 0xFFF44336.toInt()         // 红
        }
    }

    // ========== 内部辅助方法 ==========

    private fun frequencyToChannel(freq: Int): Int {
        return when {
            freq in 2412..2472 -> (freq - 2407) / 5
            freq == 2484 -> 14
            freq in 5170..5825 -> (freq - 5000) / 5
            else -> 0
        }
    }

    private fun is5GHz(freq: Int): Boolean {
        return freq >= 5000
    }

    private fun calculateSignalPercent(rssi: Int): Int {
        // RSSI 范围通常 -100 ~ -50
        val level = if (rssi < -100) -100 else if (rssi > -50) -50 else rssi
        return ((level + 100) * 100 / 50).coerceIn(0, 100)
    }

    private fun intToIp(ipInt: Int): String {
        return try {
            "${(ipInt ushr 0) and 0xFF}.${(ipInt ushr 8) and 0xFF}.${(ipInt ushr 16) and 0xFF}.${(ipInt ushr 24) and 0xFF}"
        } catch (e: Exception) {
            "未知"
        }
    }
}
