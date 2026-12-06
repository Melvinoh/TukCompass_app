
package com.project.tukcompass.viewModels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.tukcompass.models.ContactsRes
import com.project.tukcompass.models.LoginModels
import com.project.tukcompass.models.LoginResModel
import com.project.tukcompass.models.SignupReqModel
import com.project.tukcompass.models.SignupResModel
import com.project.tukcompass.models.SignupCoursesResponse
import com.project.tukcompass.models.SignupDepartmentsResponse
import com.project.tukcompass.repositories.AuthRepo
import com.project.tukcompass.utills.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val repo: AuthRepo
) : ViewModel() {

    private val _signupResponse =MutableLiveData<Resource<SignupResModel>>()
    val signupResponse: LiveData<Resource<SignupResModel>> = _signupResponse

    private val _loginResponse = MutableLiveData<Resource<LoginResModel>>()
    val loginResponse: LiveData<Resource<LoginResModel>> = _loginResponse

    private val _contacts = MutableLiveData<Resource<ContactsRes>>()
    val contacts: LiveData<Resource<ContactsRes>> =_contacts

    private val _signupCourses =
        MutableLiveData<Resource<SignupCoursesResponse>>()
    val signupCourses: LiveData<Resource<SignupCoursesResponse>> = _signupCourses

    private val _signupDepartments = MutableLiveData<Resource<SignupDepartmentsResponse>>()
    val signupDepartments: LiveData<Resource<SignupDepartmentsResponse>> = _signupDepartments

    fun login(reqBody: LoginModels) {
        viewModelScope.launch {
            _loginResponse.value = Resource.Loading
            _loginResponse.postValue(repo.login(reqBody))
        }
    }

    fun signup(reqBody: SignupReqModel) {
        viewModelScope.launch {
            _signupResponse.value = Resource.Loading
            _signupResponse.postValue(repo.signup(reqBody))
        }
    }

    fun loadSignupCourses() {
        viewModelScope.launch {
            _signupCourses.value = Resource.Loading
            _signupCourses.postValue(repo.getSignupCourses())
        }
    }

    fun loadSignupDepartments() {
        viewModelScope.launch {
            _signupDepartments.value = Resource.Loading
            _signupDepartments.postValue(repo.getSignupDepartments())
        }
    }

    fun getUserContacts() {
        viewModelScope.launch {
            _contacts.value = Resource.Loading
            _contacts.postValue(repo.getUserContacts())
        }
    }
}
