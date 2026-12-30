package com.example

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.PathInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.animation.doOnEnd
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.ui.ShurApp
import com.example.ui.ShurViewModel
import com.example.ui.theme.ShurTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ShurViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Install Android SplashScreen API before super.onCreate(); never block app loading.
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        val splashPrefs = getSharedPreferences(SPLASH_CACHE_PREFS, Context.MODE_PRIVATE)
        val systemIsDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val fallbackBg = ContextCompat.getColor(this, R.color.splash_bg)
        val splashBgArgb = if (splashPrefs.contains(KEY_SPLASH_BG_ARGB)) {
            splashPrefs.getInt(KEY_SPLASH_BG_ARGB, fallbackBg)
        } else {
            fallbackBg
        }
        val splashIsDark = splashPrefs.getBoolean(KEY_SPLASH_IS_DARK, systemIsDark)

        // Match the underlying window and status bar icons immediately to the active theme.
        window.decorView.setBackgroundColor(splashBgArgb)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars =
            !splashIsDark

        val shouldAnimateSplash = savedInstanceState == null
        splashScreen.setOnExitAnimationListener { splashScreenViewProvider ->
            if (!shouldAnimateSplash) {
                splashScreenViewProvider.remove()
                return@setOnExitAnimationListener
            }

            val splashView = splashScreenViewProvider.view
            splashView.setBackgroundColor(splashBgArgb)
            splashView.alpha = 1f

            val iconView = runCatching { splashScreenViewProvider.iconView }.getOrNull()
            if (iconView == null) {
                ObjectAnimator.ofFloat(splashView, View.ALPHA, 1f, 0f).apply {
                    duration = EXIT_FADE_MS
                    interpolator = EXIT_INTERPOLATOR
                    doOnEnd { splashScreenViewProvider.remove() }
                    start()
                }
                return@setOnExitAnimationListener
            }

            // Phase 1 (0–360 ms): logo scales and fades in smoothly.
            iconView.alpha = 0f
            iconView.scaleX = LOGO_START_SCALE
            iconView.scaleY = LOGO_START_SCALE

            val logoFadeIn = ObjectAnimator.ofFloat(iconView, View.ALPHA, 0f, 1f).apply {
                duration = LOGO_ENTER_MS
                interpolator = ENTER_INTERPOLATOR
            }
            val logoScaleInX = ObjectAnimator.ofFloat(iconView, View.SCALE_X, LOGO_START_SCALE, 1f).apply {
                duration = LOGO_ENTER_MS
                interpolator = ENTER_INTERPOLATOR
            }
            val logoScaleInY = ObjectAnimator.ofFloat(iconView, View.SCALE_Y, LOGO_START_SCALE, 1f).apply {
                duration = LOGO_ENTER_MS
                interpolator = ENTER_INTERPOLATOR
            }

            // Phase 2 (380–600 ms): gentle lift and fade straight into the live app.
            val logoExitScaleX = ObjectAnimator.ofFloat(iconView, View.SCALE_X, 1f, LOGO_EXIT_SCALE).apply {
                startDelay = EXIT_START_DELAY_MS
                duration = EXIT_FADE_MS
                interpolator = EXIT_INTERPOLATOR
            }
            val logoExitScaleY = ObjectAnimator.ofFloat(iconView, View.SCALE_Y, 1f, LOGO_EXIT_SCALE).apply {
                startDelay = EXIT_START_DELAY_MS
                duration = EXIT_FADE_MS
                interpolator = EXIT_INTERPOLATOR
            }
            val splashFadeOut = ObjectAnimator.ofFloat(splashView, View.ALPHA, 1f, 0f).apply {
                startDelay = EXIT_START_DELAY_MS
                duration = EXIT_FADE_MS
                interpolator = EXIT_INTERPOLATOR
            }

            AnimatorSet().apply {
                playTogether(
                    logoFadeIn,
                    logoScaleInX,
                    logoScaleInY,
                    logoExitScaleX,
                    logoExitScaleY,
                    splashFadeOut
                )
                doOnEnd { splashScreenViewProvider.remove() }
                start()
            }
        }

        // Configure Firebase App Check with launch intent before any UI or Firebase call.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        hideSystemNavigationBar()

        setContent {
            val themeState by viewModel.themeState.collectAsStateWithLifecycle()

            // Persist the active theme's background color so future SplashScreen launches match it.
            LaunchedEffect(
                themeState.hasLoadedTheme,
                themeState.activeSpec.palette.background,
                themeState.activeSpec.flags.isDark
            ) {
                if (!themeState.hasLoadedTheme) return@LaunchedEffect
                val bgArgb = themeState.activeSpec.palette.background.toInt()
                val isDark = themeState.activeSpec.flags.isDark
                window.decorView.setBackgroundColor(bgArgb)
                splashPrefs.edit()
                    .putInt(KEY_SPLASH_BG_ARGB, bgArgb)
                    .putBoolean(KEY_SPLASH_IS_DARK, isDark)
                    .apply()
            }

            ShurTheme(spec = themeState.activeSpec) {
                // Render and load the app immediately underneath the single SplashScreen API view.
                ShurApp(viewModel = viewModel)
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

    companion object {
        private const val SPLASH_CACHE_PREFS = "shur_splash_cache"
        private const val KEY_SPLASH_BG_ARGB = "bg_argb"
        private const val KEY_SPLASH_IS_DARK = "is_dark"

        private const val LOGO_START_SCALE = 0.78f
        private const val LOGO_EXIT_SCALE = 1.06f
        private const val LOGO_ENTER_MS = 360L
        private const val EXIT_START_DELAY_MS = 380L
        private const val EXIT_FADE_MS = 220L

        private val ENTER_INTERPOLATOR = DecelerateInterpolator(1.8f)
        private val EXIT_INTERPOLATOR = PathInterpolator(0.4f, 0f, 0.2f, 1f)
    }
}
