package com.example.loja.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.loja.data.model.Product
import com.example.loja.databinding.ItemProductBinding
import java.text.NumberFormat
import java.util.*

class ProductAdapter(private val onProductClick: (Product) -> Unit) :
    ListAdapter<Product, ProductAdapter.ProductViewHolder>(ProductDiffCallback()) {

    var lowStockThreshold: Int = 5

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val binding = ItemProductBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ProductViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ProductViewHolder(private val binding: ItemProductBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private val format = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))

        fun bind(product: Product) {
            binding.tvProductName.text = product.name
            binding.tvProductStock.text = "Estoque: ${product.stockQuantity} un"
            binding.tvProductPrice.text = format.format(product.price)
            binding.tvProductCategory.text = product.category.ifBlank { "Geral" }

            if (product.costPrice > 0) {
                binding.tvProductCostPrice.text = "Custo: ${format.format(product.costPrice)}"
                binding.tvProductCostPrice.visibility = View.VISIBLE
            } else {
                binding.tvProductCostPrice.visibility = View.GONE
            }

            val isLowStock = product.stockQuantity <= lowStockThreshold
            binding.tvLowStockBadge.visibility = if (isLowStock) View.VISIBLE else View.GONE
            binding.tvProductStock.setTextColor(
                binding.root.context.getColor(
                    if (isLowStock) com.example.loja.R.color.color_low_stock
                    else android.R.color.darker_gray
                )
            )

            binding.root.setOnClickListener { onProductClick(product) }
        }
    }

    class ProductDiffCallback : DiffUtil.ItemCallback<Product>() {
        override fun areItemsTheSame(oldItem: Product, newItem: Product) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Product, newItem: Product) = oldItem == newItem
    }
}
