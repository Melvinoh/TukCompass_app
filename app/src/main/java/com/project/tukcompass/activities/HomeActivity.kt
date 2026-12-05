package com.project.tukcompass.activities

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.project.tukcompass.R
import com.project.tukcompass.databinding.ActivityHomeBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding
    private lateinit var navController: NavController

    private var isImeVisible = false

    // Destinations where the bottom navigation should be hidden
    private val hideBottomNavOn = setOf(
        R.id.eventsDetailsFragment,
        R.id.clubsFragment,
        R.id.unitContentFragment,
        R.id.unitDetailsFragment,
        R.id.clubSportEnrollment,
        R.id.messageFragment,
        R.id.eventsFragment
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Navigation setup (done before the insets listener so navController is ready)
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.fragmentContainerView) as NavHostFragment
        navController = navHostFragment.navController

        binding.bottomNavigation.setupWithNavController(navController)
        navController.addOnDestinationChangedListener { _, _, _ ->
            updateBottomNavVisibility()
        }

        // Handle system bars + keyboard (IME) insets
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)

            val imeNowVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (imeNowVisible != isImeVisible) {
                isImeVisible = imeNowVisible
                updateBottomNavVisibility()
            }
            insets
        }
    }

    private fun updateBottomNavVisibility() {
        val destinationId = navController.currentDestination?.id
        val hideForDestination = destinationId != null && destinationId in hideBottomNavOn
        binding.bottomNavigation.visibility =
            if (isImeVisible || hideForDestination) View.GONE else View.VISIBLE
    }
}