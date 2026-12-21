package com.viptube.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.viptube.app.core.theme.VipTubeTheme
import com.viptube.app.core.util.Formatters
import com.viptube.app.ui.VipTubeRoot

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* optional */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val container = (application as VipTubeApp).container
        handleIncomingIntent(intent, container)

        setContent {
            VipTubeTheme {
                VipTubeRoot(container = container)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val container = (application as VipTubeApp).container
        handleIncomingIntent(intent, container)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val container = (application as VipTubeApp).container
        val state = container.playerController.state.value
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            container.prefs.pipEnabled &&
            state.isVisible &&
            state.isPlaying &&
            !state.audioOnlyMode
        ) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    private fun handleIncomingIntent(intent: Intent?, container: AppContainer) {
        val data = intent?.dataString ?: return
        val videoId = Formatters.extractVideoId(data) ?: return
        container.playerController.playVideoById(videoId, expand = true)
    }
}
