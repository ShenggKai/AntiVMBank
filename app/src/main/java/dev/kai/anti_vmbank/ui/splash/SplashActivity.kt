package dev.kai.anti_vmbank.ui.splash

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import dev.kai.anti_vmbank.MainActivity
import dev.kai.anti_vmbank.R
import dev.kai.anti_vmbank.security.AntiVMManager
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        AntiVMManager.initialize(applicationContext)

        lifecycleScope.launch {
            val result = AntiVMManager.awaitBackgroundScan(applicationContext, force = true)
            val intent = Intent(this@SplashActivity, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_START_BLOCKED, result.blocked)
            }
            startActivity(intent)
            finish()
        }
    }
}
