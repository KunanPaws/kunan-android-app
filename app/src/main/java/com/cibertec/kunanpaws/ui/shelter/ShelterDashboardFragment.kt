package com.cibertec.kunanpaws.ui.shelter

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.cibertec.kunanpaws.R
import com.cibertec.kunanpaws.data.local.AppDatabase
import com.cibertec.kunanpaws.data.local.entities.PetEntity
import com.cibertec.kunanpaws.data.repository.PetRepository
import com.cibertec.kunanpaws.data.repository.ShelterRepository
import com.cibertec.kunanpaws.databinding.FragmentShelterDashboardBinding
import com.cibertec.kunanpaws.databinding.ItemPetAdminBinding
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.launch

class ShelterDashboardFragment : Fragment() {

    private var _binding: FragmentShelterDashboardBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: AdminPetAdapter
    private var selectedPhotoUri: Uri? = null
    private var bottomSheetImageView: ImageView? = null
    private val currentShelterId = FirebaseAuth.getInstance().currentUser?.uid ?: ""

    private val viewModel: ShelterDashboardViewModel by viewModels {
        ShelterDashboardViewModel.Factory(
            currentShelterId,
            PetRepository(
                FirebaseFirestore.getInstance(),
                FirebaseStorage.getInstance(),
                AppDatabase.getDatabase(requireContext()).petDao()
            ),
            ShelterRepository(
                AppDatabase.getDatabase(requireContext()).shelterDao(),
                FirebaseFirestore.getInstance()
            )
        )
    }

    private val pickMedia = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri
            bottomSheetImageView?.setImageURI(uri)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentShelterDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupListeners()
        observeData()
    }

    private fun setupRecyclerView() {
        adapter = AdminPetAdapter(
            onEditClick = { showBottomSheet(it) },
            onDeleteClick = { confirmDeletePet(it) }
        )
        binding.rvDashboardPets.adapter = adapter
    }

    private fun confirmDeletePet(pet: PetEntity) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Eliminar peludito")
            .setMessage("¿Seguro que deseas eliminar a ${pet.name}? Esta acción no se puede deshacer.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar") { _, _ ->
                viewModel.deletePet(pet) { isSuccess, message ->
                    val text = if (isSuccess) "Peludito eliminado" else (message ?: "Error al eliminar")
                    Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun setupListeners() {
        binding.ivLogout.setOnClickListener {
            FirebaseAuth.getInstance().signOut()
            findNavController().navigate(R.id.splashFragment)
        }
        binding.fabAddPet.setOnClickListener { showBottomSheet(null) }
    }

    private fun observeData() {
        // FIX: nombre del refugio en el header (antes no se pintaba en ninguna parte)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.shelterName.collect { name ->
                    binding.tvShelterDashboardName.text = name
                }
            }
        }

        // FIX: "Recaudado" -> monto simulado (no pasa de S/.5000)
        binding.tvRecaudadoMonto.text = "S/ ${viewModel.recaudadoMonto}"

        // FIX: "En adopción" -> total real de peluditos con status "adoptado"
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.totalAdoptados.collect { total ->
                    binding.tvEnAdopcionCantidad.text = total.toString()
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.myPets.collect { adapter.submitList(it) }
            }
        }
    }

    private fun showBottomSheet(existingPet: PetEntity?) {
        val bottomSheetDialog = BottomSheetDialog(requireContext())
        val view = layoutInflater.inflate(R.layout.bottom_sheet_add_pet, null)
        bottomSheetDialog.setContentView(view)

        val etName = view.findViewById<EditText>(R.id.etNewPetName)
        val etAge = view.findViewById<EditText>(R.id.etNewPetAge)
        val etGender = view.findViewById<MaterialAutoCompleteTextView>(R.id.etNewPetGender)
        val etSize = view.findViewById<MaterialAutoCompleteTextView>(R.id.etNewPetSize)
        val etHealth = view.findViewById<MaterialAutoCompleteTextView>(R.id.etNewPetHealth)
        val etHistory = view.findViewById<EditText>(R.id.etNewPetHistory)
        val btnSave = view.findViewById<Button>(R.id.btnSaveNewPet)
        bottomSheetImageView = view.findViewById(R.id.ivPreviewPhoto)
        val cardPhoto = view.findViewById<View>(R.id.cardPetPhoto)

        selectedPhotoUri = null

        if (existingPet != null) {
            etName.setText(existingPet.name)
            etAge.setText(existingPet.age)
            etGender.setText(existingPet.gender, false)
            etSize.setText(existingPet.size, false)
            etHealth.setText(existingPet.health, false)
            etHistory.setText(existingPet.history)
            btnSave.text = "Guardar Cambios"

            if (existingPet.photoUrl.isNotBlank()) {
                Glide.with(this).load(existingPet.photoUrl).centerCrop().into(bottomSheetImageView!!)
            }
        }

        cardPhoto.setOnClickListener {
            pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        btnSave.setOnClickListener {
            val name = etName.text.toString().trim()
            val age = etAge.text.toString().trim()
            val gender = etGender.text.toString().trim().uppercase()
            val size = etSize.text.toString().trim()
            val health = etHealth.text.toString().trim()
            val history = etHistory.text.toString().trim()

            if (name.isEmpty() || age.isEmpty() || gender.isEmpty() || size.isEmpty() || health.isEmpty()) {
                Toast.makeText(requireContext(), "Llena todos los campos", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (gender != "M" && gender != "H") {
                Toast.makeText(requireContext(), "Sexo debe ser M o H", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnSave.isEnabled = false
            btnSave.text = "Procesando..."

            viewModel.saveOrUpdatePet(existingPet?.id, name, age, gender, size, health, history, selectedPhotoUri) { isSuccess, message ->
                if (isSuccess) {
                    Toast.makeText(requireContext(), "Éxito", Toast.LENGTH_SHORT).show()
                    bottomSheetDialog.dismiss()
                } else {
                    Toast.makeText(requireContext(), message ?: "Error", Toast.LENGTH_SHORT).show()
                    btnSave.isEnabled = true
                    btnSave.text = if (existingPet != null) "Guardar Cambios" else "Guardar Peludito"
                }
            }
        }
        bottomSheetDialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

// Adaptador simplificado
class AdminPetAdapter(
    private val onEditClick: (PetEntity) -> Unit,
    private val onDeleteClick: (PetEntity) -> Unit
) :
    ListAdapter<PetEntity, AdminPetAdapter.AdminPetViewHolder>(PetDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = AdminPetViewHolder(
        ItemPetAdminBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: AdminPetViewHolder, position: Int) = holder.bind(getItem(position))

    inner class AdminPetViewHolder(private val binding: ItemPetAdminBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(pet: PetEntity) {
            val context = binding.root.context
            binding.tvAdminPetName.text = pet.name
            binding.tvAdminPetDetails.text = "${pet.age} • ${pet.health}"

            // FIX: la foto del peludito no se estaba reflejando en el dashboard
            if (pet.photoUrl.isNotBlank()) {
                Glide.with(context)
                    .load(pet.photoUrl)
                    .centerCrop()
                    .into(binding.ivAdminPetPhoto)
            } else {
                Glide.with(context).clear(binding.ivAdminPetPhoto)
            }

            val isAdopted = pet.status.equals("adoptado", ignoreCase = true)
            binding.chipStatus.text = if (isAdopted) "Adoptado" else "Disponible"
            binding.chipStatus.setChipBackgroundColorResource(
                if (isAdopted) R.color.kunan_red_light else R.color.kunan_green_light
            )
            binding.chipStatus.setTextColor(
                ContextCompat.getColor(context, if (isAdopted) R.color.kunan_red else R.color.kunan_green)
            )

            binding.btnEditPet.setOnClickListener { onEditClick(pet) }
            binding.btnDeletePet.setOnClickListener { onDeleteClick(pet) }
        }
    }

    class PetDiffCallback : DiffUtil.ItemCallback<PetEntity>() {
        override fun areItemsTheSame(old: PetEntity, new: PetEntity) = old.id == new.id
        override fun areContentsTheSame(old: PetEntity, new: PetEntity) = old == new
    }
}