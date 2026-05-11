package com.example.loja.data.model

data class ProductSalesData(
    val productId: Long,
    val productName: String,
    val totalQuantity: Int,
    val totalRevenue: Double,
    val salesCount: Int
)
