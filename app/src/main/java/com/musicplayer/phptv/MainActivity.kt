package com.musicplayer.phptv

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import com.musicplayer.phptv.data.PhPlayerApi
import com.musicplayer.phptv.player.TvMediaManager
import com.musicplayer.phptv.ui.MainViewModel
import com.musicplayer.phptv.ui.PhPlayerTvTheme
import com.musicplayer.phptv.ui.TvMainShell

class MainActivity : ComponentActivity() {

    private lateinit var api: PhPlayerApi
    private lateinit var mediaManager: TvMediaManager
    private lateinit var viewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        api = PhPlayerApi()
        mediaManager = TvMediaManager(applicationContext, api)
        viewModel = ViewModelProvider(
            this,
            MainViewModel.Factory(applicationContext, api, mediaManager)
        )[MainViewModel::class.java]

        setContent {
            val uiState by viewModel.uiState.collectAsState()
            val videoState by mediaManager.videoState.collectAsState()
            val audioState by mediaManager.audioState.collectAsState()

            LaunchedEffect(videoState.isOpen, audioState.isPlaying, uiState.screensaverActive) {
                if (videoState.isOpen || audioState.isPlaying || uiState.screensaverActive) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            PhPlayerTvTheme(theme = uiState.appTheme) {
                TvMainShell(viewModel = viewModel)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (::viewModel.isInitialized && event.action == KeyEvent.ACTION_DOWN) {
            val code = event.keyCode
            val isVolumeKey = code == KeyEvent.KEYCODE_VOLUME_UP ||
                code == KeyEvent.KEYCODE_VOLUME_DOWN ||
                code == KeyEvent.KEYCODE_VOLUME_MUTE
            if (!isVolumeKey) {
                if (viewModel.uiState.value.screensaverActive) {
                    viewModel.dismissScreensaver()
                    return true
                }
                viewModel.notifyUserInteraction()
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        if (::viewModel.isInitialized) {
            viewModel.notifyUserInteraction()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::mediaManager.isInitialized) {
            mediaManager.release()
        }
    }
}
