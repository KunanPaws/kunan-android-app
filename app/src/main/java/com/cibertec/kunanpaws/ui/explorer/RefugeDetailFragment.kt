package com.cibertec.kunanpaws.ui.explorer

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
import com.cibertec.kunanpaws.databinding.FragmentRefugeDetailBinding
import com.cibertec.kunanpaws.databinding.ItemPetBinding
import com.bumptech.glide.Glide
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.launch

class RefugeDetailFragment : Fragment() {

    private var _binding: FragmentRefugeDetailBinding? = null
    private val binding get() = _binding!!

    private lateinit var shelterId: String
    private lateinit var petAdapter: PetAdapter

    private val viewModel: RefugeDetailViewModel by viewModels {
        RefugeDetailViewModel.Factory(
            shelterId,
            ShelterRepository(
                AppDatabase.getDatabase(requireContext()).shelterDao(),
                FirebaseFirestore.getInstance()
            ),
            PetRepository(
                FirebaseFirestore.getInstance(),
                FirebaseStorage.getInstance(),
                AppDatabase.getDatabase(requireContext()).petDao()
            )
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shelterId = arguments?.getString("shelterId") ?: ""
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRefugeDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupListeners()
        observeData()
    }

    private fun setupRecyclerView() {
        petAdapter = PetAdapter { petId ->
            val bundle = Bundle().apply { putString("petId", petId) }
            findNavController().navigate(R.id.action_refugeDetail_to_petDetail, bundle)
        }
        binding.rvPetsGrid.adapter = petAdapter
    }

    private fun setupListeners() {
        binding.fabBack.setOnClickListener {
            findNavController().navigateUp()
        }

        binding.btnDonateToRefuge.setOnClickListener {
            // FIX: usar la action declarada en nav_graph (ver nav_graph.xml actualizado)
            val bundle = Bundle().apply { putString("shelterId", shelterId) }
            findNavController().navigate(R.id.action_refugeDetail_to_donation, bundle)
        }
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.shelterInfo.collect { shelter ->
                        shelter?.let {
                            binding.tvRefugeNameDetail.text = it.name
                            val year = (2012..2022).random()
                            binding.tvRefugeDescription.text =
                                "Luchando por los peluditos de la calle desde $year."
                        }
                    }
                }
                launch {
                    viewModel.shelterPets.collect { pets ->
                        petAdapter.submitList(pets)

                        // FIX: la imagen de portada del refugio ahora es una foto al azar
                        // entre sus mascotas disponibles, en vez de quedar siempre vacía.
                        val coverUrl = pickRandomCoverPhoto(shelterId, pets)
                        if (coverUrl != null) {
                            Glide.with(this@RefugeDetailFragment)
                                .load(coverUrl)
                                .centerCrop()
                                .into(binding.ivRefugeCoverDetail)
                        } else {
                            Glide.with(this@RefugeDetailFragment).clear(binding.ivRefugeCoverDetail)
                        }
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

class PetAdapter(private val onPetClick: (String) -> Unit) :
    ListAdapter<PetEntity, PetAdapter.PetViewHolder>(PetDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PetViewHolder {
        val binding = ItemPetBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return PetViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PetViewHolder, position: Int) = holder.bind(getItem(position))

    inner class PetViewHolder(private val binding: ItemPetBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(pet: PetEntity) {
            binding.tvPetName.text = pet.name
            binding.tvPetSexAge.text = listOf(pet.gender, pet.age)
                .filter { it.isNotBlank() }
                .joinToString(", ")
            binding.root.setOnClickListener { onPetClick(pet.id) }

            if (pet.photoUrl.isNotBlank()) {
                Glide.with(binding.root.context)
                    .load(pet.photoUrl)
                    .centerCrop()
                    .into(binding.ivPetPhoto)
            } else {
                Glide.with(binding.root.context).clear(binding.ivPetPhoto)
            }
        }
    }

    class PetDiffCallback : DiffUtil.ItemCallback<PetEntity>() {
        override fun areItemsTheSame(oldItem: PetEntity, newItem: PetEntity) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: PetEntity, newItem: PetEntity) = oldItem == newItem
    }
}

// FIX: elige una foto "al azar" entre las mascotas disponibles para usarla como portada.
// Se usa un índice determinístico (basado en el seed) en vez de Random() puro, para que
// la portada no cambie/parpadee cada vez que la lista se vuelve a emitir con los mismos datos.
fun pickRandomCoverPhoto(seed: String, pets: List<PetEntity>): String? {
    val withPhotos = pets.filter { it.photoUrl.isNotBlank() }
    if (withPhotos.isEmpty()) return null
    val index = kotlin.math.abs(seed.hashCode()) % withPhotos.size
    return withPhotos[index].photoUrl
}