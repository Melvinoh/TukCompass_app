package com.project.tukcompass.repositories

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.project.tukcompass.Api
import com.project.tukcompass.models.ChatResponse
import com.project.tukcompass.models.ChatUpdate
import com.project.tukcompass.models.DeleteResponse
import com.project.tukcompass.models.MessageDeleted
import com.project.tukcompass.models.MessageModel
import com.project.tukcompass.models.MessageResponse
import com.project.tukcompass.models.MessageStatusUpdate
import com.project.tukcompass.models.SendRes
import com.project.tukcompass.models.UserPresence
import com.project.tukcompass.socket.SocketManager
import com.project.tukcompass.utills.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import javax.inject.Inject

class ChatRepo @Inject constructor(
    private val api: Api,
    private val socketManager: SocketManager
) {

    // ---------- Socket streams ----------

    val incomingMessages: SharedFlow<MessageModel> = socketManager.incomingMessages
    val chatUpdates: SharedFlow<ChatUpdate> = socketManager.chatUpdates
    val deletedMessages: SharedFlow<MessageDeleted> = socketManager.deletedMessages
    val statusUpdates: SharedFlow<MessageStatusUpdate> = socketManager.statusUpdates
    val presence: SharedFlow<UserPresence> = socketManager.presence
    val connected: StateFlow<Boolean> = socketManager.connected

    fun connectSocket(serverUrl: String, token: String) {
        socketManager.connect(serverUrl, token)
    }

    fun disconnectSocket() {
        socketManager.disconnect()
    }

    fun joinChat(chatId: String) = socketManager.joinChat(chatId)

    fun leaveChat(chatId: String) = socketManager.leaveChat(chatId)

    fun requestPresence(userID: String, onResult: (UserPresence) -> Unit) =
        socketManager.requestPresence(userID, onResult)

    // ---------- Chats ----------

    suspend fun getUserChats(): Resource<ChatResponse> {
        return try {
            val response = api.getUserChats()
            Log.d("ChatRepo", "getUserChats: ${response.code()} ${response.message()}")

            if (response.isSuccessful) {
                response.body()?.let { Resource.Success(it) }
                    ?: Resource.Error("Response body is null")
            } else {
                Resource.Error("Request failed with code ${response.code()} - ${response.message()}")
            }
        } catch (e: IOException) {
            Log.e("ChatRepo", "Network error: ${e.localizedMessage}")
            Resource.Error("Network Error: ${e.localizedMessage}")
        } catch (e: Exception) {
            Log.e("ChatRepo", "Unexpected error: ${e.localizedMessage}")
            Resource.Error("Unexpected Error: ${e.localizedMessage}")
        }
    }

    suspend fun getChatMessages(chatID: String): Resource<MessageResponse> {
        return try {
            val response = api.getChatMessages(chatID)
            Log.d("ChatRepo", "getChatMessages: ${response.code()} ${response.message()}")

            if (response.isSuccessful) {
                response.body()?.let { Resource.Success(it) }
                    ?: Resource.Error("Response body is null")
            } else {
                Resource.Error("Request failed with code ${response.code()}")
            }
        } catch (e: IOException) {
            Log.e("ChatRepo", "Network error: ${e.localizedMessage}")
            Resource.Error("Network Error: ${e.localizedMessage}")
        } catch (e: Exception) {
            Log.e("ChatRepo", "Unexpected error: ${e.localizedMessage}")
            Resource.Error("Unexpected Error: ${e.localizedMessage}")
        }
    }

    // Marks every message in the chat as read for the current user
    suspend fun markChatRead(chatID: String): Resource<Unit> {
        return try {
            val response = api.markChatRead(chatID)
            if (response.isSuccessful) {
                Resource.Success(Unit)
            } else {
                Resource.Error("Request failed with code ${response.code()}")
            }
        } catch (e: IOException) {
            Resource.Error("Network Error: ${e.localizedMessage}")
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Unexpected error")
        }
    }

    // ---------- Delete ----------

    suspend fun deleteChat(chatId: String): Resource<DeleteResponse> {
        return try {
            val response = api.deleteChat(chatId)
            if (response.isSuccessful) {
                response.body()?.let { Resource.Success(it) }
                    ?: Resource.Error("Response body is null")
            } else {
                Resource.Error(response.errorBody()?.string() ?: "Failed to delete chat")
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Unexpected error")
        }
    }

    suspend fun deleteMessage(messageID: String): Resource<DeleteResponse> {
        return try {
            val response = api.deleteMessage(messageID)
            if (response.isSuccessful) {
                response.body()?.let { Resource.Success(it) }
                    ?: Resource.Error("Response body is null")
            } else {
                Resource.Error(response.errorBody()?.string() ?: "Failed to delete message")
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Unexpected error")
        }
    }

    // ---------- Send ----------

    suspend fun sendMessage(
        receiverID: String,
        type: String,
        message: String,
        chatName: String?,
        chatAvatar: String?,
        imageUri: Uri?,
        context: Context
    ): Resource<SendRes> {
        var tempFile: File? = null
        return try {
            val textType = "text/plain".toMediaTypeOrNull()
            val receiverPart = receiverID.toRequestBody(textType)
            val typePart = type.toRequestBody(textType)
            val messagePart = message.toRequestBody(textType)
            val chatNamePart = chatName?.toRequestBody(textType)
            val chatAvatarPart = chatAvatar?.toRequestBody(textType)

            val filePart = imageUri?.let { uri ->
                // Copy the picked file into the app cache (off the main thread)
                tempFile = withContext(Dispatchers.IO) { copyUriToCache(context, uri) }
                val file = tempFile ?: return Resource.Error("Could not read the selected file")

                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                val requestFile = file.asRequestBody(mime.toMediaTypeOrNull())
                // The part name must match upload.single("file") on the server
                MultipartBody.Part.createFormData("file", file.name, requestFile)
            }

            val response = api.sendMessageAPI(
                receiverPart,
                typePart,
                messagePart,
                chatNamePart,
                chatAvatarPart,
                filePart
            )
            Log.d("ChatRepo", "sendMessage: ${response.code()} ${response.message()}")

            if (response.isSuccessful) {
                response.body()?.let { Resource.Success(it) }
                    ?: Resource.Error("Response body is null")
            } else {
                Resource.Error("Failed with code ${response.code()}: ${response.message()}")
            }
        } catch (e: IOException) {
            Log.e("ChatRepo", "Network error: ${e.localizedMessage}")
            Resource.Error("Network Error: ${e.localizedMessage}")
        } catch (e: Exception) {
            Log.e("ChatRepo", "Unexpected error: ${e.localizedMessage}")
            Resource.Error("Unexpected Error: ${e.localizedMessage}")
        } finally {
            tempFile?.delete()   // don't leave uploaded copies in the cache
        }
    }

    // ---------- Helpers ----------

    // Works with any content:// URI (gallery, camera, documents) on every Android version.
    private fun copyUriToCache(context: Context, uri: Uri): File? {
        return try {
            val name = queryDisplayName(context, uri)
                ?: "upload_${System.currentTimeMillis()}"
            val file = File(context.cacheDir, name)

            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: return null

            file
        } catch (e: Exception) {
            Log.e("ChatRepo", "copyUriToCache failed: ${e.localizedMessage}")
            null
        }
    }

    // Keeps the original file name with its extension, which the server uses
    // to decide whether the upload is an image, video or document.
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