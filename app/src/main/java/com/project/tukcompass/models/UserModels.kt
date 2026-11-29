package com.project.tukcompass.models

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

data class UserModels(
    val userID: String = "",
    val fname: String = "",
    val sname: String = "",
    val email: String = "",
    val role: String = "",
    val courseName: String = "",
    val departmentName: String = "",
    val enrolmentYear: String = "",
    val mobile: String = "",
    val profileUrl: String = ""
)

data class UserStatus(
    val userID: String = "",
    val online: Boolean = false,
    val lastSeen: String? = null,
)

@Parcelize
data class ContactsModel(
    val userID: String = "",
    val fname: String = "",
    val sname: String = "",
    val email: String = "",
    val profileUrl: String? = ""
) : Parcelable

data class ContactsRes(
    val course: String = "",
    val classmates: List<ContactsModel> = emptyList(),
    val lecturers: List<ContactsModel> = emptyList()
)
