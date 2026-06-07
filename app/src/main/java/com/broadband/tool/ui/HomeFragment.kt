package com.broadband.tool.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.broadband.tool.BroadbandApp
import com.broadband.tool.DeviceInfoActivity
import com.broadband.tool.ScanActivity
import com.broadband.tool.ScanHistoryActivity
import com.broadband.tool.data.ScanHistoryEntity
import com.broadband.tool.databinding.FragmentHomeBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val dao by lazy { (requireActivity().application as BroadbandApp).database.scanHistoryDao() }
    private val dateFormat = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupListeners()
        observeHistory()
    }

    private fun setupListeners() {
        binding.cardScan.setOnClickListener {
            try { startActivity(Intent(requireActivity(), ScanActivity::class.java)) }
            catch (e: Exception) { Toast.makeText(context, "无法打开扫描", Toast.LENGTH_SHORT).show() }
        }

        binding.btnViewAllHistory.setOnClickListener {
            try { startActivity(Intent(requireActivity(), ScanHistoryActivity::class.java)) }
            catch (e: Exception) { Toast.makeText(context, "无法打开历史记录", Toast.LENGTH_SHORT).show() }
        }

        binding.btnCopyCmccAdmin.setOnClickListener { copyToClipboard("超级管理员账号", "CMCCAdmin") }
        binding.btnCopyCmccPwd.setOnClickListener { copyToClipboard("超级管理员密码", "aDm8H%MdA") }
    }

    private fun observeHistory() {
        lifecycleScope.launch {
            dao.getRecentHistory(5).collectLatest { list ->
                updateHistoryDisplay(list)
            }
        }
    }

    private fun updateHistoryDisplay(list: List<ScanHistoryEntity>) {
        try {
            binding.layoutHistoryList.removeAllViews()

            if (list.isEmpty()) {
                binding.tvHistoryEmpty.visibility = View.VISIBLE
                binding.layoutHistoryList.visibility = View.GONE
                binding.btnViewAllHistory.visibility = View.GONE
                return
            }

            binding.tvHistoryEmpty.visibility = View.GONE
            binding.layoutHistoryList.visibility = View.VISIBLE
            binding.btnViewAllHistory.visibility = View.VISIBLE

            list.forEachIndexed { index, item ->
                addHistoryItem(binding.layoutHistoryList, item, index < list.size - 1)
            }
        } catch (_: Exception) {}
    }

    private fun addHistoryItem(container: LinearLayout, item: ScanHistoryEntity, showDivider: Boolean) {
        val ctx = requireContext()
        val typedValue = android.util.TypedValue()
        ctx.theme.resolveAttribute(android.R.attr.selectableItemBackground, typedValue, true)
        val selectableBg = if (typedValue.resourceId != 0) {
            ContextCompat.getDrawable(ctx, typedValue.resourceId)
        } else null

        val row = LinearLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            orientation = LinearLayout.VERTICAL
            isClickable = true
            isFocusable = true
            foreground = selectableBg
            setOnClickListener {
                try {
                    startActivity(Intent(requireActivity(), DeviceInfoActivity::class.java).apply {
                        putExtra("device_info", item.toDeviceInfo())
                    })
                } catch (_: Exception) {}
            }
            setPadding(0, 8, 0, 8)
        }

        // Top line: title + time
        val topLine = LinearLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        topLine.addView(TextView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            text = item.title
            setTextColor(Color.parseColor("#1A1A2E"))
            textSize = 14f
            setTypeface(android.graphics.Typeface.DEFAULT_BOLD)
        })

        topLine.addView(TextView(ctx).apply {
            text = dateFormat.format(Date(item.createdAt))
            setTextColor(Color.parseColor("#9CA3AF"))
            textSize = 11f
        })

        row.addView(topLine)

        // Bottom line: SSID + IP summary
        val bottomLine = TextView(ctx).apply {
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dpToPx(2)
            layoutParams = lp
            val ssid = item.ssid.ifBlank { "未获取SSID" }
            val ip = item.ip.ifBlank { "未获取IP" }
            text = "SSID: $ssid  ·  IP: $ip"
            setTextColor(Color.parseColor("#6B7280"))
            textSize = 12f
        }
        row.addView(bottomLine)

        container.addView(row)

        // Divider
        if (showDivider) {
            container.addView(View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(1)).apply {
                    leftMargin = dpToPx(0)
                }
                setBackgroundColor(Color.parseColor("#E5E7EB"))
            })
        }
    }

    private fun dpToPx(dp: Int): Int = (resources.displayMetrics.density * dp).toInt()

    private fun copyToClipboard(label: String, text: String) {
        try {
            val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            Toast.makeText(context, "${label}已复制到剪贴板", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(context, "复制失败", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView(); _binding = null
    }
}
