package com.project.tukcompass.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.project.tukcompass.R
import com.project.tukcompass.adapters.CommentsAdapter
import com.project.tukcompass.databinding.BottomsheetCommentsBinding
import com.project.tukcompass.models.CommentModel
import com.project.tukcompass.utills.EncryptedSharedPrefManager
import com.project.tukcompass.utills.Resource
import com.project.tukcompass.viewModels.ClubViewModel
import com.project.tukcompass.viewModels.PostEvent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class BottomsheetCommentFragment : BottomSheetDialogFragment() {

    private var _binding: BottomsheetCommentsBinding? = null
    private val binding get() = _binding!!

    // The SAME ViewModel as ClubFragment, so the comment count on the post card updates too
    private val viewModel: ClubViewModel by viewModels({ requireParentFragment() })

    private lateinit var adapter: CommentsAdapter
    private lateinit var postId: String

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomsheetCommentsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        postId = requireArguments().getString("postID").orEmpty()
        val postOwnerId = requireArguments().getString("postOwnerID").orEmpty()

        val user = EncryptedSharedPrefManager(requireContext()).getUser()

        adapter = CommentsAdapter(
            currentUserID = user?.userID.orEmpty(),
            postOwnerID = postOwnerId,
            onDelete = { comment -> confirmDelete(comment) }
        )

        Glide.with(this)
            .load(user?.profileUrl)
            .placeholder(R.drawable.ic_account)
            .error(R.drawable.ic_account)
            .into(binding.avatarImage)

        binding.commentsRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.commentsRecyclerView.adapter = adapter

        binding.sendBtn.setOnClickListener { send() }

        viewModel.openComments(postId)   // before observing, so old comments never flash
        observeComments()
        collectEvents()
    }

    override fun onStart() {
        super.onStart()
        // Resize for the keyboard and open fully, so the input stays visible
        dialog?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        (dialog as? BottomSheetDialog)?.behavior?.apply {
            state = BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun confirmDelete(comment: CommentModel) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Delete comment?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->
                viewModel.deleteComment(comment.commentID, postId)
            }
            .show()
    }

    private fun send() {
        val text = binding.editTxt.text.toString().trim()
        if (text.isEmpty()) return
        binding.sendBtn.isEnabled = false
        viewModel.addComment(postId, text)
    }

    private fun collectEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.postEvents.collect { event ->
                    when (event) {
                        is PostEvent.CommentAdded -> {
                            binding.editTxt.setText("")
                            binding.sendBtn.isEnabled = true
                        }
                        is PostEvent.Failed -> {
                            // The text stays in the box so the user can try again
                            binding.sendBtn.isEnabled = true
                            Toast.makeText(requireContext(), event.message, Toast.LENGTH_LONG).show()
                        }
                        else -> {}
                    }
                }
            }
        }
    }

    private fun observeComments() {
        viewModel.comment.observe(viewLifecycleOwner) { response ->
            when (response) {
                is Resource.Loading -> {
                    adapter.submitList(emptyList())
                    binding.loading.isVisible = true
                    binding.emptyState.isVisible = false
                }
                is Resource.Success -> {
                    binding.loading.isVisible = false
                    val list = response.data.comments
                    val grew = list.size > adapter.itemCount

                    adapter.submitList(list) {
                        if (grew && list.isNotEmpty()) {
                            binding.commentsRecyclerView.scrollToPosition(list.size - 1)
                        }
                    }
                    binding.emptyState.isVisible = list.isEmpty()
                }
                is Resource.Error -> {
                    binding.loading.isVisible = false
                    Toast.makeText(requireContext(), response.message, Toast.LENGTH_SHORT).show()
                }
                else -> {}
            }
        }
    }
}