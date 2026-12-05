package com.project.tukcompass.adapters

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.project.tukcompass.R
import com.project.tukcompass.databinding.ViewholderPostBinding
import com.project.tukcompass.models.PostModel
import com.project.tukcompass.utills.toTimeAgo

class PostAdapter(
    private val onLike: (PostModel) -> Unit,
    private val onComment: (PostModel) -> Unit,
    private val onShare: (PostModel) -> Unit,
    private val currentUserID: String,
    private val onDelete: (PostModel) -> Unit
) : ListAdapter<PostModel, PostAdapter.ViewHolder>(DIFF) {

    class ViewHolder(val binding: ViewholderPostBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ViewholderPostBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val post = getItem(position)
        val b = holder.binding
        val ctx = holder.itemView.context
        val content = post.posts_tb
        val author = content.user_tb

        b.nameTxt.text = "${author.fname} ${author.sname}"
        b.timeTxt.text = content.date.toTimeAgo()

        Glide.with(ctx)
            .load(author.profileUrl)
            .placeholder(R.drawable.ic_account)
            .error(R.drawable.ic_account)
            .into(b.profilePic)

        // Shared into this club by someone
        if (post.sharedBy != null) {
            b.sharedRow.visibility = View.VISIBLE
            b.sharedTxt.text = "Shared by ${post.sharedByName ?: "a member"}"
        } else {
            b.sharedRow.visibility = View.GONE
        }

        // Text and image are both optional
        val text: String? = content.description
        if (text.isNullOrBlank()) {
            b.message.visibility = View.GONE
        } else {
            b.message.visibility = View.VISIBLE
            b.message.text = text
        }

        val imageUrl: String? = content.imageURL
        if (imageUrl.isNullOrEmpty()) {
            Glide.with(ctx).clear(b.postImage)
            b.postImage.visibility = View.GONE
        } else {
            b.postImage.visibility = View.VISIBLE
            Glide.with(ctx).load(imageUrl).into(b.postImage)
        }

        // Heart
        if (post.likedByMe) {
            b.likeIcon.setImageResource(R.drawable.ic_heart_filled)
            b.likeIcon.imageTintList = null
        } else {
            b.likeIcon.setImageResource(R.drawable.favourite_outlined)
            b.likeIcon.imageTintList = ColorStateList.valueOf(0xFF666666.toInt())
        }
        b.likesTxt.text = post.likesCount.toString()
        b.commentsTxt.text = post.commentsCount.toString()

        // Only the author sees the menu (the server also refuses anyone else)
        val isMine = !content.userID.isNullOrEmpty() && content.userID == currentUserID
        b.moreBtn.visibility = if (isMine) View.VISIBLE else View.GONE
        b.moreBtn.setOnClickListener { anchor ->
            val menu = PopupMenu(anchor.context, anchor)
            menu.menu.add(0, MENU_DELETE, 0, "Delete post")
            menu.setOnMenuItemClickListener { item ->
                if (item.itemId == MENU_DELETE) itemAt(holder)?.let(onDelete)
                true
            }
            menu.show()
        }

        b.likeBtn.setOnClickListener { itemAt(holder)?.let(onLike) }
        b.commentBtn.setOnClickListener { itemAt(holder)?.let(onComment) }
        b.shareBtn.setOnClickListener { itemAt(holder)?.let(onShare) }
    }

    private fun itemAt(holder: ViewHolder): PostModel? {
        val pos = holder.bindingAdapterPosition
        return if (pos == RecyclerView.NO_POSITION) null else getItem(pos)
    }

    companion object {
        private const val MENU_DELETE = 1

        private val DIFF = object : DiffUtil.ItemCallback<PostModel>() {
            override fun areItemsTheSame(a: PostModel, b: PostModel) = a.postID == b.postID
            override fun areContentsTheSame(a: PostModel, b: PostModel) = a == b
        }
    }
}