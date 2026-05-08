package com.example.loja.ui

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.loja.LojaApplication
import com.example.loja.R
import com.example.loja.data.model.Customer
import com.example.loja.data.model.Product
import com.example.loja.data.model.Sale
import com.example.loja.data.model.SaleItem
import com.example.loja.databinding.FragmentSalesListBinding
import com.example.loja.ui.adapter.SaleAdapter
import com.example.loja.viewmodel.MainViewModel
import com.example.loja.viewmodel.MainViewModelFactory
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

class SalesListFragment : Fragment() {
    private var _binding: FragmentSalesListBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: SaleAdapter

    private val viewModel: MainViewModel by viewModels {
        MainViewModelFactory((requireActivity().application as LojaApplication).repository)
    }

    private val currencyFormat = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))
    private val dateLabel = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR"))
    private var printWebView: WebView? = null
    private var currentSales: List<Sale> = emptyList()
    private var currentPeriodLabel: String = "Histórico"

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSalesListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = SaleAdapter { sale -> onSaleClicked(sale) }
        binding.rvSales.layoutManager = LinearLayoutManager(context)
        binding.rvSales.adapter = adapter

        viewModel.salesForRange.observe(viewLifecycleOwner) { sales ->
            currentSales = sales ?: emptyList()
            adapter.submitList(currentSales)
        }

        binding.btnPrintReport.setOnClickListener { printCurrentReport() }

        viewModel.todaySalesTotal.observe(viewLifecycleOwner) { total ->
            binding.tvTodayTotal.text = currencyFormat.format(total)
        }
        viewModel.todaySalesCount.observe(viewLifecycleOwner) { count ->
            binding.tvTodayCount.text = "$count ${if (count == 1) "venda" else "vendas"}"
        }
        viewModel.allTimeTotal.observe(viewLifecycleOwner) { total ->
            binding.tvAllTimeTotal.text = currencyFormat.format(total)
        }
        viewModel.allTimeCount.observe(viewLifecycleOwner) { count ->
            binding.tvAllTimeCount.text = "$count ${if (count == 1) "venda" else "vendas"}"
        }

        setupDateFilter()
    }

    // ── Filtro de data ────────────────────────────────────────────────────────

    private fun setupDateFilter() {
        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            when (checkedIds.firstOrNull()) {
                R.id.chipToday     -> applyDayFilter(0)
                R.id.chipYesterday -> applyDayFilter(-1)
                R.id.chipWeek      -> applyWeekFilter()
                else -> {
                    viewModel.clearSalesDateRange()
                    updatePeriodLabel("Histórico")
                }
            }
        }
        binding.btnPickDate.setOnClickListener { showDatePicker() }
    }

    private fun applyDayFilter(daysOffset: Int) {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, daysOffset)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val from = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59); cal.set(Calendar.MILLISECOND, 999)
        viewModel.setSalesDateRange(from, cal.timeInMillis)
        updatePeriodLabel(if (daysOffset == 0) "Hoje" else "Ontem")
    }

    private fun applyWeekFilter() {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -6)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        viewModel.setSalesDateRange(cal.timeInMillis, System.currentTimeMillis())
        updatePeriodLabel("Últimos 7 dias")
    }

    private fun showDatePicker() {
        val cal = Calendar.getInstance()
        DatePickerDialog(
            requireContext(),
            { _, year, month, day ->
                cal.set(year, month, day, 0, 0, 0); cal.set(Calendar.MILLISECOND, 0)
                val from = cal.timeInMillis
                cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59); cal.set(Calendar.MILLISECOND, 999)
                viewModel.setSalesDateRange(from, cal.timeInMillis)
                binding.chipGroupFilter.clearCheck()
                updatePeriodLabel(dateLabel.format(Date(from)))
            },
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun updatePeriodLabel(label: String) {
        currentPeriodLabel = label
        binding.tvHistoricoLabel.text = label
    }

    // ── Impressão do relatório ────────────────────────────────────────────────

    private fun printCurrentReport() {
        if (currentSales.isEmpty()) {
            Toast.makeText(context, "Nenhuma venda no período selecionado", Toast.LENGTH_SHORT).show()
            return
        }
        val prefs = requireContext().getSharedPreferences("loja_prefs", Context.MODE_PRIVATE)
        val storeName    = prefs.getString("store_name", "Loja Plus Multi") ?: "Loja Plus Multi"
        val storePhone   = prefs.getString("store_phone", "") ?: ""
        val storeAddress = prefs.getString("store_address", "") ?: ""
        val html = buildReportHtml(storeName, storePhone, storeAddress)
        printReport(html)
    }

    private fun buildReportHtml(storeName: String, phone: String, address: String): String {
        val dtFmt  = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR"))
        val nowStr = dtFmt.format(Date())
        val grandTotal = currentSales.sumOf { it.totalAmount }

        return buildString {
            append("""
                <!DOCTYPE html><html><head><meta charset="UTF-8">
                <style>
                  *{margin:0;padding:0;box-sizing:border-box}
                  body{font-family:'Courier New',monospace;font-size:10pt;color:#000}
                  .w{max-width:100%;padding:6mm}
                  .c{text-align:center}.r{text-align:right}.b{font-weight:bold}
                  .dash{border-top:1px dashed #000;margin:6px 0}
                  table{width:100%;border-collapse:collapse;margin-top:6px}
                  th{border-bottom:1px solid #000;padding:4px 2px;font-size:9pt}
                  td{padding:3px 2px;font-size:9pt;border-bottom:1px dotted #ccc}
                  .tot{font-size:12pt;font-weight:bold}
                  .sub{color:#555;font-size:8pt}
                </style></head><body><div class="w">
            """.trimIndent())

            // Cabeçalho
            append("<p class='c b' style='font-size:13pt'>$storeName</p>")
            if (phone.isNotBlank())   append("<p class='c'>Tel: $phone</p>")
            if (address.isNotBlank()) append("<p class='c'>$address</p>")
            append("<div class='dash'></div>")
            append("<p class='c b'>RELATÓRIO DE VENDAS</p>")
            append("<p class='c'>Período: $currentPeriodLabel</p>")
            append("<p class='c sub'>Gerado em: $nowStr</p>")
            append("<div class='dash'></div>")

            // Tabela de vendas
            append("<table>")
            append("<tr><th>#</th><th>Data / Hora</th><th>Pagamento</th><th class='r'>Total</th></tr>")
            currentSales.forEachIndexed { idx, sale ->
                val dt    = dtFmt.format(Date(sale.date))
                val total = currencyFormat.format(sale.totalAmount)
                append("<tr>")
                append("<td>${idx + 1}</td>")
                append("<td>$dt</td>")
                append("<td>${sale.paymentMethod}</td>")
                append("<td class='r'>$total</td>")
                append("</tr>")
            }
            append("</table>")

            // Rodapé com totais
            append("<div class='dash'></div>")
            append("<table>")
            append("<tr><td class='b'>Total de vendas</td><td class='r b'>${currentSales.size}</td></tr>")
            append("<tr><td class='b tot'>TOTAL GERAL</td><td class='r b tot'>${currencyFormat.format(grandTotal)}</td></tr>")
            append("</table>")
            append("<div class='dash'></div>")
            append("<p class='c sub' style='margin-top:8px'>*** Documento não fiscal ***</p>")
            append("</div></body></html>")
        }
    }

    private fun printReport(html: String) {
        val wv = WebView(requireContext())
        printWebView = wv
        wv.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val pm = requireContext().getSystemService(Context.PRINT_SERVICE) as PrintManager
                pm.print(
                    "Relatório $currentPeriodLabel",
                    view.createPrintDocumentAdapter("Relatório de Vendas"),
                    PrintAttributes.Builder().build()
                )
            }
        }
        wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    // ── Clique na venda → cupom ───────────────────────────────────────────────

    private fun onSaleClicked(sale: Sale) {
        viewModel.loadSaleDetails(sale.id, sale.customerId) { items, productMap, customer ->
            if (isAdded) showReceiptDialog(sale, items, productMap, customer)
        }
    }

    private fun showReceiptDialog(
        sale: Sale,
        items: List<SaleItem>,
        productMap: Map<Long, Product>,
        customer: Customer?
    ) {
        val prefs = requireContext().getSharedPreferences("loja_prefs", Context.MODE_PRIVATE)
        val storeName = prefs.getString("store_name", "Loja Plus Multi") ?: "Loja Plus Multi"

        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_receipt, null)
        val tvDetails = dialogView.findViewById<android.widget.TextView>(R.id.tvReceiptDetails)
        val tvTotal   = dialogView.findViewById<android.widget.TextView>(R.id.tvReceiptTotal)
        val btnOk      = dialogView.findViewById<android.widget.Button>(R.id.btnReceiptOk)
        val btnPrint   = dialogView.findViewById<android.widget.Button>(R.id.btnPrintReceipt)
        val btnShare   = dialogView.findViewById<android.widget.Button>(R.id.btnShareReceipt)
        val btnCancel  = dialogView.findViewById<android.widget.Button>(R.id.btnCancelSale)

        tvDetails.text = buildReceiptText(sale, items, productMap, customer)
        tvTotal.text = buildString {
            if (sale.discountAmount > 0) {
                appendLine("Subtotal: ${currencyFormat.format(sale.totalAmount + sale.discountAmount)}")
                appendLine("Desconto: - ${currencyFormat.format(sale.discountAmount)}")
            }
            append("TOTAL: ${currencyFormat.format(sale.totalAmount)}")
        }

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()

        // Mostra cancelar só se venda estiver ativa
        if (sale.status == "CANCELLED") {
            btnCancel?.visibility = android.view.View.GONE
        } else {
            btnCancel?.visibility = android.view.View.VISIBLE
        }

        btnOk.setOnClickListener { dialog.dismiss() }

        btnCancel?.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Cancelar venda?")
                .setMessage("O estoque dos produtos será restaurado.\n\nEsta ação não pode ser desfeita.")
                .setPositiveButton("Cancelar venda") { _, _ ->
                    viewModel.cancelSale(sale.id) {
                        if (isAdded) {
                            dialog.dismiss()
                            Toast.makeText(context, "Venda cancelada e estoque restaurado", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .setNegativeButton("Voltar", null)
                .show()
        }

        btnShare.setOnClickListener {
            val text = buildString {
                appendLine(storeName)
                appendLine(tvDetails.text)
                appendLine(tvTotal.text)
                appendLine("\nObrigado pela preferência!")
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Cupom — $storeName")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            startActivity(Intent.createChooser(intent, "Compartilhar Cupom"))
        }

        btnPrint.setOnClickListener {
            val html = buildReceiptHtml(storeName, prefs, sale, items, productMap, customer)
            printCupom(html)
        }

        dialog.show()
    }

    // ── Geração do cupom ──────────────────────────────────────────────────────

    private fun buildReceiptText(
        sale: Sale,
        items: List<SaleItem>,
        productMap: Map<Long, Product>,
        customer: Customer?
    ): String = buildString {
        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(sale.date))
        appendLine("Data: $dateStr")
        appendLine("Pgto: ${sale.paymentMethod}")
        if (customer != null) appendLine("Cliente: ${customer.name}")
        appendLine()
        appendLine("ITENS:")
        items.forEach { item ->
            val name = productMap[item.productId]?.name ?: "Produto #${item.productId}"
            val itemTotal = item.unitPrice * item.quantity
            appendLine("${item.quantity}x $name")
            appendLine("   ${currencyFormat.format(item.unitPrice)} = ${currencyFormat.format(itemTotal)}")
        }
    }

    private fun buildReceiptHtml(
        storeName: String,
        prefs: android.content.SharedPreferences,
        sale: Sale,
        items: List<SaleItem>,
        productMap: Map<Long, Product>,
        customer: Customer?
    ): String {
        val storePhone   = prefs.getString("store_phone", "") ?: ""
        val storeAddress = prefs.getString("store_address", "") ?: ""
        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date(sale.date))

        return buildString {
            append("""
                <!DOCTYPE html><html><head><meta charset="UTF-8">
                <style>
                  *{margin:0;padding:0;box-sizing:border-box}
                  body{font-family:'Courier New',monospace;font-size:11pt;color:#000;background:#fff}
                  .w{max-width:80mm;margin:0 auto;padding:4mm}
                  .c{text-align:center}.b{font-weight:bold}
                  .dash{border-top:1px dashed #000;margin:6px 0}
                  .row{display:flex;justify-content:space-between;margin:2px 0}
                  .sub{font-size:9pt;color:#555;padding-left:8px}
                  .tot{font-size:14pt;font-weight:bold}
                </style></head><body><div class="w">
            """.trimIndent())
            append("<p class='c b'>$storeName</p>")
            if (storePhone.isNotBlank())   append("<p class='c'>Tel: $storePhone</p>")
            if (storeAddress.isNotBlank()) append("<p class='c'>$storeAddress</p>")
            append("<p class='c'>$dateStr</p>")
            append("<div class='dash'></div>")
            append("<p class='c b'>*** CUPOM NÃO FISCAL ***</p>")
            append("<div class='dash'></div>")
            items.forEach { item ->
                val name = productMap[item.productId]?.name ?: "Produto #${item.productId}"
                val itemTotal = item.unitPrice * item.quantity
                append("<div class='row'><span>${item.quantity}x $name</span><span>${currencyFormat.format(itemTotal)}</span></div>")
                append("<div class='sub'>${currencyFormat.format(item.unitPrice)} un</div>")
            }
            append("<div class='dash'></div>")
            append("<div class='row tot'><span>TOTAL</span><span>${currencyFormat.format(sale.totalAmount)}</span></div>")
            append("<div class='dash'></div>")
            append("<p>Pagamento: ${sale.paymentMethod}</p>")
            if (customer != null) append("<p>Cliente: ${customer.name}</p>")
            append("<div class='dash'></div>")
            append("<p class='c'>Obrigado pela preferência!</p>")
            append("</div></body></html>")
        }
    }

    private fun printCupom(html: String) {
        val wv = WebView(requireContext())
        printWebView = wv
        wv.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val pm = requireContext().getSystemService(Context.PRINT_SERVICE) as PrintManager
                val adapter = view.createPrintDocumentAdapter("Cupom de Venda")
                pm.print("Cupom", adapter, PrintAttributes.Builder().build())
            }
        }
        wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        printWebView?.destroy()
        printWebView = null
        _binding = null
    }
}
