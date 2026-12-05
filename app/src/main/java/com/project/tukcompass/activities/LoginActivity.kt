package com.project.tukcompass.activities

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.project.tukcompass.databinding.ActivityLoginBinding
import com.project.tukcompass.models.LoginModels
import com.project.tukcompass.models.UserModels
import com.project.tukcompass.utills.EncryptedSharedPrefManager
import com.project.tukcompass.utills.Resource
import com.project.tukcompass.utills.applyScreenInsets
import com.project.tukcompass.viewModels.AuthViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var sharedPrefManager: EncryptedSharedPrefManager
    private val viewModel: AuthViewModel by viewModels()

    // Ignore old results that LiveData replays (for example after a rotation)
    private var awaitingLogin = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityLoginBinding.inflate(layoutInflater)
        sharedPrefManager = EncryptedSharedPrefManager(this)

        setContentView(binding.root)

        // Keep the form clear of the system bars and the keyboard
        findViewById<View>(android.R.id.content).applyScreenInsets()

        observeLogin()

        binding.btnLogin.setOnClickListener { attemptLogin() }

        // The keyboard's Done key on the password field logs in
        binding.etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptLogin()
                true
            } else {
                false
            }
        }

        binding.txtSignUp.setOnClickListener {
            startActivity(Intent(this, SignupActivity::class.java))
        }
    }

    private fun attemptLogin() {
        val regNo = binding.etRegNo.text.toString().trim()
        val password = binding.etPassword.text.toString().trim()

        if (!validate(regNo, password)) return

        awaitingLogin = true
        setLoading(true)
        viewModel.login(LoginModels(regNo, password))
    }

    // Registered once. Before, a new observer was added on every tap of Login,
    // so one login could run the success code several times.
    private fun observeLogin() {
        viewModel.loginResponse.observe(this) { response ->
            if (!awaitingLogin) return@observe

            when (response) {
                is Resource.Success -> {
                    awaitingLogin = false
                    Toast.makeText(this, "Login successful", Toast.LENGTH_SHORT).show()

                    val user: UserModels = response.data.user
                    val token: String = response.data.token

                    sharedPrefManager.saveToken(token)
                    sharedPrefManager.saveUser(user)

                    Log.d("UserLog", "$user")

                    startActivity(Intent(this, HomeActivity::class.java))
                    finish()
                }
                is Resource.Error -> {
                    awaitingLogin = false
                    setLoading(false)
                    Toast.makeText(this, "Login failed: ${response.message}", Toast.LENGTH_SHORT).show()
                    Log.d("error", response.message)
                }
                else -> {}
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnLogin.isEnabled = !loading
        binding.btnLogin.alpha = if (loading) 0.6f else 1f
    }

    private fun validate(regNo: String, password: String): Boolean {
        if (regNo.isEmpty()) {
            binding.etRegNo.error = "Registration number required"
            binding.etRegNo.requestFocus()
            return false
        }
        if (password.isEmpty()) {
            binding.etPassword.error = "Password required"
            binding.etPassword.requestFocus()
            return false
        }
        return true
    }
}