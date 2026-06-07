package com.broadband.tool

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.broadband.tool.adapter.MainPagerAdapter
import com.broadband.tool.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // ViewPager2 + BottomNavigationView 联动
        val adapter = MainPagerAdapter(this)
        binding.viewPager.offscreenPageLimit = 3 // 保持所有Fragment存活
        binding.viewPager.adapter = adapter
        binding.viewPager.isUserInputEnabled = false // 禁止滑动切换，用底部导航

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> { binding.viewPager.currentItem = 0; true }
                R.id.nav_tools -> { binding.viewPager.currentItem = 1; true }
                R.id.nav_memo -> { binding.viewPager.currentItem = 2; true }
                R.id.nav_settings -> { binding.viewPager.currentItem = 3; true }
                else -> false
            }
        }

        // 页面切换时同步底部导航选中项
        binding.viewPager.registerOnPageChangeCallback(object : androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                val menuId = when (position) {
                    0 -> R.id.nav_home
                    1 -> R.id.nav_tools
                    2 -> R.id.nav_memo
                    3 -> R.id.nav_settings
                    else -> R.id.nav_home
                }
                binding.bottomNav.selectedItemId = menuId
            }
        })
    }
}
