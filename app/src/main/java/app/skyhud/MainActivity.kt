package app.skyhud

import android.Manifest
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.skyhud.ui.BootScreen
import app.skyhud.ui.FlightScreen
import app.skyhud.ui.Onboarding
import androidx.compose.runtime.collectAsState
import app.skyhud.ui.FlightViewModel

class MainActivity : ComponentActivity() {
    private val askCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        askCamera.launch(Manifest.permission.CAMERA)
        setContent {
            val vm: FlightViewModel = viewModel()
            var booted by rememberSaveable { mutableStateOf(false) }
            val settings by vm.settings.collectAsState()
            when {
                !booted -> BootScreen { booted = true }
                !settings.onboarded -> Onboarding { vm.edit { it.copy(onboarded = true) } }
                else -> FlightScreen(vm)
            }
        }
    }
}
