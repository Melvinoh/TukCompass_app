package com.project.tukcompass

import com.project.tukcompass.models.SignupCoursesResponse
import com.project.tukcompass.models.SignupDepartmentsResponse
import com.project.tukcompass.models.AnnouncementResponse
import com.project.tukcompass.models.ChatResponse
import com.project.tukcompass.models.ClubSportReq
import com.project.tukcompass.models.ClubSportResponse
import com.project.tukcompass.models.CommentReqData
import com.project.tukcompass.models.CommentRequest
import com.project.tukcompass.models.CommentResponse
import com.project.tukcompass.models.ContactsRes
import com.project.tukcompass.models.CourseRequest
import com.project.tukcompass.models.CourseResponse
import com.project.tukcompass.models.CourseUnitsResponse
import com.project.tukcompass.models.CreatePostResponse
import com.project.tukcompass.models.DeleteResponse
import com.project.tukcompass.models.EnrollmentStatus
import com.project.tukcompass.models.EventResponse
import com.project.tukcompass.models.LikeResponse
import com.project.tukcompass.models.LoginModels
import com.project.tukcompass.models.LoginResModel
import com.project.tukcompass.models.MessageResponse
import com.project.tukcompass.models.PostResponse
import com.project.tukcompass.models.SendRes
import com.project.tukcompass.models.SharePostRequest
import com.project.tukcompass.models.SharePostResponse
import com.project.tukcompass.models.SignupReqModel
import com.project.tukcompass.models.SignupResModel
import com.project.tukcompass.models.TimetableResponse
import com.project.tukcompass.models.UnitContentResponse
import com.project.tukcompass.models.UnitData
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

interface Api {

    // ---------- Auth ----------

    @POST("registration/signup")
    suspend fun signup(@Body reqBody: SignupReqModel): Response<SignupResModel>

    @POST("auth/login")
    suspend fun login(@Body reqBody: LoginModels): Response<LoginResModel>

  
    @GET("registration/getCourses")
    suspend fun getSignupCourses(): Response<SignupCoursesResponse>

    @GET("registration/getDepartments")
    suspend fun getSignupDepartments(): Response<SignupDepartmentsResponse>


    // ---------- Events & announcements ----------

    @Multipart
    @POST("events/createEvent")
    suspend fun addEvent(
        @Part("title") title: RequestBody,
        @Part("description") description: RequestBody,
        @Part("location") location: RequestBody,
        @Part("date") date: RequestBody,
        @Part("time") time: RequestBody,
        @Part image: MultipartBody.Part?
    ): Response<EventResponse>

    @GET("events/getEvents")
    suspend fun getEvents(): Response<EventResponse>

    @GET("announcment/getAnnouncments/")
    suspend fun getAnnouncements(): Response<AnnouncementResponse>

    // ---------- Clubs & sports ----------

    @POST("clubSports/enrollClubSport")
    suspend fun enrollClubSport(@Body clubSportID: ClubSportReq): Response<EnrollmentStatus>

    @GET("clubSports/getClubSport")
    suspend fun getClubSports(): Response<ClubSportResponse>

    @GET("clubSports/getMyClubs")
    suspend fun getMyClubs(): Response<ClubSportResponse>

    // ---------- Posts ----------

    @Multipart
    @POST("posts/addPost")
    suspend fun createPost(
        @Part("description") description: RequestBody,
        @Part image: MultipartBody.Part?,
        @Part("clubID") clubID: RequestBody,
    ): Response<CreatePostResponse>

    @GET("posts/getPosts/{id}")
    suspend fun getPosts(@Path("id") id: String): Response<PostResponse>

    @DELETE("posts/deletePost/{id}")
    suspend fun deletePost(@Path("id") postID: String): Response<DeleteResponse>

    @POST("posts/sharePost")
    suspend fun sharePost(@Body body: SharePostRequest): Response<SharePostResponse>

    // ---------- Likes ----------

    @POST("likes/likePost/{id}")
    suspend fun likePost(@Path("id") postID: String): Response<LikeResponse>

    // ---------- Comments ----------

    @POST("comments/addComments")
    suspend fun addComment(@Body reqBody: CommentReqData): Response<CommentResponse>

    @POST("comments/getComments")
    suspend fun getComments(@Body postID: CommentRequest): Response<CommentResponse>

    @DELETE("comments/deleteComment/{id}")
    suspend fun deleteComment(@Path("id") commentID: String): Response<DeleteResponse>

    // ---------- Academics ----------

    @GET("admin/fetchUnits")
    suspend fun fetchUserCourseUnits(): Response<CourseUnitsResponse>

    @POST("lecturer/fetchCourses")
    suspend fun fetchCourses(@Body reqBody: CourseRequest): Response<CourseResponse>

    @GET("timetable/studentTimetable")
    suspend fun getStudentsTimetable(): Response<TimetableResponse>

    @GET("unitContent/getUnitOfferingContent/{unitOfferingID}")
    suspend fun getUnitOfferingContent(
        @Path("unitOfferingID") offeringId: String
    ): Response<UnitContentResponse>

    @GET("unitContent/getUnitDetails/{unitID}")
    suspend fun getUnitDetails(@Path("unitID") unitID: String): Response<UnitData>

    // ---------- Chats ----------

    @GET("chats/getUserChats")
    suspend fun getUserChats(): Response<ChatResponse>

    @GET("registration/getContacts")
    suspend fun getUserContacts(): Response<ContactsRes>

    @GET("chats/getChatMessages/{chatID}")
    suspend fun getChatMessages(@Path("chatID") chatID: String): Response<MessageResponse>

    @PATCH("chats/markChatRead/{chatID}")
    suspend fun markChatRead(@Path("chatID") chatID: String): Response<Unit>

    @DELETE("chats/deleteChat/{chatID}")
    suspend fun deleteChat(@Path("chatID") chatID: String): Response<DeleteResponse>

    @DELETE("chats/deleteMessage/{messageID}")
    suspend fun deleteMessage(@Path("messageID") messageID: String): Response<DeleteResponse>

    @Multipart
    @POST("chats/sendMessage")
    suspend fun sendMessageAPI(
        @Part("receiverID") receiverID: RequestBody,
        @Part("type") type: RequestBody,
        @Part("message") message: RequestBody,
        @Part("chatName") chatName: RequestBody?,
        @Part("chatAvatar") chatAvatar: RequestBody?,
        @Part file: MultipartBody.Part?,
    ): Response<SendRes>
}