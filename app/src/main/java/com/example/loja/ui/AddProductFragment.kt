package com.example.loja.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResultListener
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.example.loja.LojaApplication
import com.example.loja.R
import com.example.loja.data.model.Product
import com.example.loja.databinding.FragmentAddProductBinding
import com.example.loja.viewmodel.MainViewModel
import com.example.loja.viewmodel.MainViewModelFactory

class AddProductFragment : Fragment() {
    private var _binding: FragmentAddProductBinding? = null
    private val binding get() = _binding!!
    private var productToEdit: Product? = null

    private val viewModel: MainViewModel by viewModels {
        MainViewModelFactory((requireActivity().application as LojaApplication).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            if (it.containsKey("product")) {
                @Suppress("DEPRECATION")
                productToEdit = it.getParcelable("product")
            }
        }
        setFragmentResultListener("scanner_result") { _, bundle ->
            val barcode = bundle.getString("barcode")
            binding.etProductBarcode.setText(barcode)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAddProductBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        productToEdit?.let {
            fillFields(it)
            binding.btnDeleteProduct.visibility = View.VISIBLE
            binding.btnRestock.visibility = View.VISIBLE
        }

        binding.btnSaveProduct.setOnClickListener { saveProduct() }
        binding.btnDeleteProduct.setOnClickListener { confirmDelete() }
        binding.btnRestock.setOnClickListener { showRestockDialog() }
        binding.tilBarcode.setEndIconOnClickListener {
            findNavController().navigate(R.id.scannerFragment)
        }
    }

    private fun confirmDelete() {
        val product = productToEdit ?: return
        AlertDialog.Builder(requireContext())
            .setTitle("Confirmar exclusão")
            .setMessage("Deseja excluir o produto \"${product.name}\"? Esta ação não pode ser desfeita.")
            .setPositiveButton("Excluir") { _, _ ->
                viewModel.deleteProduct(product)
                Toast.makeText(context, "Produto excluído!", Toast.LENGTH_SHORT).show()
                findNavController().popBackStack()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showRestockDialog() {
        val product = productToEdit ?: return
        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_restock, null)
        val tvName = dialogView.findViewById<android.widget.TextView>(R.id.tvRestockProductName)
        val tvStock = dialogView.findViewById<android.widget.TextView>(R.id.tvRestockCurrentStock)
        val etQty = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etRestockQuantity)

        tvName.text = product.name
        tvStock.text = "Estoque atual: ${product.stockQuantity} unidades"

        AlertDialog.Builder(requireContext())
            .setTitle("Repor Estoque")
            .setView(dialogView)
            .setPositiveButton("Confirmar") { _, _ ->
                val qty = etQty.text.toString().toIntOrNull() ?: 0
                if (qty <= 0) {
                    Toast.makeText(context, "Quantidade inválida", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                viewModel.increaseStock(product.id, qty)
                val novoEstoque = product.stockQuantity + qty
                val updated = product.copy(stockQuantity = novoEstoque)
                productToEdit = updated
                binding.etProductStock.setText(novoEstoque.toString())
                Toast.makeText(context, "Estoque atualizado! (+$qty unidades)", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun fillFields(product: Product) {
        binding.etProductName.setText(product.name)
        binding.etProductBarcode.setText(product.barcode)
        binding.etProductCategory.setText(product.category)
        binding.etProductCostPrice.setText(if (product.costPrice > 0) product.costPrice.toString() else "")
        binding.etProductPrice.setText(if (product.price > 0) product.price.toString() else "")
        binding.etProductStock.setText(product.stockQuantity.toString())
        binding.etProductObservation.setText(product.observation)
        binding.btnSaveProduct.text = "ATUALIZAR PRODUTO"
    }

    private fun saveProduct() {
        val name = binding.etProductName.text.toString().trim()
        if (name.isBlank()) {
            binding.etProductName.error = "Nome obrigatório"
            return
        }

        val price = binding.etProductPrice.text.toString().toDoubleOrNull() ?: 0.0
        if (price <= 0) {
            binding.etProductPrice.error = "Informe um preço de venda válido"
            return
        }

        val costPrice = binding.etProductCostPrice.text.toString().toDoubleOrNull() ?: 0.0
        val stock = binding.etProductStock.text.toString().toIntOrNull() ?: 0

        val product = Product(
            id = productToEdit?.id ?: 0,
            name = name,
            description = "",
            price = price,
            costPrice = costPrice,
            stockQuantity = stock,
            category = binding.etProductCategory.text.toString().trim().ifBlank { "Geral" },
            barcode = binding.etProductBarcode.text.toString().trim().ifBlank { null },
            observation = binding.etProductObservation.text.toString().trim().ifBlank { null }
        )

        if (productToEdit == null) {
            viewModel.insertProduct(product)
            Toast.makeText(context, "Produto cadastrado!", Toast.LENGTH_SHORT).show()
        } else {
            viewModel.updateProduct(product)
            Toast.makeText(context, "Produto atualizado!", Toast.LENGTH_SHORT).show()
        }
        findNavController().popBackStack()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
