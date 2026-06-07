package com.broadband.tool

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.broadband.tool.data.ScanHistoryEntity
import com.broadband.tool.databinding.ActivityScanHistoryBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScanHistoryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityScanHistoryBinding
    private lateinit var adapter: HistoryAdapter

    private val dao by lazy { (application as BroadbandApp).database.scanHistoryDao() }
    private val dateFormat = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityScanHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener { finish() }

        adapter = HistoryAdapter(
            onClick = { entity ->
                try {
                    startActivity(Intent(this, DeviceInfoActivity::class.java).apply {
                        putExtra("device_info", entity.toDeviceInfo())
                    })
                } catch (_: Exception) {}
            },
            onLongClick = { entity ->
                AlertDialog.Builder(this)
                    .setTitle("删除记录")
                    .setMessage("确定要删除这条扫描记录吗？")
                    .setPositiveButton("删除") { _, _ ->
                        lifecycleScope.launch { dao.deleteById(entity.id) }
                    }
                    .setNegativeButton("取消", null)
                    .show()
            }
        )

        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter

        lifecycleScope.launch {
            dao.getAllHistory().collectLatest { list ->
                adapter.submitList(list)
                binding.recyclerView.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
                binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    class HistoryAdapter(
        private val onClick: (ScanHistoryEntity) -> Unit,
        private val onLongClick: (ScanHistoryEntity) -> Unit
    ) : ListAdapter<ScanHistoryEntity, HistoryAdapter.ViewHolder>(DiffCallback()) {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(android.R.layout.simple_list_item_2, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            private val text1 = view.findViewById<TextView>(android.R.id.text1)
            private val text2 = view.findViewById<TextView>(android.R.id.text2)
            private val df = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())

            init {
                itemView.setOnClickListener { onClick(getItem(adapterPosition)) }
                itemView.setOnLongClickListener {
                    onLongClick(getItem(adapterPosition)); true
                }
            }

            fun bind(entity: ScanHistoryEntity) {
                text1.text = entity.title
                val ssid = entity.ssid.ifBlank { "未获取SSID" }
                val ip = entity.ip.ifBlank { "未获取IP" }
                text2.text = "SSID: $ssid  ·  IP: $ip  ·  ${df.format(Date(entity.createdAt))}"
            }
        }

        class DiffCallback : DiffUtil.ItemCallback<ScanHistoryEntity>() {
            override fun areItemsTheSame(a: ScanHistoryEntity, b: ScanHistoryEntity) = a.id == b.id
            override fun areContentsTheSame(a: ScanHistoryEntity, b: ScanHistoryEntity) = a == b
        }
    }
}
