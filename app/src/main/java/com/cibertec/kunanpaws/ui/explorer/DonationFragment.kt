package com.cibertec.kunanpaws.ui.explorer

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.cibertec.kunanpaws.R
import com.cibertec.kunanpaws.data.local.AppDatabase
import com.cibertec.kunanpaws.data.repository.DonationRepository
import com.cibertec.kunanpaws.data.repository.ShelterRepository
import com.cibertec.kunanpaws.databinding.FragmentDonationBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.launch

class DonationFragment : Fragment() {

    private var _binding: FragmentDonationBinding? = null
    private val binding get() = _binding!!

    private lateinit var shelterId: String
    private var petId: String? = null

    private val viewModel: DonationViewModel by viewModels {
        DonationViewModel.Factory(
            DonationRepository(
                FirebaseFirestore.getInstance(),
                FirebaseStorage.getInstance(),
                AppDatabase.getDatabase(requireContext()).donationDao()
            ),
            ShelterRepository(
                AppDatabase.getDatabase(requireContext()).shelterDao(),
                FirebaseFirestore.getInstance()
            )
        )
    }

    // El lanzador nativo de la galería de fotos (PhotoPicker)
    private val pickMedia = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            // El usuario seleccionó una imagen. Lanzamos el proceso a Firebase.
            val amount = binding.etDonationAmount.text.toString().toDoubleOrNull() ?: 1.0
            val method = if (binding.togglePaymentMethod.checkedButtonId == R.id.btnYape) "Yape" else "Plin"
            val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return@registerForActivityResult

            viewModel.processDonation(userId, shelterId, amount, method, uri)
        } else {
            Toast.makeText(requireContext(), "No se seleccionó ningún voucher", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shelterId = arguments?.getString("shelterId") ?: ""
        petId = arguments?.getString("petId")
        viewModel.loadShelter(shelterId)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDonationBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupUI()
        setupListeners()
        observeData()
    }

    private fun setupUI() {
        // Configuramos textos según de dónde venimos
        binding.tvDonationTitle.text = if (petId != null) "Apoyar al peludito" else "Donar al Refugio"
    }

    private fun setupListeners() {
        binding.ivBackDonation.setOnClickListener { findNavController().navigateUp() }

        // Lógica de los botones de montos (S/1, S/5, S/20)
        binding.toggleAmount.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                when (checkedId) {
                    R.id.btnAmount1 -> binding.etDonationAmount.setText("1.00")
                    R.id.btnAmount5 -> binding.etDonationAmount.setText("5.00")
                    R.id.btnAmount20 -> binding.etDonationAmount.setText("20.00")
                }
            }
        }

        // Lógica del Método de Pago (Cambia los colores de la caja inferior)
        binding.togglePaymentMethod.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                val shelterName = viewModel.shelter.value?.name
                val suffix = if (shelterName.isNullOrBlank()) "del Refugio" else "de $shelterName"
                if (checkedId == R.id.btnYape) {
                    binding.cardPaymentInfo.setCardBackgroundColor(Color.parseColor("#FDF4FF"))
                    binding.tvPaymentPhone.setTextColor(Color.parseColor("#7B33A5"))
                    binding.tvPaymentInstructions.text = "Yape a nombre $suffix"
                } else {
                    binding.cardPaymentInfo.setCardBackgroundColor(Color.parseColor("#E1F5FE"))
                    binding.tvPaymentPhone.setTextColor(Color.parseColor("#00A2D3"))
                    binding.tvPaymentInstructions.text = "Plin a nombre $suffix"
                }
            }
        }

        // Abrir la galería para subir el voucher
        binding.btnUploadVoucher.setOnClickListener {
            // Verificamos que el monto sea válido
            val amountText = binding.etDonationAmount.text.toString()
            if (amountText.isEmpty() || amountText.toDoubleOrNull() == null || amountText.toDouble() <= 0) {
                Toast.makeText(requireContext(), "Ingresa un monto válido", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Lanzamos el PhotoPicker pidiendo solo imágenes
            pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.donationState.collect { state ->
                    when (state) {
                        is DonationState.Idle -> { }
                        is DonationState.Uploading -> {
                            binding.btnUploadVoucher.isEnabled = false
                            binding.btnUploadVoucher.text = "Subiendo y verificando..."
                        }
                        is DonationState.Success -> {
                            Toast.makeText(requireContext(), "¡Gracias por tu gran corazón! 🐶❤️", Toast.LENGTH_LONG).show()
                            findNavController().navigateUp() // Volvemos a la pantalla anterior
                        }
                        is DonationState.Error -> {
                            binding.btnUploadVoucher.isEnabled = true
                            binding.btnUploadVoucher.text = "Ya hice el pago, subir voucher"
                            Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }

        // FIX: mostramos el número de celular real del refugio en vez del placeholder fijo
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.shelter.collect { shelter ->
                    val phone = shelter?.phone
                    binding.tvPaymentPhone.text = if (phone.isNullOrBlank()) {
                        "Número no registrado"
                    } else {
                        phone
                    }
                    if (!shelter?.name.isNullOrBlank()) {
                        val method = if (binding.togglePaymentMethod.checkedButtonId == R.id.btnYape) "Yape" else "Plin"
                        binding.tvPaymentInstructions.text = "$method a nombre de ${shelter?.name}"
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}