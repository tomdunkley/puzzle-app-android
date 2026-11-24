package com.tomdunkley.dailypuzzles

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.tomdunkley.dailypuzzles.data.auth.AuthRepository
import com.tomdunkley.dailypuzzles.data.auth.AuthState
import com.tomdunkley.dailypuzzles.navigation.DailyPuzzlesNavHost
import com.tomdunkley.dailypuzzles.ui.theme.DailyPuzzlesTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* no-op */ }

    private val mainViewModel: MainViewModel by lazy {
        ViewModelProvider(this)[MainViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        askForNotificationsOnceSignedIn()
        intent?.getStringExtra("navigate_to")?.let { mainViewModel.navigate(it) }
        setContent {
            DailyPuzzlesTheme {
                DailyPuzzlesNavHost(mainViewModel = mainViewModel)
            }
        }
    }

    /** Notifications are only for challenges and friend activity, which need an
     * account -- so ask the first time someone is signed in, not on first launch. */
    private fun askForNotificationsOnceSignedIn() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_NOTIFICATIONS_ASKED, false)) return
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                AuthRepository.state.collect { state ->
                    if (state is AuthState.SignedIn && !prefs.getBoolean(KEY_NOTIFICATIONS_ASKED, false)) {
                        prefs.edit().putBoolean(KEY_NOTIFICATIONS_ASKED, true).apply()
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity, Manifest.permission.POST_NOTIFICATIONS,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("navigate_to")?.let { mainViewModel.navigate(it) }
    }

    private companion object {
        const val PREFS = "main_activity"
        const val KEY_NOTIFICATIONS_ASKED = "notifications_asked"
    }
}
