package com.example.loja.data.local.dao

import androidx.room.*
import com.example.loja.data.model.Sale
import com.example.loja.data.model.SaleItem
import kotlinx.coroutines.flow.Flow

@Dao
interface SaleDao {
    @Insert
    suspend fun insertSale(sale: Sale): Long

    @Insert
    suspend fun insertSaleItems(items: List<SaleItem>)

    @Transaction
    @Query("SELECT * FROM sales ORDER BY date DESC")
    fun getAllSales(): Flow<List<Sale>>

    @Query("SELECT * FROM sales WHERE date >= :startOfDay ORDER BY date DESC")
    fun getTodaySales(startOfDay: Long): Flow<List<Sale>>

    @Query("SELECT SUM(totalAmount) FROM sales WHERE date >= :startOfDay")
    fun getTodayTotal(startOfDay: Long): Flow<Double?>

    @Query("SELECT COUNT(*) FROM sales WHERE date >= :startOfDay")
    fun getTodayCount(startOfDay: Long): Flow<Int>

    @Query("SELECT SUM(totalAmount) FROM sales")
    fun getAllTimeTotal(): Flow<Double?>

    @Query("SELECT COUNT(*) FROM sales")
    fun getAllTimeCount(): Flow<Int>

    @Query("SELECT * FROM sales WHERE date >= :from AND date <= :to ORDER BY date DESC")
    fun getSalesByDateRange(from: Long, to: Long): Flow<List<Sale>>

    @Query("SELECT * FROM sale_items WHERE saleId = :saleId")
    suspend fun getSaleItemsBySaleId(saleId: Long): List<SaleItem>

    @Query("SELECT * FROM sale_items")
    suspend fun getAllSaleItems(): List<SaleItem>

    @Query("SELECT * FROM sales ORDER BY date DESC")
    suspend fun getAllSalesOnce(): List<Sale>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreSale(sale: Sale): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreSaleItems(items: List<SaleItem>)

    @Query("DELETE FROM sales")
    suspend fun deleteAllSales()

    @Query("DELETE FROM sale_items")
    suspend fun deleteAllSaleItems()

    @Query("UPDATE sales SET status = 'CANCELLED' WHERE id = :saleId")
    suspend fun cancelSale(saleId: Long)

    @Query("SELECT * FROM sales WHERE status = 'COMPLETED' AND date >= :from ORDER BY date DESC")
    suspend fun getCompletedSalesFrom(from: Long): List<Sale>
}
