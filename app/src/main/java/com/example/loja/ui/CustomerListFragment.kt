package com.example.loja.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.loja.LojaApplication
import com.example.loja.R
import com.example.loja.databinding.FragmentCustomerListBinding
import com.example.loja.ui.adapter.CustomerAdapter
import com.example.loja.viewmodel.MainViewModel
import com.example.loja.viewmodel.MainViewModelFactory

class CustomerListFragment : Fragment() {
    private var _binding: FragmentCustomerListBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: CustomerAdapter

    private val viewModel: MainViewModel by viewModels {
        MainViewModelFactory((requireActivity().application as LojaApplication).repository)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCustomerListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupSearch()

        binding.fabAddCustomer.setOnClickListener {
            findNavController().navigate(R.id.action_customerListFragment_to_addCustomerFragment)
        }

        viewModel.filteredCustomers.observe(viewLifecycleOwner) { customers ->
            adapter.submitList(customers)
        }
    }

    private fun setupRecyclerView() {
        adapter = CustomerAdapter { customer ->
            val bundle = Bundle().apply { putParcelable("customer", customer) }
            findNavController().navigate(R.id.action_customerListFragment_to_addCustomerFragment, bundle)
        }
        binding.rvCustomers.layoutManager = LinearLayoutManager(context)
        binding.rvCustomers.adapter = adapter
    }

    private fun setupSearch() {
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?) = true
            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.setCustomerQuery(newText.orEmpty())
                return true
            }
        })
        binding.searchView.setOnCloseListener {
            viewModel.setCustomerQuery("")
            false
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
