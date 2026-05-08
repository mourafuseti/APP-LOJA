package com.example.loja.ui

import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.animation.AnimationUtils
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.app.AppCompatActivity
import com.example.loja.MainActivity
import com.example.loja.R
import com.example.loja.databinding.ActivityLoginBinding
import com.google.android.material.textfield.TextInputEditText
import java.io.File
import java.security.MessageDigest

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding

    // Hash SHA-256 da senha mestra de emergência
    private val MASTER_HASH = sha256Static("22191978")

    override fun onCreate(savedInstanceState: Bundle?) {
        // Apply dark mode preference before setContentView
        val prefs = getSharedPreferences("loja_prefs", MODE_PRIVATE)
        val darkMode = prefs.getBoolean("dark_mode", false)
        AppCompatDelegate.setDefaultNightMode(
            if (darkMode) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        )

        super.onCreate(savedInstanceState)

        if (!prefs.getBoolean("login_enabled", false)) {
            goToMain()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val storeName = prefs.getString("store_name", "").takeIf { !it.isNullOrBlank() } ?: "Loja Plus Multi"
        binding.tvStoreName.text = storeName

        val logoPath = prefs.getString("store_logo_path", null)
        if (logoPath != null) {
            val file = File(logoPath)
            if (file.exists()) {
                val bmp = BitmapFactory.decodeFile(file.absolutePath)
                if (bmp != null) {
                    binding.ivLogo.setImageBitmap(bmp)
                    binding.ivLogo.imageTintList = null
                }
            }
        }

        binding.btnLogin.setOnClickListener { attemptLogin() }

        binding.etLoginPassword.setOnEditorActionListener { _, _, _ ->
            attemptLogin()
            true
        }

        binding.tvForgotPassword.setOnClickListener { showForgotPasswordDialog() }
    }

    private fun attemptLogin() {
        val prefs = getSharedPreferences("loja_prefs", MODE_PRIVATE)
        val user = binding.etLoginUser.text.toString().trim()
        val pass = binding.etLoginPassword.text.toString()

        val savedUser = prefs.getString("login_user", "") ?: ""
        val savedHash = prefs.getString("login_password_hash", "") ?: ""
        val inputHash = sha256(pass)

        val isCorrect = user == savedUser && inputHash == savedHash
        val isMaster  = inputHash == MASTER_HASH

        if (isCorrect || isMaster) {
            goToMain()
        } else {
            binding.tvLoginError.visibility = View.VISIBLE
            val shake = AnimationUtils.loadAnimation(this, R.anim.shake)
            binding.cardLogin.startAnimation(shake)
            binding.etLoginPassword.text?.clear()
        }
    }

    private fun showForgotPasswordDialog() {
        val prefs = getSharedPreferences("loja_prefs", MODE_PRIVATE)
        val question   = prefs.getString("security_question", "").orEmpty()
        val answerHash = prefs.getString("security_answer_hash", "").orEmpty()

        if (question.isBlank() || answerHash.isBlank()) {
            AlertDialog.Builder(this)
                .setTitle("Recuperação indisponível")
                .setMessage("Nenhuma pergunta secreta foi configurada.\n\nVocê precisa reinstalar o aplicativo para redefinir o acesso.")
                .setPositiveButton("OK", null)
                .show()
            return
        }

        val dialogView = LayoutInflater.from(this)
            .inflate(R.layout.dialog_forgot_password, null)
        val tvQuestion  = dialogView.findViewById<TextView>(R.id.tvSecurityQuestion)
        val etAnswer    = dialogView.findViewById<TextInputEditText>(R.id.etSecurityAnswer)
        val tvError     = dialogView.findViewById<TextView>(R.id.tvAnswerError)
        val btnConfirm  = dialogView.findViewById<Button>(R.id.btnConfirmAnswer)

        tvQuestion.text = question

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        btnConfirm.setOnClickListener {
            val typed = etAnswer.text.toString().trim().lowercase()
            if (sha256(typed) == answerHash) {
                dialog.dismiss()
                showResetPasswordDialog()
            } else {
                tvError.visibility = View.VISIBLE
                etAnswer.text?.clear()
                val shake = AnimationUtils.loadAnimation(this, R.anim.shake)
                etAnswer.startAnimation(shake)
            }
        }

        dialog.show()
    }

    private fun showResetPasswordDialog() {
        val dialogView = LayoutInflater.from(this)
            .inflate(R.layout.dialog_reset_password, null)
        val etNew     = dialogView.findViewById<TextInputEditText>(R.id.etNewPassword)
        val etConfirm = dialogView.findViewById<TextInputEditText>(R.id.etConfirmNewPassword)
        val tvError   = dialogView.findViewById<TextView>(R.id.tvResetError)
        val btnSave   = dialogView.findViewById<Button>(R.id.btnSaveNewPassword)

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        btnSave.setOnClickListener {
            val newPass = etNew.text.toString()
            val confirm = etConfirm.text.toString()
            when {
                newPass.length < 4 -> {
                    tvError.text = "A senha deve ter ao menos 4 caracteres"
                    tvError.visibility = View.VISIBLE
                }
                newPass != confirm -> {
                    tvError.text = "As senhas não conferem"
                    tvError.visibility = View.VISIBLE
                }
                else -> {
                    getSharedPreferences("loja_prefs", MODE_PRIVATE).edit()
                        .putString("login_password_hash", sha256(newPass))
                        .apply()
                    dialog.dismiss()
                    Toast.makeText(this, "✓ Senha redefinida com sucesso!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        dialog.show()
    }

    private fun goToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    fun sha256(input: String): String = sha256Static(input)

    companion object {
        fun sha256Static(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
