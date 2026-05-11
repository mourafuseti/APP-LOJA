package com.example.loja.data.model

import android.os.Parcelable
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.parcelize.Parcelize

@Parcelize
@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val price: Double,
    val costPrice: Double = 0.0,
    val stockQuantity: Int,
    val category: String = "Geral",
    val barcode: String? = null,
    val observation: String? = null,
    val photoUri: String? = null
) : Parcelable
