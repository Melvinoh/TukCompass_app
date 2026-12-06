package com.project.tukcompass.activities

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.project.tukcompass.databinding.ActivitySignupBinding
import com.project.tukcompass.models.SignupReqModel
import com.project.tukcompass.utills.Resource
import com.project.tukcompass.utills.applyScreenInsets
import com.project.tukcompass.viewModels.AuthViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SignupActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySignupBinding
    private val viewModel: AuthViewModel by viewModels()

    private var awaitingSignup = false

    private val roles = listOf("Student", "Lecturer", "Admin")

    private var availableCourses: List<String> = emptyList()
    private var availableDepartments: List<String> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        binding = ActivitySignupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        findViewById<View>(android.R.id.content).applyScreenInsets()

        setupRoleDropdown()
        setupFieldListeners()
        observeSignup()
        observeSignupOptions()

        updateFieldsForRole("")

        // Load dropdown options from the backend
        viewModel.loadSignupCourses()
        viewModel.loadSignupDepartments()

        binding.btnSignUp.setOnClickListener {
            attemptSignup()
        }

        binding.etConfirmPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptSignup()
                true
            } else {
                false
            }
        }

        binding.tvLoginLink.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
        }
    }

    private fun setupRoleDropdown() {
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            roles
        )

        binding.etRole.setAdapter(adapter)

        binding.etRole.setOnClickListener {
            binding.etRole.showDropDown()
        }

        binding.etRole.setOnItemClickListener { _, _, position, _ ->
            val selectedRole = roles[position]
            updateFieldsForRole(selectedRole)
        }
    }

    private fun setupFieldListeners() {
        binding.etCourse.setOnClickListener {
            if (availableCourses.isNotEmpty()) {
                binding.etCourse.showDropDown()
            } else {
                Toast.makeText(
                    this,
                    "Courses are not available yet",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        binding.etDepartment.setOnClickListener {
            if (availableDepartments.isNotEmpty()) {
                binding.etDepartment.showDropDown()
            } else {
                Toast.makeText(
                    this,
                    "Departments are not available yet",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun observeSignupOptions() {

        viewModel.signupCourses.observe(this) { response ->
            when (response) {
                is Resource.Success -> {
                    availableCourses = response.data.courseName

                    val adapter = ArrayAdapter(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        availableCourses
                    )

                    binding.etCourse.setAdapter(adapter)
                }

                is Resource.Error -> {
                    Toast.makeText(
                        this,
                        response.message ?: "Unable to load courses",
                        Toast.LENGTH_LONG
                    ).show()
                }

                else -> Unit
            }
        }

        viewModel.signupDepartments.observe(this) { response ->
            when (response) {
                is Resource.Success -> {
                    availableDepartments = response.data.departmentName

                    val adapter = ArrayAdapter(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        availableDepartments
                    )

                    binding.etDepartment.setAdapter(adapter)
                }

                is Resource.Error -> {
                    Toast.makeText(
                        this,
                        response.message ?: "Unable to load departments",
                        Toast.LENGTH_LONG
                    ).show()
                }

                else -> Unit
            }
        }
    }

    private fun updateFieldsForRole(role: String) {

        val normalizedRole = role.trim().lowercase()

        val isStudent = normalizedRole == "student"
        val isLecturer = normalizedRole == "lecturer"
        val isAdmin = normalizedRole == "admin"

        binding.regNumberLayout.visibility = View.VISIBLE
        binding.courseContainer.visibility =
            if (isStudent) View.VISIBLE else View.GONE

        binding.yearContainer.visibility =
            if (isStudent) View.VISIBLE else View.GONE

        binding.departmentContainer.visibility =
            if (isLecturer) View.VISIBLE else View.GONE

        binding.adminCodeContainer.visibility =
            if (isAdmin) View.VISIBLE else View.GONE

        binding.regNumberLayout.hint = when {
            isStudent -> "Registration number"
            isLecturer -> "Lecturer / Staff ID"
            isAdmin -> "Admin User ID"
            else -> "User ID / Registration number"
        }

        // Clear fields that do not belong to the newly selected role
        if (!isStudent) {
            binding.etCourse.setText("", false)
            binding.etYear.text?.clear()
        }

        if (!isLecturer) {
            binding.etDepartment.setText("", false)
        }

        if (!isAdmin) {
            binding.etAdminInviteCode.text?.clear()
        }
    }

    private fun attemptSignup() {

        val fname = binding.etFirstName.text.toString().trim()
        val sname = binding.etLastName.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()

        val userID = binding.etRegNumber.text.toString().trim()

        val role = binding.etRole.text.toString()
            .trim()
            .lowercase()

        val courseName = binding.etCourse.text.toString().trim()
        val departmentName = binding.etDepartment.text.toString().trim()
        val enrolmentYear = binding.etYear.text.toString().trim()

        val adminInviteCode =
            binding.etAdminInviteCode.text.toString().trim()

        val password = binding.etPassword.text.toString()
        val confirmPassword = binding.etConfirmPassword.text.toString()

        if (!validateInput(
                fname,
                sname,
                email,
                userID,
                role,
                courseName,
                departmentName,
                enrolmentYear,
                adminInviteCode,
                password,
                confirmPassword
            )
        ) {
            return
        }

        val signupRequest = SignupReqModel(
            fname = fname,
            sname = sname,
            email = email,
            userID = userID,
            role = role,
            courseName = if (role == "student") courseName else "",
            departmentName = if (role == "lecturer") departmentName else "",
            enrolmentYear = if (role == "student") enrolmentYear else "",
            password = password,
            confirmPassword = confirmPassword,
            adminInviteCode = if (role == "admin") adminInviteCode else ""
        )

        awaitingSignup = true
        setLoading(true)

        viewModel.signup(signupRequest)
    }

    private fun validateInput(
        fname: String,
        sname: String,
        email: String,
        userID: String,
        role: String,
        courseName: String,
        departmentName: String,
        enrolmentYear: String,
        adminInviteCode: String,
        password: String,
        confirmPassword: String
    ): Boolean {

        return when {

            fname.isEmpty() -> {
                binding.etFirstName.error = "First name required"
                binding.etFirstName.requestFocus()
                false
            }

            sname.isEmpty() -> {
                binding.etLastName.error = "Second name required"
                binding.etLastName.requestFocus()
                false
            }

            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                binding.etEmail.error = "Enter a valid email"
                binding.etEmail.requestFocus()
                false
            }

            role !in listOf("student", "lecturer", "admin") -> {
                binding.etRole.error = "Select an account role"
                binding.etRole.requestFocus()
                false
            }

            userID.isEmpty() -> {
                binding.etRegNumber.error = "User ID is required"
                binding.etRegNumber.requestFocus()
                false
            }

            role == "student" && courseName.isEmpty() -> {
                binding.etCourse.error = "Select your course"
                binding.etCourse.requestFocus()
                false
            }

            role == "student" && enrolmentYear.isEmpty() -> {
                binding.etYear.error = "Enrolment year required"
                binding.etYear.requestFocus()
                false
            }

            role == "lecturer" && departmentName.isEmpty() -> {
                binding.etDepartment.error = "Select your department"
                binding.etDepartment.requestFocus()
                false
            }

            role == "admin" && adminInviteCode.isEmpty() -> {
                binding.etAdminInviteCode.error =
                    "Admin invitation code required"
                binding.etAdminInviteCode.requestFocus()
                false
            }

            password.length < 6 -> {
                binding.etPassword.error =
                    "Password must contain at least 6 characters"
                binding.etPassword.requestFocus()
                false
            }

            confirmPassword.isEmpty() -> {
                binding.etConfirmPassword.error =
                    "Confirm your password"
                binding.etConfirmPassword.requestFocus()
                false
            }

            password != confirmPassword -> {
                binding.etConfirmPassword.error =
                    "Passwords do not match"
                binding.etConfirmPassword.requestFocus()
                false
            }

            else -> true
        }
    }

    private fun observeSignup() {

        viewModel.signupResponse.observe(this) { response ->

            if (!awaitingSignup) return@observe

            when (response) {

                is Resource.Success -> {
                    awaitingSignup = false
                    setLoading(false)

                    Toast.makeText(
                        this,
                        "Account created successfully",
                        Toast.LENGTH_LONG
                    ).show()

                    startActivity(
                        Intent(this, LoginActivity::class.java)
                    )

                    finish()
                }

                is Resource.Error -> {
                    awaitingSignup = false
                    setLoading(false)

                    Toast.makeText(
                        this,
                        response.message ?: "Signup failed",
                        Toast.LENGTH_LONG
                    ).show()
                }

                else -> Unit
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnSignUp.isEnabled = !loading
        binding.btnSignUp.alpha = if (loading) 0.6f else 1f
    }
}
