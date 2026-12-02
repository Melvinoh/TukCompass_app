package com.project.tukcompass.fragments

import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.ActionMode
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.project.tukcompass.R
import com.project.tukcompass.adapters.MessageAdapter
import com.project.tukcompass.databinding.FragmentMessageBinding
import com.project.tukcompass.models.ChatModel
import com.project.tukcompass.models.ContactsModel
import com.project.tukcompass.utills.EncryptedSharedPrefManager
import com.project.tukcompass.utills.Resource
import com.project.tukcompass.utills.toLastSeenLabel
import com.project.tukcompass.viewModels.ChatsViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MessageFragment : Fragment() {

    private lateinit var binding: FragmentMessageBinding
    private val viewModel: ChatsViewModel by viewModels()
    private lateinit var adapter: MessageAdapter
    private var actionMode: ActionMode? = null
    private lateinit var chatInfo: ChatModel
    private lateinit var contactInfo: ContactsModel
    private lateinit var sharedPrefManager: EncryptedSharedPrefManager
    private var imageUri: Uri? = null

    // Known for existing chats, or after the first message to a new contact is sent
    private var currentChatID: String? = null
    private var awaitingDelete = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentMessageBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val contactArg = arguments?.getParcelable<ContactsModel>("contacts")
        val chatArg = arguments?.getParcelable<ChatModel>("chat")

        Log.d("MessageFragment", "chatArg: $chatArg, contactArg: $contactArg")

        sharedPrefManager = EncryptedSharedPrefManager(requireContext())
        val user = sharedPrefManager.getUser() ?: return

        adapter = MessageAdapter(currentUserId = user.userID).apply {
            onItemLongClick = { pos -> enableActionMode(pos) }
            onItemClick = { pos -> if (actionMode != null) toggleSelection(pos) }
        }

        binding.chatMessagesRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.chatMessagesRecyclerView.adapter = adapter

        // When the keyboard opens the list gets shorter, so stay on the latest message
        binding.chatMessagesRecyclerView.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, oldBottom ->
            if (bottom < oldBottom && adapter.itemCount > 0) {
                binding.chatMessagesRecyclerView.post {
                    binding.chatMessagesRecyclerView.scrollToPosition(adapter.itemCount - 1)
                }
            }
        }

        binding.emptyState.visibility = View.GONE

        // This screen has its own ViewModel, so it must start listening for live
        // messages, deletions and ticks itself
        viewModel.startListeningForMessages()

        if (chatArg != null) {
            chatInfo = chatArg
            currentChatID = chatArg.chatID

            lifecycleScope.launch {
                viewModel.connected.filter { it }.first()
                viewModel.joinChat(chatArg.chatID)
            }

            binding.nameTxt.text = chatArg.receiverName
            Glide.with(requireContext())
                .load(chatArg.profileUrl)
                .placeholder(R.drawable.user_outlined)
                .into(binding.profilePic)

            viewModel.loadMessages(chatArg.chatID)
        }

        if (contactArg != null) {
            contactInfo = contactArg
            binding.nameTxt.text = "${contactArg.fname} ${contactArg.sname}"
            Glide.with(requireContext())
                .load(contactArg.profileUrl)
                .placeholder(R.drawable.user_outlined)
                .into(binding.profilePic)
        }

        // Online / last seen under the name (green for online, grey for last seen)
        viewModel.presence.observe(viewLifecycleOwner) { p ->
            val label = if (p.online) "online" else p.lastSeen.toLastSeenLabel()
            binding.statusTxt.text = label
            binding.statusTxt.setTextColor(
                if (p.online) 0xFF4CAF50.toInt() else 0xFF8696A0.toInt()
            )
            binding.statusTxt.visibility = if (label.isEmpty()) View.GONE else View.VISIBLE
        }

        // Ask for the person's status once the socket is connected
        val presenceUserID = (chatArg?.receiverID ?: contactArg?.userID)?.takeIf { it.isNotEmpty() }
        if (presenceUserID != null) {
            lifecycleScope.launch {
                viewModel.connected.filter { it }.first()
                viewModel.watchPresence(presenceUserID)
            }
        }

        viewModel.messages.observe(viewLifecycleOwner) { resource ->
            when (resource) {
                is Resource.Success -> {
                    val results = resource.data ?: emptyList()

                    // Only jump to the bottom if you were already there,
                    // or if you just sent a message
                    val lm = binding.chatMessagesRecyclerView.layoutManager as LinearLayoutManager
                    val wasAtBottom = adapter.itemCount == 0 ||
                            lm.findLastVisibleItemPosition() >= adapter.itemCount - 2

                    adapter.submitList(results)

                    if (results.isNotEmpty() &&
                        (wasAtBottom || results.last().senderID == user.userID)
                    ) {
                        binding.chatMessagesRecyclerView.scrollToPosition(adapter.itemCount - 1)
                    }
                }
                is Resource.Error -> {
                    Toast.makeText(requireContext(), resource.message, Toast.LENGTH_SHORT).show()
                }
                else -> { /* loading: ignore */ }
            }
        }

        // For a chat started from the contacts screen, the chat ID is only known
        // after the first message is sent
        viewModel.sendResponse.observe(viewLifecycleOwner) { res ->
            if (res.data.chatID.isNotEmpty()) currentChatID = res.data.chatID
        }

        observeDeleteResult()

        binding.backBtn.setOnClickListener {
            // Go back to the EXISTING chat list instead of stacking a new copy on top
            if (!findNavController().popBackStack(R.id.chatFragment, false)) {
                findNavController().navigate(R.id.chatFragment)
            }
        }

        binding.addBtn.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        val receiverID = when {
            chatArg != null -> chatArg.receiverID
            contactArg != null -> contactArg.userID
            else -> null
        }

        binding.sendBtn.setOnClickListener {
            val text = binding.messageInput.text.toString().trim()
            val receiver = receiverID ?: return@setOnClickListener

            // Allow image-only messages too
            if (text.isNotEmpty() || imageUri != null) {
                viewModel.sendMessage(
                    receiverID = receiver,
                    type = "private",
                    message = text,
                    chatName = null,
                    chatAvatar = null,
                    imageUri = imageUri,
                    context = requireContext()
                )
                binding.messageInput.text?.clear()
                binding.imagePreview.visibility = View.GONE
                imageUri = null   // otherwise the same image is re-sent with every later message
            }
        }
    }

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            imageUri = it
            binding.imagePreview.setImageURI(it)
            binding.imagePreview.visibility = View.VISIBLE
        }
    }

    // Registered once. Before, a new observer was added on every delete tap.
    private fun observeDeleteResult() {
        viewModel.deleteMessageResult.observe(viewLifecycleOwner) { result ->
            if (!awaitingDelete) return@observe   // ignore a replayed old value
            when (result) {
                is Resource.Success -> {
                    awaitingDelete = false
                    Toast.makeText(requireContext(), "Message deleted", Toast.LENGTH_SHORT).show()
                }
                is Resource.Error -> {
                    awaitingDelete = false
                    Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show()
                }
                else -> {}
            }
        }
    }

    private fun enableActionMode(position: Int) {
        if (actionMode == null) {
            binding.topBar.visibility = View.GONE
            actionMode = requireActivity().startActionMode(actionModeCallback)
        }
        toggleSelection(position)
    }

    private fun toggleSelection(position: Int) {
        adapter.toggleSelection(position)
        val count = adapter.getSelectedMessages().size
        if (count == 0) {
            actionMode?.finish()
        } else {
            actionMode?.title = "$count"
        }
    }

    private val actionModeCallback = object : ActionMode.Callback {
        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            mode?.menuInflater?.inflate(R.menu.contextual_menu, menu)
            return true
        }

        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?) = false

        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
            return when (item?.itemId) {
                R.id.action_delete -> {
                    val selected = adapter.getSelectedMessages()
                    Toast.makeText(
                        requireContext(),
                        "Delete ${selected.size} messages",
                        Toast.LENGTH_SHORT
                    ).show()

                    awaitingDelete = true
                    selected.forEach {
                        viewModel.deleteMessage(it.messageID, it.chatID)
                    }

                    mode?.finish()
                    true
                }
                R.id.action_forward -> {
                    val selected = adapter.getSelectedMessages()
                    Toast.makeText(
                        requireContext(),
                        "Forward ${selected.size} messages",
                        Toast.LENGTH_SHORT
                    ).show()
                    mode?.finish()
                    true
                }
                else -> false
            }
        }

        override fun onDestroyActionMode(mode: ActionMode?) {
            adapter.clearSelection()
            actionMode = null
            binding.topBar.visibility = View.VISIBLE
        }
    }

    override fun onDestroyView() {
        viewModel.stopWatchingPresence()
        actionMode?.finish()
        // Leave the chat room. Otherwise live events for this chat keep arriving after
        // you leave, and reloading them marks the chat as read on the server.
        currentChatID?.let { viewModel.leaveChat(it) }
        super.onDestroyView()
    }

    companion object {
        fun newInstance(chat: ChatModel) = MessageFragment().apply {
            arguments = bundleOf("chat" to chat)
        }
    }
}