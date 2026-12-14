package com.ambalbook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.ambalbook.data.repo.ProfileRepository
import com.ambalbook.ui.navigation.AppRoot
import com.ambalbook.ui.theme.Ambal
import com.ambalbook.ui.theme.AmbalTheme
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class RootViewModel @Inject constructor(profile: ProfileRepository) : ViewModel() {
    /** null — ещё грузимся (держим сплэш), иначе — есть ли профиль. Считываем один раз при старте. */
    val hasProfile: StateFlow<Boolean?> = flow { emit(profile.profile.first() != null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val root: RootViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { root.hasProfile.value == null }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            AmbalTheme {
                val has by root.hasProfile.collectAsStateWithLifecycle()
                Box(Modifier.fillMaxSize().background(Ambal.Graphite)) {
                    AnimatedContent(has, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "root") { h ->
                        if (h != null) AppRoot(hasProfile = h)
                    }
                }
            }
        }
    }
}
