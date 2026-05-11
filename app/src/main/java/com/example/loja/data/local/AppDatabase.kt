package com.example.loja.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.loja.data.local.dao.CashSessionDao
import com.example.loja.data.local.dao.CustomerDao
import com.example.loja.data.local.dao.ProductDao
import com.example.loja.data.local.dao.SaleDao
import com.example.loja.data.model.CashSession
import com.example.loja.data.model.Customer
import com.example.loja.data.model.Product
import com.example.loja.data.model.Sale
import com.example.loja.data.model.SaleItem

@Database(
    entities = [Product::class, Customer::class, Sale::class, SaleItem::class, CashSession::class],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun customerDao(): CustomerDao
    abstract fun saleDao(): SaleDao
    abstract fun cashSessionDao(): CashSessionDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE sales ADD COLUMN discountAmount REAL NOT NULL DEFAULT 0.0")
                database.execSQL("ALTER TABLE sales ADD COLUMN status TEXT NOT NULL DEFAULT 'COMPLETED'")
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS cash_sessions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        openedAt INTEGER NOT NULL,
                        closedAt INTEGER,
                        openingBalance REAL NOT NULL,
                        closingBalance REAL,
                        notes TEXT
                    )
                """.trimIndent())
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE products ADD COLUMN photoUri TEXT")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "loja_database"
                )
                .addMigrations(MIGRATION_3_4, MIGRATION_4_5)
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
