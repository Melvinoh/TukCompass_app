package com.project.tukcompass.repositories

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.project.tukcompass.Api
import com.project.tukcompass.models.ClubSportReq
import com.project.tukcompass.models.ClubSportResponse
import com.project.tukcompass.models.CommentReqData
import com.project.tukcompass.models.CommentRequest
import com.project.tukcompass.models.CommentResponse
import com.project.tukcompass.models.CreatePostResponse
import com.project.tukcompass.models.DeleteResponse
import com.project.tukcompass.models.EnrollmentStatus
import com.project.tukcompass.models.LikeResponse
import com.project.tukcompass.models.PostResponse
import com.project.tukcompass.models.SharePostRequest
import com.project.tukcompass.models.SharePostResponse
import com.project.tukcompass.utills.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import retrofit2.Response
import java.io.File
import java.io.IOException
import javax.inject.Inject

class ClubRepo @Inject constructor(private val api: Api) {

    // ---------- Posts ----------

    suspend fun getPosts(id: String): Resource<PostResponse> =
        call { api.getPosts(id) }

    suspend fun createPost(
        description: String,
        clubID: String,
        imageUri: Uri?,
        context: Context
    ): Resource<CreatePostResponse> {
        var tempFile: File? = null
        return try {
            val textType = "text/plain".toMediaTypeOrNull()
            val descriptionPart = description.toRequestBody(textType)
            val clubIDPart = clubID.toRequestBody(textType)

            var imagePart: MultipartBody.Part? = null
            if (imageUri != null) {
                tempFile = withContext(Dispatchers.IO) { copyUriToCache(context, imageUri) }
                val file = tempFile ?: return Resource.Error("Could not read the selected image")
                val mime = context.contentResolver.getType(imageUri) ?: "image/*"
                // The part name must match upload.single("image") on the server
                imagePart = MultipartBody.Part.createFormData(
                    "image", file.name, file.asRequestBody(mime.toMediaTypeOrNull())
                )
            }

            call { api.createPost(descriptionPart, imagePart, clubIDPart) }
        } finally {
            tempFile?.delete()
        }
    }

    suspend fun deletePost(postID: String): Resource<DeleteResponse> =
        call { api.deletePost(postID) }

    suspend fun likePost(postID: String): Resource<LikeResponse> =
        call { api.likePost(postID) }

    suspend fun sharePost(postID: String, clubIDs: List<String>): Resource<SharePostResponse> =
        call { api.sharePost(SharePostRequest(postID, clubIDs)) }

    // ---------- Comments ----------

    suspend fun getComments(postID: CommentRequest): Resource<CommentResponse> =
        call { api.getComments(postID) }

    suspend fun addComments(reqBody: CommentReqData): Resource<Unit> {
        return when (val result = call { api.addComment(reqBody) }) {
            is Resource.Success -> Resource.Success(Unit)
            is Resource.Error -> Resource.Error(result.message)
            else -> Resource.Error("Unexpected error")
        }
    }

    suspend fun deleteComment(commentID: String): Resource<DeleteResponse> =
        call { api.deleteComment(commentID) }

    // ---------- Clubs & sports ----------

    suspend fun enrollClubSport(clubSportID: ClubSportReq): Resource<EnrollmentStatus> =
        call { api.enrollClubSport(clubSportID) }

    suspend fun getMyClubs(): Resource<ClubSportResponse> =
        call { api.getMyClubs() }

    suspend fun getClubSport(): Resource<ClubSportResponse> =
        call { api.getClubSports() }

    // ---------- Helpers ----------

    // One place for success / error / exception handling
    private suspend fun <T> call(block: suspend () -> Response<T>): Resource<T> {
        return try {
            val response = block()
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) Resource.Success(body)
                else Resource.Error("Response body is null")
            } else {
                Resource.Error(errorText(response))
            }
        } catch (e: IOException) {
            Log.e("ClubRepo", "Network error: ${e.localizedMessage}")
            Resource.Error("Network Error: ${e.localizedMessage}")
        } catch (e: Exception) {
            Log.e("ClubRepo", "Unexpected error: ${e.localizedMessage}")
            Resource.Error("Unexpected Error: ${e.localizedMessage}")
        }
    }

    // Uses the server's own message (for example "Kindly enroll") when there is one
    private fun <T> errorText(response: Response<T>): String {
        val raw = try { response.errorBody()?.string() } catch (e: Exception) { null }
        val serverMessage = raw?.let {
            try { JSONObject(it).optString("message") } catch (e: Exception) { null }
        }?.takeIf { it.isNotBlank() }
        return serverMessage ?: "Request failed with code ${response.code()}"
    }

    // Works with any content:// URI on every Android version
    private fun copyUriToCache(context: Context, uri: Uri): File? {
        return try {
            val name = queryDisplayName(context, uri) ?: "upload_${System.currentTimeMillis()}"
            val file = File(context.cacheDir, name)
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            file
        } catch (e: Exception) {
            Log.e("ClubRepo", "copyUriToCache failed: ${e.localizedMessage}")
            null
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index != -1) return cursor.getString(index)
                }
            }
        return null
    }
}