package com.fridgechef.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.fridgechef.app.notifications.ExpiryCheckWorker
import com.fridgechef.app.notifications.FridgeNotificationHelper
import com.fridgechef.app.ui.FridgeChefApp
import com.fridgechef.app.ui.theme.FridgeChefTheme

/**
 * Single-activity entry point for the FridgeChef application.
 *
 * ### What
 * Hosts the Jetpack Compose UI tree ([FridgeChefTheme] wrapping [FridgeChefApp]), enables
 * edge-to-edge system bar rendering, initializes notification channels, schedules periodic
 * background expiry checks, and requests the runtime notification permission on Android 13+.
 *
 * ### Why
 * Using a single `ComponentActivity` with Compose avoids fragment transaction overhead and
 * keeps navigation, theming, and window-inset handling centralized. Initializing the
 * notification channel and WorkManager schedule at launch guarantees perishable alerts remain
 * active even if the user never visits the Settings screen.
 *
 * ### How
 * - Calls [enableEdgeToEdge] before `setContent` so content can draw behind system bars.
 * - Registers [requestNotificationPermissionLauncher] via the Activity Result API to handle
 *   `POST_NOTIFICATIONS` on `Build.VERSION_CODES.TIRAMISU` (API 33) and higher.
 * - Delegates UI rendering to [FridgeChefApp] inside a full-size Material 3 [Surface].
 *
 * ### Available Alternatives (APIs used)
 * - **Activity Result API (`registerForActivityResult`)**: Could be replaced with Accompanist
 *   Permissions (`rememberPermissionState`) inside Compose, or `ActivityCompat.requestPermissions`
 *   with `onRequestPermissionsResult` (legacy).
 * - **`enableEdgeToEdge()`**: Replaces manual `WindowCompat.setDecorFitsSystemWindows(window, false)`
 *   and explicit status/navigation bar color configuration.
 * - **Direct `FridgeChefApp()` root**: Could host [MainNavigation] (`NavDisplay`) for multi-screen
 *   back-stack management instead of a single tab-switched root composable.
 */
class MainActivity : ComponentActivity() {

    /**
     * Activity Result launcher for requesting `Manifest.permission.POST_NOTIFICATIONS` on
     * Android 13+ (API 33+). The result is handled passively; [FridgeNotificationHelper]
     * re-checks permission status before posting any notification.
     */
    private val requestNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            // Notification permission callback
        }

    /**
     * Initializes edge-to-edge layout, notification infrastructure, background expiry work,
     * runtime permission checks, and the root Compose content.
     *
     * @param savedInstanceState Previously saved instance state bundle, or `null` on cold start.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // 1. Initialize Notification Channels
        FridgeNotificationHelper.createNotificationChannel(this)

        // 2. Schedule Periodic Expiry Checking WorkManager
        ExpiryCheckWorker.schedule(this)

        // 3. Request Notification Permission for Android 13+ (API 33+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            FridgeChefTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    FridgeChefApp()
                }
            }
        }
    }
}
