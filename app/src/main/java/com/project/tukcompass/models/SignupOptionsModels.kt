package com.project.tukcompass.models

data class SignupCoursesResponse(
    val courseName: List<String> = emptyList()
)

data class SignupDepartmentsResponse(
    val departmentName: List<String> = emptyList()
)
