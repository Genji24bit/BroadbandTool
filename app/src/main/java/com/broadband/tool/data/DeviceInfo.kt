package com.broadband.tool.data

import android.net.Uri
import java.io.Serializable

/**
 * 解析光猫零配置二维码得到的光猫信息
 */
data class DeviceInfo(
    val ssid: String = "",
    val wifiPassword: String = "",
    val username: String = "",
    val userPassword: String = "",
    val model: String = "",
    val sn: String = "",
    val ip: String = "",
    val vendor: String = "",
    val productName: String = "",
    val date: String = "",
    val lanAbility: String = "",
    val mac: String = "",
    val cmei: String = "",
    val rawData: String = ""
) : Serializable {

    companion object {
        /**
         * 从二维码原始字符串解析设备信息
         * 格式: ssid1=xxx&wifipwd=xxx&username=xxx&userpwd=xxx&model=xxx&sn=xxx&ip=xxx&vendor=xxx&productname=xxx
         */
        fun fromQrCode(rawData: String): DeviceInfo {
            val params = mutableMapOf<String, String>()

            // 手动解析参数，避免Uri解析转义问题
            try {
                val pairs = rawData.split("&")
                for (pair in pairs) {
                    val eqIndex = pair.indexOf("=")
                    if (eqIndex > 0 && eqIndex < pair.length - 1) {
                        val key = pair.substring(0, eqIndex).lowercase().trim()
                        val value = pair.substring(eqIndex + 1).trim()
                        params[key] = value
                    }
                }
            } catch (e: Exception) {
                // 用Uri方式作为后备
                try {
                    val uri = Uri.parse("http://localhost/?$rawData")
                    for (key in uri.queryParameterNames) {
                        params[key.lowercase()] = uri.getQueryParameter(key) ?: ""
                    }
                } catch (_: Exception) {}
            }

            return DeviceInfo(
                ssid = params["ssid1"] ?: params["ssid"] ?: "",
                wifiPassword = params["wifipwd"] ?: params["wifi_password"] ?: "",
                username = params["username"] ?: "user",
                userPassword = params["userpwd"] ?: "",
                model = params["model"] ?: "",
                sn = params["sn"] ?: "",
                ip = params["ip"] ?: "",
                vendor = params["vendor"] ?: "",
                productName = params["productname"] ?: "",
                date = params["date"] ?: "",
                lanAbility = params["lanability"] ?: "",
                mac = params["mac"] ?: "",
                cmei = params["cmei"] ?: "",
                rawData = rawData
            )
        }
    }
}
