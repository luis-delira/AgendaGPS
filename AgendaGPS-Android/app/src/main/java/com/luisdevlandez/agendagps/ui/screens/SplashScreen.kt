package com.luisdevlandez.agendagps.ui.screens

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.luisdevlandez.agendagps.R
import com.luisdevlandez.agendagps.ui.theme.Girly
import kotlinx.coroutines.delay

/** Pantalla de inicio: reproduce una vez el video del logo. Se cierra al terminar o al tocarla. */
@Composable
fun SplashScreen(onFinish: () -> Unit) {
    val finish by rememberUpdatedState(onFinish)

    // El video dura 3.5 s. Si no pudiera reproducirse, la app se abre igualmente.
    LaunchedEffect(Unit) {
        delay(5_000)
        finish()
    }

    Box(
        Modifier.fillMaxSize().background(Color.White)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "continuar") { finish() }
            .semantics { contentDescription = "Global Pink Studio" },
    ) {
        AndroidView(
            factory = { context -> SplashVideo(context) { finish() } },
            // Proporción de splash.mp4, que ya trae el fondo blanco
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp).widthIn(max = 480.dp).aspectRatio(1200f / 720f),
            onRelease = { it.release() },
        )
        Text(
            "By: Elizabeth Alférez",
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp),
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Girly.Pink,
        )
    }
}

private class SplashVideo(context: android.content.Context, private val onEnd: () -> Unit) :
    TextureView(context), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        player = MediaPlayer.create(context, R.raw.splash)?.apply {
            setSurface(Surface(surface))
            setVolume(0f, 0f)
            setOnCompletionListener { onEnd() }
            setOnErrorListener { _, _, _ -> onEnd(); true }
            start()
        }
        if (player == null) onEnd()
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        release()
        return true
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit
    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    fun release() {
        player?.release()
        player = null
    }
}
