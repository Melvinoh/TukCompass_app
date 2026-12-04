package com.project.tukcompass.models

data class PostModel(
    val postID: String,
    val clubSportID: String,
    val posts_tb: PostContent,
    val sharedBy: String? = null,
    val sharedByName: String? = null,
    val likesCount: Int = 0,
    val commentsCount: Int = 0,
    val likedByMe: Boolean = false,
)

data class PostContent(
    val description: String,
    val imageURL: String?,
    val date: String,
    val user_tb: UserModels,
    val userID: String? = null,
)

data class PostResponse(
    val posts: List<PostModel>,
)

data class PostReqData(
    val clubID: String,
    val description: String,
)

data class CreatedPost(val postID: String = "")

data class CreatePostResponse(
    val message: String = "",
    val post: CreatedPost? = null,
)

data class LikeResponse(
    val message: String = "",
    val liked: Boolean = false,
    val likesCount: Int = 0,
)

data class SharePostRequest(
    val postID: String,
    val clubIDs: List<String>,
)

data class SharePostResponse(
    val message: String = "",
    val shared: List<String> = emptyList(),
    val skipped: List<String> = emptyList(),
)

data class CommentModel(
    val commentID: String,
    val description: String,
    val user_tb: UserModels,
    val createdAt: String? = null,
    val userID: String? = null,
)

data class CommentResponse(
    val comments: List<CommentModel> = emptyList(),
    val count: Int = 0,
)

data class CommentRequest(
    val postID: String
)

data class CommentReqData(
    val postID: String,
    val description: String
)