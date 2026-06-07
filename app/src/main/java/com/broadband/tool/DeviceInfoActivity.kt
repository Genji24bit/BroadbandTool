package com.broadband.tool

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.broadband.tool.data.DeviceInfo
import com.broadband.tool.data.ScanHistoryEntity
import com.broadband.tool.databinding.ActivityDeviceInfoBinding
import com.broadband.tool.utils.WifiConnector
import kotlinx.coroutines.launch

class DeviceInfoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDeviceInfoBinding
    private var deviceInfo: DeviceInfo? = null
    private var connectingDialog: AlertDialog? = null
    private var pendingSsid: String = ""

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        val allGranted = granted.values.all { it }
        if (allGranted) {
            if (pendingSsid.isNotBlank()) connectWifi(pendingSsid)
        } else {
            Toast.makeText(this, "需要相关权限才能连接WiFi", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDeviceInfoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        deviceInfo = getDeviceInfoFromIntent()
        if (deviceInfo == null) {
            Toast.makeText(this, "未获取到设备信息", Toast.LENGTH_SHORT).show()
            finish(); return
        }

        setupToolbar()
        displayDeviceInfo()
        setupClickListeners()
        saveToHistory()
    }

    @Suppress("DEPRECATION")
    private fun getDeviceInfoFromIntent(): DeviceInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getSerializableExtra("device_info", DeviceInfo::class.java)
            } else {
                intent.getSerializableExtra("device_info") as? DeviceInfo
            }
        } catch (e: Exception) { null }
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener { finish() }
    }

    private fun displayDeviceInfo() {
        val info = deviceInfo ?: return
        binding.tvVendor.text = info.vendor.ifBlank { "未知品牌" }
        binding.tvModel.text = buildString {
            append(info.model.ifBlank { "未知型号" })
            if (info.productName.isNotBlank()) append(" (${info.productName})")
        }
        // 2.4G WiFi
        binding.tvSsid.text = info.ssid.ifBlank { "未获取" }
        binding.tvWifiPwd.text = info.wifiPassword.ifBlank { "未获取" }
        // 5G WiFi（光猫默认在SSID后加 -5G）
        val ssid5g = "${info.ssid}-5G"
        binding.tvSsid5g.text = ssid5g
        binding.tvWifiPwd5g.text = info.wifiPassword.ifBlank { "未获取" }

        binding.tvSn.text = info.sn.ifBlank { "未获取" }
        binding.tvIp.text = info.ip.ifBlank { "未获取" }
        binding.tvAdminUser.text = info.username.ifBlank { "user" }
        binding.tvAdminPwd.text = info.userPassword.ifBlank { "未获取" }
    }

    private fun setupClickListeners() {
        val info = deviceInfo ?: return

        // 连接2.4G WiFi
        binding.btnConnectWifi.setOnClickListener {
            if (info.ssid.isNotBlank()) checkPermissionAndConnect(info.ssid)
            else Toast.makeText(this, "未获取到WiFi名称", Toast.LENGTH_SHORT).show()
        }
        // 连接5G WiFi
        binding.btnConnectWifi5g.setOnClickListener {
            val ssid5g = "${info.ssid}-5G"
            if (info.ssid.isNotBlank()) checkPermissionAndConnect(ssid5g)
            else Toast.makeText(this, "未获取到WiFi名称", Toast.LENGTH_SHORT).show()
        }

        binding.btnCopySsid.setOnClickListener { copyToClipboard("WiFi名称(2.4G)", info.ssid) }
        binding.btnCopySsid5g.setOnClickListener { copyToClipboard("WiFi名称(5G)", "${info.ssid}-5G") }
        binding.btnCopyWifiPwd.setOnClickListener { copyToClipboard("WiFi密码", info.wifiPassword) }
        binding.btnCopyWifiPwd5g.setOnClickListener { copyToClipboard("WiFi密码(5G)", info.wifiPassword) }
        binding.btnCopySn.setOnClickListener { copyToClipboard("设备SN", info.sn) }

        binding.btnOpenRegister.setOnClickListener {
            val ip = info.ip.ifBlank { "192.168.1.1" }
            WebViewActivity.open(this, "http://$ip", "设备注册")
        }
        binding.btnCopyAdminPwd.setOnClickListener { copyToClipboard("管理员密码", info.userPassword) }

        binding.btnOpenRouter.setOnClickListener {
            WebViewActivity.open(this, "http://192.168.10.1", "路由器后台")
        }
        binding.btnSpeedTest.setOnClickListener {
            WebViewActivity.open(this, "http://10086.gs.cn:9080/", "宽带测速")
        }
        // 复制超级管理员
        binding.btnCopyCmccAdmin.setOnClickListener { copyToClipboard("超级管理员账号", "CMCCAdmin") }
        binding.btnCopyCmccPwd.setOnClickListener { copyToClipboard("超级管理员密码", "aDm8H%MdA") }
    }

    private fun checkPermissionAndConnect(ssid: String) {
        pendingSsid = ssid
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES))
                return
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val needed = mutableListOf<String>()
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (needed.isNotEmpty()) { requestPermissionLauncher.launch(needed.toTypedArray()); return }
        }
        connectWifi(ssid)
    }

    private fun connectWifi(ssid: String) {
        val info = deviceInfo ?: return
        if (info.wifiPassword.isBlank()) {
            Toast.makeText(this, "未获取到WiFi密码", Toast.LENGTH_SHORT).show(); return
        }

        showConnectingDialog(ssid)
        WifiConnector.connectToWifi(this, ssid, info.wifiPassword,
            object : WifiConnector.WifiConnectionCallback {
                override fun onConnected(ssid: String) {
                    runOnUiThread {
                        dismissConnectingDialog()
                        Toast.makeText(this@DeviceInfoActivity, "已成功连接到 $ssid", Toast.LENGTH_LONG).show()
                    }
                }
                override fun onError(message: String) {
                    runOnUiThread {
                        dismissConnectingDialog()
                        AlertDialog.Builder(this@DeviceInfoActivity)
                            .setTitle("连接失败")
                            .setMessage(message)
                            .setPositiveButton("重试") { _, _ ->
                                connectWifi(ssid)
                            }
                            .setNeutralButton("打开WiFi设置") { _, _ ->
                                WifiConnector.openWifiSettings(this@DeviceInfoActivity)
                            }
                            .setNegativeButton("取消", null)
                            .show()
                    }
                }
                override fun onNeedUserAction(ssid: String) {
                    runOnUiThread {
                        dismissConnectingDialog()
                        AlertDialog.Builder(this@DeviceInfoActivity)
                            .setTitle("连接WiFi")
                            .setMessage("请在系统通知中点击确认，连接到 \"$ssid\"\n\n如未出现通知，可点击「打开WiFi设置」手动选择此网络")
                            .setPositiveButton("知道了", null)
                            .setNeutralButton("打开WiFi设置") { _, _ ->
                                WifiConnector.openWifiSettings(this@DeviceInfoActivity)
                            }
                            .show()
                    }
                }
            })
    }

    private fun showConnectingDialog(ssid: String) {
        try {
            connectingDialog = AlertDialog.Builder(this)
                .setTitle("连接中")
                .setMessage("正在连接 $ssid …\n请稍候，注意查看系统提示")
                .setCancelable(false)
                .show()
        } catch (_: Exception) {}
    }

    private fun dismissConnectingDialog() {
        try { connectingDialog?.dismiss(); connectingDialog = null } catch (_: Exception) {}
    }

    private fun copyToClipboard(label: String, text: String) {
        if (text.isBlank()) {
            Toast.makeText(this, "未获取到$label", Toast.LENGTH_SHORT).show(); return
        }
        try {
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            Toast.makeText(this, "${label}已复制到剪贴板", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "复制失败", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * 自动保存扫描记录到历史
     */
    private fun saveToHistory() {
        val info = deviceInfo ?: return
        lifecycleScope.launch {
            try {
                val app = application as BroadbandApp
                val entity = ScanHistoryEntity.fromDeviceInfo(info)
                app.database.scanHistoryDao().insert(entity)
            } catch (_: Exception) {}
        }
    }

    override fun onDestroy() {
        dismissConnectingDialog(); super.onDestroy()
    }
}
