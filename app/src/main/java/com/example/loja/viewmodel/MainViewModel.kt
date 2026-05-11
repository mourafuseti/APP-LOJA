package com.example.loja.viewmodel

import androidx.lifecycle.*
import com.example.loja.data.model.*
import com.example.loja.data.model.ProductSalesData
import com.example.loja.data.repository.LojaRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

private data class DateRange(val from: Long, val to: Long)

class MainViewModel(private val repository: LojaRepository) : ViewModel() {

    // ── Busca reativa de produtos ──────────────────────────────────────────────
    private val _productQuery = MutableStateFlow("")
    val productQuery: StateFlow<String> = _productQuery.asStateFlow()

    val filteredProducts: LiveData<List<Product>> = _productQuery
        .combine(repository.allProducts) { query, products ->
            if (query.isBlank()) products
            else products.filter {
                it.name.contains(query, ignoreCase = true) ||
                it.barcode?.contains(query, ignoreCase = true) == true ||
                it.category.contains(query, ignoreCase = true)
            }
        }
        .asLiveData()

    fun setProductQuery(query: String) { _productQuery.value = query }

    // ── Busca reativa de clientes ──────────────────────────────────────────────
    private val _customerQuery = MutableStateFlow("")
    val customerQuery: StateFlow<String> = _customerQuery.asStateFlow()

    val filteredCustomers: LiveData<List<Customer>> = _customerQuery
        .combine(repository.allCustomers) { query, customers ->
            if (query.isBlank()) customers
            else customers.filter {
                it.name.contains(query, ignoreCase = true) ||
                it.phone?.contains(query) == true ||
                it.cpf?.contains(query) == true ||
                it.email?.contains(query, ignoreCase = true) == true
            }
        }
        .asLiveData()

    fun setCustomerQuery(query: String) { _customerQuery.value = query }

    // Mantém compatibilidade com fragments que ainda usam allProducts/allCustomers
    val allProducts: LiveData<List<Product>> = repository.allProducts.asLiveData()
    val allCustomers: LiveData<List<Customer>> = repository.allCustomers.asLiveData()
    val allSales: LiveData<List<Sale>> = repository.allSales.asLiveData()

    // ── Filtro de data para relatório ──────────────────────────────────────────
    private val _salesDateRange = MutableLiveData<DateRange?>(null)

    val salesForRange: LiveData<List<Sale>> = _salesDateRange.switchMap { range ->
        if (range == null) repository.allSales.asLiveData()
        else repository.getSalesByDateRange(range.from, range.to).asLiveData()
    }

    fun setSalesDateRange(from: Long, to: Long) { _salesDateRange.value = DateRange(from, to) }
    fun clearSalesDateRange() { _salesDateRange.value = null }

    // ── Stats do dia ───────────────────────────────────────────────────────────
    private val startOfToday: Long
        get() {
            val cal = Calendar.getInstance()
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

    val todaySalesTotal: LiveData<Double> = repository.getTodayTotal(startOfToday).asLiveData()
    val todaySalesCount: LiveData<Int> = repository.getTodayCount(startOfToday).asLiveData()
    val allTimeTotal: LiveData<Double> = repository.getAllTimeTotal().asLiveData()
    val allTimeCount: LiveData<Int> = repository.getAllTimeCount().asLiveData()

    // ── Alertas de estoque ─────────────────────────────────────────────────────
    val lowStockCount: LiveData<Int> = repository.getLowStockCount(5).asLiveData()
    val lowStockProducts: LiveData<List<Product>> = repository.getLowStockProducts(5).asLiveData()
    val totalProductCount: LiveData<Int> = repository.getTotalProductCount().asLiveData()

    // ── PDV: cliente e carrinho ────────────────────────────────────────────────
    private val _selectedCustomer = MutableLiveData<Customer?>(null)
    val selectedCustomer: LiveData<Customer?> = _selectedCustomer

    fun selectCustomer(customer: Customer?) { _selectedCustomer.value = customer }

    private val _cartItems = MutableLiveData<List<CartItem>>(emptyList())
    val cartItems: LiveData<List<CartItem>> = _cartItems

    private val _totalCartAmount = MutableLiveData(0.0)
    val totalCartAmount: LiveData<Double> = _totalCartAmount

    fun addProductToCart(product: Product, quantity: Int = 1) {
        val current = _cartItems.value.orEmpty().toMutableList()
        val existing = current.find { it.product.id == product.id }
        if (existing != null) {
            val idx = current.indexOf(existing)
            current[idx] = existing.copy(quantity = existing.quantity + quantity)
        } else {
            current.add(CartItem(product, quantity))
        }
        _cartItems.value = current
        recalculateTotal()
    }

    fun removeProductFromCart(product: Product) {
        val current = _cartItems.value.orEmpty().toMutableList()
        val existing = current.find { it.product.id == product.id }
        if (existing != null) {
            if (existing.quantity > 1) {
                val idx = current.indexOf(existing)
                current[idx] = existing.copy(quantity = existing.quantity - 1)
            } else {
                current.remove(existing)
            }
        }
        _cartItems.value = current
        recalculateTotal()
    }

    fun clearCart() {
        _cartItems.value = emptyList()
        _totalCartAmount.value = 0.0
    }

    private fun recalculateTotal() {
        _totalCartAmount.value = _cartItems.value.orEmpty().sumOf { it.product.price * it.quantity }
    }

    fun finalizeSale(
        customerId: Long?,
        paymentMethod: String,
        gorjetaAmount: Double = 0.0,
        discountAmount: Double = 0.0
    ) = viewModelScope.launch {
        val cart = _cartItems.value ?: return@launch
        if (cart.isEmpty()) return@launch
        val subtotal = _totalCartAmount.value ?: 0.0
        val sale = Sale(
            customerId = customerId,
            totalAmount = (subtotal + gorjetaAmount - discountAmount).coerceAtLeast(0.0),
            discountAmount = discountAmount,
            paymentMethod = paymentMethod
        )
        val saleItems = cart.map {
            SaleItem(saleId = 0, productId = it.product.id, quantity = it.quantity, unitPrice = it.product.price)
        }
        repository.completeSale(sale, saleItems)
        clearCart()
    }

    // ── Produtos ───────────────────────────────────────────────────────────────
    fun insertProduct(product: Product) = viewModelScope.launch { repository.insertProduct(product) }
    fun updateProduct(product: Product) = viewModelScope.launch { repository.updateProduct(product) }
    fun deleteProduct(product: Product) = viewModelScope.launch { repository.deleteProduct(product) }
    fun increaseStock(productId: Long, quantity: Int) = viewModelScope.launch {
        repository.increaseStock(productId, quantity)
    }

    // ── Detalhes de venda (para reabrir cupom) ─────────────────────────────────
    fun loadSaleDetails(
        saleId: Long,
        customerId: Long?,
        onLoaded: (items: List<SaleItem>, products: Map<Long, Product>, customer: Customer?) -> Unit
    ) = viewModelScope.launch {
        val items = repository.getSaleItems(saleId)
        val productMap = mutableMapOf<Long, Product>()
        items.forEach { item ->
            repository.getProductById(item.productId)?.let { productMap[item.productId] = it }
        }
        val customer = customerId?.let { repository.getCustomerById(it) }
        onLoaded(items, productMap, customer)
    }

    // ── Backup / Restore ───────────────────────────────────────────────────────
    fun exportAllData(onReady: (json: String) -> Unit) = viewModelScope.launch {
        onReady(repository.buildBackupJson())
    }

    fun importAllData(
        json: String,
        onComplete: (success: Boolean, message: String) -> Unit
    ) = viewModelScope.launch {
        try {
            repository.restoreFromJson(json)
            onComplete(true, "✓ Backup restaurado com sucesso!")
        } catch (e: Exception) {
            onComplete(false, "Erro ao restaurar: ${e.message}")
        }
    }

    // ── Cancelamento de venda ──────────────────────────────────────────────────
    fun cancelSale(saleId: Long, onDone: () -> Unit) = viewModelScope.launch {
        repository.cancelSale(saleId)
        onDone()
    }

    // ── Caixa ──────────────────────────────────────────────────────────────────
    val activeCashSession = repository.getActiveCashSession().asLiveData()
    val recentCashSessions = repository.getRecentSessions().asLiveData()

    fun openCashSession(openingBalance: Double) = viewModelScope.launch {
        repository.openCashSession(openingBalance)
    }

    fun closeCashSession(sessionId: Long, closingBalance: Double, notes: String?, onDone: () -> Unit) =
        viewModelScope.launch {
            repository.closeCashSession(sessionId, closingBalance, notes)
            onDone()
        }

    fun getCompletedSalesFrom(from: Long, onResult: (List<Sale>) -> Unit) = viewModelScope.launch {
        onResult(repository.getCompletedSalesFrom(from))
    }

    // ── Clientes ───────────────────────────────────────────────────────────────
    fun insertCustomer(customer: Customer) = viewModelScope.launch { repository.insertCustomer(customer) }
    fun updateCustomer(customer: Customer) = viewModelScope.launch { repository.updateCustomer(customer) }
    fun deleteCustomer(customer: Customer) = viewModelScope.launch { repository.deleteCustomer(customer) }

    fun getCustomerSalesHistory(customerId: Long, onResult: (List<Sale>) -> Unit) =
        viewModelScope.launch { onResult(repository.getSalesForCustomer(customerId)) }

    fun getBestSelling(from: Long, to: Long, onResult: (List<ProductSalesData>) -> Unit) =
        viewModelScope.launch { onResult(repository.getBestSellingProducts(from, to)) }
}

class MainViewModelFactory(private val repository: LojaRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
