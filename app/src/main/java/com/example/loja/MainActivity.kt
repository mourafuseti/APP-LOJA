package com.example.loja

import android.content.Context
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("crash_log", Context.MODE_PRIVATE)
        val savedCrash = prefs.getString("crash", null)
        if (savedCrash != null) {
            prefs.edit().remove("crash").apply()
            AlertDialog.Builder(this)
                .setTitle("Erro detectado")
                .setMessage(savedCrash)
                .setPositiveButton("OK", null)
                .show()
        }

        setContentView(R.layout.activity_main)

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)

        bottomNav.setOnItemSelectedListener { item ->
            try {
                navController.navigate(
                    item.itemId,
                    null,
                    NavOptions.Builder()
                        .setLaunchSingleTop(true)
                        .setPopUpTo(navController.graph.startDestinationId, false)
                        .build()
                )
            } catch (_: Exception) {}
            true
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            val menu = bottomNav.menu
            for (i in 0 until menu.size()) {
                if (menu.getItem(i).itemId == destination.id) {
                    menu.getItem(i).isChecked = true
                    break
                }
            }
        }
    }
}
