// Purpose: Android activity entry point that launches the Compose application.
// Known outstanding issues: None recorded.
package com.example.dascamp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/**
 * The app's single activity. It draws edge to edge (behind the status and navigation
 * bars) and hosts [DasCampApp], which owns navigation and applies the saved theme.
 *
 * Insets are handled by the screens themselves (`Header` uses `statusBarsPadding()`
 * and the nav bars use `navigationBarsPadding()`).
 */
class MainActivity : ComponentActivity() {
    /**
     * Enables edge-to-edge drawing and sets the Compose content.
     *
     * @param savedInstanceState the saved state from a previous instance, if any
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DasCampApp()
        }
    }
}
