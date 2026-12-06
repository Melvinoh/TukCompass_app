package com.project.tukcompass.repositories

import android.util.Log
import com.project.tukcompass.Api
import com.project.tukcompass.models.ContactsRes
import com.project.tukcompass.models.LoginModels
import com.project.tukcompass.models.LoginResModel
import com.project.tukcompass.models.SignupReqModel
import com.project.tukcompass.models.SignupResModel
import com.project.tukcompass.models.SignupCoursesResponse
import com.project.tukcompass.models.SignupDepartmentsResponse
import com.project.tukcompass.utills.Resource
import java.io.IOException
import javax.inject.Inject

class AuthRepo @Inject constructor(private val api: Api) {

    suspend fun signup(reqBody: SignupReqModel): Resource<SignupResModel> {
        return try {
            val response = api.signup(reqBody)

            if (response.isSuccessful) {
                response.body()?.let {
                    Resource.Success(it)
                } ?: Resource.Error("Response body is null")
            } else {
                val errorText = response.errorBody()?.string()
                Resource.Error(
                    errorText ?: "Signup failed with code ${response.code()}",
                    response.code()
                )
            }
        } catch (e: IOException) {
            Log.e("SignupNetworkError", e.localizedMessage ?: "Network error")
            Resource.Error("Network Error: ${e.localizedMessage}")
        } catch (e: Exception) {
            Log.e("SignupGeneralError", e.localizedMessage ?: "Unexpected error")
            Resource.Error("Signup Error: ${e.localizedMessage}")
        }
    }

    suspend fun getSignupCourses(): Resource<SignupCoursesResponse> {
        return try {
            val response = api.getSignupCourses()

            if (response.isSuccessful) {
                response.body()?.let {
                    Resource.Success(it)
                } ?: Resource.Error("Courses response was empty")
            } else {
                Resource.Error("Could not load courses: ${response.code()}")
            }
        } catch (e: Exception) {
            Resource.Error("Could not load courses: ${e.localizedMessage}")
        }
    }

    suspend fun getSignupDepartments(): Resource<SignupDepartmentsResponse> {
        return try {
            val response = api.getSignupDepartments()

            if (response.isSuccessful) {
                response.body()?.let {
                    Resource.Success(it)
                } ?: Resource.Error("Departments response was empty")
            } else {
                Resource.Error("Could not load departments: ${response.code()}")
            }
        } catch (e: Exception) {
            Resource.Error("Could not load departments: ${e.localizedMessage}")
        }
    }

    suspend fun login(reqBody: LoginModels): Resource<LoginResModel> {
        return try {
            val response = api.login(reqBody)

            if (response.isSuccessful) {
                response.body()?.let {
                    Resource.Success(it)
                } ?: Resource.Error("Response body is null")
            } else {
                Resource.Error("Login failed with code ${response.code()}")
            }
        } catch (e: IOException) {
            Log.e("LoginNetworkError", e.localizedMessage ?: "Network error")
            Resource.Error("Network Error: ${e.localizedMessage}")
        } catch (e: Exception) {
            Log.e("LoginGeneralError", e.localizedMessage ?: "Unexpected error")
            Resource.Error("Login Error: ${e.localizedMessage}")
        }
    }

    suspend fun getUserContacts(): Resource<ContactsRes> {
        return try {
            val response = api.getUserContacts()

            if (response.isSuccessful) {
                response.body()?.let {
                    Resource.Success(it)
                } ?: Resource.Error("Contacts response was empty")
            } else {
                Resource.Error(
                    "Request failed: ${response.code()} - ${response.message()}"
                )
            }
        } catch (e: Exception) {
            Log.e("ContactsError", e.localizedMessage ?: "Unexpected error")
            Resource.Error("Contacts Error: ${e.localizedMessage}")
        }
    }
}
