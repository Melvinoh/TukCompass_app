package com.project.tukcompass.viewModels

import android.content.Context
import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.tukcompass.models.ClubSportModel
import com.project.tukcompass.models.ClubSportReq
import com.project.tukcompass.models.ClubSportResponse
import com.project.tukcompass.models.CommentReqData
import com.project.tukcompass.models.CommentRequest
import com.project.tukcompass.models.CommentResponse
import com.project.tukcompass.models.EnrollmentStatus
import com.project.tukcompass.models.PostModel
import com.project.tukcompass.models.PostResponse
import com.project.tukcompass.repositories.ClubRepo
import com.project.tukcompass.utills.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

// One-off results the bottom sheets react to (close, show an error, clear the box)
sealed class PostEvent {
    data class Created(val warning: String? = null) : PostEvent()
    data class Shared(val message: String) : PostEvent()
    object CommentAdded : PostEvent()
    data class Failed(val message: String) : PostEvent()
}

@HiltViewModel
class ClubViewModel @Inject constructor(private val repo: ClubRepo) : ViewModel() {

    private val _clubSports = MutableLiveData<Resource<ClubSportResponse>>()
    val clubSports: LiveData<Resource<ClubSportResponse>> = _clubSports

    private val _myClubSports = MutableLiveData<Resource<ClubSportResponse>>()
    val myClubSports: LiveData<Resource<ClubSportResponse>> = _myClubSports

    private val _enrolmentStatus = MutableLiveData<Resource<EnrollmentStatus>>()
    val enrollmentStatus: LiveData<Resource<EnrollmentStatus>> = _enrolmentStatus

    private val _posts = MutableLiveData<Resource<PostResponse>>()
    val posts: LiveData<Resource<PostResponse>> = _posts

    private val _comments = MutableLiveData<Resource<CommentResponse>>()
    val comment: LiveData<Resource<CommentResponse>> = _comments

    // Results the bottom sheets react to
    private val _postEvents = MutableSharedFlow<PostEvent>(extraBufferCapacity = 8)
    val postEvents: SharedFlow<PostEvent> = _postEvents

    // Plain messages for ClubFragment to toast (like and delete results)
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages

    private val likesInFlight = mutableSetOf<String>()
    private val deletesInFlight = mutableSetOf<String>()

    // ---------- Clubs & sports ----------

    fun getClubSport() {
        viewModelScope.launch {
            _clubSports.value = Resource.Loading
            _clubSports.value = repo.getClubSport()
        }
    }

    fun getMyClubs() {
        viewModelScope.launch {
            _myClubSports.value = Resource.Loading
            _myClubSports.value = repo.getMyClubs()
        }
    }

    fun enrollClubSport(clubSportID: ClubSportReq) {
        viewModelScope.launch {
            _enrolmentStatus.value = Resource.Loading
            _enrolmentStatus.value = repo.enrollClubSport(clubSportID)
        }
    }

    // The clubs and sports I belong to, except the one I'm in now.
    // ADJUST: use the real list name inside your ClubSportResponse if it isn't "clubSports".
    fun myOtherClubs(currentClubID: String): List<ClubSportModel> {
        val result = _myClubSports.value
        if (result !is Resource.Success) return emptyList()
        return result.data.clubSports.filter { it.clubSportsID != currentClubID }
    }

    // ---------- Posts ----------

    fun getPosts(id: String) {
        viewModelScope.launch {
            // Only show the loading state the first time, so the list doesn't flash
            if (_posts.value !is Resource.Success) _posts.value = Resource.Loading
            _posts.value = repo.getPosts(id)
        }
    }

    fun createPost(
        description: String,
        clubID: String,
        imageUri: Uri?,
        shareTo: List<String>,
        context: Context
    ) {
        viewModelScope.launch {
            when (val result = repo.createPost(description, clubID, imageUri, context)) {
                is Resource.Success -> {
                    var warning: String? = null
                    val postID = result.data.post?.postID.orEmpty()

                    if (shareTo.isNotEmpty() && postID.isNotEmpty()) {
                        val share = repo.sharePost(postID, shareTo)
                        if (share is Resource.Error) {
                            warning = "Posted, but sharing failed: ${share.message}"
                        }
                    }

                    getPosts(clubID)
                    _postEvents.emit(PostEvent.Created(warning))
                }
                is Resource.Error -> _postEvents.emit(PostEvent.Failed(result.message))
                else -> {}
            }
        }
    }

    fun deletePost(postID: String) {
        if (!deletesInFlight.add(postID)) return   // ignore double taps

        viewModelScope.launch {
            when (val result = repo.deletePost(postID)) {
                is Resource.Success -> {
                    removePost(postID)
                    _messages.emit("Post deleted")
                }
                is Resource.Error -> _messages.emit(result.message)
                else -> {}
            }
            deletesInFlight.remove(postID)
        }
    }

    // ---------- Likes ----------

    fun toggleLike(postID: String) {
        if (!likesInFlight.add(postID)) return   // ignore taps while one is in flight

        updatePost(postID) { it.withLikeToggled() }   // show the change straight away

        viewModelScope.launch {
            when (val result = repo.likePost(postID)) {
                is Resource.Success -> updatePost(postID) {
                    it.copy(likedByMe = result.data.liked, likesCount = result.data.likesCount)
                }
                is Resource.Error -> {
                    updatePost(postID) { it.withLikeToggled() }   // undo
                    _messages.emit(result.message)
                }
                else -> {}
            }
            likesInFlight.remove(postID)
        }
    }

    private fun PostModel.withLikeToggled(): PostModel {
        val nowLiked = !likedByMe
        val count = (likesCount + if (nowLiked) 1 else -1).coerceAtLeast(0)
        return copy(likedByMe = nowLiked, likesCount = count)
    }

    // ---------- Sharing ----------

    fun sharePost(postID: String, clubIDs: List<String>) {
        if (clubIDs.isEmpty()) return
        viewModelScope.launch {
            when (val result = repo.sharePost(postID, clubIDs)) {
                is Resource.Success -> {
                    val count = result.data.shared.size
                    val text = when (count) {
                        0 -> "Already shared there"
                        1 -> "Shared to 1 place"
                        else -> "Shared to $count places"
                    }
                    _postEvents.emit(PostEvent.Shared(text))
                }
                is Resource.Error -> _postEvents.emit(PostEvent.Failed(result.message))
                else -> {}
            }
        }
    }

    // ---------- Comments ----------

    // Clears the previous post's comments, then loads this post's
    fun openComments(postID: String) {
        _comments.value = Resource.Loading
        loadComments(postID)
    }

    private fun loadComments(postID: String) {
        viewModelScope.launch {
            _comments.value = repo.getComments(CommentRequest(postID))
        }
    }

    fun addComment(postID: String, text: String) {
        viewModelScope.launch {
            when (val result = repo.addComments(CommentReqData(postID, text))) {
                is Resource.Success -> {
                    updatePost(postID) { it.copy(commentsCount = it.commentsCount + 1) }
                    _postEvents.emit(PostEvent.CommentAdded)
                    loadComments(postID)
                }
                is Resource.Error -> _postEvents.emit(PostEvent.Failed(result.message))
                else -> {}
            }
        }
    }

    fun deleteComment(commentID: String, postID: String) {
        if (!deletesInFlight.add(commentID)) return

        viewModelScope.launch {
            when (val result = repo.deleteComment(commentID)) {
                is Resource.Success -> {
                    removeCommentLocally(commentID)
                    updatePost(postID) {
                        it.copy(commentsCount = (it.commentsCount - 1).coerceAtLeast(0))
                    }
                }
                is Resource.Error -> _messages.emit(result.message)
                else -> {}
            }
            deletesInFlight.remove(commentID)
        }
    }

    // ---------- Local list helpers ----------

    private fun updatePost(postID: String, transform: (PostModel) -> PostModel) {
        val current = _posts.value
        if (current !is Resource.Success) return
        val updated = current.data.posts.map { if (it.postID == postID) transform(it) else it }
        _posts.value = Resource.Success(current.data.copy(posts = updated))
    }

    private fun removePost(postID: String) {
        val current = _posts.value
        if (current !is Resource.Success) return
        val updated = current.data.posts.filter { it.postID != postID }
        _posts.value = Resource.Success(current.data.copy(posts = updated))
    }

    private fun removeCommentLocally(commentID: String) {
        val current = _comments.value
        if (current !is Resource.Success) return
        val updated = current.data.comments.filter { it.commentID != commentID }
        _comments.value = Resource.Success(
            current.data.copy(comments = updated, count = updated.size)
        )
    }
}