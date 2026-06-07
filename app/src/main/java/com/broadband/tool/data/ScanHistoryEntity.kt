package com.broadband.tool.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scan_history")
data class ScanHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "ssid")
    val ssid: String = "",

    @ColumnInfo(name = "wifi_password")
    val wifiPassword: String = "",

    @ColumnInfo(name = "username")
    val username: String = "",

    @ColumnInfo(name = "user_password")
    val userPassword: String = "",

    @ColumnInfo(name = "model")
    val model: String = "",

    @ColumnInfo(name = "sn")
    val sn: String = "",

    @ColumnInfo(name = "ip")
    val ip: String = "",

    @ColumnInfo(name = "vendor")
    val vendor: String = "",

    @ColumnInfo(name = "product_name")
    val productName: String = "",

    @ColumnInfo(name = "raw_data")
    val rawData: String = "",

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDeviceInfo(): DeviceInfo = DeviceInfo(
        ssid = ssid,
        wifiPassword = wifiPassword,
        username = username,
        userPassword = userPassword,
        model = model,
        sn = sn,
        ip = ip,
        vendor = vendor,
        productName = productName,
        rawData = rawData
    )

    companion object {
        fun fromDeviceInfo(info: DeviceInfo): ScanHistoryEntity {
            val title = buildString {
                append(info.vendor.ifBlank { "未知品牌" })
                append(" ")
                append(info.model.ifBlank { "未知型号" })
            }
            return ScanHistoryEntity(
                title = title,
                ssid = info.ssid,
                wifiPassword = info.wifiPassword,
                username = info.username,
                userPassword = info.userPassword,
                model = info.model,
                sn = info.sn,
                ip = info.ip,
                vendor = info.vendor,
                productName = info.productName,
                rawData = info.rawData
            )
        }
    }
}
