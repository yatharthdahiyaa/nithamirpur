package com.example.netprismm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import com.example.netprismm.data.UserPreferencesRepository
import com.example.netprismm.ui.navigation.NetGuardApp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.netprismm.viewmodel.NetGuardViewModel
import com.example.netprismm.ui.theme.NETPRISMMTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val repository = UserPreferencesRepository(this)
        
        enableEdgeToEdge()
        setContent {
            val scope = rememberCoroutineScope()
            // We collect state. Defaults to 'true' (simulate already-completed) during blink,
            // but effectively read from DataStore. For genuine splash screens, you'd use a ViewModel
            // to hold state before `setContent`. For hackathons, this works smoothly enough!
            val onboardingCompleted by repository.onboardingCompletedFlow.collectAsState(initial = false)

            val viewModel: NetGuardViewModel = viewModel()

            NETPRISMMTheme {
                NetGuardApp(
                    viewModel = viewModel,
                    onboardingCompleted = onboardingCompleted,
                    onFinishOnboarding = {
                        scope.launch { repository.setOnboardingCompleted(true) }
                    }
                )
            }
        }
    }
}
