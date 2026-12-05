package com.project.tukcompass.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.bumptech.glide.Glide
import com.project.tukcompass.R
import com.project.tukcompass.databinding.FragmentClubSportEnrolmentBinding
import com.project.tukcompass.models.ClubSportModel
import com.project.tukcompass.models.ClubSportReq
import com.project.tukcompass.utills.EncryptedSharedPrefManager
import com.project.tukcompass.utills.Resource
import com.project.tukcompass.utills.avoidKeyboard
import com.project.tukcompass.viewModels.ClubViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ClubSportEnrolment : Fragment() {

    private lateinit var binding: FragmentClubSportEnrolmentBinding
    private lateinit var club: ClubSportModel

    private val viewModel: ClubViewModel by viewModels()

    // Ignore old results that LiveData replays when the screen comes back
    private var awaitingEnrol = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentClubSportEnrolmentBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        club = requireArguments().getParcelable("club") ?: ClubSportModel()

        // Lift the form above the keyboard
        binding.root.avoidKeyboard()

        showClubAndUser()
        observeEnrolment()

        binding.backBtn.setOnClickListener { findNavController().popBackStack() }

        binding.submitBtn.setOnClickListener {
            awaitingEnrol = true
            setLoading(true)
            viewModel.enrollClubSport(ClubSportReq(club.clubSportsID))
        }
    }

    private fun showClubAndUser() {
        binding.clubNameTxt.text = club.name

        Glide.with(this)
            .load(club.profileURL)
            .placeholder(R.drawable.cultural)
            .error(R.drawable.cultural)
            .into(binding.avatarImage)

        // The name and registration number come from the logged-in user
        val user = EncryptedSharedPrefManager(requireContext()).getUser()
        binding.nameInput.setText("${user?.fname.orEmpty()} ${user?.sname.orEmpty()}".trim())
        binding.regNoInput.setText(user?.userID.orEmpty())
        binding.nameInput.isEnabled = false
        binding.regNoInput.isEnabled = false
    }

    // Registered once. Before, a new observer was added on every tap of the button.
    private fun observeEnrolment() {
        viewModel.enrollmentStatus.observe(viewLifecycleOwner) { response ->
            if (!awaitingEnrol) return@observe

            when (response) {
                is Resource.Success -> {
                    awaitingEnrol = false
                    setLoading(false)
                    SuccessDialogFragment.newInstance(
                        "You have successfully enrolled to ${club.name}!",
                        R.id.clubsFragment,
                        club = club
                    ).show(parentFragmentManager, "SuccessDialog")
                }
                is Resource.Error -> {
                    awaitingEnrol = false
                    setLoading(false)
                    Toast.makeText(requireContext(), response.message, Toast.LENGTH_SHORT).show()
                }
                else -> {}
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.submitBtn.isEnabled = !loading
        binding.submitBtn.text = if (loading) "Enrolling…" else "Enrol"
    }
}