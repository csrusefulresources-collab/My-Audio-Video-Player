package com.mirnasir.myaudiovideoplayer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mirnasir.myaudiovideoplayer.data.MediaItem
import com.mirnasir.myaudiovideoplayer.ui.navigation.AppNavigation
import com.mirnasir.myaudiovideoplayer.ui.player.PlayerViewModel
import com.mirnasir.myaudiovideoplayer.ui.theme.MyAudioVideoPlayerTheme

class MainActivity : ComponentActivity() {

    private var playerViewModel: PlayerViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MyAudioVideoPlayerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val vm: PlayerViewModel = viewModel()
                    playerViewModel = vm
                    AppNavigation(playerViewModel = vm)
                    handleIncomingIntent(intent, vm)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        playerViewModel?.let { handleIncomingIntent(intent, it) }
    }

    private fun handleIncomingIntent(intent: Intent?, viewModel: PlayerViewModel) {
        if (intent == null) return
        val action = intent.action
        val data: Uri? = intent.data
        val type = intent.type

        when {
            Intent.ACTION_VIEW == action && data != null -> {
                viewModel.playExternalUri(data, type)
            }
            Intent.ACTION_SEND == action -> {
                val uri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                if (uri != null) {
                    viewModel.playExternalUri(uri, type)
                }
            }
        }
    }
}
