package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.ui.ShurApp
import com.example.ui.ShurViewModel
import com.example.ui.theme.ShurTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ShurViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase call.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val themeState by viewModel.themeState.collectAsStateWithLifecycle()
            ShurTheme(spec = themeState.activeSpec) {
                ShurApp(viewModel = viewModel)
            }
        }
    }
}
