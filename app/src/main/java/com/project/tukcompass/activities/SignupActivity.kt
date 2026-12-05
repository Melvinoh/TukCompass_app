package com.project.tukcompass.activities

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.view.View
import android.view.inputmethod.EditorInfo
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

    // Ignore old results that LiveData replays (for example after a rotation)
    private var awaitingSignup = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivitySignupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Keep the form clear of the system bars and the keyboard
        findViewById<View>(android.R.id.content).applyScreenInsets()

        observeSignup()

        binding.btnSignUp.setOnClickListener { attemptSignup() }

        // The keyboard's Done key on the last field signs up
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

    private fun attemptSignup() {
        val fname = binding.etFirstName.text.toString().trim()
        val sname = binding.etLastName.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()
        val regNo = binding.etRegNumber.text.toString().trim()
        val role = binding.etRole.text.toString().trim()
        val courseName = binding.etCourse.text.toString().trim()
        val enrolmentYear = binding.etYear.text.toString().trim()
        val password = binding.etPassword.text.toString()
        val confirmPassword = binding.etConfirmPassword.text.toString()

        if (!validateInput(fname, sname, email, regNo, role, courseName, password, confirmPassword)) return

        val signupRequest = SignupReqModel(
            fname, sname, email, regNo, role, courseName, "", enrolmentYear, password, confirmPassword
        )

        awaitingSignup = true
        setLoading(true)
        viewModel.signup(signupRequest)
    }

    // Registered once. Before, a new observer was added on every tap of Sign Up.
    private fun observeSignup() {
        viewModel.signupResponse.observe(this) { response ->
            if (!awaitingSignup) return@observe

            when (response) {
                is Resource.Success -> {
                    awaitingSignup = false
                    Toast.makeText(this, "Signup successful", Toast.LENGTH_SHORT).show()
                    Log.d("UserLog", "${response.data.new_user}")
                    startActivity(Intent(this, LoginActivity::class.java))
                    finish()
                }
                is Resource.Error -> {
                    awaitingSignup = false
                    setLoading(false)
                    Toast.makeText(this, "Signup failed: ${response.message}", Toast.LENGTH_SHORT).show()
                }
                else -> {}
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnSignUp.isEnabled = !loading
        binding.btnSignUp.alpha = if (loading) 0.6f else 1f
    }

    // Checked in the same order as the fields on screen, so focus lands on the first problem
    private fun validateInput(
        fname: String,
        lname: String,
        email: String,
        regNo: String,
        role: String,
        courseName: String,
        password: String,
        confirmPassword: String
    ): Boolean {
        return when {
            fname.isEmpty() -> {
                binding.etFirstName.error = "First name required"
                binding.etFirstName.requestFocus()
                false
            }
            lname.isEmpty() -> {
                binding.etLastName.error = "Last name required"
                binding.etLastName.requestFocus()
                false
            }
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                binding.etEmail.error = "Invalid email"
                binding.etEmail.requestFocus()
                false
            }
            regNo.isEmpty() -> {
                binding.etRegNumber.error = "Registration number required"
                binding.etRegNumber.requestFocus()
                false
            }
            role.isEmpty() -> {
                binding.etRole.error = "Role required"
                binding.etRole.requestFocus()
                false
            }
            courseName.isEmpty() -> {
                binding.etCourse.error = "Course required"
                binding.etCourse.requestFocus()
                false
            }
            password.isEmpty() -> {
                binding.etPassword.error = "Password required"
                binding.etPassword.requestFocus()
                false
            }
            confirmPassword.isEmpty() -> {
                binding.etConfirmPassword.error = "Confirm password required"
                binding.etConfirmPassword.requestFocus()
                false
            }
            password != confirmPassword -> {
                binding.etConfirmPassword.error = "Passwords do not match"
                binding.etConfirmPassword.requestFocus()
                false
            }
            else -> true
        }
    }
}