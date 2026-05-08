package com.example.loja

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.example.loja.data.local.AppDatabase
import com.example.loja.data.repository.LojaRepository

class LojaApplication : Application() {
    val database by lazy { AppDatabase.getDatabase(this) }
    val repository by lazy {
        LojaRepository(
            database.productDao(),
            database.customerDao(),
            database.saleDao(),
            database.cashSessionDao()
        )
    }

    override fun onCreate() {
        super.onCreate()

        val prefs = getSharedPreferences("loja_prefs", MODE_PRIVATE)
        val darkMode = prefs.getBoolean("dark_mode", false)
        AppCompatDelegate.setDefaultNightMode(
            if (darkMode) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        )

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            getSharedPreferences("crash_log", MODE_PRIVATE).edit()
                .putString("crash", "${throwable.javaClass.name}: ${throwable.message}\n\n${throwable.stackTraceToString().take(3000)}")
                .apply()
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }
}
