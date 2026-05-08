package com.example.loja.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.loja.LojaApplication
import com.example.loja.R
import com.example.loja.data.model.CartItem
import com.example.loja.data.model.Customer
import com.example.loja.data.model.Product
import com.example.loja.databinding.FragmentPosBinding
import com.example.loja.ui.adapter.CartAdapter
import com.example.loja.viewmodel.MainViewModel
import com.example.loja.viewmodel.MainViewModelFactory
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

class PosFragment : Fragment() {
    private var _binding: FragmentPosBinding? = null
    private val binding get() = _binding!!
    private lateinit var cartAdapter: CartAdapter

    private val viewModel: MainViewModel by viewModels {
        MainViewModelFactory((requireActivity().application as LojaApplication).repository)
    }

    private val currencyFormat = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))

    private var products: List<Product> = emptyList()
    private var customers: List<Customer> = emptyList()
    private var gorjetaPercent: Int = 0
    private var gorjetaAmount: Double = 0.0
    private var discountAmount: Double = 0.0
    private var printWebView: WebView? = null

    private val barcodeScanLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val barcode = result.data?.getStringExtra(BarcodeScannerActivity.EXTRA_BARCODE)
                if (!barcode.isNullOrBlank()) handleBarcodeResult(barcode)
            }
        }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPosBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupObservers()
        setupSearch()

        binding.btnFinishSale.setOnClickListener {
            if (viewModel.cartItems.value.isNullOrEmpty()) {
                Toast.makeText(context, "O carrinho está vazio!", Toast.LENGTH_SHORT).show()
            } else {
                showGorjetaDialog(viewModel.totalCartAmount.value ?: 0.0)
            }
        }
        binding.fabAddProductToCart.setOnClickListener { showProductSelectionDialog() }
        binding.btnSelectCustomer.setOnClickListener { showCustomerSelectionDialog() }
        binding.btnClearCustomer.setOnClickListener { viewModel.selectCustomer(null) }
        binding.btnScanBarcode.setOnClickListener {
            barcodeScanLauncher.launch(Intent(requireContext(), BarcodeScannerActivity::class.java))
        }
        binding.btnAddDiscount.setOnClickListener { showDiscountDialog() }
        binding.btnRemoveDiscount.setOnClickListener { clearDiscount() }
    }

    private fun setupRecyclerView() {
        cartAdapter = CartAdapter(
            onAddClick = { item -> viewModel.addProductToCart(item.product, 1) },
            onRemoveClick = { item -> viewModel.removeProductFromCart(item.product) }
        )
        binding.rvCart.layoutManager = LinearLayoutManager(context)
        binding.rvCart.adapter = cartAdapter
    }

    private fun setupObservers() {
        viewModel.cartItems.observe(viewLifecycleOwner) { items ->
            cartAdapter.submitList(items)
            val isEmpty = items.isNullOrEmpty()
            binding.layoutEmptyCart.visibility = if (isEmpty) View.VISIBLE else View.GONE
            binding.rvCart.visibility = if (isEmpty) View.GONE else View.VISIBLE
            val count = items?.sumOf { it.quantity } ?: 0
            binding.tvItemCount.text = if (count == 0) "0 itens" else "$count ${if (count == 1) "item" else "itens"}"
            binding.tvItemsLabel.text = if (count == 0) "Nenhum item" else "$count ${if (count == 1) "item no carrinho" else "itens no carrinho"}"
        }
        viewModel.totalCartAmount.observe(viewLifecycleOwner) { total ->
            refreshTotalDisplay(total)
        }
        viewModel.selectedCustomer.observe(viewLifecycleOwner) { customer ->
            if (customer != null) {
                binding.tvSelectedCustomer.text = customer.name
                binding.tvSelectedCustomer.setTextColor(requireContext().getColor(R.color.primary_orange))
                binding.btnClearCustomer.visibility = View.VISIBLE
            } else {
                binding.tvSelectedCustomer.text = "Selecionar Cliente (Opcional)"
                binding.tvSelectedCustomer.setTextColor(
                    requireContext().getColor(android.R.color.tab_indicator_text)
                )
                binding.btnClearCustomer.visibility = View.GONE
            }
        }
        viewModel.allProducts.observe(viewLifecycleOwner) { list ->
            products = list ?: emptyList()
        }
        viewModel.allCustomers.observe(viewLifecycleOwner) { list ->
            customers = list ?: emptyList()
        }
    }

    // ── Busca + scanner ───────────────────────────────────────────────────────

    private fun setupSearch() {
        binding.etProductSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val query = binding.etProductSearch.text.toString().trim()
                handleSearchQuery(query)
                true
            } else false
        }

        binding.etProductSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val query = s.toString().trim()
                if (query.length >= 3) {
                    val barcodeMatch = products.find { it.barcode == query }
                    if (barcodeMatch != null) {
                        handleBarcodeResult(query)
                    }
                }
            }
        })
    }

    private fun handleSearchQuery(query: String) {
        if (query.isBlank()) {
            showProductSelectionDialog()
            return
        }
        val barcodeMatch = products.find { it.barcode == query }
        if (barcodeMatch != null) {
            handleBarcodeResult(query)
            return
        }
        val filtered = products.filter {
            it.name.contains(query, ignoreCase = true) ||
            it.barcode?.contains(query, ignoreCase = true) == true
        }
        if (filtered.isEmpty()) {
            Toast.makeText(context, "Nenhum produto encontrado: \"$query\"", Toast.LENGTH_SHORT).show()
            return
        }
        showFilteredProductDialog(filtered)
    }

    private fun handleBarcodeResult(barcode: String) {
        val match = products.find { it.barcode == barcode }
        binding.etProductSearch.text?.clear()
        if (match == null) {
            Toast.makeText(context, "Código não encontrado: $barcode", Toast.LENGTH_LONG).show()
            return
        }
        if (match.stockQuantity <= 0) {
            Toast.makeText(context, "${match.name} — sem estoque!", Toast.LENGTH_SHORT).show()
            return
        }
        viewModel.addProductToCart(match, 1)
        Toast.makeText(context, "✓ ${match.name}", Toast.LENGTH_SHORT).show()
    }

    // ── Gorjeta ───────────────────────────────────────────────────────────────

    private fun showGorjetaDialog(subtotal: Double) {
        val options = arrayOf(
            "Sem gorjeta  (0%)",
            "5%   —   ${currencyFormat.format(subtotal * 0.05)}",
            "10%  —  ${currencyFormat.format(subtotal * 0.10)}",
            "15%  —  ${currencyFormat.format(subtotal * 0.15)}",
            "Personalizado..."
        )
        val currentIndex = when (gorjetaPercent) { 5 -> 1; 10 -> 2; 15 -> 3; else -> 0 }
        AlertDialog.Builder(requireContext())
            .setTitle("Gorjeta do Garçom")
            .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                dialog.dismiss()
                when (which) {
                    0 -> { gorjetaPercent = 0;  gorjetaAmount = 0.0;              showPaymentMethodDialog() }
                    1 -> { gorjetaPercent = 5;  gorjetaAmount = subtotal * 0.05;  showPaymentMethodDialog() }
                    2 -> { gorjetaPercent = 10; gorjetaAmount = subtotal * 0.10;  showPaymentMethodDialog() }
                    3 -> { gorjetaPercent = 15; gorjetaAmount = subtotal * 0.15;  showPaymentMethodDialog() }
                    4 -> showCustomGorjetaDialog(subtotal)
                }
            }
            .setNegativeButton("Pular") { _, _ ->
                gorjetaPercent = 0; gorjetaAmount = 0.0
                showPaymentMethodDialog()
            }
            .show()
    }

    private fun showCustomGorjetaDialog(subtotal: Double) {
        val input = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = "Ex: 12"
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Gorjeta personalizada (%)")
            .setView(input)
            .setPositiveButton("Confirmar") { _, _ ->
                val pct = input.text.toString().toIntOrNull()?.coerceIn(0, 100) ?: 0
                gorjetaPercent = pct
                gorjetaAmount = subtotal * pct / 100.0
                showPaymentMethodDialog()
            }
            .setNegativeButton("Cancelar") { _, _ ->
                gorjetaPercent = 0; gorjetaAmount = 0.0
                showPaymentMethodDialog()
            }
            .show()
    }

    // ── Seleção de produto e cliente ──────────────────────────────────────────

    private fun showProductSelectionDialog() = showFilteredProductDialog(products)

    private fun showFilteredProductDialog(list: List<Product>) {
        if (list.isEmpty()) {
            Toast.makeText(context, "Nenhum produto cadastrado!", Toast.LENGTH_LONG).show()
            return
        }
        val available = list.filter { it.stockQuantity > 0 }
        val outOfStock = list.filter { it.stockQuantity <= 0 }

        val entries = mutableListOf<Pair<String, Product?>>()
        available.forEach { p ->
            entries.add("${p.name} — ${currencyFormat.format(p.price)}  [${p.stockQuantity} un]" to p)
        }
        if (outOfStock.isNotEmpty()) {
            entries.add("── Sem estoque ──" to null)
            outOfStock.forEach { p -> entries.add("${p.name} (sem estoque)" to null) }
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Selecionar Produto")
            .setItems(entries.map { it.first }.toTypedArray()) { _, which ->
                entries[which].second?.let { showQuantityDialog(it) }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showQuantityDialog(product: Product) {
        val input = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("1")
            setSelectAllOnFocus(true)
        }
        AlertDialog.Builder(requireContext())
            .setTitle(product.name)
            .setMessage("Estoque: ${product.stockQuantity} un  •  ${currencyFormat.format(product.price)}")
            .setView(input)
            .setPositiveButton("Adicionar") { _, _ ->
                val qty = input.text.toString().toIntOrNull() ?: 1
                when {
                    qty <= 0 -> Toast.makeText(context, "Quantidade inválida", Toast.LENGTH_SHORT).show()
                    qty > product.stockQuantity -> Toast.makeText(context, "Estoque insuficiente! Disponível: ${product.stockQuantity}", Toast.LENGTH_LONG).show()
                    else -> viewModel.addProductToCart(product, qty)
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showCustomerSelectionDialog() {
        if (customers.isEmpty()) {
            Toast.makeText(context, "Nenhum cliente cadastrado! Vá em 'Clientes' primeiro.", Toast.LENGTH_LONG).show()
            return
        }
        val names = customers.map {
            "${it.name}${if (!it.phone.isNullOrBlank()) " — ${it.phone}" else ""}"
        }.toTypedArray()

        AlertDialog.Builder(requireContext())
            .setTitle("Selecionar Cliente")
            .setItems(names) { _, which -> viewModel.selectCustomer(customers[which]) }
            .setNeutralButton("Consumidor Final") { _, _ -> viewModel.selectCustomer(null) }
            .show()
    }

    // ── Desconto ──────────────────────────────────────────────────────────────

    private fun showDiscountDialog() {
        val subtotal = viewModel.totalCartAmount.value ?: 0.0
        if (subtotal <= 0) return

        val options = arrayOf("Desconto em %", "Desconto em R$")
        AlertDialog.Builder(requireContext())
            .setTitle("Tipo de desconto")
            .setItems(options) { _, which ->
                val input = EditText(requireContext()).apply {
                    inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                    hint = if (which == 0) "Ex: 10" else "Ex: 5,00"
                }
                val container = LinearLayout(requireContext()).apply {
                    setPadding(60, 20, 60, 0); addView(input)
                }
                AlertDialog.Builder(requireContext())
                    .setTitle(if (which == 0) "Desconto em %" else "Desconto em R$")
                    .setView(container)
                    .setPositiveButton("Aplicar") { _, _ ->
                        val value = input.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
                        val newDiscount = if (which == 0) subtotal * (value / 100.0) else value
                        when {
                            newDiscount <= 0 -> Toast.makeText(context, "Valor inválido", Toast.LENGTH_SHORT).show()
                            newDiscount >= subtotal -> Toast.makeText(context, "Desconto não pode ser maior que o total", Toast.LENGTH_SHORT).show()
                            else -> { discountAmount = newDiscount; refreshTotalDisplay(subtotal) }
                        }
                    }
                    .setNegativeButton("Cancelar", null)
                    .show()
            }
            .show()
    }

    private fun clearDiscount() {
        discountAmount = 0.0
        refreshTotalDisplay(viewModel.totalCartAmount.value ?: 0.0)
    }

    private fun refreshTotalDisplay(subtotal: Double) {
        if (discountAmount > 0) {
            val finalTotal = (subtotal - discountAmount).coerceAtLeast(0.0)
            binding.layoutSubtotal.visibility = View.VISIBLE
            binding.layoutDiscount.visibility = View.VISIBLE
            binding.tvSubtotal.text = currencyFormat.format(subtotal)
            binding.tvDiscountAmount.text = "- ${currencyFormat.format(discountAmount)}"
            binding.tvTotal.text = currencyFormat.format(finalTotal)
        } else {
            binding.layoutSubtotal.visibility = View.GONE
            binding.layoutDiscount.visibility = View.GONE
            binding.tvTotal.text = currencyFormat.format(subtotal)
        }
    }

    // ── Pagamento ─────────────────────────────────────────────────────────────

    private fun showPaymentMethodDialog() {
        val methods = arrayOf("Dinheiro (À vista)", "Cartão de Crédito", "Cartão de Débito", "PIX", "Transferência", "Dividir Pagamento")
        val totalDue = (viewModel.totalCartAmount.value ?: 0.0) + gorjetaAmount - discountAmount
        AlertDialog.Builder(requireContext())
            .setTitle("Forma de Pagamento")
            .setItems(methods) { _, which ->
                when (which) {
                    methods.size - 1 -> showSplitPaymentDialog(totalDue)
                    0 -> showTrocoDialog(totalDue) { finalizeSaleAndShowReceipt(methods[which]) }
                    else -> finalizeSaleAndShowReceipt(methods[which])
                }
            }
            .show()
    }

    private fun showSplitPaymentDialog(totalDue: Double) {
        val payments = mutableListOf<Pair<String, Double>>()
        val methodNames = arrayOf("Dinheiro", "Cartão de Crédito", "Cartão de Débito", "PIX", "Transferência")

        fun buildSummary(): String {
            val paid = payments.sumOf { it.second }
            val remaining = totalDue - paid
            return buildString {
                appendLine("Total: ${currencyFormat.format(totalDue)}")
                appendLine("Pago:  ${currencyFormat.format(paid)}")
                append("Restante: ${currencyFormat.format(remaining.coerceAtLeast(0.0))}")
            }
        }

        fun showAddPaymentStep(onAdded: () -> Unit) {
            val paid = payments.sumOf { it.second }
            val remaining = (totalDue - paid).coerceAtLeast(0.0)
            val input = EditText(requireContext()).apply {
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                hint = "Valor"
                setText(String.format("%.2f", remaining).replace(".", ","))
            }
            val container = LinearLayout(requireContext()).apply { setPadding(60, 20, 60, 0); addView(input) }
            AlertDialog.Builder(requireContext())
                .setTitle("Valor para este pagamento")
                .setView(container)
                .setPositiveButton("Adicionar") { _, _ ->
                    val value = input.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
                    if (value > 0) { payments.add(Pair("?", value)); onAdded() }
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }

        fun showDialog() {
            val paid = payments.sumOf { it.second }
            val allPaid = paid >= totalDue - 0.01
            val items = buildList {
                payments.forEach { add("✓ ${it.first}: ${currencyFormat.format(it.second)}") }
                if (!allPaid) add("＋ Adicionar pagamento")
            }
            AlertDialog.Builder(requireContext())
                .setTitle("Dividir Pagamento\n${buildSummary()}")
                .setItems(items.toTypedArray()) { _, which ->
                    if (which == payments.size) {
                        AlertDialog.Builder(requireContext())
                            .setTitle("Forma de pagamento")
                            .setItems(methodNames) { _, m ->
                                val tempMethod = methodNames[m]
                                showAddPaymentStep {
                                    val lastIdx = payments.size - 1
                                    payments[lastIdx] = Pair(tempMethod, payments[lastIdx].second)
                                    showDialog()
                                }
                            }
                            .show()
                    } else showDialog()
                }
                .setPositiveButton(if (allPaid) "Finalizar" else null) { _, _ ->
                    val label = payments.joinToString(" + ") { "${it.first} (${currencyFormat.format(it.second)})" }
                    finalizeSaleAndShowReceipt(label)
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }

        showDialog()
    }

    private fun showTrocoDialog(total: Double, onConfirm: () -> Unit) {
        val inputEdit = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            hint = "Valor recebido (R$)"
        }
        val tvChange = TextView(requireContext()).apply {
            textSize = 16f
            setPadding(0, 12, 0, 0)
            text = "Troco: —"
        }
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 20, 60, 0)
            addView(inputEdit)
            addView(tvChange)
        }
        inputEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val received = s.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
                tvChange.text = when {
                    received == 0.0 -> "Troco: —"
                    received >= total -> "Troco: ${currencyFormat.format(received - total)}"
                    else -> "Valor insuficiente (faltam ${currencyFormat.format(total - received)})"
                }
            }
        })

        AlertDialog.Builder(requireContext())
            .setTitle("Troco — ${currencyFormat.format(total)}")
            .setView(container)
            .setPositiveButton("Confirmar") { _, _ -> onConfirm() }
            .setNegativeButton("Voltar", null)
            .show()
    }

    private fun finalizeSaleAndShowReceipt(paymentMethod: String) {
        val subtotal   = viewModel.totalCartAmount.value ?: 0.0
        val total      = (subtotal + gorjetaAmount - discountAmount).coerceAtLeast(0.0)
        val customer   = viewModel.selectedCustomer.value
        val items      = viewModel.cartItems.value.orEmpty()
        val gPct       = gorjetaPercent
        val gAmt       = gorjetaAmount
        val disc       = discountAmount

        viewModel.finalizeSale(customer?.id, paymentMethod, gorjetaAmount, discountAmount)
        viewModel.selectCustomer(null)

        gorjetaPercent = 0; gorjetaAmount = 0.0; discountAmount = 0.0
        refreshTotalDisplay(0.0)

        showReceiptDialog(subtotal, gAmt, gPct, disc, total, paymentMethod, customer, items)
    }

    // ── Cupom ─────────────────────────────────────────────────────────────────

    private fun showReceiptDialog(
        subtotal: Double, gorjeta: Double, gorjetaPct: Int, discount: Double, total: Double,
        method: String, customer: Customer?, items: List<CartItem>
    ) {
        val prefs = requireContext().getSharedPreferences("loja_prefs", Context.MODE_PRIVATE)
        val storeName = prefs.getString("store_name", "Loja Plus Multi") ?: "Loja Plus Multi"

        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_receipt, null)
        val tvDetails = dialogView.findViewById<TextView>(R.id.tvReceiptDetails)
        val tvTotal   = dialogView.findViewById<TextView>(R.id.tvReceiptTotal)
        val btnOk     = dialogView.findViewById<android.widget.Button>(R.id.btnReceiptOk)
        val btnPrint  = dialogView.findViewById<android.widget.Button>(R.id.btnPrintReceipt)
        val btnShare  = dialogView.findViewById<android.widget.Button>(R.id.btnShareReceipt)

        tvDetails.text = buildReceiptText(subtotal, gorjeta, gorjetaPct, discount, method, customer, items)
        tvTotal.text = buildString {
            if (gorjetaPct > 0 || discount > 0) {
                appendLine("Subtotal: ${currencyFormat.format(subtotal)}")
                if (discount > 0) appendLine("Desconto: - ${currencyFormat.format(discount)}")
                if (gorjetaPct > 0) appendLine("Gorjeta ($gorjetaPct%): ${currencyFormat.format(gorjeta)}")
            }
            append("TOTAL: ${currencyFormat.format(total)}")
        }

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView).setCancelable(false).create()

        btnOk.setOnClickListener { dialog.dismiss() }
        btnShare.setOnClickListener {
            val text = "$storeName\n${tvDetails.text}\n${tvTotal.text}\n\nObrigado pela preferência!"
            startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) },
                "Compartilhar Cupom"
            ))
        }
        btnPrint.setOnClickListener {
            printCupom(buildReceiptHtml(storeName, prefs, subtotal, gorjeta, gorjetaPct, discount, total, method, customer, items))
        }
        dialog.show()
    }

    private fun buildReceiptText(
        subtotal: Double, gorjeta: Double, gorjetaPct: Int, discount: Double,
        method: String, customer: Customer?, items: List<CartItem>
    ): String = buildString {
        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date())
        appendLine("Data: $dateStr")
        appendLine("Pgto: $method")
        if (customer != null) appendLine("Cliente: ${customer.name}")
        appendLine()
        appendLine("ITENS:")
        items.forEach { item ->
            appendLine("${item.quantity}x ${item.product.name}")
            appendLine("   ${currencyFormat.format(item.product.price)} = ${currencyFormat.format(item.product.price * item.quantity)}")
        }
        appendLine()
        if (discount > 0 || gorjetaPct > 0) {
            appendLine("Subtotal: ${currencyFormat.format(subtotal)}")
            if (discount > 0) appendLine("Desconto: - ${currencyFormat.format(discount)}")
            if (gorjetaPct > 0) appendLine("Gorjeta ($gorjetaPct%): ${currencyFormat.format(gorjeta)}")
        }
    }

    private fun buildReceiptHtml(
        storeName: String, prefs: android.content.SharedPreferences,
        subtotal: Double, gorjeta: Double, gorjetaPct: Int, discount: Double, total: Double,
        method: String, customer: Customer?, items: List<CartItem>
    ): String {
        val storePhone   = prefs.getString("store_phone", "") ?: ""
        val storeAddress = prefs.getString("store_address", "") ?: ""
        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date())
        return buildString {
            append("<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><style>*{margin:0;padding:0;box-sizing:border-box}body{font-family:'Courier New',monospace;font-size:11pt;color:#000;background:#fff}.w{max-width:80mm;margin:0 auto;padding:4mm}.c{text-align:center}.b{font-weight:bold}.dash{border-top:1px dashed #000;margin:6px 0}.row{display:flex;justify-content:space-between;margin:2px 0}.sub{font-size:9pt;color:#555;padding-left:8px}.tot{font-size:14pt;font-weight:bold}</style></head><body><div class=\"w\">")
            append("<p class='c b'>$storeName</p>")
            if (storePhone.isNotBlank()) append("<p class='c'>Tel: $storePhone</p>")
            if (storeAddress.isNotBlank()) append("<p class='c'>$storeAddress</p>")
            append("<p class='c'>$dateStr</p><div class='dash'></div><p class='c b'>*** CUPOM NÃO FISCAL ***</p><div class='dash'></div>")
            items.forEach { item ->
                append("<div class='row'><span>${item.quantity}x ${item.product.name}</span><span>${currencyFormat.format(item.product.price * item.quantity)}</span></div>")
                append("<div class='sub'>${currencyFormat.format(item.product.price)} un</div>")
            }
            append("<div class='dash'></div>")
            if (discount > 0 || gorjetaPct > 0) {
                append("<div class='row'><span>Subtotal</span><span>${currencyFormat.format(subtotal)}</span></div>")
                if (discount > 0) append("<div class='row' style='color:#388E3C'><span>Desconto</span><span>- ${currencyFormat.format(discount)}</span></div>")
                if (gorjetaPct > 0) append("<div class='row'><span>Gorjeta ($gorjetaPct%)</span><span>${currencyFormat.format(gorjeta)}</span></div>")
            }
            append("<div class='row tot'><span>TOTAL</span><span>${currencyFormat.format(total)}</span></div>")
            append("<div class='dash'></div><p>Pagamento: $method</p>")
            if (customer != null) append("<p>Cliente: ${customer.name}</p>")
            append("<div class='dash'></div><p class='c'>Obrigado pela preferência!</p></div></body></html>")
        }
    }

    private fun printCupom(html: String) {
        val wv = WebView(requireContext())
        printWebView = wv
        wv.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                val pm = requireContext().getSystemService(Context.PRINT_SERVICE) as PrintManager
                pm.print("Cupom", view.createPrintDocumentAdapter("Cupom de Venda"), PrintAttributes.Builder().build())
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
