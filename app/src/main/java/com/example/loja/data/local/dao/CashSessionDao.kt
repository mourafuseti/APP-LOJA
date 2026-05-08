package com.example.loja.data.local.dao

import androidx.room.*
import com.example.loja.data.model.CashSession
import kotlinx.coroutines.flow.Flow

@Dao
interface CashSessionDao {

    @Insert
    suspend fun openSession(session: CashSession): Long

    @Query("SELECT * FROM cash_sessions WHERE closedAt IS NULL LIMIT 1")
    fun getActiveSessionFlow(): Flow<CashSession?>

    @Query("SELECT * FROM cash_sessions WHERE closedAt IS NULL LIMIT 1")
    suspend fun getActiveSession(): CashSession?

    @Query("UPDATE cash_sessions SET closedAt = :closedAt, closingBalance = :closingBalance, notes = :notes WHERE id = :id")
    suspend fun closeSession(id: Long, closedAt: Long, closingBalance: Double, notes: String?)

    @Query("SELECT * FROM cash_sessions ORDER BY openedAt DESC LIMIT 10")
    fun getRecentSessions(): Flow<List<CashSession>>
}
