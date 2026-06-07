package com.broadband.tool.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.broadband.tool.BroadbandApp
import com.broadband.tool.data.MemoEntity
import com.broadband.tool.databinding.FragmentMemoBinding
import com.broadband.tool.databinding.ItemMemoBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MemoFragment : Fragment() {

    private var _binding: FragmentMemoBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: MemoAdapter

    private val dao by lazy { (requireActivity().application as BroadbandApp).database.memoDao() }
    private var currentFilter = FilterType.ALL

    enum class FilterType { ALL, ACTIVE, DONE }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMemoBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupInput()
        setupFilterChips()
        observeMemos()
    }

    private fun setupRecyclerView() {
        adapter = MemoAdapter(
            onToggleDone = { memo ->
                lifecycleScope.launch { dao.update(memo.copy(isDone = !memo.isDone, updatedAt = System.currentTimeMillis())) }
            },
            onDelete = { memo ->
                context?.let { ctx ->
                    AlertDialog.Builder(ctx)
                        .setTitle("确认删除")
                        .setMessage("确定要删除这条记录吗？")
                        .setPositiveButton("删除") { _, _ -> lifecycleScope.launch { dao.delete(memo) } }
                        .setNegativeButton("取消", null)
                        .show()
                }
            }
        )
        binding.recyclerView.layoutManager = LinearLayoutManager(context)
        binding.recyclerView.adapter = adapter
    }

    private fun setupInput() {
        binding.btnAdd.setOnClickListener { addMemo() }
        binding.etMemoInput.setOnEditorActionListener { _, _, _ -> addMemo(); true }
    }

    private fun setupFilterChips() {
        binding.chipAll.isChecked = true
        binding.chipAll.setOnClickListener { currentFilter = FilterType.ALL; observeMemos() }
        binding.chipActive.setOnClickListener { currentFilter = FilterType.ACTIVE; observeMemos() }
        binding.chipDone.setOnClickListener { currentFilter = FilterType.DONE; observeMemos() }
    }

    private fun observeMemos() {
        lifecycleScope.launch {
            val flow = when (currentFilter) {
                FilterType.ALL -> dao.getAllMemos()
                FilterType.ACTIVE -> dao.getActiveMemos()
                FilterType.DONE -> dao.getDoneMemos()
            }
            flow.collectLatest { memos ->
                adapter.submitList(memos)
                binding.recyclerView.visibility = if (memos.isEmpty()) View.GONE else View.VISIBLE
                binding.emptyView.visibility = if (memos.isEmpty()) View.VISIBLE else View.GONE
                val label = when (currentFilter) { FilterType.ALL -> "全部"; FilterType.ACTIVE -> "待处理"; FilterType.DONE -> "已完成" }
                binding.tvStats.text = "$label (${memos.size})"
            }
        }
    }

    private fun addMemo(): Boolean {
        val content = binding.etMemoInput.text.toString().trim()
        if (content.isBlank()) { Toast.makeText(context, "请输入待办事项", Toast.LENGTH_SHORT).show(); return false }
        lifecycleScope.launch { dao.insert(MemoEntity(content = content)); binding.etMemoInput.text?.clear() }
        return true
    }

    override fun onDestroyView() {
        super.onDestroyView(); _binding = null
    }

    class MemoAdapter(
        private val onToggleDone: (MemoEntity) -> Unit,
        private val onDelete: (MemoEntity) -> Unit
    ) : ListAdapter<MemoEntity, MemoAdapter.ViewHolder>(DiffCallback()) {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            return ViewHolder(ItemMemoBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }
        override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

        inner class ViewHolder(private val b: ItemMemoBinding) : RecyclerView.ViewHolder(b.root) {
            private val df = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
            fun bind(m: MemoEntity) {
                b.tvContent.text = m.content
                b.tvContent.alpha = if (m.isDone) 0.5f else 1f
                b.tvContent.paintFlags = if (m.isDone) b.tvContent.paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                else b.tvContent.paintFlags and android.graphics.Paint.STRIKE_THRU_TEXT_FLAG.inv()
                b.tvTime.text = df.format(Date(m.createdAt))
                b.checkDone.isChecked = m.isDone
                b.checkDone.setOnCheckedChangeListener(null)
                b.checkDone.setOnCheckedChangeListener { _, _ -> onToggleDone(m) }
                b.btnDelete.setOnClickListener { onDelete(m) }
            }
        }

        class DiffCallback : DiffUtil.ItemCallback<MemoEntity>() {
            override fun areItemsTheSame(a: MemoEntity, b: MemoEntity) = a.id == b.id
            override fun areContentsTheSame(a: MemoEntity, b: MemoEntity) = a == b
        }
    }
}
