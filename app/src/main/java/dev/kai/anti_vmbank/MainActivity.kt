package dev.kai.anti_vmbank

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.findNavController
import androidx.navigation.ui.setupWithNavController
import dev.kai.anti_vmbank.data.BankRepository
import dev.kai.anti_vmbank.databinding.ActivityMainBinding
import dev.kai.anti_vmbank.security.AntiVMManager
import androidx.navigation.NavController
import androidx.navigation.NavDestination

class MainActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_START_BLOCKED = "extra_start_blocked"
    }

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        BankRepository.initialize(applicationContext)
        AntiVMManager.initialize(applicationContext)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navController = findNavController(R.id.nav_host_fragment_activity_main)
        binding.navView.setupWithNavController(navController)

        navController.addOnDestinationChangedListener { _: NavController, destination: NavDestination, _: Bundle? ->
            binding.navView.visibility = if (destination.id == R.id.dashboardFragment || destination.id == R.id.securityBlockFragment) {
                View.GONE
            } else {
                View.VISIBLE
            }
        }

        val startBlocked = intent.getBooleanExtra(EXTRA_START_BLOCKED, false)
        if (savedInstanceState == null && (startBlocked || AntiVMManager.shouldBlockSensitiveAction())) {
            navController.navigate(R.id.securityBlockFragment)
        }
    }
}