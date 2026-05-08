package com.example.loja.data.model

import android.os.Parcelable
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.parcelize.Parcelize

@Parcelize
@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val email: String? = null,
    val phone: String? = null,
    val cpf: String? = null,
    val address: String? = null,
    val number: String? = null,
    val city: String? = null,
    val state: String? = null,
    val cep: String? = null,
    val observation: String? = null
) : Parcelable
