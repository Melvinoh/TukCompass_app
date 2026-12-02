package com.project.tukcompass.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.project.tukcompass.databinding.ViewholderDateBinding
import com.project.tukcompass.databinding.ViewholderReceiverBinding
import com.project.tukcompass.databinding.ViewholderSenderBinding
import com.project.tukcompass.models.MessageModel
import com.project.tukcompass.utills.statusIconRes
import com.project.tukcompass.utills.toHeaderLabel
import com.project.tukcompass.utills.toLocalDateOrNull
import com.project.tukcompass.utills.toMessageTimeLabel
import java.time.LocalDate

// What the list actually shows: date separators mixed in with messages
private sealed class ChatItem {
    data class DateHeader(val date: LocalDate, val label: String) : ChatItem()
    data class Msg(val message: MessageModel) : ChatItem()
}

class MessageAdapter(
    private val currentUserId: String?,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var messages: List<MessageModel> = emptyList()
    private var items: List<ChatItem> = emptyList()

    // Selection is tracked by messageID, so it survives list reloads
    private val selectedIds = mutableSetOf<String>()

    // Positions here are adapter positions (they include the date separators)
    var onItemLongClick: ((Int) -> Unit)? = null
    var onItemClick: ((Int) -> Unit)? = null

    companion object {
        private const val VIEW_TYPE_SENT = 1
        private const val VIEW_TYPE_RECEIVED = 2
        private const val VIEW_TYPE_DATE = 3
    }

    override fun getItemViewType(position: Int): Int {
        return when (val item = items[position]) {
            is ChatItem.DateHeader -> VIEW_TYPE_DATE
            is ChatItem.Msg ->
                if (item.message.senderID == currentUserId) VIEW_TYPE_SENT else VIEW_TYPE_RECEIVED
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_SENT -> SentMessageViewHolder(
                ViewholderSenderBinding.inflate(inflater, parent, false)
            )
            VIEW_TYPE_RECEIVED -> ReceivedMessageViewHolder(
                ViewholderReceiverBinding.inflate(inflater, parent, false)
            )
            else -> DateViewHolder(
                ViewholderDateBinding.inflate(inflater, parent, false)
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is ChatItem.DateHeader -> (holder as DateViewHolder).bind(item.label)

            is ChatItem.Msg -> {
                val message = item.message
                val isSelected = message.messageID in selectedIds
                when (holder) {
                    is SentMessageViewHolder -> holder.bind(message, isSelected)
                    is ReceivedMessageViewHolder -> holder.bind(message, isSelected)
                }

                holder.itemView.setOnLongClickListener {
                    val pos = holder.bindingAdapterPosition
                    if (pos != RecyclerView.NO_POSITION) onItemLongClick?.invoke(pos)
                    true
                }
                holder.itemView.setOnClickListener {
                    val pos = holder.bindingAdapterPosition
                    if (pos != RecyclerView.NO_POSITION) onItemClick?.invoke(pos)
                }
            }
        }
    }

    override fun getItemCount(): Int = items.size

    // ---------- View holders ----------

    class SentMessageViewHolder(private val binding: ViewholderSenderBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(message: MessageModel, isSelected: Boolean) {
            binding.root.isActivated = isSelected
            bindMessageContent(binding.textMessage, binding.imageMedia, binding.textTime, message)

            // Clock / one grey tick / two grey ticks / two blue ticks
            val icon = statusIconRes(message.status)
            if (icon != 0) {
                binding.imageStatus.visibility = View.VISIBLE
                binding.imageStatus.setImageResource(icon)
            } else {
                binding.imageStatus.visibility = View.GONE
            }
        }
    }

    class ReceivedMessageViewHolder(private val binding: ViewholderReceiverBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(message: MessageModel, isSelected: Boolean) {
            binding.root.isActivated = isSelected
            bindMessageContent(binding.textMessage, binding.imageMedia, binding.textTime, message)
        }
    }

    class DateViewHolder(private val binding: ViewholderDateBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(label: String) {
            binding.textDate.text = label
        }
    }

    // ---------- List ----------

    fun submitList(newMessages: List<MessageModel>) {
        val oldItems = items
        val newItems = buildItems(newMessages)

        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = oldItems.size
            override fun getNewListSize() = newItems.size

            override fun areItemsTheSame(o: Int, n: Int): Boolean {
                val a = oldItems[o]
                val b = newItems[n]
                return when {
                    a is ChatItem.DateHeader && b is ChatItem.DateHeader -> a.date == b.date
                    a is ChatItem.Msg && b is ChatItem.Msg ->
                        a.message.messageID == b.message.messageID
                    else -> false
                }
            }

            // Includes the status, so a tick that changes redraws its row
            override fun areContentsTheSame(o: Int, n: Int) = oldItems[o] == newItems[n]
        })

        messages = newMessages.toList()
        items = newItems
        selectedIds.retainAll(messages.map { it.messageID }.toSet())
        diff.dispatchUpdatesTo(this)
    }

    // Messages are oldest-first. Insert a separator whenever the calendar day changes.
    private fun buildItems(list: List<MessageModel>): List<ChatItem> {
        val result = mutableListOf<ChatItem>()
        var lastDate: LocalDate? = null

        for (message in list) {
            val date = message.createdAt.toLocalDateOrNull()
            if (date != null && date != lastDate) {
                result.add(ChatItem.DateHeader(date, date.toHeaderLabel()))
                lastDate = date
            }
            result.add(ChatItem.Msg(message))
        }
        return result
    }

    // ---------- Selection ----------

    fun toggleSelection(position: Int) {
        val item = items.getOrNull(position) as? ChatItem.Msg ?: return   // separators can't be selected
        val id = item.message.messageID
        if (!selectedIds.remove(id)) selectedIds.add(id)
        notifyItemChanged(position)
    }

    fun clearSelection() {
        val ids = selectedIds.toSet()
        selectedIds.clear()
        items.forEachIndexed { index, item ->
            if (item is ChatItem.Msg && item.message.messageID in ids) notifyItemChanged(index)
        }
    }

    fun getSelectedMessages(): List<MessageModel> =
        messages.filter { it.messageID in selectedIds }
}

// Shared by the sent and received rows
private fun bindMessageContent(
    text: TextView,
    image: ImageView,
    time: TextView,
    message: MessageModel
) {
    val content = message.messageContent
    if (content.isNullOrBlank()) {
        text.visibility = View.GONE          // no empty bubble for image-only messages
    } else {
        text.visibility = View.VISIBLE
        text.text = content
    }

    if (!message.mediaUrl.isNullOrEmpty()) {
        image.visibility = View.VISIBLE
        Glide.with(image.context).load(message.mediaUrl).into(image)
    } else {
        Glide.with(image.context).clear(image)   // stop a recycled row showing an old image
        image.visibility = View.GONE
    }

    time.text = message.createdAt.toMessageTimeLabel()
}