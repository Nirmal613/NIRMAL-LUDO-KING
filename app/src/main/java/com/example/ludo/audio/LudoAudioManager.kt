package com.example.ludo.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class MusicTrack {
    NONE,
    MENU,
    GAME
}

/**
 * Full-featured audio, music, voice announcement, and haptic feedback engine for Nirmal Ludo King.
 * Audio stays gated until the user's first interaction so nothing autoplays loudly on launch.
 */
class LudoAudioManager(
    context: Context,
    private val settingsRepository: AudioSettingsRepository
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sfxExecutor = Executors.newSingleThreadExecutor()

    private val _settings = MutableStateFlow(AudioSettings())
    val settings: StateFlow<AudioSettings> = _settings.asStateFlow()

    @Volatile
    private var userInteracted = false
    @Volatile
    private var desiredTrack = MusicTrack.MENU
    @Volatile
    private var activeTrack = MusicTrack.NONE

    private var musicThread: Thread? = null
    private val musicRunning = AtomicBoolean(false)
    @Volatile
    private var currentMusicAudioTrack: AudioTrack? = null

    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsReady = false

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    // Cached PCM clips
    private val clipClick by lazy { SoundSynthesizer.synthesizeButtonClick() }
    private val clipDiceRoll by lazy { SoundSynthesizer.synthesizeDiceRoll() }
    private val clipDiceLand by lazy { SoundSynthesizer.synthesizeDiceLand() }
    private val clipCapture by lazy { SoundSynthesizer.synthesizeTokenCapture() }
    private val clipHome by lazy { SoundSynthesizer.synthesizeTokenHome() }
    private val clipTurn by lazy { SoundSynthesizer.synthesizeTurnNotify() }
    private val clipWin by lazy { SoundSynthesizer.synthesizeWinFanfare() }
    private val clipLose by lazy { SoundSynthesizer.synthesizeLoseEffect() }
    private val clipTickNormal by lazy { SoundSynthesizer.synthesizeTimerTick(urgent = false) }
    private val clipTickUrgent by lazy { SoundSynthesizer.synthesizeTimerTick(urgent = true) }
    private val menuLoopPcm by lazy { SoundSynthesizer.synthesizeMenuMusicLoop() }
    private val gameLoopPcm by lazy { SoundSynthesizer.synthesizeGameMusicLoop() }

    init {
        scope.launch {
            settingsRepository.settingsFlow.collect { updated ->
                _settings.value = updated
                syncMusicPlayback()
            }
        }
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.US
                    ttsReady = true
                }
            }
        }.onFailure {
            Log.w(TAG, "TTS unavailable in current environment: ${it.message}")
        }
    }

    fun unlockAudioOnFirstInteraction() {
        if (!userInteracted) {
            userInteracted = true
            syncMusicPlayback()
        }
    }

    fun setMusicTrack(track: MusicTrack) {
        desiredTrack = track
        if (userInteracted) {
            syncMusicPlayback()
        }
    }

    fun playButtonClick() {
        unlockAudioOnFirstInteraction()
        playPcmClip(clipClick, _settings.value.effectiveSfxVolume)
        vibrate(18L)
    }

    fun playDiceRoll() {
        unlockAudioOnFirstInteraction()
        playPcmClip(clipDiceRoll, _settings.value.effectiveSfxVolume)
        vibrate(25L)
    }

    fun playDiceLand() {
        playPcmClip(clipDiceLand, _settings.value.effectiveSfxVolume)
        vibrate(32L)
    }

    fun playTokenStep(stepNumber: Int) {
        val vol = _settings.value.effectiveSfxVolume
        if (vol <= 0.01f) return
        val clip = SoundSynthesizer.synthesizeTokenStep(stepNumber)
        playPcmClip(clip, vol)
    }

    fun playTokenCapture() {
        playPcmClip(clipCapture, _settings.value.effectiveSfxVolume)
        vibrate(75L)
    }

    fun playTokenEnterHome() {
        playPcmClip(clipHome, _settings.value.effectiveSfxVolume)
        vibrate(60L)
    }

    fun playTurnNotification() {
        playPcmClip(clipTurn, _settings.value.effectiveSfxVolume)
    }

    fun playTimerTick(urgent: Boolean) {
        val vol = _settings.value.effectiveTimerVolume
        playPcmClip(if (urgent) clipTickUrgent else clipTickNormal, vol)
    }

    fun playWinCelebration() {
        playPcmClip(clipWin, _settings.value.effectiveSfxVolume)
        vibrate(120L)
    }

    fun playLoseSound() {
        playPcmClip(clipLose, _settings.value.effectiveSfxVolume)
        vibrate(65L)
    }

    fun announceVoice(text: String) {
        if (!userInteracted) return
        val voiceVol = _settings.value.effectiveVoiceVolume
        if (voiceVol <= 0.01f || !ttsReady) return
        runCatching {
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, voiceVol)
            }
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "ludo_voice_${System.currentTimeMillis()}")
        }
    }

    fun updateSettings(transform: (AudioSettings) -> AudioSettings) {
        scope.launch {
            settingsRepository.updateSettings(transform)
        }
    }

    fun toggleMuteAll() {
        unlockAudioOnFirstInteraction()
        updateSettings { it.copy(isMutedAll = !it.isMutedAll) }
    }

    private fun syncMusicPlayback() {
        val vol = _settings.value.effectiveMusicVolume
        if (!userInteracted || desiredTrack == MusicTrack.NONE || vol <= 0.01f) {
            stopMusicLoop()
            return
        }
        if (activeTrack == desiredTrack && musicRunning.get()) {
            runCatching { currentMusicAudioTrack?.setVolume(vol) }
            return
        }
        startMusicLoop(desiredTrack, vol)
    }

    private fun startMusicLoop(track: MusicTrack, initialVolume: Float) {
        stopMusicLoop()
        activeTrack = track
        musicRunning.set(true)
        val pcm = if (track == MusicTrack.MENU) menuLoopPcm else gameLoopPcm

        musicThread = Thread {
            runCatching {
                val minBuf = AudioTrack.getMinBufferSize(
                    SoundSynthesizer.SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SoundSynthesizer.SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                currentMusicAudioTrack = audioTrack
                audioTrack.setVolume(initialVolume)
                audioTrack.play()

                var offset = 0
                val chunkSize = 2048
                while (musicRunning.get()) {
                    val v = _settings.value.effectiveMusicVolume
                    if (v <= 0.01f) break
                    audioTrack.setVolume(v)
                    val remaining = pcm.size - offset
                    val toWrite = minOf(chunkSize, remaining)
                    audioTrack.write(pcm, offset, toWrite)
                    offset = (offset + toWrite) % pcm.size
                }
                audioTrack.pause()
                audioTrack.flush()
                audioTrack.release()
                currentMusicAudioTrack = null
            }.onFailure {
                Log.w(TAG, "Music playback skipped: ${it.message}")
            }
        }.apply {
            name = "NirmalLudoMusicLoop"
            isDaemon = true
            start()
        }
    }

    private fun stopMusicLoop() {
        musicRunning.set(false)
        activeTrack = MusicTrack.NONE
        runCatching { currentMusicAudioTrack?.pause() }
        musicThread?.interrupt()
        musicThread = null
    }

    private fun playPcmClip(pcm: ShortArray, volume: Float) {
        if (!userInteracted || volume <= 0.01f) return
        sfxExecutor.execute {
            runCatching {
                val byteSize = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SoundSynthesizer.SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.setVolume(volume.coerceIn(0f, 1f))
                track.play()
                val durationMs = (pcm.size * 1000L / SoundSynthesizer.SAMPLE_RATE) + 40L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            }.onFailure {
                // Safe no-op in headless/JVM test environments without native audio hardware
            }
        }
    }

    private fun vibrate(millis: Long) {
        if (!_settings.value.vibrationEnabled || _settings.value.isMutedAll) return
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(millis)
            }
        }
    }

    fun release() {
        stopMusicLoop()
        runCatching { tts?.stop(); tts?.shutdown() }
        sfxExecutor.shutdownNow()
    }

    private companion object {
        const val TAG = "LudoAudioManager"
    }
}
