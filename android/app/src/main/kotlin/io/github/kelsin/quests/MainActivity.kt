package io.github.kelsin.quests

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import io.github.kelsin.quests.probe.ProbeScreen

class MainActivity : ComponentActivity() {
    // Bumped on every resume so the probe re-reads permissions after the user returns from a settings screen.
    private var resumes by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                ProbeScreen(refresh = resumes)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumes++
    }
}
