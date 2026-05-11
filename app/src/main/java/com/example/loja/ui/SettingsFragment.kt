package com.example.loja.ui

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import java.security.MessageDigest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.example.loja.LojaApplication
import com.example.loja.R
import com.example.loja.databinding.FragmentSettingsBinding
import com.example.loja.viewmodel.MainViewModel
import com.example.loja.viewmodel.MainViewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

class SettingsFragment : Fragment() {
    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by viewModels {
        MainViewModelFactory((requireActivity().application as LojaApplication).repository)
    }

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) copyImageToInternal(uri)?.let { path ->
            requireContext().getSharedPreferences("loja_prefs", Context.MODE_PRIVATE)
                .edit().putString("store_logo_path", path).apply()
            loadLogoPreview(path)
        }
    }

    private val pickBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmAndRestore(uri)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val prefs = requireContext().getSharedPreferences("loja_prefs", Context.MODE_PRIVATE)

        // ── Perfil ──────────────────────────────────────────────────────────────
        binding.etStoreName.setText(prefs.getString("store_name", ""))
        binding.etStorePhone.setText(prefs.getString("store_phone", ""))
        binding.etStoreAddress.setText(prefs.getString("store_address", ""))
        binding.etLowStockThreshold.setText(prefs.getInt("low_stock_threshold", 5).toString())
        loadLogoPreview(prefs.getString("store_logo_path", null))

        binding.cardLogoPreview.setOnClickListener { pickImage.launch("image/*") }

        binding.btnSaveStoreProfile.setOnClickListener {
            val name = binding.etStoreName.text.toString().trim()
            if (name.isBlank()) { binding.etStoreName.error = "Informe o nome da loja"; return@setOnClickListener }
            prefs.edit()
                .putString("store_name", name)
                .putString("store_phone", binding.etStorePhone.text.toString().trim())
                .putString("store_address", binding.etStoreAddress.text.toString().trim())
                .apply()
            Toast.makeText(context, "Perfil salvo!", Toast.LENGTH_SHORT).show()
        }

        // ── Aparência ───────────────────────────────────────────────────────────
        binding.switchDarkMode.isChecked = prefs.getBoolean("dark_mode", false)
        binding.switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("dark_mode", isChecked).apply()
            AppCompatDelegate.setDefaultNightMode(
                if (isChecked) AppCompatDelegate.MODE_NIGHT_YES
                else AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            )
        }

        // ── Alertas ─────────────────────────────────────────────────────────────
        binding.btnSaveAlerts.setOnClickListener {
            val threshold = binding.etLowStockThreshold.text.toString().toIntOrNull()
            if (threshold == null || threshold < 0) {
                binding.etLowStockThreshold.error = "Valor inválido"; return@setOnClickListener
            }
            prefs.edit().putInt("low_stock_threshold", threshold).apply()
            Toast.makeText(context, "Limite de alerta salvo!", Toast.LENGTH_SHORT).show()
        }

        // ── Backup ──────────────────────────────────────────────────────────────
        binding.btnExportBackup.setOnClickListener { exportBackup() }
        binding.btnImportBackup.setOnClickListener { pickBackup.launch(arrayOf("application/json", "*/*")) }

        // ── Segurança ────────────────────────────────────────────────────────────
        setupSecuritySection(prefs)

        // ── Sobre ───────────────────────────────────────────────────────────────
        binding.tvDbInfo.text = "Banco de dados: versão 5 | Dados armazenados localmente"

        binding.tvDevWebsite.setOnClickListener {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.websistemasbr.com")))
        }
        binding.tvDevPhone.setOnClickListener {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:+5535999037763")))
        }
    }

    private fun setupSecuritySection(prefs: android.content.SharedPreferences) {
        val loginEnabled = prefs.getBoolean("login_enabled", false)
        binding.switchLoginEnabled.isChecked = loginEnabled
        binding.layoutLoginFields.visibility = if (loginEnabled) View.VISIBLE else View.GONE

        // Pré-preenche usuário e pergunta secreta se já configurado
        if (loginEnabled) {
            binding.etLoginUserSetup.setText(prefs.getString("login_user", ""))
            binding.etSecurityQuestion.setText(prefs.getString("security_question", ""))
        }

        binding.switchLoginEnabled.setOnCheckedChangeListener { _, isChecked ->
            if (!isChecked && prefs.getBoolean("login_enabled", false)) {
                AlertDialog.Builder(requireContext())
                    .setTitle("Desativar proteção?")
                    .setMessage("O aplicativo ficará sem senha de acesso.\n\nDeseja continuar?")
                    .setPositiveButton("Desativar") { _, _ ->
                        prefs.edit()
                            .putBoolean("login_enabled", false)
                            .remove("login_user")
                            .remove("login_password_hash")
                            .apply()
                        binding.layoutLoginFields.visibility = View.GONE
                        binding.etLoginUserSetup.text?.clear()
                        binding.etLoginPasswordSetup.text?.clear()
                        binding.etLoginPasswordConfirmSetup.text?.clear()
                        binding.etSecurityQuestion.text?.clear()
                        binding.etSecurityAnswer.text?.clear()
                        Toast.makeText(context, "Proteção por senha removida", Toast.LENGTH_SHORT).show()
                    }
                    .setNegativeButton("Cancelar") { _, _ ->
                        binding.switchLoginEnabled.isChecked = true
                    }
                    .show()
            } else if (isChecked) {
                binding.layoutLoginFields.visibility = View.VISIBLE
            } else {
                binding.layoutLoginFields.visibility = View.GONE
            }
        }

        binding.btnSaveLogin.setOnClickListener {
            val user     = binding.etLoginUserSetup.text.toString().trim()
            val pass     = binding.etLoginPasswordSetup.text.toString()
            val confirm  = binding.etLoginPasswordConfirmSetup.text.toString()
            val question = binding.etSecurityQuestion.text.toString().trim()
            val answer   = binding.etSecurityAnswer.text.toString().trim()

            when {
                user.isBlank() -> {
                    binding.etLoginUserSetup.error = "Informe o usuário"
                    binding.etLoginUserSetup.requestFocus()
                }
                pass.length < 4 -> {
                    binding.etLoginPasswordSetup.error = "Senha deve ter ao menos 4 caracteres"
                    binding.etLoginPasswordSetup.requestFocus()
                }
                pass != confirm -> {
                    binding.etLoginPasswordConfirmSetup.error = "As senhas não conferem"
                    binding.etLoginPasswordConfirmSetup.requestFocus()
                }
                question.isBlank() -> {
                    binding.etSecurityQuestion.error = "Informe a pergunta secreta"
                    binding.etSecurityQuestion.requestFocus()
                }
                answer.isBlank() -> {
                    binding.etSecurityAnswer.error = "Informe a resposta"
                    binding.etSecurityAnswer.requestFocus()
                }
                else -> {
                    prefs.edit()
                        .putBoolean("login_enabled", true)
                        .putString("login_user", user)
                        .putString("login_password_hash", sha256(pass))
                        .putString("security_question", question)
                        .putString("security_answer_hash", sha256(answer.lowercase()))
                        .apply()
                    binding.etLoginPasswordSetup.text?.clear()
                    binding.etLoginPasswordConfirmSetup.text?.clear()
                    binding.etSecurityAnswer.text?.clear()
                    Toast.makeText(context, "✓ Acesso configurado com sucesso!", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    // ── Logo ──────────────────────────────────────────────────────────────────

    private fun copyImageToInternal(uri: Uri): String? = try {
        val dir = File(requireContext().filesDir, "logos").also { it.mkdirs() }
        val dest = File(dir, "store_logo.jpg")
        requireContext().contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        }
        dest.absolutePath
    } catch (e: Exception) { null }

    private fun loadLogoPreview(path: String?) {
        if (path != null) {
            val file = File(path)
            if (file.exists()) {
                val bmp = BitmapFactory.decodeFile(file.absolutePath)
                if (bmp != null) {
                    binding.ivLogoPreview.setImageBitmap(bmp)
                    binding.ivLogoPreview.imageTintList = null
                    return
                }
            }
        }
        binding.ivLogoPreview.setImageResource(R.drawable.ic_info)
        binding.ivLogoPreview.setColorFilter(requireContext().getColor(R.color.primary_orange))
    }

    // ── Exportar Backup ───────────────────────────────────────────────────────

    private fun exportBackup() {
        binding.btnExportBackup.isEnabled = false
        binding.btnExportBackup.text = "Gerando..."

        viewModel.exportAllData { json ->
            if (!isAdded) return@exportAllData
            try {
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                val dir = File(requireContext().cacheDir, "backups").also { it.mkdirs() }
                val file = File(dir, "loja_backup_$timestamp.json")
                file.writeText(json)

                val uri = FileProvider.getUriForFile(
                    requireContext(), "${requireContext().packageName}.provider", file
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "*/*"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Backup Loja — $timestamp")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(intent, "Compartilhar Backup"))
            } catch (e: Exception) {
                Toast.makeText(context, "Erro ao gerar backup: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                binding.btnExportBackup.isEnabled = true
                binding.btnExportBackup.text = "EXPORTAR"
            }
        }
    }

    // ── Restaurar Backup ──────────────────────────────────────────────────────

    private fun confirmAndRestore(uri: Uri) {
        AlertDialog.Builder(requireContext())
            .setTitle("Restaurar Backup")
            .setMessage("Atenção: todos os dados atuais serão SUBSTITUÍDOS pelos dados do backup.\n\nDeseja continuar?")
            .setPositiveButton("Restaurar") { _, _ -> doRestore(uri) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun doRestore(uri: Uri) {
        binding.btnImportBackup.isEnabled = false
        binding.btnImportBackup.text = "Restaurando..."

        lifecycleScope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    requireContext().contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.readText()
                } ?: throw Exception("Não foi possível ler o arquivo")

                viewModel.importAllData(json) { success, message ->
                    if (!isAdded) return@importAllData
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    binding.btnImportBackup.isEnabled = true
                    binding.btnImportBackup.text = "RESTAURAR"
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Erro: ${e.message}", Toast.LENGTH_LONG).show()
                binding.btnImportBackup.isEnabled = true
                binding.btnImportBackup.text = "RESTAURAR"
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
