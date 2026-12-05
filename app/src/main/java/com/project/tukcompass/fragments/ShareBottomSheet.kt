package com.project.tukcompass.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.Chip
import com.project.tukcompass.databinding.BottomsheetShareBinding
import com.project.tukcompass.viewModels.ClubViewModel
import com.project.tukcompass.viewModels.PostEvent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ShareBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomsheetShareBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ClubViewModel by viewModels({ requireParentFragment() })

    private lateinit var postId: String
    private lateinit var currentClubId: String
    private var sharing = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomsheetShareBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        postId = requireArguments().getString(ARG_POST_ID).orEmpty()
        currentClubId = requireArguments().getString(ARG_CLUB_ID).orEmpty()

        val clubs = viewModel.myOtherClubs(currentClubId)
        if (clubs.isEmpty()) {
            binding.noClubsTxt.isVisible = true
        } else {
            clubs.forEach { club ->
                val chip = Chip(requireContext()).apply {
                    text = club.name
                    tag = club.clubSportsID
                    isCheckable = true
                    isCheckedIconVisible = true
                    setOnCheckedChangeListener { _, _ -> updateButton() }
                }
                binding.shareChips.addView(chip)
            }
        }

        binding.shareBtn.setOnClickListener { share() }
        collectEvents()
        updateButton()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun selectedIDs(): List<String> =
        (0 until binding.shareChips.childCount)
            .map { binding.shareChips.getChildAt(it) as Chip }
            .filter { it.isChecked }
            .map { it.tag as String }

    private fun updateButton() {
        binding.shareBtn.isEnabled = selectedIDs().isNotEmpty() && !sharing
    }

    private fun setSharing(value: Boolean) {
        sharing = value
        isCancelable = !value
        binding.errorTxt.isVisible = false
        binding.shareBtn.text = if (value) "Sharing…" else "Share"
        updateButton()
    }

    private fun share() {
        val ids = selectedIDs()
        if (ids.isEmpty()) return
        setSharing(true)
        viewModel.sharePost(postId, ids)
    }

    private fun collectEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.postEvents.collect { event ->
                    when (event) {
                        is PostEvent.Shared -> {
                            Toast.makeText(requireContext(), event.message, Toast.LENGTH_SHORT).show()
                            dismiss()
                        }
                        is PostEvent.Failed -> {
                            setSharing(false)
                            binding.errorTxt.text = event.message
                            binding.errorTxt.isVisible = true
                        }
                        else -> {}
                    }
                }
            }
        }
    }

    companion object {
        const val TAG = "ShareBottomSheet"
        private const val ARG_POST_ID = "postId"
        private const val ARG_CLUB_ID = "clubId"

        fun newInstance(postId: String, currentClubId: String) =
            ShareBottomSheet().apply {
                arguments = bundleOf(ARG_POST_ID to postId, ARG_CLUB_ID to currentClubId)
            }
    }
}