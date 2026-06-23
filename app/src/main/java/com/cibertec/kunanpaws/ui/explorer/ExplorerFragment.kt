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
import com.cibertec.kunanpaws.data.repository.PetRepository
import com.cibertec.kunanpaws.data.repository.ShelterRepository
import com.cibertec.kunanpaws.databinding.FragmentExplorerBinding
import com.cibertec.kunanpaws.databinding.ItemShelterBinding
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.launch

class ExplorerFragment : Fragment() {

    private var _binding: FragmentExplorerBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ExplorerViewModel by viewModels {
        ExplorerViewModel.Factory(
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

    private lateinit var adapter: ShelterAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentExplorerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupUserInitials()
        setupRecyclerView()
        setupListeners()
        observeData()
    }

    private fun setupUserInitials() {
        val currentUser = FirebaseAuth.getInstance().currentUser
        val displayName = currentUser?.displayName
            ?: currentUser?.email
            ?: ""

        // Tomamos hasta 2 iniciales: si hay nombre completo "Juan Pérez" → "JP"
        // Si solo hay email "juan@mail.com" → "J"
        val initials = displayName
            .trim()
            .split(" ")
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "?" }

        binding.tvUserInitials.text = initials
    }

    private fun setupRecyclerView() {
        adapter = ShelterAdapter { shelterId ->
            val bundle = Bundle().apply { putString("shelterId", shelterId) }
            findNavController().navigate(R.id.action_explorer_to_refugeDetail, bundle)
        }
        binding.rvShelters.adapter = adapter
    }

    private fun setupListeners() {
        binding.ivUserProfile.setOnClickListener {
            findNavController().navigate(R.id.action_explorer_to_userProfile)
        }
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.shelters.collect { list ->
                    adapter.submitList(list)
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

// =====================================================================
// ADAPTADOR DEL RECYCLERVIEW
// =====================================================================
class ShelterAdapter(private val onShelterClick: (String) -> Unit) :
    ListAdapter<ShelterListItem, ShelterAdapter.ShelterViewHolder>(ShelterDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ShelterViewHolder {
        val binding = ItemShelterBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ShelterViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ShelterViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ShelterViewHolder(private val binding: ItemShelterBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ShelterListItem) {
            val shelter = item.shelter

            binding.tvShelterName.text = shelter.name
            binding.tvShelterInfo.text = "Lima"
            binding.tvPeluditosCount.text = "${shelter.totalAnimals} Peluditos"

            if (!item.coverPhotoUrl.isNullOrBlank()) {
                Glide.with(binding.root.context)
                    .load(item.coverPhotoUrl)
                    .centerCrop()
                    .into(binding.ivShelterCover)
            } else {
                Glide.with(binding.root.context).clear(binding.ivShelterCover)
            }

            val clickListener = View.OnClickListener { onShelterClick(shelter.shelterId) }
            binding.root.setOnClickListener(clickListener)
            binding.btnVisitProfile.setOnClickListener(clickListener)
        }
    }

    class ShelterDiffCallback : DiffUtil.ItemCallback<ShelterListItem>() {
        override fun areItemsTheSame(oldItem: ShelterListItem, newItem: ShelterListItem) =
            oldItem.shelter.shelterId == newItem.shelter.shelterId
        override fun areContentsTheSame(oldItem: ShelterListItem, newItem: ShelterListItem) = oldItem == newItem
    }
}