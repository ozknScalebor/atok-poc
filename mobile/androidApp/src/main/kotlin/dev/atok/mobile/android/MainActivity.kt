package dev.atok.mobile.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import dev.atok.mobile.ui.App
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val foregroundPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            // Android 11+ asks for "Allow all the time" in a separate step.
            if (!has(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) backgroundPermission.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            syncService()
        }
    }

    private val backgroundPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { syncService() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val controller = atok
        setContent { App(controller) }

        lifecycleScope.launch {
            combine(controller.session, controller.trackingEnabled) { s, t -> s != null && t }.collect { wanted ->
                if (wanted && !has(Manifest.permission.ACCESS_FINE_LOCATION)) {
                    foregroundPermissions.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS),
                    )
                } else {
                    syncService()
                }
            }
        }
    }

    private fun has(permission: String) = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun syncService() {
        val c = atok
        if (c.session.value != null && c.trackingEnabled.value && has(Manifest.permission.ACCESS_FINE_LOCATION)) {
            LocationService.start(this)
        } else {
            LocationService.stop(this)
        }
    }
}
