package com.cibertec.kunanpaws.ui.explorer

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.cibertec.kunanpaws.R
import com.cibertec.kunanpaws.data.local.AppDatabase
import com.cibertec.kunanpaws.data.repository.PetRepository
import com.cibertec.kunanpaws.databinding.FragmentPetDetailBinding
import com.bumptech.glide.Glide
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.launch

class PetDetailFragment : Fragment() {

    private var _binding: FragmentPetDetailBinding? = null
    private val binding get() = _binding!!

    private lateinit var petId: String

    private val viewModel: PetDetailViewModel by viewModels {
        PetDetailViewModel.Factory(
            petId,
            PetRepository(
                FirebaseFirestore.getInstance(),
                FirebaseStorage.getInstance(),
                AppDatabase.getDatabase(requireContext()).petDao()
            ),
            com.cibertec.kunanpaws.data.repository.ShelterRepository(
                AppDatabase.getDatabase(requireContext()).shelterDao(),
                FirebaseFirestore.getInstance()
            )
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        petId = arguments?.getString("petId") ?: ""
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPetDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupListeners()
        observeData()
    }

    private fun setupListeners() {
        binding.fabBackPet.setOnClickListener {
            findNavController().navigateUp()
        }

        binding.btnApadrinar.setOnClickListener {
            // FIX: pasamos también el shelterId (leído del pet actual en el ViewModel)
            val shelterId = viewModel.petInfo.value?.shelterId ?: ""
            val bundle = Bundle().apply {
                putString("petId", petId)
                putString("shelterId", shelterId)  // antes faltaba esto
            }
            findNavController().navigate(R.id.action_petDetail_to_donation, bundle)
        }

        binding.btnAdoptar.setOnClickListener {
            showAdoptionDialog()
        }
    }

    private fun showAdoptionDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle("¡Confirmar Adopción!")
            .setMessage("¿Estás seguro de que deseas iniciar el proceso de adopción para este peludito?")
            .setPositiveButton("Adoptar") { _, _ ->
                binding.btnAdoptar.isEnabled = false
                binding.btnAdoptar.text = "Procesando..."

                viewModel.adoptPet { isSuccess ->
                    if (isSuccess) {
                        Toast.makeText(requireContext(), "¡Mascota adoptada con éxito! 🎉", Toast.LENGTH_LONG).show()
                        findNavController().navigateUp()
                    } else {
                        binding.btnAdoptar.isEnabled = true
                        binding.btnAdoptar.text = "Adoptar"
                        Toast.makeText(requireContext(), "Error al procesar", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.petInfo.collect { pet ->
                        pet?.let {
                            binding.tvPetNameCard.text = it.name
                            binding.tvPetAge.text = it.age
                            binding.tvPetGender.text = it.gender
                            binding.tvPetSize.text = it.size
                            binding.tvPetHealth.text = it.health
                            binding.tvPetHistory.text = it.history

                            if (it.photoUrl.isNotBlank()) {
                                Glide.with(requireContext())
                                    .load(it.photoUrl)
                                    .centerCrop()
                                    .into(binding.ivPetCoverDetail)
                            } else {
                                Glide.with(requireContext()).clear(binding.ivPetCoverDetail)
                            }
                        }
                    }
                }
                launch {
                    viewModel.shelterName.collect { name ->
                        binding.tvPetShelterName.text = name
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