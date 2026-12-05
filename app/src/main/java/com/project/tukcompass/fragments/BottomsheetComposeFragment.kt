package com.project.tukcompass.fragments

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.Chip
import com.project.tukcompass.databinding.BottomsheetComposeBinding
import com.project.tukcompass.viewModels.ClubViewModel
import com.project.tukcompass.viewModels.PostEvent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class BottomSheetComposeFragment : BottomSheetDialogFragment() {

    private var _binding: BottomsheetComposeBinding? = null
    private val binding get() = _binding!!

    // The SAME ViewModel as ClubFragment (this sheet is shown from its childFragmentManager)
    private val viewModel: ClubViewModel by viewModels({ requireParentFragment() })

    private var imageUri: Uri? = null
    private var sending = false
    private lateinit var clubId: String

    private val pickImage = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? -> uri?.let { setImage(it) } }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomsheetComposeBinding.inflate(inflater, container, false)
        return binding.root
    }

    @Suppress("DEPRECATION")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        clubId = requireArguments().getString(ARG_CLUB_ID).orEmpty()
        val clubName = requireArguments().getString(ARG_CLUB_NAME).orEmpty()
        binding.clubNameTxt.text = "Posting to $clubName"

        buildShareChips()
        savedInstanceState?.getParcelable<Uri>(STATE_IMAGE)?.let { setImage(it) }

        binding.editTxt.doAfterTextChanged { updateState() }
        binding.closeBtn.setOnClickListener { dismiss() }
        binding.selectImage.setOnClickListener { pickImage.launch("image/*") }
        binding.removeImage.setOnClickListener { clearImage() }
        binding.submitPost.setOnClickListener { submit() }

        collectEvents()
        updateState()
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        (dialog as? BottomSheetDialog)?.behavior?.apply {
            state = BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable(STATE_IMAGE, imageUri)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun collectEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.postEvents.collect { event ->
                    when (event) {
                        is PostEvent.Created -> {
                            event.warning?.let {
                                Toast.makeText(requireContext(), it, Toast.LENGTH_LONG).show()
                            }
                            dismiss()
                        }
                        is PostEvent.Failed -> showError(event.message)
                        else -> {}
                    }
                }
            }
        }
    }

    // ---------- Image ----------

    private fun setImage(uri: Uri) {
        imageUri = uri
        Glide.with(this).load(uri).centerCrop().into(binding.previewImage)
        binding.previewContainer.isVisible = true
        updateState()
    }

    private fun clearImage() {
        imageUri = null
        Glide.with(this).clear(binding.previewImage)
        binding.previewContainer.isVisible = false
        updateState()
    }

    // ---------- "Also share to" ----------

    private fun buildShareChips() {
        viewModel.myOtherClubs(clubId).forEach { club ->
            val chip = Chip(requireContext()).apply {
                text = club.name
                tag = club.clubSportsID
                isCheckable = true
                isCheckedIconVisible = true
            }
            binding.shareChips.addView(chip)
        }
        binding.shareSection.isVisible = binding.shareChips.childCount > 0
    }

    private fun selectedClubIDs(): List<String> =
        (0 until binding.shareChips.childCount)
            .map { binding.shareChips.getChildAt(it) as Chip }
            .filter { it.isChecked }
            .map { it.tag as String }

    // ---------- State ----------

    private fun updateState() {
        val length = binding.editTxt.text?.length ?: 0
        binding.charCount.text = "$length/$MAX_LENGTH"
        val hasContent = binding.editTxt.text.toString().isNotBlank() || imageUri != null
        binding.submitPost.isEnabled = hasContent && !sending
    }

    private fun setSending(value: Boolean) {
        sending = value
        isCancelable = !value
        binding.progress.isVisible = value
        binding.errorTxt.isVisible = false
        binding.submitPost.text = if (value) "Posting…" else "Post"
        binding.editTxt.isEnabled = !value
        binding.selectImage.isEnabled = !value
        binding.removeImage.isEnabled = !value
        binding.closeBtn.isEnabled = !value
        updateState()
    }

    private fun showError(message: String) {
        setSending(false)
        binding.errorTxt.text = message
        binding.errorTxt.isVisible = true
    }

    private fun submit() {
        val text = binding.editTxt.text.toString().trim()
        if (text.isEmpty() && imageUri == null) return

        setSending(true)
        viewModel.createPost(
            description = text,
            clubID = clubId,
            imageUri = imageUri,
            shareTo = selectedClubIDs(),
            context = requireContext().applicationContext
        )
    }

    companion object {
        const val MAX_LENGTH = 255
        private const val ARG_CLUB_ID = "clubId"
        private const val ARG_CLUB_NAME = "clubName"
        private const val STATE_IMAGE = "state_image"

        fun newInstance(clubId: String, clubName: String = "") =
            BottomSheetComposeFragment().apply {
                arguments = bundleOf(ARG_CLUB_ID to clubId, ARG_CLUB_NAME to clubName)
            }
    }
}