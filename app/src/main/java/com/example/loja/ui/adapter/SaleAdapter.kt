package com.example.loja.ui.adapter

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.loja.data.model.Sale
import com.example.loja.databinding.ItemSaleBinding
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

class SaleAdapter(
    private val onItemClick: (Sale) -> Unit = {}
) : ListAdapter<Sale, SaleAdapter.SaleViewHolder>(SaleDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SaleViewHolder {
        val binding = ItemSaleBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return SaleViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SaleViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class SaleViewHolder(private val binding: ItemSaleBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        private val currencyFormat = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))

        fun bind(sale: Sale) {
            binding.tvSaleDate.text = dateFormat.format(Date(sale.date))
            binding.tvPaymentMethod.text = sale.paymentMethod
            binding.tvSaleTotal.text = currencyFormat.format(sale.totalAmount)

            val isCancelled = sale.status == "CANCELLED"
            binding.tvCancelledBadge.visibility = if (isCancelled) View.VISIBLE else View.GONE

            if (isCancelled) {
                binding.tvSaleTotal.paintFlags = binding.tvSaleTotal.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                binding.tvSaleTotal.alpha = 0.5f
                binding.tvSaleDate.alpha = 0.5f
                binding.tvPaymentMethod.alpha = 0.5f
            } else {
                binding.tvSaleTotal.paintFlags = binding.tvSaleTotal.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                binding.tvSaleTotal.alpha = 1f
                binding.tvSaleDate.alpha = 1f
                binding.tvPaymentMethod.alpha = 1f
            }

            binding.root.setOnClickListener { onItemClick(sale) }
        }
    }

    class SaleDiffCallback : DiffUtil.ItemCallback<Sale>() {
        override fun areItemsTheSame(oldItem: Sale, newItem: Sale): Boolean = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Sale, newItem: Sale): Boolean = oldItem == newItem
    }
}
