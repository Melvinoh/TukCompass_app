package com.project.tukcompass.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.project.tukcompass.R
import com.project.tukcompass.databinding.ViewholderChatsBinding
import com.project.tukcompass.models.ChatModel
import com.project.tukcompass.utills.statusIconRes
import com.project.tukcompass.utills.toChatTimeLabel

class ChatAdapter(
    private var chats: List<ChatModel> = emptyList(),
    private val onItemClick: (ChatModel) -> Unit
) : RecyclerView.Adapter<ChatAdapter.ViewHolder>() {

    // Selection is tracked by chatID, so it survives list updates and re-ordering
    private val selectedIds = mutableSetOf<String>()

    var onItemLongClick: ((ChatModel) -> Unit)? = null
    var onSelectionChanged: ((Int) -> Unit)? = null

    val isSelecting: Boolean get() = selectedIds.isNotEmpty()

    inner class ViewHolder(val binding: ViewholderChatsBinding) :
        RecyclerView.ViewHolder(binding.root) {
        // Remember the normal (grey) time colour so it can be restored after a green one
        val defaultTimeColor: Int = binding.time.currentTextColor
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ViewholderChatsBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val chat = chats[position]
        val b = holder.binding
        val ctx = holder.itemView.context

        b.name.text = chat.receiverName
        b.text.text = when {
            !chat.message.isNullOrBlank() -> chat.message
            chat.lastMessageTime != null -> "📎 Attachment"   // media-only message
            else -> ""
        }
        b.time.text = chat.lastMessageTime.toChatTimeLabel()

        // Tick before the preview text, only when the last message is mine
        b.text.setCompoundDrawablesRelativeWithIntrinsicBounds(
            statusIconRes(chat.lastMessageStatus), 0, 0, 0
        )
        b.text.compoundDrawablePadding = (4 * ctx.resources.displayMetrics.density).toInt()

        if (chat.unreadCount > 0) {
            b.lable.visibility = View.VISIBLE
            b.lable.text = if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString()
            b.time.setTextColor(ContextCompat.getColor(ctx, R.color.green))
        } else {
            b.lable.visibility = View.GONE
            b.time.setTextColor(holder.defaultTimeColor)
        }

        Glide.with(ctx)
            .load(chat.profileUrl)
            .placeholder(R.drawable.ic_account)
            .error(R.drawable.ic_account)
            .into(b.avatarImage)

        holder.itemView.isActivated = chat.chatID in selectedIds

        holder.itemView.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos == RecyclerView.NO_POSITION) return@setOnClickListener
            val item = chats[pos]
            if (isSelecting) toggleSelection(item.chatID) else onItemClick(item)
        }

        holder.itemView.setOnLongClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos == RecyclerView.NO_POSITION) return@setOnLongClickListener true
            onItemLongClick?.invoke(chats[pos])
            true
        }
    }

    override fun getItemCount(): Int = chats.size

    fun updateAdapter(newChats: List<ChatModel>) {
        val old = chats
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = old.size
            override fun getNewListSize() = newChats.size
            override fun areItemsTheSame(o: Int, n: Int) = old[o].chatID == newChats[n].chatID
            override fun areContentsTheSame(o: Int, n: Int) = old[o] == newChats[n]
        })
        chats = newChats
        // Forget selections for chats that no longer exist
        selectedIds.retainAll(newChats.map { it.chatID }.toSet())
        diff.dispatchUpdatesTo(this)
    }

    fun toggleSelection(chatID: String) {
        if (!selectedIds.remove(chatID)) selectedIds.add(chatID)
        val index = chats.indexOfFirst { it.chatID == chatID }
        if (index != -1) notifyItemChanged(index)
        onSelectionChanged?.invoke(selectedIds.size)
    }

    // Does not call onSelectionChanged, otherwise finishing the ActionMode would loop
    fun clearSelection() {
        val ids = selectedIds.toSet()
        selectedIds.clear()
        chats.forEachIndexed { i, c -> if (c.chatID in ids) notifyItemChanged(i) }
    }

    fun getSelectedChats(): List<ChatModel> = chats.filter { it.chatID in selectedIds }
}