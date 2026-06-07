package com.broadband.tool.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.broadband.tool.WebViewActivity
import com.broadband.tool.databinding.FragmentToolsBinding
import com.broadband.tool.features.RootLauncher
import com.broadband.tool.utils.WifiInfoUtil

class ToolsFragment : Fragment() {

    private var _binding: FragmentToolsBinding? = null
    private val binding get() = _binding!!

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refreshWifiInfo() }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentToolsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupListeners()
    }

    override fun onResume() {
        super.onResume()
        refreshWifiInfo()
    }

    private fun setupListeners() {
        val ctx = requireActivity()

        // 原有功能
        binding.cardRegister.setOnClickListener { WebViewActivity.open(ctx, "http://192.168.1.1", "设备注册") }
        binding.cardRouter.setOnClickListener { WebViewActivity.open(ctx, "http://192.168.10.1", "路由器后台") }
        binding.cardSpeedTest.setOnClickListener { WebViewActivity.open(ctx, "http://10086.gs.cn:9080/", "宽带测速") }
        binding.btnRefreshWifi.setOnClickListener { checkPermissionAndRefresh() }

        // ===== 和装维整合功能（通过Root启动） =====
        binding.cardAlarmQuery.setOnClickListener {
            RootLauncher.launch(ctx, RootLauncher.ACTIVITY_ALARM, "告警查询")
        }
        binding.cardSuperPassword.setOnClickListener {
            RootLauncher.launch(ctx, RootLauncher.ACTIVITY_GATEWAY, "智能网关超级密码")
        }
        binding.cardChangeTerminal.setOnClickListener {
            RootLauncher.launch(ctx, RootLauncher.ACTIVITY_CHANGE_MODEM, "在线换终端")
        }
        binding.cardLaunchHzw.setOnClickListener {
            RootLauncher.launch(ctx, RootLauncher.ACTIVITY_SPLASH, "和装维")
        }
    }

    private fun checkPermissionAndRefresh() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES))
                return
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val needed = mutableListOf<String>()
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (needed.isNotEmpty()) {
                requestPermissionLauncher.launch(needed.toTypedArray())
                return
            }
        }
        refreshWifiInfo()
    }

    private fun refreshWifiInfo() {
        try {
            val info = WifiInfoUtil.getCurrentWifiInfo(requireContext())
            if (info.ssid != "未连接" && info.ssid.isNotBlank()) {
                binding.layoutWifiConnected.visibility = View.VISIBLE
                binding.tvWifiDisconnected.visibility = View.GONE
                binding.tvWifiSsid.text = info.ssid
                binding.tvWifiSignal.text = "${info.rssi}dBm (${WifiInfoUtil.getSignalLevelText(info.rssi)})"
                binding.tvWifiSignal.setTextColor(WifiInfoUtil.getSignalLevelColor(info.rssi))
                val band = if (info.is5GHz) "5GHz" else "2.4GHz"
                binding.tvWifiChannel.text = "CH${info.channel} · $band (${info.frequency}MHz)"
                binding.tvWifiIp.text = info.ipAddress
                binding.tvWifiSpeed.text = "${info.linkSpeed}Mbps"
            } else {
                binding.layoutWifiConnected.visibility = View.GONE
                binding.tvWifiDisconnected.visibility = View.VISIBLE
            }
        } catch (_: Exception) {}
    }

    override fun onDestroyView() {
        super.onDestroyView(); _binding = null
    }
}
