package com.example

import android.animation.ObjectAnimator
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.ui.ShurApp
import com.example.ui.ShurViewModel
import com.example.ui.components.ShurOpeningAnimationOverlay
import com.example.ui.theme.ShurTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ShurViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Install Android SplashScreen API before super.onCreate(); never block app loading.
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Quick handoff fade into the theme-matched Compose vinyl + "Shur" opening overlay.
        splashScreen.setOnExitAnimationListener { splashScreenViewProvider ->
            val fadeOut = ObjectAnimator.ofFloat(
                splashScreenViewProvider.view,
                View.ALPHA,
                1f,
                0f
            ).apply {
                duration = 100L
                interpolator = DecelerateInterpolator()
                doOnEnd { splashScreenViewProvider.remove() }
            }
            fadeOut.start()
        }

        // Configure Firebase App Check with launch intent before any UI or Firebase call.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        hideSystemNavigationBar()

        val playOpeningAnimation = savedInstanceState == null

        setContent {
            val themeState by viewModel.themeState.collectAsStateWithLifecycle()
            var showOpeningAnimation by rememberSaveable { mutableStateOf(playOpeningAnimation) }

            ShurTheme(spec = themeState.activeSpec) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Render and load the app immediately underneath without delaying startup.
                    ShurApp(viewModel = viewModel)

                    if (showOpeningAnimation) {
                        ShurOpeningAnimationOverlay(
                            onFinished = { showOpeningAnimation = false }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemNavigationBar()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemNavigationBar()
        }
    }

    private fun hideSystemNavigationBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.navigationBars())
    }
}
