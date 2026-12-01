package com.project.tukcompass.fragments

import android.os.Bundle
import android.view.ActionMode
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.project.tukcompass.R
import com.project.tukcompass.adapters.ChatAdapter
import com.project.tukcompass.databinding.FragmentChatBinding
import com.project.tukcompass.models.ChatModel
import com.project.tukcompass.utills.EncryptedSharedPrefManager
import com.project.tukcompass.utills.Resource
import com.project.tukcompass.viewModels.ChatsViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ChatFragment : Fragment() {

    private lateinit var binding: FragmentChatBinding
    private lateinit var sharedPrefManager: EncryptedSharedPrefManager
    private lateinit var chatAdapter: ChatAdapter
    private val viewModel: ChatsViewModel by viewModels()

    // 10.0.2.2 on the emulator, your PC's LAN IP on a real phone.
    // 127.0.0.1 points at the phone itself, so it won't reach your server.
    private val serverUrl = "http://127.0.0.1:3000/"
    private var socketConnectInitiated = false

    private var actionMode: ActionMode? = null
    private var awaitingDelete = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentChatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sharedPrefManager = EncryptedSharedPrefManager(requireContext())
        val token = sharedPrefManager.getToken() ?: return

        binding.fabNewMessage.setOnClickListener {
            findNavController().navigate(R.id.UserFragment)
        }

        setupRecyclerView()
        observeUserChats()
        observeDeleteResult()

        viewModel.getUserchats()

        if (!socketConnectInitiated) {
            viewModel.connectSocket(serverUrl, token)
            socketConnectInitiated = true
        }
    }

    override fun onResume() {
        super.onResume()
        // Back on the list: no chat is open any more
        viewModel.openChatID = null
    }

    // The adapter is created every time the view is created, because the RecyclerView
    // is new each time. Before, the adapter was created once, so after coming back
    // from a chat the new RecyclerView had no adapter and the list was blank.
    private fun setupRecyclerView() {
        chatAdapter = ChatAdapter { chat -> openChat(chat) }.apply {
            onItemLongClick = { chat ->
                if (actionMode == null) {
                    actionMode = requireActivity().startActionMode(chatActionModeCallback)
                }
                toggleSelection(chat.chatID)
            }
            onSelectionChanged = { count ->
                if (count == 0) actionMode?.finish()
                else actionMode?.title = "$count selected"
            }
        }
        binding.chatRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.chatRecyclerView.adapter = chatAdapter
    }

    private fun openChat(chat: ChatModel) {
        viewModel.openChatID = chat.chatID
        viewModel.clearUnread(chat.chatID)   // badge disappears instantly
        findNavController().navigate(R.id.messageFragment, bundleOf("chat" to chat))
    }

    private fun observeUserChats() {
        viewModel.chats.observe(viewLifecycleOwner) { response ->
            when (response) {
                is Resource.Success -> {
                    val chats = response.data?.chats ?: emptyList()
                    chatAdapter.updateAdapter(chats)
                    binding.emptyState.visibility =
                        if (chats.isEmpty()) View.VISIBLE else View.GONE
                }
                is Resource.Error -> {
                    Toast.makeText(requireContext(), response.message, Toast.LENGTH_SHORT).show()
                }
                else -> {}
            }
        }
    }

    // Registered once. Before, a new observer was added on every delete tap,
    // and it called popBackStack(), which left the chat list.
    private fun observeDeleteResult() {
        viewModel.deleteChatResult.observe(viewLifecycleOwner) { result ->
            if (!awaitingDelete) return@observe   // ignore the old value replayed on re-entry
            when (result) {
                is Resource.Success -> {
                    awaitingDelete = false
                    Toast.makeText(requireContext(), "Chat deleted", Toast.LENGTH_SHORT).show()
                }
                is Resource.Error -> {
                    awaitingDelete = false
                    Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show()
                }
                else -> {}
            }
        }
    }

    private val chatActionModeCallback = object : ActionMode.Callback {
        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            binding.chatMessages.visibility = View.GONE
            mode?.menuInflater?.inflate(R.menu.contextual_menu, menu)
            return true
        }

        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?) = false

        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
            return when (item?.itemId) {
                R.id.action_delete -> {
                    val selected = chatAdapter.getSelectedChats()
                    awaitingDelete = true
                    selected.forEach { viewModel.deleteChat(it.chatID) }
                    mode?.finish()
                    true
                }
                else -> false
            }
        }

        override fun onDestroyActionMode(mode: ActionMode?) {
            chatAdapter.clearSelection()
            actionMode = null
            binding.chatMessages.visibility = View.VISIBLE
        }
    }
}