package com.example.loja.data.repository

import com.example.loja.data.local.dao.CustomerDao
import com.example.loja.data.local.dao.ProductDao
import com.example.loja.data.local.dao.SaleDao
import com.example.loja.data.model.Customer
import com.example.loja.data.model.Product
import com.example.loja.data.model.ProductSalesData
import com.example.loja.data.model.Sale
import com.example.loja.data.model.SaleItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class LojaRepository(
    private val productDao: ProductDao,
    private val customerDao: CustomerDao,
    private val saleDao: SaleDao,
    private val cashSessionDao: com.example.loja.data.local.dao.CashSessionDao
) {
    // Products
    val allProducts: Flow<List<Product>> = productDao.getAllProducts()
    fun searchProducts(query: String): Flow<List<Product>> = productDao.searchProducts(query)
    fun getLowStockProducts(threshold: Int = 5): Flow<List<Product>> = productDao.getLowStockProducts(threshold)
    fun getLowStockCount(threshold: Int = 5): Flow<Int> = productDao.getLowStockCount(threshold)
    fun getTotalProductCount(): Flow<Int> = productDao.getTotalCount()

    suspend fun insertProduct(product: Product) = productDao.insertProduct(product)
    suspend fun updateProduct(product: Product) = productDao.updateProduct(product)
    suspend fun deleteProduct(product: Product) = productDao.deleteProduct(product)
    suspend fun increaseStock(productId: Long, quantity: Int) = productDao.increaseStock(productId, quantity)

    // Customers
    val allCustomers: Flow<List<Customer>> = customerDao.getAllCustomers()
    fun searchCustomers(query: String): Flow<List<Customer>> = customerDao.searchCustomers(query)

    suspend fun insertCustomer(customer: Customer) = customerDao.insertCustomer(customer)
    suspend fun updateCustomer(customer: Customer) = customerDao.updateCustomer(customer)
    suspend fun deleteCustomer(customer: Customer) = customerDao.deleteCustomer(customer)

    // Sales
    val allSales: Flow<List<Sale>> = saleDao.getAllSales()
    fun getTodayTotal(startOfDay: Long): Flow<Double> = saleDao.getTodayTotal(startOfDay).map { it ?: 0.0 }
    fun getTodayCount(startOfDay: Long): Flow<Int> = saleDao.getTodayCount(startOfDay)
    fun getAllTimeTotal(): Flow<Double> = saleDao.getAllTimeTotal().map { it ?: 0.0 }
    fun getAllTimeCount(): Flow<Int> = saleDao.getAllTimeCount()
    fun getTodaySales(startOfDay: Long): Flow<List<Sale>> = saleDao.getTodaySales(startOfDay)
    fun getSalesByDateRange(from: Long, to: Long): Flow<List<Sale>> = saleDao.getSalesByDateRange(from, to)

    suspend fun getSaleItems(saleId: Long): List<SaleItem> = saleDao.getSaleItemsBySaleId(saleId)
    suspend fun getCustomerById(id: Long): Customer? = customerDao.getCustomerById(id)
    suspend fun getProductById(id: Long): Product? = productDao.getProductById(id)

    // ── Backup ────────────────────────────────────────────────────────────────
    suspend fun buildBackupJson(): String {
        val products  = productDao.getAllProductsOnce()
        val customers = customerDao.getAllCustomersOnce()
        val sales     = saleDao.getAllSalesOnce()
        val saleItems = saleDao.getAllSaleItems()
        val dateStr   = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt","BR")).format(Date())

        return JSONObject().apply {
            put("version", 1)
            put("app", "Loja Plus Multi")
            put("backup_date", dateStr)
            put("products", JSONArray().also { arr ->
                products.forEach { p ->
                    arr.put(JSONObject().apply {
                        put("id", p.id); put("name", p.name); put("description", p.description)
                        put("price", p.price); put("costPrice", p.costPrice)
                        put("stockQuantity", p.stockQuantity); put("category", p.category)
                        put("barcode", p.barcode ?: JSONObject.NULL)
                        put("observation", p.observation ?: JSONObject.NULL)
                        put("photoUri", p.photoUri ?: JSONObject.NULL)
                    })
                }
            })
            put("customers", JSONArray().also { arr ->
                customers.forEach { c ->
                    arr.put(JSONObject().apply {
                        put("id", c.id); put("name", c.name)
                        put("email", c.email ?: JSONObject.NULL)
                        put("phone", c.phone ?: JSONObject.NULL)
                        put("cpf", c.cpf ?: JSONObject.NULL)
                        put("address", c.address ?: JSONObject.NULL)
                        put("number", c.number ?: JSONObject.NULL)
                        put("city", c.city ?: JSONObject.NULL)
                        put("state", c.state ?: JSONObject.NULL)
                        put("cep", c.cep ?: JSONObject.NULL)
                        put("observation", c.observation ?: JSONObject.NULL)
                    })
                }
            })
            put("sales", JSONArray().also { arr ->
                sales.forEach { s ->
                    arr.put(JSONObject().apply {
                        put("id", s.id); put("customerId", s.customerId ?: JSONObject.NULL)
                        put("date", s.date); put("totalAmount", s.totalAmount)
                        put("discountAmount", s.discountAmount)
                        put("paymentMethod", s.paymentMethod)
                        put("status", s.status)
                    })
                }
            })
            put("sale_items", JSONArray().also { arr ->
                saleItems.forEach { si ->
                    arr.put(JSONObject().apply {
                        put("id", si.id); put("saleId", si.saleId)
                        put("productId", si.productId); put("quantity", si.quantity)
                        put("unitPrice", si.unitPrice)
                    })
                }
            })
        }.toString(2)
    }

    suspend fun restoreFromJson(json: String) {
        val root = JSONObject(json)

        // Limpa tabelas (itens primeiro por referência)
        saleDao.deleteAllSaleItems()
        saleDao.deleteAllSales()
        customerDao.deleteAllCustomers()
        productDao.deleteAllProducts()

        // Restaura produtos
        val products = root.optJSONArray("products")
        if (products != null) {
            for (i in 0 until products.length()) {
                val j = products.getJSONObject(i)
                productDao.insertProduct(Product(
                    id = j.getLong("id"), name = j.getString("name"),
                    description = j.optString("description", ""),
                    price = j.getDouble("price"), costPrice = j.optDouble("costPrice", 0.0),
                    stockQuantity = j.getInt("stockQuantity"),
                    category = j.optString("category", "Geral"),
                    barcode = j.optString("barcode").takeIf { it.isNotEmpty() && it != "null" },
                    observation = j.optString("observation").takeIf { it.isNotEmpty() && it != "null" },
                    photoUri = j.optString("photoUri").takeIf { it.isNotEmpty() && it != "null" && java.io.File(it).exists() }
                ))
            }
        }

        // Restaura clientes
        val customers = root.optJSONArray("customers")
        if (customers != null) {
            for (i in 0 until customers.length()) {
                val j = customers.getJSONObject(i)
                customerDao.insertCustomer(Customer(
                    id = j.getLong("id"), name = j.getString("name"),
                    email    = j.optString("email").takeIf { it.isNotEmpty() && it != "null" },
                    phone    = j.optString("phone").takeIf { it.isNotEmpty() && it != "null" },
                    cpf      = j.optString("cpf").takeIf { it.isNotEmpty() && it != "null" },
                    address  = j.optString("address").takeIf { it.isNotEmpty() && it != "null" },
                    number   = j.optString("number").takeIf { it.isNotEmpty() && it != "null" },
                    city     = j.optString("city").takeIf { it.isNotEmpty() && it != "null" },
                    state    = j.optString("state").takeIf { it.isNotEmpty() && it != "null" },
                    cep      = j.optString("cep").takeIf { it.isNotEmpty() && it != "null" },
                    observation = j.optString("observation").takeIf { it.isNotEmpty() && it != "null" }
                ))
            }
        }

        // Restaura vendas
        val sales = root.optJSONArray("sales")
        if (sales != null) {
            for (i in 0 until sales.length()) {
                val j = sales.getJSONObject(i)
                saleDao.restoreSale(Sale(
                    id = j.getLong("id"),
                    customerId = if (j.isNull("customerId")) null else j.getLong("customerId"),
                    date = j.getLong("date"),
                    totalAmount = j.getDouble("totalAmount"),
                    discountAmount = j.optDouble("discountAmount", 0.0),
                    paymentMethod = j.getString("paymentMethod"),
                    status = j.optString("status", "COMPLETED")
                ))
            }
        }

        // Restaura itens de venda
        val saleItems = root.optJSONArray("sale_items")
        if (saleItems != null) {
            val items = (0 until saleItems.length()).map { i ->
                val j = saleItems.getJSONObject(i)
                SaleItem(
                    id = j.getLong("id"), saleId = j.getLong("saleId"),
                    productId = j.getLong("productId"), quantity = j.getInt("quantity"),
                    unitPrice = j.getDouble("unitPrice")
                )
            }
            if (items.isNotEmpty()) saleDao.restoreSaleItems(items)
        }
    }

    // ── Cancelamento de venda ─────────────────────────────────────────────────
    suspend fun cancelSale(saleId: Long) {
        val items = saleDao.getSaleItemsBySaleId(saleId)
        items.forEach { item -> productDao.increaseStock(item.productId, item.quantity) }
        saleDao.cancelSale(saleId)
    }

    // ── Caixa ─────────────────────────────────────────────────────────────────
    fun getActiveCashSession() = cashSessionDao.getActiveSessionFlow()
    fun getRecentSessions() = cashSessionDao.getRecentSessions()
    suspend fun openCashSession(openingBalance: Double) =
        cashSessionDao.openSession(com.example.loja.data.model.CashSession(openingBalance = openingBalance))
    suspend fun closeCashSession(id: Long, closingBalance: Double, notes: String?) =
        cashSessionDao.closeSession(id, System.currentTimeMillis(), closingBalance, notes)
    suspend fun getCompletedSalesFrom(from: Long) = saleDao.getCompletedSalesFrom(from)
    suspend fun getSalesForCustomer(customerId: Long) = saleDao.getSalesForCustomer(customerId)
    suspend fun getBestSellingProducts(from: Long, to: Long): List<ProductSalesData> =
        saleDao.getBestSellingProducts(from, to)

    suspend fun completeSale(sale: Sale, items: List<SaleItem>) {
        val saleId = saleDao.insertSale(sale)
        val itemsWithId = items.map { it.copy(saleId = saleId) }
        saleDao.insertSaleItems(itemsWithId)
        items.forEach { item ->
            productDao.reduceStock(item.productId, item.quantity)
        }
    }
}
