package com.example.loja.ui

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.viewModels
import com.example.loja.LojaApplication
import com.example.loja.R
import com.example.loja.data.model.CashSession
import com.example.loja.databinding.FragmentCaixaBinding
import com.example.loja.viewmodel.MainViewModel
import com.example.loja.viewmodel.MainViewModelFactory
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

class CaixaFragment : BottomSheetDialogFragment() {

    private var _binding: FragmentCaixaBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by viewModels {
        MainViewModelFactory((requireActivity().application as LojaApplication).repository)
    }

    private val currencyFormat = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))
    private val dtFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR"))

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCaixaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.activeCashSession.observe(viewLifecycleOwner) { session ->
            if (session == null) showClosedUI() else showOpenUI(session)
        }

        binding.btnOpenCaixa.setOnClickListener {
            val balance = binding.etOpeningBalance.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
            viewModel.openCashSession(balance)
            Toast.makeText(context, "✓ Caixa aberto!", Toast.LENGTH_SHORT).show()
        }

        binding.btnCloseCaixa.setOnClickListener { confirmClose() }
    }

    private fun showClosedUI() {
        binding.tvCaixaStatus.text = "FECHADO"
        binding.tvCaixaStatus.setBackgroundResource(R.drawable.bg_cancelled_badge)
        binding.cardOpen.visibility = View.VISIBLE
        binding.cardSession.visibility = View.GONE
    }

    private fun showOpenUI(session: CashSession) {
        binding.tvCaixaStatus.text = "ABERTO"
        binding.tvCaixaStatus.backgroundTintList =
            android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#388E3C"))
        binding.cardOpen.visibility = View.GONE
        binding.cardSession.visibility = View.VISIBLE

        val openedStr = dtFormat.format(Date(session.openedAt))
        binding.tvSessionInfo.text = "Aberto em: $openedStr\nFundo de caixa: ${currencyFormat.format(session.openingBalance)}"

        viewModel.getCompletedSalesFrom(session.openedAt) { sales ->
            if (!isAdded) return@getCompletedSalesFrom
            val totalSales  = sales.sumOf { it.totalAmount }
            val byMethod    = sales.groupBy { it.paymentMethod }
            val cashTotal   = byMethod.filterKeys { it.contains("Dinheiro", ignoreCase = true) }.values.flatten().sumOf { it.totalAmount }
            val expectedCash = session.openingBalance + cashTotal

            binding.tvSalesSummary.text = buildString {
                appendLine("── Vendas do período ──────────────")
                appendLine("Total de vendas: ${sales.size}")
                appendLine("Faturamento:     ${currencyFormat.format(totalSales)}")
                appendLine()
                appendLine("── Por forma de pagamento ─────────")
                byMethod.forEach { (method, list) ->
                    val label = method.take(18).padEnd(20)
                    appendLine("$label ${currencyFormat.format(list.sumOf { it.totalAmount })}")
                }
                appendLine()
                appendLine("── Dinheiro em caixa ──────────────")
                appendLine("Fundo inicial:   ${currencyFormat.format(session.openingBalance)}")
                appendLine("Vendas dinheiro: ${currencyFormat.format(cashTotal)}")
                append("Esperado em cx:  ${currencyFormat.format(expectedCash)}")
            }
        }
    }

    private fun confirmClose() {
        val session = viewModel.activeCashSession.value ?: return
        val closingStr = binding.etClosingBalance.text.toString().replace(",", ".").toDoubleOrNull()

        if (closingStr == null) {
            binding.etClosingBalance.error = "Informe o valor em caixa"
            return
        }

        val sales = mutableListOf<com.example.loja.data.model.Sale>()
        viewModel.getCompletedSalesFrom(session.openedAt) { list ->
            if (!isAdded) return@getCompletedSalesFrom
            val cashTotal    = list.filter { it.paymentMethod.contains("Dinheiro", ignoreCase = true) }.sumOf { it.totalAmount }
            val expectedCash = session.openingBalance + cashTotal
            val difference   = closingStr - expectedCash
            val diffStr      = if (difference >= 0) "+${currencyFormat.format(difference)}" else currencyFormat.format(difference)

            val notes = "Vendas: ${list.size} | Faturamento: ${currencyFormat.format(list.sumOf { it.totalAmount })} | Diferença caixa: $diffStr"

            viewModel.closeCashSession(session.id, closingStr, notes) {
                if (isAdded) {
                    showCloseReport(session, list, closingStr, expectedCash, difference)
                }
            }
        }
    }

    private fun showCloseReport(
        session: CashSession,
        sales: List<com.example.loja.data.model.Sale>,
        actualCash: Double,
        expectedCash: Double,
        difference: Double
    ) {
        val total    = sales.sumOf { it.totalAmount }
        val byMethod = sales.groupBy { it.paymentMethod }
        val diffStr  = if (difference >= 0) "+${currencyFormat.format(difference)}" else currencyFormat.format(difference)
        val diffColor = if (difference >= 0) "#388E3C" else "#D32F2F"

        val msg = buildString {
            appendLine("✓ Caixa fechado com sucesso!")
            appendLine()
            appendLine("Período: ${dtFormat.format(Date(session.openedAt))} → ${dtFormat.format(Date())}")
            appendLine()
            appendLine("Vendas realizadas: ${sales.size}")
            appendLine("Faturamento total: ${currencyFormat.format(total)}")
            appendLine()
            byMethod.forEach { (method, list) ->
                appendLine("${method}: ${currencyFormat.format(list.sumOf { it.totalAmount })}")
            }
            appendLine()
            appendLine("Esperado em caixa: ${currencyFormat.format(expectedCash)}")
            appendLine("Encontrado em cx:  ${currencyFormat.format(actualCash)}")
            appendLine("Diferença: $diffStr")
        }

        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Relatório de Fechamento")
            .setMessage(msg)
            .setPositiveButton("OK") { _, _ -> dismiss() }
            .setCancelable(false)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
