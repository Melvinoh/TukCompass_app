package com.project.tukcompass.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.project.tukcompass.adapters.PostAdapter
import com.project.tukcompass.databinding.FragmentClubBinding
import com.project.tukcompass.models.ClubSportModel
import com.project.tukcompass.models.PostModel
import com.project.tukcompass.utills.EncryptedSharedPrefManager
import com.project.tukcompass.utills.Resource
import com.project.tukcompass.viewModels.ClubViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ClubFragment : Fragment() {

    private lateinit var binding: FragmentClubBinding
    private val viewModel: ClubViewModel by viewModels()
    private lateinit var club: ClubSportModel
    private lateinit var clubId: String
    private lateinit var postAdapter: PostAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentClubBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        club = requireArguments().getParcelable<ClubSportModel>("club") ?: ClubSportModel()
        clubId = club.clubSportsID

        setupHeader()
        setupList()
        observePosts()
        collectMessages()

        binding.backBtn.setOnClickListener { findNavController().popBackStack() }
        binding.fabAddPost.setOnClickListener {
            showSheet(BottomSheetComposeFragment.newInstance(clubId, club.name), TAG_COMPOSE)
        }

        viewModel.getPosts(clubId)
        viewModel.getMyClubs()   // for the "Also share to" and "Share" pickers
    }

    private fun setupHeader() {
        Glide.with(requireContext()).load(club.coverURL).into(binding.headerImage)
        Glide.with(requireContext()).load(club.profileURL).into(binding.avatarImage)
        Glide.with(requireContext()).load(club.profileURL).into(binding.avatarTab)

        binding.titleText.text = club.name
        binding.titleTab.text = club.name

        binding.appBarLayout.addOnOffsetChangedListener { appBar, verticalOffset ->
            val total = appBar.totalScrollRange.toFloat()
            if (total == 0f) return@addOnOffsetChangedListener

            val ratio = -verticalOffset.toFloat() / total
            binding.headerImage.alpha = 1f - ratio
            binding.tabContainer.alpha = ratio

            val scale = 1f - (ratio * 0.2f)
            binding.headerContainer.scaleX = scale
            binding.headerContainer.scaleY = scale
            binding.headerContainer.translationY = -ratio * 300
        }
    }

    private fun setupList() {
        val myID = EncryptedSharedPrefManager(requireContext()).getUser()?.userID.orEmpty()

        postAdapter = PostAdapter(
            onLike = { post -> viewModel.toggleLike(post.postID) },
            onComment = { post -> openComments(post) },
            onShare = { post ->
                showSheet(ShareBottomSheet.newInstance(post.postID, clubId), ShareBottomSheet.TAG)
            },
            currentUserID = myID,
            onDelete = { post -> confirmDeletePost(post) }
        )
        binding.recyclerViewPosts.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerViewPosts.adapter = postAdapter
    }

    private fun observePosts() {
        viewModel.posts.observe(viewLifecycleOwner) { response ->
            when (response) {
                is Resource.Success -> {
                    val posts = response.data.posts
                    val firstBefore = postAdapter.currentList.firstOrNull()?.postID

                    postAdapter.submitList(posts) {
                        // A new post appeared at the top: scroll up to it
                        val firstNow = posts.firstOrNull()?.postID
                        if (firstBefore != null && firstNow != null && firstNow != firstBefore) {
                            binding.recyclerViewPosts.scrollToPosition(0)
                        }
                    }
                    binding.emptyPosts.visibility = if (posts.isEmpty()) View.VISIBLE else View.GONE
                }
                is Resource.Error -> {
                    Toast.makeText(requireContext(), response.message, Toast.LENGTH_SHORT).show()
                }
                else -> {}
            }
        }
    }

    // Like and delete results, and other one-off messages
    private fun collectMessages() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.messages.collect { message ->
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun openComments(post: PostModel) {
        val sheet = BottomsheetCommentFragment().apply {
            arguments = bundleOf(
                "postID" to post.postID,
                "postOwnerID" to post.posts_tb.userID.orEmpty()
            )
        }
        showSheet(sheet, TAG_COMMENTS)
    }

    private fun confirmDeletePost(post: PostModel) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Delete post?")
            .setMessage(
                "This removes the post, with its likes and comments, " +
                        "from every club or sport it was shared to."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ -> viewModel.deletePost(post.postID) }
            .show()
    }

    // Shown from childFragmentManager so the sheets share this fragment's ViewModel.
    // The tag check stops a double tap from stacking two sheets.
    private fun showSheet(sheet: DialogFragment, tag: String) {
        if (childFragmentManager.findFragmentByTag(tag) == null) {
            sheet.show(childFragmentManager, tag)
        }
    }

    companion object {
        private const val TAG_COMPOSE = "ComposePostBottomSheet"
        private const val TAG_COMMENTS = "commentBottomSheet"
    }
}