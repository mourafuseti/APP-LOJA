package com.example.loja.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.example.loja.LojaApplication
import com.example.loja.R
import com.example.loja.databinding.FragmentHomeBinding
import com.example.loja.viewmodel.MainViewModel
import com.example.loja.viewmodel.MainViewModelFactory
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by viewModels {
        MainViewModelFactory((requireActivity().application as LojaApplication).repository)
    }

    private val currencyFormat = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupMenuClickListeners()
        setupObservers()
        binding.tvDate.text = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())
    }

    override fun onResume() {
        super.onResume()
        loadStoreInfo()
    }

    private fun loadStoreInfo() {
        val prefs = requireContext().getSharedPreferences("loja_prefs", Context.MODE_PRIVATE)
        val storeName = prefs.getString("store_name", "").takeIf { !it.isNullOrBlank() } ?: "Loja Plus Multi"
        binding.tvStoreName.text = storeName

        val logoPath = prefs.getString("store_logo_path", null)
        if (logoPath != null) {
            val file = File(logoPath)
            if (file.exists()) {
                val bmp = BitmapFactory.decodeFile(file.absolutePath)
                if (bmp != null) {
                    binding.ivStoreLogo.setImageBitmap(bmp)
                    binding.ivStoreLogo.imageTintList = null
                    return
                }
            }
        }
        binding.ivStoreLogo.setImageResource(R.drawable.ic_info)
        binding.ivStoreLogo.setColorFilter(requireContext().getColor(R.color.primary_orange))
    }

    private fun setupMenuClickListeners() {
        binding.menuVendas.setOnClickListener { findNavController().navigate(R.id.posFragment) }
        binding.menuProdutos.setOnClickListener { findNavController().navigate(R.id.productListFragment) }
        binding.menuClientes.setOnClickListener { findNavController().navigate(R.id.customerListFragment) }
        binding.menuEstoque.setOnClickListener { findNavController().navigate(R.id.productListFragment) }
        binding.menuRelatorios.setOnClickListener { findNavController().navigate(R.id.salesListFragment) }
        binding.menuConfig.setOnClickListener { findNavController().navigate(R.id.settingsFragment) }
        binding.btnGoToProducts.setOnClickListener { findNavController().navigate(R.id.productListFragment) }
        binding.cardCaixa.setOnClickListener {
            CaixaFragment().show(parentFragmentManager, "caixa")
        }
    }

    private fun setupObservers() {
        viewModel.todaySalesTotal.observe(viewLifecycleOwner) { total ->
            binding.tvTodaySales.text = currencyFormat.format(total)
        }

        viewModel.todaySalesCount.observe(viewLifecycleOwner) { count ->
            binding.tvTodayCount.text = "$count transações"
        }

        viewModel.allTimeTotal.observe(viewLifecycleOwner) { total ->
            binding.tvTotalSales.text = currencyFormat.format(total)
        }

        viewModel.allTimeCount.observe(viewLifecycleOwner) { count ->
            binding.tvAllTimeCount.text = "$count vendas"
        }

        viewModel.lowStockCount.observe(viewLifecycleOwner) { count ->
            if (count > 0) {
                binding.cardLowStockAlert.visibility = View.VISIBLE
                binding.tvLowStockAlertText.text = "$count produto(s) com estoque ≤ 5 unidades. Toque para ver."
            } else {
                binding.cardLowStockAlert.visibility = View.GONE
            }
        }

        viewModel.activeCashSession.observe(viewLifecycleOwner) { session ->
            if (session != null) {
                binding.tvCaixaBadge.text = "ABERTO"
                binding.tvCaixaBadge.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#388E3C"))
                val fmt = java.text.SimpleDateFormat("HH:mm", java.util.Locale("pt", "BR"))
                binding.tvCaixaStatusHome.text = "Aberto às ${fmt.format(java.util.Date(session.openedAt))}"
            } else {
                binding.tvCaixaBadge.text = "FECHADO"
                binding.tvCaixaBadge.backgroundTintList = null
                binding.tvCaixaStatusHome.text = "Caixa fechado"
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
