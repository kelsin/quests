package io.github.kelsin.quests

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.kelsin.quests.app.QuestsViewModel
import io.github.kelsin.quests.ui.QuestsApp

class MainActivity : ComponentActivity() {
    // Bumped on every resume so Setup re-reads permissions after the user returns from a settings screen.
    private var resumes by mutableIntStateOf(0)
    private val vm: QuestsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    QuestsApp(vm, refresh = resumes, onExit = ::finish)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumes++
    }
}
