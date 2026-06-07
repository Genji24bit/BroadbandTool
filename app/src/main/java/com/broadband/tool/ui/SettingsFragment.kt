package com.broadband.tool.ui

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import com.broadband.tool.databinding.FragmentSettingsBinding

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupDarkModeSwitch()
        loadVersionInfo()
    }

    private fun setupDarkModeSwitch() {
        val prefs = requireActivity().getSharedPreferences("settings", Context.MODE_PRIVATE)
        val currentMode = prefs.getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        binding.switchDarkMode.isChecked = currentMode == AppCompatDelegate.MODE_NIGHT_YES
        updateThemeDesc(currentMode)

        binding.switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
            val mode = if (isChecked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            AppCompatDelegate.setDefaultNightMode(mode)
            prefs.edit().putInt("theme_mode", mode).apply()
            updateThemeDesc(mode)
            try { Toast.makeText(context, if (isChecked) "已切换为深色模式" else "已切换为浅色模式", Toast.LENGTH_SHORT).show() } catch (_: Exception) {}
            // 延迟重启Activity以全面刷新主题
            binding.root.postDelayed({
                try { requireActivity().recreate() } catch (_: Exception) {}
            }, 300)
        }
    }

    private fun updateThemeDesc(mode: Int) {
        binding.tvThemeDesc.text = when (mode) {
            AppCompatDelegate.MODE_NIGHT_YES -> "深色模式已开启"
            AppCompatDelegate.MODE_NIGHT_NO -> "浅色模式"
            else -> "跟随系统"
        }
    }

    private fun loadVersionInfo() {
        try {
            val info = requireActivity().packageManager.getPackageInfo(requireActivity().packageName, 0)
            binding.tvVersion.text = info.versionName ?: "1.0.0"
        } catch (_: Exception) {
            binding.tvVersion.text = "1.0.0"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView(); _binding = null
    }
}
