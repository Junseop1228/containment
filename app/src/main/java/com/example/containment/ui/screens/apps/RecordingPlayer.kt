package com.example.containment.ui.screens.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.containment.ui.theme.TextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class RecordingPlaybackState(
    val ready: Boolean = false,
    val playing: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val error: Boolean = false,
)

/** Plays bundled fiction only. Never opens the microphone or device audio library. */
internal class RecordingPlayer(context: Context, recording: RecordingItem) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val mutableState = MutableStateFlow(RecordingPlaybackState())
    val state = mutableState.asStateFlow()
    private var player: MediaPlayer? = MediaPlayer()
    private var released = false
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener({ change ->
            if (change < 0) pause()
        }, Handler(Looper.getMainLooper()))
        .build()

    init {
        try {
            player?.apply {
                setAudioAttributes(attributes)
                context.resources.openRawResourceFd(recording.audioResource).use { descriptor ->
                    setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
                }
                setOnPreparedListener {
                    if (!released) mutableState.value = RecordingPlaybackState(ready = true, durationMs = it.duration)
                }
                setOnCompletionListener {
                    if (!released) {
                        mutableState.value = mutableState.value.copy(playing = false, positionMs = 0)
                        it.seekTo(0)
                        audioManager.abandonAudioFocusRequest(focusRequest)
                    }
                }
                setOnErrorListener { _, _, _ ->
                    if (!released) {
                        mutableState.value = RecordingPlaybackState(error = true)
                        audioManager.abandonAudioFocusRequest(focusRequest)
                    }
                    true
                }
                prepareAsync()
            }
        } catch (_: Exception) {
            mutableState.value = RecordingPlaybackState(error = true)
        }
    }

    fun toggle() {
        if (released || !mutableState.value.ready) return
        if (mutableState.value.playing) {
            pause()
        } else if (audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            player?.start()
            mutableState.value = mutableState.value.copy(playing = true)
        }
    }

    fun updatePosition() {
        if (!released && mutableState.value.ready) {
            mutableState.value = mutableState.value.copy(positionMs = player?.currentPosition ?: 0)
        }
    }

    fun pause() {
        if (released) return
        if (mutableState.value.playing) {
            player?.pause()
            updatePosition()
            mutableState.value = mutableState.value.copy(playing = false)
        }
        audioManager.abandonAudioFocusRequest(focusRequest)
    }

    fun release() {
        if (released) return
        released = true
        audioManager.abandonAudioFocusRequest(focusRequest)
        player?.release()
        player = null
    }
}

@Composable
fun RecordingPlaybackControls(recording: RecordingItem) {
    if (LocalInspectionMode.current) {
        Text("Sample audio · ${recording.duration}", color = TextMuted)
        return
    }
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val player = remember(recording.id) { RecordingPlayer(context, recording) }
    val state by player.state.collectAsState()
    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) player.pause()
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) { player.pause() }
        }
        lifecycle.addObserver(observer)
        ContextCompat.registerReceiver(context, receiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            lifecycle.removeObserver(observer)
            context.unregisterReceiver(receiver)
            player.release()
        }
    }
    LaunchedEffect(player, state.playing) {
        while (state.playing) {
            player.updatePosition()
            delay(200)
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(when {
            state.error -> "Could not load this sample recording."
            !state.ready -> "Loading audio..."
            state.playing -> "PLAYING"
            else -> "PAUSED — SAMPLE RECORDING"
        }, color = TextMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        LinearProgressIndicator(
            progress = { if (state.durationMs > 0) state.positionMs.toFloat() / state.durationMs else 0f },
            modifier = Modifier.fillMaxWidth(),
        )
        Text("${audioTime(state.positionMs)} / ${audioTime(state.durationMs)}", color = TextMuted)
        Button(onClick = {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) player.toggle()
        }, enabled = state.ready && !state.error, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.playing) "PAUSE" else "PLAY")
        }
    }
}

internal fun audioTime(milliseconds: Int): String {
    val seconds = milliseconds.coerceAtLeast(0) / 1000
    return "%02d:%02d".format(seconds / 60, seconds % 60)
}
