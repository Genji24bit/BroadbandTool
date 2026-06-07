package com.broadband.tool.adapter

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.broadband.tool.ui.HomeFragment
import com.broadband.tool.ui.ToolsFragment
import com.broadband.tool.ui.MemoFragment
import com.broadband.tool.ui.SettingsFragment

class MainPagerAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {

    override fun getItemCount(): Int = 4

    override fun createFragment(position: Int): Fragment {
        return when (position) {
            0 -> HomeFragment()
            1 -> ToolsFragment()
            2 -> MemoFragment()
            3 -> SettingsFragment()
            else -> HomeFragment()
        }
    }
}
