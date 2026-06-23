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
import com.cibertec.kunanpaws.data.local.entities.DonationEntity
import com.cibertec.kunanpaws.data.repository.DonationRepository
import com.cibertec.kunanpaws.data.repository.UserRepository
import com.cibertec.kunanpaws.databinding.FragmentUserProfileBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.launch

class UserProfileFragment : Fragment() {

    private var _binding: FragmentUserProfileBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ProfileViewModel by viewModels {
        ProfileViewModel.Factory(
            UserRepository(
                FirebaseAuth.getInstance(),
                FirebaseFirestore.getInstance(),
                AppDatabase.getDatabase(requireContext()).userDao()
            ),
            DonationRepository(
                FirebaseFirestore.getInstance(),
                FirebaseStorage.getInstance(),
                AppDatabase.getDatabase(requireContext()).donationDao()
            )
        )
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentUserProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        val historyAdapter = DonationHistoryAdapter()
        binding.rvDonationHistory.adapter = historyAdapter

        setupListeners()

        // Observar datos del usuario y donaciones
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.getUser(uid).collect { user ->
                        val name = user?.name ?: "Usuario"
                        binding.tvUserNameProfile.text = name
                        // Extraer iniciales (máximo 2 letras)
                        val initials = name.trim()
                            .split("\\s+".toRegex())
                            .filter { it.isNotEmpty() }
                            .take(2)
                            .joinToString("") { it.first().uppercaseChar().toString() }
                        binding.ivProfilePic.text = initials
                    }
                }
                launch {
                    viewModel.getDonations(uid).collect { list ->
                        historyAdapter.submitList(list)
                    }
                }
            }
        }
    }

    private fun setupListeners() {
        binding.ivBackProfile.setOnClickListener { findNavController().navigateUp() }

        binding.btnLogout.setOnClickListener {
            FirebaseAuth.getInstance().signOut()
            // Limpiamos el stack y volvemos al inicio
            findNavController().navigate(R.id.splashFragment)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

// =====================================================================
// ADAPTADOR PARA EL HISTORIAL DE DONACIONES
// =====================================================================
class DonationHistoryAdapter :
    ListAdapter<DonationEntity, DonationHistoryAdapter.DonationViewHolder>(DonationDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DonationViewHolder {
        // Usamos un layout simple de Android para no crear uno extra innecesario
        val view = LayoutInflater.from(parent.context)
            .inflate(android.R.layout.simple_list_item_2, parent, false)
        return DonationViewHolder(view)
    }

    override fun onBindViewHolder(holder: DonationViewHolder, position: Int) {
        val item = getItem(position)
        holder.bind(item)
    }

    class DonationViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        fun bind(donation: DonationEntity) {
            val textView1 = itemView.findViewById<android.widget.TextView>(android.R.id.text1)
            val textView2 = itemView.findViewById<android.widget.TextView>(android.R.id.text2)

            textView1.text = "Donación: S/ ${donation.amount}"
            textView2.text = "Método: ${donation.paymentMethod} | Fecha: ${java.text.SimpleDateFormat("dd/MM/yyyy").format(donation.timestamp)}"
        }
    }

    class DonationDiffCallback : DiffUtil.ItemCallback<DonationEntity>() {
        override fun areItemsTheSame(oldItem: DonationEntity, newItem: DonationEntity) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: DonationEntity, newItem: DonationEntity) = oldItem == newItem
    }
}