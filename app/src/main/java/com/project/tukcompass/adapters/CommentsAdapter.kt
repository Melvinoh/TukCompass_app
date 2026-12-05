package com.project.tukcompass.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.project.tukcompass.R
import com.project.tukcompass.databinding.ViewholderCommentsBinding
import com.project.tukcompass.models.CommentModel
import com.project.tukcompass.utills.toTimeAgo

class CommentsAdapter(
    private val currentUserID: String,
    private val postOwnerID: String,
    private val onDelete: (CommentModel) -> Unit
) : ListAdapter<CommentModel, CommentsAdapter.ViewHolder>(DIFF) {

    class ViewHolder(val binding: ViewholderCommentsBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ViewholderCommentsBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val comment = getItem(position)
        val b = holder.binding
        val author = comment.user_tb

        b.nameTxt.text = "${author.fname} ${author.sname}"
        b.commentsTxt.text = comment.description
        b.timeTxt.text = comment.createdAt.toTimeAgo()

        Glide.with(holder.itemView.context)
            .load(author.profileUrl)
            .placeholder(R.drawable.ic_account)
            .error(R.drawable.ic_account)
            .into(b.profilePic)

        // The comment's author, or the author of the post, can delete it (hold to delete)
        val canDelete = currentUserID.isNotEmpty() &&
                (comment.userID == currentUserID || postOwnerID == currentUserID)

        if (canDelete) {
            holder.itemView.setOnLongClickListener {
                onDelete(comment)
                true
            }
        } else {
            holder.itemView.setOnLongClickListener(null)
            holder.itemView.isLongClickable = false
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<CommentModel>() {
            override fun areItemsTheSame(a: CommentModel, b: CommentModel) =
                a.commentID == b.commentID

            override fun areContentsTheSame(a: CommentModel, b: CommentModel) = a == b
        }
    }
}