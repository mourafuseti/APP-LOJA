package com.example.loja.ui

import android.os.Bundle
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.example.loja.LojaApplication
import com.example.loja.data.model.Customer
import com.example.loja.databinding.FragmentAddCustomerBinding
import com.example.loja.viewmodel.MainViewModel
import com.example.loja.viewmodel.MainViewModelFactory

class AddCustomerFragment : Fragment() {
    private var _binding: FragmentAddCustomerBinding? = null
    private val binding get() = _binding!!
    private var customerToEdit: Customer? = null

    private val viewModel: MainViewModel by viewModels {
        MainViewModelFactory((requireActivity().application as LojaApplication).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            if (it.containsKey("customer")) {
                @Suppress("DEPRECATION")
                customerToEdit = it.getParcelable("customer")
            }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAddCustomerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        customerToEdit?.let {
            fillFields(it)
            binding.btnDeleteCustomer.visibility = View.VISIBLE
        }

        binding.btnSaveCustomer.setOnClickListener { saveCustomer() }
        binding.btnDeleteCustomer.setOnClickListener { confirmDelete() }
    }

    private fun confirmDelete() {
        val customer = customerToEdit ?: return
        AlertDialog.Builder(requireContext())
            .setTitle("Confirmar exclusão")
            .setMessage("Deseja excluir o cliente \"${customer.name}\"? Esta ação não pode ser desfeita.")
            .setPositiveButton("Excluir") { _, _ ->
                viewModel.deleteCustomer(customer)
                Toast.makeText(context, "Cliente excluído!", Toast.LENGTH_SHORT).show()
                findNavController().popBackStack()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun fillFields(customer: Customer) {
        binding.etCustomerName.setText(customer.name)
        binding.etCustomerCpf.setText(customer.cpf)
        binding.etCustomerPhone.setText(customer.phone)
        binding.etCustomerEmail.setText(customer.email)
        binding.etCustomerCep.setText(customer.cep)
        binding.etCustomerAddress.setText(customer.address)
        binding.etCustomerNumber.setText(customer.number)
        binding.etCustomerCity.setText(customer.city)
        binding.etCustomerState.setText(customer.state)
        binding.etCustomerObservation.setText(customer.observation)
        binding.btnSaveCustomer.text = "ATUALIZAR CLIENTE"
    }

    private fun saveCustomer() {
        val name = binding.etCustomerName.text.toString().trim()
        if (name.isBlank()) {
            binding.etCustomerName.error = "Nome obrigatório"
            return
        }

        val email = binding.etCustomerEmail.text.toString().trim()
        if (email.isNotBlank() && !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etCustomerEmail.error = "E-mail inválido"
            return
        }

        val customer = Customer(
            id = customerToEdit?.id ?: 0,
            name = name,
            cpf = binding.etCustomerCpf.text.toString().trim().ifBlank { null },
            phone = binding.etCustomerPhone.text.toString().trim().ifBlank { null },
            email = email.ifBlank { null },
            cep = binding.etCustomerCep.text.toString().trim().ifBlank { null },
            address = binding.etCustomerAddress.text.toString().trim().ifBlank { null },
            number = binding.etCustomerNumber.text.toString().trim().ifBlank { null },
            city = binding.etCustomerCity.text.toString().trim().ifBlank { null },
            state = binding.etCustomerState.text.toString().trim().ifBlank { null },
            observation = binding.etCustomerObservation.text.toString().trim().ifBlank { null }
        )

        if (customerToEdit == null) {
            viewModel.insertCustomer(customer)
            Toast.makeText(context, "Cliente cadastrado!", Toast.LENGTH_SHORT).show()
        } else {
            viewModel.updateCustomer(customer)
            Toast.makeText(context, "Cliente atualizado!", Toast.LENGTH_SHORT).show()
        }
        findNavController().popBackStack()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
