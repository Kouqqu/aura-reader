package com.aura.reader.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.pm.ServiceInfo
import androidx.core.app.ServiceCompat
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.aura.reader.MainActivity
import com.aura.reader.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.RandomAccessFile
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import android.graphics.drawable.Icon
import kotlinx.coroutines.ExperimentalCoroutinesApi

data class TtsVoiceInfo(
    val name: String,
    val locale: String,
    val displayName: String,
    val languageCode: String = "",
    val languageDisplayName: String = "",
    val isNetworkRequired: Boolean = false
)

data class TtsState(
    val isPlaying: Boolean = false,
    val isServiceRunning: Boolean = false,
    val currentParagraphIndex: Int = 0,
    val totalParagraphs: Int = 0,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val selectedVoiceName: String? = null,
    val availableVoices: List<TtsVoiceInfo> = emptyList(),
    val currentText: String = "",
    val bookTitle: String = "",
    val chapterTitle: String = "",
    val isInitialized: Boolean = false,
    val currentWordStart: Int = -1,
    val currentWordEnd: Int = -1,
    val currentWordProgress: Float = 0f,
    val currentSpokenWord: String = "",
    val currentOriginalBlockIndex: Int = -1,
    val chapterFinishedEvent: Long = 0L,
    val highlightDelayMs: Int = -1,
    val isWordHighlightEnabled: Boolean = true
)

private data class WordTiming(
    val start: Int,
    val end: Int,
    val word: String,
    val startMs: Long,
    val endMs: Long
)

private data class RawRangeEvent(
    val start: Int,
    val end: Int,
    val frame: Int
)

private data class PreparedParagraph(
    val index: Int,
    val charOffset: Int,
    val fullText: String,
    val textToSpeak: String,
    val wavFile: File,
    val durationMs: Long,
    val words: List<WordTiming>,
    val speed: Float,
    val pitch: Float,
    val voice: String?
)

data class TtsHighlightEvent(
    val utteranceId: String,
    val start: Int,
    val end: Int,
    val word: String,
    val arrivalUptimeMs: Long
)

@OptIn(ExperimentalCoroutinesApi::class)
class BookTtsService : Service(), TextToSpeech.OnInitListener {

    companion object {
        const val CHANNEL_ID = "aura_tts_channel"
        const val NOTIFICATION_ID = 1002

        const val ACTION_START = "com.aura.reader.tts.START"
        const val ACTION_PLAY_PAUSE = "com.aura.reader.tts.PLAY_PAUSE"
        const val ACTION_PLAY = "com.aura.reader.tts.PLAY"
        const val ACTION_PAUSE = "com.aura.reader.tts.PAUSE"
        const val ACTION_PREV = "com.aura.reader.tts.PREV"
        const val ACTION_NEXT = "com.aura.reader.tts.NEXT"
        const val ACTION_STOP = "com.aura.reader.tts.STOP"
        const val ACTION_SET_SPEED = "com.aura.reader.tts.SET_SPEED"
        const val ACTION_SET_PITCH = "com.aura.reader.tts.SET_PITCH"
        const val ACTION_SET_VOICE = "com.aura.reader.tts.SET_VOICE"
        const val ACTION_PREVIEW_VOICE = "com.aura.reader.tts.PREVIEW_VOICE"
        const val ACTION_SEEK_PARAGRAPH = "com.aura.reader.tts.SEEK_PARAGRAPH"
        const val ACTION_SET_HIGHLIGHT_DELAY = "com.aura.reader.tts.SET_HIGHLIGHT_DELAY"
        const val ACTION_SET_WORD_HIGHLIGHT = "com.aura.reader.tts.SET_WORD_HIGHLIGHT"
        const val EXTRA_PARAGRAPH_INDEX = "extra_paragraph_index"
        const val EXTRA_HIGHLIGHT_DELAY = "extra_highlight_delay"
        const val EXTRA_WORD_HIGHLIGHT_ENABLED = "extra_word_highlight_enabled"

        const val EXTRA_BOOK_TITLE = "extra_book_title"
        const val EXTRA_CHAPTER_TITLE = "extra_chapter_title"
        const val EXTRA_PARAGRAPHS = "extra_paragraphs"
        const val EXTRA_START_INDEX = "extra_start_index"
        const val EXTRA_SPEED = "extra_speed"
        const val EXTRA_PITCH = "extra_pitch"
        const val EXTRA_VOICE_NAME = "extra_voice_name"
        const val EXTRA_START_TEXT = "extra_start_text"
        const val EXTRA_START_CHAR_OFFSET = "extra_start_char_offset"
        const val EXTRA_ORIGINAL_BLOCK_INDICES = "extra_original_block_indices"

        private val _ttsState = MutableStateFlow(TtsState())
        val ttsState: StateFlow<TtsState> = _ttsState.asStateFlow()

        fun start(
            context: Context,
            bookTitle: String,
            chapterTitle: String,
            paragraphs: ArrayList<String>,
            startIndex: Int = 0,
            speed: Float = 1.0f,
            pitch: Float = 1.0f,
            initialVoice: String? = null,
            startText: String? = null,
            startCharOffset: Int = 0,
            originalBlockIndices: ArrayList<Int>? = null
        ) {
            val intent = Intent(context, BookTtsService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_BOOK_TITLE, bookTitle)
                putExtra(EXTRA_CHAPTER_TITLE, chapterTitle)
                putStringArrayListExtra(EXTRA_PARAGRAPHS, paragraphs)
                putExtra(EXTRA_START_INDEX, startIndex)
                putExtra(EXTRA_SPEED, speed)
                putExtra(EXTRA_PITCH, pitch)
                if (initialVoice != null) {
                    putExtra(EXTRA_VOICE_NAME, initialVoice)
                }
                if (startText != null) {
                    putExtra(EXTRA_START_TEXT, startText)
                }
                putExtra(EXTRA_START_CHAR_OFFSET, startCharOffset)
                if (originalBlockIndices != null) {
                    putIntegerArrayListExtra(EXTRA_ORIGINAL_BLOCK_INDICES, originalBlockIndices)
                }
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                try {
                    context.startService(intent)
                } catch (e2: Exception) {
                    android.util.Log.e("BookTtsService", "Failed to start service", e2)
                }
            }
        }

        fun pause(context: Context) {
            val intent = Intent(context, BookTtsService::class.java).apply {
                action = ACTION_PAUSE
            }
            context.startService(intent)
        }

        fun playPause(context: Context) {
            val intent = Intent(context, BookTtsService::class.java).apply {
                action = ACTION_PLAY_PAUSE
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                context.startService(intent)
            }
        }

        fun next(context: Context) {
            val intent = Intent(context, BookTtsService::class.java).apply {
                action = ACTION_NEXT
            }
            context.startService(intent)
        }

        fun prev(context: Context) {
            val intent = Intent(context, BookTtsService::class.java).apply {
                action = ACTION_PREV
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, BookTtsService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun setSpeed(context: Context, speed: Float) {
            val intent = Intent(context, BookTtsService::class.java).apply {
                action = ACTION_SET_SPEED
                putExtra(EXTRA_SPEED, speed)
            }
            context.startService(intent)
        }

        fun setPitch(context: Context, pitch: Float) {
            val intent = Intent(context, BookTtsService::class.java).apply {
                action = ACTION_SET_PITCH
                putExtra(EXTRA_PITCH, pitch)
            }
            context.startService(intent)
        }

        fun setVoice(context: Context, voiceName: String) {
            val intent = Intent(context, BookTtsService::class.java).apply {
                action = ACTION_SET_VOICE
                putExtra(EXTRA_VOICE_NAME, voiceName)
            }
            context.startService(intent)
        }

        fun previewVoice(context: Context, voiceName: String) {
            val intent = Intent(context, BookTtsService::class.java).apply {
                action = ACTION_PREVIEW_VOICE
                putExtra(EXTRA_VOICE_NAME, voiceName)
            }
            context.startService(intent)
        }
        fun seekParagraph(context: Context, paragraphIndex: Int) {
            val intent = Intent(context, BookTtsService::class.java).apply {
                action = ACTION_SEEK_PARAGRAPH
                putExtra(EXTRA_PARAGRAPH_INDEX, paragraphIndex)
            }
            context.startService(intent)
        }

        fun setHighlightDelay(context: Context, delayMs: Int) {
            val intent = Intent(context, BookTtsService::class.java).apply {
                action = ACTION_SET_HIGHLIGHT_DELAY
                putExtra(EXTRA_HIGHLIGHT_DELAY, delayMs)
            }
            context.startService(intent)
        }

        fun setWordHighlightEnabled(context: Context, enabled: Boolean) {
            val intent = Intent(context, BookTtsService::class.java).apply {
                action = ACTION_SET_WORD_HIGHLIGHT
                putExtra(EXTRA_WORD_HIGHLIGHT_ENABLED, enabled)
            }
            context.startService(intent)
        }
    }

    private var tts: TextToSpeech? = null
    private var mediaSession: MediaSession? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private var paragraphs: List<String> = emptyList()
    private var originalBlockIndices: ArrayList<Int> = ArrayList()
    private var currentIndex: Int = 0
    private var bookTitle: String = ""
    private var chapterTitle: String = ""
    private var speechRate: Float = 1.0f
    private var speechPitch: Float = 1.0f
    private var selectedVoice: String? = null
    private var customFirstText: String? = null
    private var customFirstCharOffset: Int = 0
    private var currentBlockCharOffset: Int = 0
    private val utteranceCounter = java.util.concurrent.atomic.AtomicLong(0)
    @Volatile
    private var currentActiveUtteranceId: String? = null
    private var isTtsReady: Boolean = false
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var userHighlightDelayMs: Int = -1
    private val highlightChannel = Channel<TtsHighlightEvent>(Channel.UNLIMITED)
    private var highlightConsumerJob: Job? = null

    // Frame-synced WAV synthesis & MediaPlayer playback state
    private var mediaPlayer: MediaPlayer? = null
    private var activePrepared: PreparedParagraph? = null
    private var prefetchedParagraph: PreparedParagraph? = null
    private var playbackJob: Job? = null
    private var preSynthJob: Job? = null
    private var tickerJob: Job? = null
    private var isPausedInPlace: Boolean = false
    private val synthSessionId = java.util.concurrent.atomic.AtomicLong(0)
    private val pendingSynthMap = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val synthRangesMap = ConcurrentHashMap<String, MutableList<RawRangeEvent>>()
    private val synthSampleRateMap = ConcurrentHashMap<String, Int>()

    private fun getSynthCacheDir(): File {
        val dir = File(cacheDir, "tts_synth")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun cleanupSynthCache() {
        try {
            getSynthCacheDir().listFiles()?.forEach { it.delete() }
        } catch (_: Throwable) {}
    }

    private fun releaseMediaPlayer() {
        tickerJob?.cancel()
        tickerJob = null
        try {
            mediaPlayer?.setOnCompletionListener(null)
            mediaPlayer?.setOnErrorListener(null)
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.stop()
            }
            mediaPlayer?.release()
        } catch (_: Throwable) {}
        mediaPlayer = null
        isPausedInPlace = false
    }

    private fun cancelAllSynthesis() {
        synthSessionId.incrementAndGet()
        playbackJob?.cancel()
        playbackJob = null
        preSynthJob?.cancel()
        preSynthJob = null
        pendingSynthMap.values.forEach { it.complete(false) }
        pendingSynthMap.clear()
        synthRangesMap.clear()
        synthSampleRateMap.clear()
        prefetchedParagraph?.wavFile?.delete()
        prefetchedParagraph = null
    }

    private fun readWavInfo(wavFile: File): Pair<Int, Long> {
        // Returns Pair(sampleRateHz, durationMs) by parsing standard RIFF/WAVE header chunks.
        return try {
            RandomAccessFile(wavFile, "r").use { raf ->
                if (raf.length() < 44) return 0 to 0L
                val header = ByteArray(12)
                raf.readFully(header)
                if (String(header, 0, 4) != "RIFF" || String(header, 8, 4) != "WAVE") {
                    return 0 to 0L
                }
                var sampleRate = 0
                var byteRate = 0
                var dataSize = 0L
                while (raf.filePointer + 8 <= raf.length()) {
                    val chunkHeader = ByteArray(8)
                    raf.readFully(chunkHeader)
                    val chunkId = String(chunkHeader, 0, 4)
                    val chunkSize = ((chunkHeader[4].toInt() and 0xFF)) or
                        ((chunkHeader[5].toInt() and 0xFF) shl 8) or
                        ((chunkHeader[6].toInt() and 0xFF) shl 16) or
                        ((chunkHeader[7].toInt() and 0xFF) shl 24)
                    val unsignedSize = chunkSize.toLong() and 0xFFFFFFFFL
                    when (chunkId) {
                        "fmt " -> {
                            if (unsignedSize >= 16) {
                                val fmt = ByteArray(16)
                                raf.readFully(fmt)
                                sampleRate = ((fmt[4].toInt() and 0xFF)) or
                                    ((fmt[5].toInt() and 0xFF) shl 8) or
                                    ((fmt[6].toInt() and 0xFF) shl 16) or
                                    ((fmt[7].toInt() and 0xFF) shl 24)
                                byteRate = ((fmt[8].toInt() and 0xFF)) or
                                    ((fmt[9].toInt() and 0xFF) shl 8) or
                                    ((fmt[10].toInt() and 0xFF) shl 16) or
                                    ((fmt[11].toInt() and 0xFF) shl 24)
                                if (unsignedSize > 16) {
                                    raf.seek(raf.filePointer + (unsignedSize - 16))
                                }
                            } else {
                                raf.seek(raf.filePointer + unsignedSize)
                            }
                        }
                        "data" -> {
                            dataSize = unsignedSize
                            break
                        }
                        else -> {
                            val padded = unsignedSize + (unsignedSize and 1L)
                            raf.seek((raf.filePointer + padded).coerceAtMost(raf.length()))
                        }
                    }
                }
                val durationMs = if (byteRate > 0 && dataSize > 0L) {
                    (dataSize * 1000L) / byteRate
                } else 0L
                sampleRate to durationMs
            }
        } catch (_: Throwable) {
            0 to 0L
        }
    }

    private fun buildWordTimings(
        fullText: String,
        textToSpeak: String,
        charOffset: Int,
        rawRanges: List<RawRangeEvent>,
        sampleRate: Int,
        durationMs: Long
    ): List<WordTiming> {
        if (durationMs <= 0L || textToSpeak.isBlank()) return emptyList()

        // Case A: TTS engine supplied real frame offsets via onRangeStart
        val hasRealFrames = sampleRate > 0 && rawRanges.size >= 2 && rawRanges.any { it.frame > 0 }
        if (hasRealFrames) {
            val sorted = rawRanges
                .filter { it.start >= 0 && it.end > it.start && it.end <= textToSpeak.length }
                .sortedBy { it.start }
            if (sorted.isNotEmpty()) {
                val result = ArrayList<WordTiming>(sorted.size)
                var prevStartMs = 0L
                for (i in sorted.indices) {
                    val ev = sorted[i]
                    val rawMs = ((ev.frame.toLong() * 1000L) / sampleRate).coerceIn(0L, durationMs)
                    val startMs = maxOf(rawMs, prevStartMs)
                    prevStartMs = startMs
                    val nextStartMs = if (i + 1 < sorted.size) {
                        ((sorted[i + 1].frame.toLong() * 1000L) / sampleRate).coerceIn(startMs + 30L, durationMs)
                    } else {
                        durationMs
                    }
                    val adjStart = (ev.start + charOffset).coerceIn(0, fullText.length)
                    val adjEnd = (ev.end + charOffset).coerceIn(adjStart, fullText.length)
                    val word = fullText.substring(adjStart, adjEnd).trim()
                    if (adjEnd > adjStart && word.isNotEmpty()) {
                        result.add(
                            WordTiming(
                                start = adjStart,
                                end = adjEnd,
                                word = word,
                                startMs = startMs,
                                endMs = maxOf(nextStartMs, startMs + 30L)
                            )
                        )
                    }
                }
                if (result.isNotEmpty()) return result
            }
        }

        // Case B: Duration-calibrated weighted fallback locked to exact WAV duration
        val wordRegex = Regex("\\S+")
        val matches = wordRegex.findAll(textToSpeak).toList()
        if (matches.isEmpty()) return emptyList()

        val weights = FloatArray(matches.size)
        var totalWeight = 0f
        for (i in matches.indices) {
            val token = matches[i].value
            val cleanLen = token.count { it.isLetterOrDigit() }.coerceAtLeast(1)
            val pauseWeight = when {
                token.endsWith(".") || token.endsWith("!") || token.endsWith("?") || token.endsWith("…") -> 3.8f
                token.endsWith(",") || token.endsWith(";") || token.endsWith(":") || token.endsWith("—") -> 2.0f
                else -> 0f
            }
            val w = 1.2f + cleanLen * 0.65f + pauseWeight
            weights[i] = w
            totalWeight += w
        }
        if (totalWeight <= 0f) return emptyList()

        val result = ArrayList<WordTiming>(matches.size)
        var acc = 0f
        for (i in matches.indices) {
            val m = matches[i]
            val startMs = ((acc / totalWeight) * durationMs).toLong()
            acc += weights[i]
            val endMs = if (i == matches.lastIndex) durationMs else ((acc / totalWeight) * durationMs).toLong()
            val adjStart = (m.range.first + charOffset).coerceIn(0, fullText.length)
            val adjEnd = (m.range.last + 1 + charOffset).coerceIn(adjStart, fullText.length)
            val word = fullText.substring(adjStart, adjEnd).trim()
            result.add(
                WordTiming(
                    start = adjStart,
                    end = adjEnd,
                    word = word,
                    startMs = startMs,
                    endMs = maxOf(endMs, startMs + 30L)
                )
            )
        }
        return result
    }

    private suspend fun synthesizeParagraphToFile(
        index: Int,
        fullText: String,
        textToSpeak: String,
        charOffset: Int
    ): PreparedParagraph? {
        val engine = tts ?: return null
        val synthId = "aura_synth_${utteranceCounter.incrementAndGet()}_$index"
        val outFile = File(getSynthCacheDir(), "$synthId.wav")
        val deferred = CompletableDeferred<Boolean>()
        val rangeList = java.util.Collections.synchronizedList(mutableListOf<RawRangeEvent>())
        pendingSynthMap[synthId] = deferred
        synthRangesMap[synthId] = rangeList

        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, synthId)
        }
        val res = try {
            engine.synthesizeToFile(textToSpeak, params, outFile, synthId)
        } catch (_: Throwable) {
            TextToSpeech.ERROR
        }
        if (res != TextToSpeech.SUCCESS) {
            pendingSynthMap.remove(synthId)
            synthRangesMap.remove(synthId)
            synthSampleRateMap.remove(synthId)
            outFile.delete()
            return null
        }

        val ok = withTimeoutOrNull(12_000L) { deferred.await() } == true
        val capturedRanges = synthRangesMap.remove(synthId)?.toList() ?: emptyList()
        val reportedRate = synthSampleRateMap.remove(synthId) ?: 0
        pendingSynthMap.remove(synthId)

        if (!ok || !outFile.exists() || outFile.length() <= 44L) {
            outFile.delete()
            return null
        }

        val (wavSampleRate, wavDurationMs) = readWavInfo(outFile)
        val effectiveRate = if (reportedRate > 0) reportedRate else wavSampleRate
        val durationMs = if (wavDurationMs > 0L) wavDurationMs else {
            // Fallback probe via MediaPlayer metadata if WAV header was non-standard
            try {
                val probe = MediaPlayer()
                probe.setDataSource(outFile.absolutePath)
                probe.prepare()
                val d = probe.duration.toLong()
                probe.release()
                d
            } catch (_: Throwable) {
                0L
            }
        }
        if (durationMs <= 0L) {
            outFile.delete()
            return null
        }

        val words = buildWordTimings(
            fullText = fullText,
            textToSpeak = textToSpeak,
            charOffset = charOffset,
            rawRanges = capturedRanges,
            sampleRate = effectiveRate,
            durationMs = durationMs
        )

        return PreparedParagraph(
            index = index,
            charOffset = charOffset,
            fullText = fullText,
            textToSpeak = textToSpeak,
            wavFile = outFile,
            durationMs = durationMs,
            words = words,
            speed = speechRate,
            pitch = speechPitch,
            voice = selectedVoice
        )
    }

    private fun getMediaPlayerSyncOffsetMs(): Long {
        if (userHighlightDelayMs >= 0) return userHighlightDelayMs.toLong()
        return if (isBluetoothAudioConnected()) 180L else 0L
    }

    private fun startMediaPlayerHighlightTicker(prepared: PreparedParagraph, sessionId: Long) {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch(Dispatchers.Main) {
            val words = prepared.words
            if (words.isEmpty()) return@launch
            var hintIdx = 0
            while (isActive && sessionId == synthSessionId.get()) {
                val mp = mediaPlayer ?: break
                val playing = try { mp.isPlaying } catch (_: Throwable) { false }
                if (!playing) {
                    delay(32L)
                    continue
                }
                if (_ttsState.value.isWordHighlightEnabled) {
                    val rawPosMs = try { mp.currentPosition.toLong() } catch (_: Throwable) { 0L }
                    val posMs = (rawPosMs - getMediaPlayerSyncOffsetMs()).coerceAtLeast(0L)

                    // Advance hint index smoothly
                    while (hintIdx < words.lastIndex && posMs >= words[hintIdx].endMs) {
                        hintIdx++
                    }
                    while (hintIdx > 0 && posMs < words[hintIdx].startMs) {
                        hintIdx--
                    }
                    val active = words[hintIdx]
                    val span = (active.endMs - active.startMs).coerceAtLeast(1L)
                    val progress = ((posMs - active.startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)

                    val cur = _ttsState.value
                    if (cur.currentWordStart != active.start ||
                        cur.currentWordEnd != active.end ||
                        kotlin.math.abs(cur.currentWordProgress - progress) >= 0.015f
                    ) {
                        _ttsState.value = cur.copy(
                            currentWordStart = active.start,
                            currentWordEnd = active.end,
                            currentWordProgress = progress,
                            currentSpokenWord = active.word
                        )
                    }
                }
                delay(16L)
            }
        }
    }

    private fun playPreparedParagraph(prepared: PreparedParagraph, sessionId: Long) {
        if (sessionId != synthSessionId.get()) {
            prepared.wavFile.delete()
            return
        }
        releaseMediaPlayer()
        val prevFile = activePrepared?.wavFile
        if (prevFile != null && prevFile != prepared.wavFile) {
            prevFile.delete()
        }
        activePrepared = prepared

        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            mp.setDataSource(prepared.wavFile.absolutePath)
            mp.prepare()
            mp.setOnCompletionListener {
                if (sessionId == synthSessionId.get() && _ttsState.value.isPlaying) {
                    serviceScope.launch(Dispatchers.Main) {
                        if (sessionId == synthSessionId.get() && _ttsState.value.isPlaying) {
                            nextParagraph()
                        }
                    }
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                if (sessionId == synthSessionId.get() && _ttsState.value.isPlaying) {
                    serviceScope.launch(Dispatchers.Main) {
                        if (sessionId == synthSessionId.get()) {
                            speakCurrentParagraphFallback(prepared.fullText, prepared.textToSpeak)
                        }
                    }
                }
                true
            }
            mediaPlayer = mp
            mp.start()
            startMediaPlayerHighlightTicker(prepared, sessionId)
            scheduleNextParagraphPrefetch(prepared.index + 1, sessionId)
        } catch (_: Throwable) {
            try { mp.release() } catch (_: Throwable) {}
            mediaPlayer = null
            speakCurrentParagraphFallback(prepared.fullText, prepared.textToSpeak)
        }
    }

    private fun scheduleNextParagraphPrefetch(nextIdx: Int, sessionId: Long) {
        preSynthJob?.cancel()
        if (nextIdx >= paragraphs.size) return
        val nextText = paragraphs.getOrNull(nextIdx)?.trim() ?: return
        if (nextText.isBlank()) return
        preSynthJob = serviceScope.launch(Dispatchers.IO) {
            val prepared = synthesizeParagraphToFile(
                index = nextIdx,
                fullText = nextText,
                textToSpeak = nextText,
                charOffset = 0
            )
            if (prepared != null) {
                if (sessionId == synthSessionId.get()) {
                    prefetchedParagraph?.wavFile?.delete()
                    prefetchedParagraph = prepared
                } else {
                    prepared.wavFile.delete()
                }
            }
        }
    }

    private fun isBluetoothAudioConnected(): Boolean {
        val am = audioManager ?: (getSystemService(Context.AUDIO_SERVICE) as? AudioManager) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                devices.any {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                    ))
                }
            } catch (_: Throwable) {
                @Suppress("DEPRECATION")
                am.isBluetoothA2dpOn
            }
        } else {
            @Suppress("DEPRECATION")
            am.isBluetoothA2dpOn
        }
    }

    private fun getEffectiveHighlightDelayMs(): Long {
        if (userHighlightDelayMs >= 0) {
            return (userHighlightDelayMs.toFloat() / speechRate.coerceIn(0.5f, 3.0f)).toLong()
        }
        val isBt = isBluetoothAudioConnected()
        // Increased base delays: BT has larger audio buffer, speaker is smaller but still needs ~350ms
        val baseDelay = if (isBt) 600f else 350f
        return (baseDelay / speechRate.coerceIn(0.5f, 3.0f)).toLong()
    }

    private fun startHighlightConsumer() {
        highlightConsumerJob?.cancel()
        highlightConsumerJob = serviceScope.launch(Dispatchers.Main) {
            var lastWordDisplayUptime = 0L
            for (event in highlightChannel) {
                if (event.utteranceId != currentActiveUtteranceId || !_ttsState.value.isPlaying) {
                    continue
                }

                val delayCompensation = getEffectiveHighlightDelayMs()
                val targetTime = event.arrivalUptimeMs + delayCompensation
                val minWordDurationMs = (80f / speechRate.coerceIn(0.5f, 3.0f)).toLong()
                val scheduledTime = maxOf(targetTime, lastWordDisplayUptime + minWordDurationMs)

                val now = android.os.SystemClock.uptimeMillis()
                // Drop stale events: if we're running >2x the expected delay behind schedule,
                // it means the channel backlog is consuming old callbacks that are already
                // "in the past" relative to audio — skip them to avoid a highlight burst
                val maxAcceptableAge = delayCompensation * 2 + 200L
                val eventAge = now - event.arrivalUptimeMs
                if (eventAge > maxAcceptableAge && highlightChannel.isEmpty) {
                    // Only drop if there's nothing newer waiting — otherwise just let it pass
                    continue
                }

                val waitMs = scheduledTime - now
                if (waitMs > 0) {
                    delay(waitMs)
                }

                if (event.utteranceId == currentActiveUtteranceId && _ttsState.value.isPlaying) {
                    if (_ttsState.value.isWordHighlightEnabled) {
                        _ttsState.value = _ttsState.value.copy(
                            currentWordStart = event.start,
                            currentWordEnd = event.end,
                            currentWordProgress = 1f,
                            currentSpokenWord = event.word
                        )
                    }
                    lastWordDisplayUptime = android.os.SystemClock.uptimeMillis()
                }
            }
        }
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                pausePlayback()
            }
        }
    }

    @Volatile
    private var pendingPreviewVoice: String? = null

    private fun findVoiceByName(name: String): android.speech.tts.Voice? {
        return try {
            tts?.voices?.firstOrNull { it.name == name }
        } catch (_: Throwable) {
            null
        }
    }

    private fun applyVoiceByName(name: String): Boolean {
        val matched = findVoiceByName(name) ?: return false
        return try {
            tts?.voice = matched
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun detectGoogleOrSystemGender(rawName: String, features: Set<String>?): String {
        if (features != null) {
            if (features.any { it.contains("female", ignoreCase = true) }) return "female"
            if (features.any { it.contains("male", ignoreCase = true) && !it.contains("female", ignoreCase = true) }) return "male"
        }
        val lower = rawName.lowercase(Locale.ROOT)
        // Known Google Russian voices
        if (lower.contains("dfc") || lower.contains("rua") || lower.contains("ruc")) return "female"
        if (lower.contains("rub") || lower.contains("rud")) return "male"

        // Known Google English voices
        if (lower.contains("sfg") || lower.contains("iom") || lower.contains("iol")) return "female"
        if (lower.contains("iob") || lower.contains("tpd") || lower.contains("tpc")) return "male"

        if (lower.contains("female")) return "female"
        if (lower.contains("male")) return "male"
        return ""
    }

    private fun formatFriendlyVoiceName(rawName: String, counter: Int, features: Set<String>?): String {
        val lower = rawName.lowercase(Locale.ROOT)
        val nameMap = mapOf(
            "aleksandr" to "Александр",
            "aleksandr-hq" to "Александр (HQ)",
            "elena" to "Елена",
            "anna" to "Анна",
            "artemiy" to "Артемий",
            "yuriy" to "Юрий",
            "victoria" to "Виктория",
            "irina" to "Ирина",
            "tatiana" to "Татьяна",
            "mikhail" to "Михаил",
            "evgeniy" to "Евгений",
            "evgeniy-rus" to "Евгений",
            "pavel" to "Павел",
            "vitaliy" to "Виталий"
        )
        // 3rd party recognized voice: keep pure name without gender suffix
        if (nameMap.containsKey(lower)) {
            return nameMap[lower]!!
        }

        // Custom named engine voice (e.g. Alan, Bick) - also keep pure name
        if (!rawName.contains("-x-") && !rawName.matches(Regex("^[a-z]{2,3}[-_][a-z]{2,3}.*", RegexOption.IGNORE_CASE))) {
            val clean = rawName.replace(Regex("[-_]"), " ").trim()
            return clean.split(" ").joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
            }
        }

        // Standard machine voice (Google/Samsung): append Male/Female
        val prefix = when (Locale.getDefault().language.lowercase(Locale.ROOT)) {
            "ru", "uk", "be" -> "Голос"
            "pl" -> "Głos"
            "cs" -> "Hlas"
            else -> "Voice"
        }

        val gender = detectGoogleOrSystemGender(rawName, features)
        val genderLabel = when (gender) {
            "female" -> when (Locale.getDefault().language.lowercase(Locale.ROOT)) {
                "ru" -> " (Женский)"
                "uk" -> " (Жіночий)"
                "be" -> " (Жаночы)"
                "pl" -> " (Żeński)"
                "cs" -> " (Ženský)"
                else -> " (Female)"
            }
            "male" -> when (Locale.getDefault().language.lowercase(Locale.ROOT)) {
                "ru" -> " (Мужской)"
                "uk" -> " (Чоловічий)"
                "be" -> " (Мужчынскі)"
                "pl" -> " (Męski)"
                "cs" -> " (Mužský)"
                else -> " (Male)"
            }
            else -> ""
        }
        return "$prefix $counter$genderLabel"
    }

    private fun getSampleTextForVoice(localeTag: String): String {
        val lang = if (localeTag.isNotBlank()) localeTag.take(2).lowercase(Locale.ROOT) else Locale.getDefault().language
        return when (lang) {
            "ru" -> "Привет! Это пример звучания голоса в читалке Aura."
            "uk" -> "Привіт! Це приклад звучання голосу в читалці Aura."
            "be" -> "Прывітанне! Гэта прыклад гучання голасу ў чыталцы Aura."
            "pl" -> "Cześć! To jest próbka głosu w czytniku Aura."
            "cs" -> "Ahoj! Toto je ukázka hlasu ve čtečce Aura."
            else -> "Hello! This is a voice sample in Aura Reader."
        }
    }

    private fun speakPreview(voiceName: String) {
        try {
            val matched = tts?.voices?.firstOrNull { it.name == voiceName }
            if (matched != null) {
                tts?.voice = matched
                val sampleText = getSampleTextForVoice(matched.locale.toLanguageTag())
                val params = Bundle().apply {
                    putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "utterance_preview")
                }
                tts?.speak(sampleText, TextToSpeech.QUEUE_FLUSH, params, "utterance_preview")
            }
        } catch (_: Throwable) {}
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        initMediaSession()
        tts = TextToSpeech(this, this)

        registerReceiver(
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        )

        serviceScope.launch {
            try {
                com.aura.reader.data.preferences.PreferencesManager(applicationContext).ttsHighlightDelayMs.collect { delay ->
                    userHighlightDelayMs = delay
                    _ttsState.value = _ttsState.value.copy(highlightDelayMs = delay)
                }
            } catch (_: Exception) {}
        }
        serviceScope.launch {
            try {
                com.aura.reader.data.preferences.PreferencesManager(applicationContext).ttsWordHighlightEnabled.collect { enabled ->
                    _ttsState.value = _ttsState.value.copy(isWordHighlightEnabled = enabled)
                }
            } catch (_: Exception) {}
        }
        startHighlightConsumer()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val langResult = tts?.setLanguage(Locale.getDefault())
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                // Fallback to Russian or English
                val ruResult = tts?.setLanguage(Locale.Builder().setLanguage("ru").setRegion("RU").build())
                if (ruResult == TextToSpeech.LANG_MISSING_DATA || ruResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.US)
                }
            }
            tts?.setSpeechRate(speechRate)
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    if (utteranceId != currentActiveUtteranceId) return
                    _ttsState.value = _ttsState.value.copy(
                        currentWordStart = -1,
                        currentWordEnd = -1,
                        currentSpokenWord = ""
                    )
                }

                override fun onBeginSynthesis(utteranceId: String?, sampleRateInHz: Int, audioFormat: Int, channelCount: Int) {
                    if (utteranceId != null && synthRangesMap.containsKey(utteranceId)) {
                        synthSampleRateMap[utteranceId] = sampleRateInHz
                    }
                }

                override fun onDone(utteranceId: String?) {
                    if (utteranceId == "utterance_preview") return
                    if (utteranceId != null) {
                        val deferred = pendingSynthMap[utteranceId]
                        if (deferred != null) {
                            deferred.complete(true)
                            return
                        }
                    }
                    if (utteranceId != currentActiveUtteranceId) return
                    _ttsState.value = _ttsState.value.copy(
                        currentWordStart = -1,
                        currentWordEnd = -1,
                        currentWordProgress = 0f,
                        currentSpokenWord = ""
                    )
                    if (_ttsState.value.isPlaying) {
                        serviceScope.launch(Dispatchers.Main) {
                            if (utteranceId == currentActiveUtteranceId) {
                                nextParagraph()
                            }
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (utteranceId == "utterance_preview") return
                    if (utteranceId != null) {
                        val deferred = pendingSynthMap[utteranceId]
                        if (deferred != null) {
                            deferred.complete(false)
                            return
                        }
                    }
                    if (utteranceId != currentActiveUtteranceId) return
                    _ttsState.value = _ttsState.value.copy(
                        currentWordStart = -1,
                        currentWordEnd = -1,
                        currentWordProgress = 0f,
                        currentSpokenWord = ""
                    )
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    if (utteranceId == "utterance_preview") return
                    if (utteranceId != null) {
                        val deferred = pendingSynthMap[utteranceId]
                        if (deferred != null) {
                            deferred.complete(false)
                            return
                        }
                    }
                    if (utteranceId != currentActiveUtteranceId) return
                    _ttsState.value = _ttsState.value.copy(
                        currentWordStart = -1,
                        currentWordEnd = -1,
                        currentWordProgress = 0f,
                        currentSpokenWord = ""
                    )
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    if (utteranceId != null) {
                        pendingSynthMap[utteranceId]?.complete(false)
                    }
                    if (utteranceId == currentActiveUtteranceId) {
                        _ttsState.value = _ttsState.value.copy(
                            currentWordStart = -1,
                            currentWordEnd = -1,
                            currentWordProgress = 0f,
                            currentSpokenWord = ""
                        )
                    }
                }

                override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                    if (utteranceId == null) return
                    val synthList = synthRangesMap[utteranceId]
                    if (synthList != null) {
                        synthList.add(RawRangeEvent(start = start, end = end, frame = frame))
                        return
                    }
                    if (utteranceId == currentActiveUtteranceId) {
                        val fullText = paragraphs.getOrNull(currentIndex) ?: _ttsState.value.currentText
                        val adjustedStart = start + currentBlockCharOffset
                        val adjustedEnd = end + currentBlockCharOffset
                        val word = if (adjustedStart in 0..fullText.length && adjustedEnd in adjustedStart..fullText.length) {
                            fullText.substring(adjustedStart, adjustedEnd).trim()
                        } else ""
                        highlightChannel.trySend(
                            TtsHighlightEvent(
                                utteranceId = utteranceId,
                                start = adjustedStart,
                                end = adjustedEnd,
                                word = word,
                                arrivalUptimeMs = android.os.SystemClock.uptimeMillis()
                            )
                        )
                    }
                }
            })
            val voicesList = try {
                val rawVoices = tts?.voices ?: emptySet()
                val currentLang = Locale.getDefault().language.lowercase(Locale.ROOT)
                val grouped = rawVoices.groupBy { it.locale.language.lowercase(Locale.ROOT) }

                val sortedLangCodes = grouped.keys.sortedWith { a, b ->
                    if (a == currentLang) -1
                    else if (b == currentLang) 1
                    else {
                        val nameA = Locale.Builder().setLanguage(a).build().getDisplayLanguage(Locale.getDefault())
                        val nameB = Locale.Builder().setLanguage(b).build().getDisplayLanguage(Locale.getDefault())
                        nameA.compareTo(nameB, ignoreCase = true)
                    }
                }

                val result = mutableListOf<TtsVoiceInfo>()
                for (langCode in sortedLangCodes) {
                    val voicesInLang = grouped[langCode] ?: continue
                    val langDisplay = Locale.Builder().setLanguage(langCode).build().getDisplayLanguage(Locale.getDefault())
                        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }

                    val sortedVoices = voicesInLang.sortedWith(compareBy({ it.isNetworkConnectionRequired }, { it.name }))
                    var voiceNum = 1
                    for (v in sortedVoices) {
                        val isNetwork = v.isNetworkConnectionRequired
                        val friendly = formatFriendlyVoiceName(v.name, voiceNum, v.features)
                        voiceNum++
                        result.add(
                            TtsVoiceInfo(
                                name = v.name,
                                locale = v.locale.toLanguageTag(),
                                displayName = friendly,
                                languageCode = langCode,
                                languageDisplayName = langDisplay,
                                isNetworkRequired = isNetwork
                            )
                        )
                    }
                }
                result
            } catch (e: Throwable) {
                emptyList()
            }
            isTtsReady = true
            if (selectedVoice != null) {
                applyVoiceByName(selectedVoice!!)
            }
            _ttsState.value = _ttsState.value.copy(
                isInitialized = true,
                availableVoices = voicesList,
                selectedVoiceName = selectedVoice ?: tts?.voice?.name
            )

            if (pendingPreviewVoice != null) {
                speakPreview(pendingPreviewVoice!!)
                pendingPreviewVoice = null
            } else if (paragraphs.isNotEmpty() && _ttsState.value.isPlaying) {
                speakCurrentParagraph()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                bookTitle = intent.getStringExtra(EXTRA_BOOK_TITLE) ?: ""
                chapterTitle = intent.getStringExtra(EXTRA_CHAPTER_TITLE) ?: ""
                paragraphs = intent.getStringArrayListExtra(EXTRA_PARAGRAPHS) ?: emptyList()
                originalBlockIndices = intent.getIntegerArrayListExtra(EXTRA_ORIGINAL_BLOCK_INDICES) ?: ArrayList()
                currentIndex = intent.getIntExtra(EXTRA_START_INDEX, 0).coerceIn(0, (paragraphs.size - 1).coerceAtLeast(0))
                customFirstText = intent.getStringExtra(EXTRA_START_TEXT)
                customFirstCharOffset = intent.getIntExtra(EXTRA_START_CHAR_OFFSET, 0)
                currentBlockCharOffset = customFirstCharOffset
                speechRate = intent.getFloatExtra(EXTRA_SPEED, speechRate)
                speechPitch = intent.getFloatExtra(EXTRA_PITCH, speechPitch)
                val initVoice = intent.getStringExtra(EXTRA_VOICE_NAME)
                if (!initVoice.isNullOrBlank()) {
                    selectedVoice = initVoice
                }

                tts?.setSpeechRate(speechRate)
                tts?.setPitch(speechPitch)
                if (selectedVoice != null) {
                    applyVoiceByName(selectedVoice!!)
                }

                _ttsState.value = _ttsState.value.copy(
                    isPlaying = true,
                    isServiceRunning = true,
                    currentParagraphIndex = currentIndex,
                    currentOriginalBlockIndex = originalBlockIndices.getOrNull(currentIndex) ?: currentIndex,
                    totalParagraphs = paragraphs.size,
                    speed = speechRate,
                    pitch = speechPitch,
                    selectedVoiceName = selectedVoice ?: tts?.voice?.name,
                    currentText = paragraphs.getOrNull(currentIndex) ?: "",
                    bookTitle = bookTitle,
                    chapterTitle = chapterTitle,
                    isInitialized = isTtsReady,
                    currentWordStart = -1,
                    currentWordEnd = -1,
                    currentSpokenWord = ""
                )

                requestAudioFocus()
                safeStartForeground(buildNotification(isPlaying = true))
                updateMediaSessionState(isPlaying = true)

                if (isTtsReady) {
                    speakCurrentParagraph()
                }
            }
            ACTION_PLAY_PAUSE -> {
                if (_ttsState.value.isPlaying) {
                    pausePlayback()
                } else {
                    resumePlayback()
                }
            }
            ACTION_PLAY -> resumePlayback()
            ACTION_PAUSE -> pausePlayback()
            ACTION_NEXT -> nextParagraph()
            ACTION_PREV -> previousParagraph()
            ACTION_STOP -> stopPlayback()
            ACTION_SET_SPEED -> {
                val newSpeed = intent.getFloatExtra(EXTRA_SPEED, 1.0f).coerceIn(0.5f, 3.0f)
                speechRate = newSpeed
                tts?.setSpeechRate(speechRate)
                _ttsState.value = _ttsState.value.copy(speed = speechRate)
                serviceScope.launch {
                    try {
                        com.aura.reader.data.preferences.PreferencesManager(applicationContext).setTtsSpeed(newSpeed)
                    } catch (_: Exception) {}
                }
                val mp = mediaPlayer
                val prepared = activePrepared
                if (mp != null && prepared != null) {
                    try {
                        val ratio = (newSpeed / prepared.speed.coerceAtLeast(0.5f)).coerceIn(0.25f, 4.0f)
                        mp.playbackParams = mp.playbackParams.setSpeed(ratio)
                        // Re-prefetch next paragraph at native new speed
                        prefetchedParagraph?.wavFile?.delete()
                        prefetchedParagraph = null
                        scheduleNextParagraphPrefetch(prepared.index + 1, synthSessionId.get())
                        updateMediaSessionState(isPlaying = _ttsState.value.isPlaying)
                    } catch (_: Throwable) {
                        if (_ttsState.value.isPlaying) {
                            speakCurrentParagraph()
                        }
                    }
                } else if (_ttsState.value.isPlaying) {
                    speakCurrentParagraph()
                }
            }
            ACTION_SET_PITCH -> {
                val newPitch = intent.getFloatExtra(EXTRA_PITCH, 1.0f)
                speechPitch = newPitch
                tts?.setPitch(speechPitch)
                _ttsState.value = _ttsState.value.copy(pitch = speechPitch)
                serviceScope.launch {
                    try {
                        com.aura.reader.data.preferences.PreferencesManager(applicationContext).setTtsPitch(newPitch)
                    } catch (_: Exception) {}
                }
                if (_ttsState.value.isPlaying) {
                    speakCurrentParagraph()
                }
            }
            ACTION_SET_VOICE -> {
                val voiceName = intent.getStringExtra(EXTRA_VOICE_NAME)
                if (!voiceName.isNullOrBlank()) {
                    if (applyVoiceByName(voiceName)) {
                        selectedVoice = voiceName
                        _ttsState.value = _ttsState.value.copy(selectedVoiceName = voiceName)
                        serviceScope.launch {
                            try {
                                com.aura.reader.data.preferences.PreferencesManager(applicationContext).setTtsSelectedVoice(voiceName)
                            } catch (_: Exception) {}
                        }
                        if (_ttsState.value.isPlaying) {
                            speakCurrentParagraph()
                        }
                    }
                }
            }
            ACTION_PREVIEW_VOICE -> {
                val voiceName = intent.getStringExtra(EXTRA_VOICE_NAME) ?: return START_NOT_STICKY
                if (isTtsReady) {
                    speakPreview(voiceName)
                } else {
                    pendingPreviewVoice = voiceName
                }
            }
            ACTION_SEEK_PARAGRAPH -> {
                val targetIdx = intent.getIntExtra(EXTRA_PARAGRAPH_INDEX, 0)
                if (paragraphs.isNotEmpty()) {
                    currentBlockCharOffset = 0
                    drainHighlightChannel()
                    currentIndex = targetIdx.coerceIn(0, paragraphs.size - 1)
                    _ttsState.value = _ttsState.value.copy(
                        currentParagraphIndex = currentIndex,
                        currentOriginalBlockIndex = originalBlockIndices.getOrNull(currentIndex) ?: currentIndex,
                        currentText = paragraphs.getOrNull(currentIndex) ?: "",
                        currentWordStart = -1,
                        currentWordEnd = -1,
                        currentSpokenWord = ""
                    )
                    if (_ttsState.value.isPlaying && isTtsReady) {
                        speakCurrentParagraph()
                    }
                }
            }
            ACTION_SET_HIGHLIGHT_DELAY -> {
                val delayMs = intent.getIntExtra(EXTRA_HIGHLIGHT_DELAY, -1)
                userHighlightDelayMs = delayMs
                _ttsState.value = _ttsState.value.copy(highlightDelayMs = delayMs)
                serviceScope.launch {
                    try {
                        com.aura.reader.data.preferences.PreferencesManager(applicationContext).setTtsHighlightDelay(delayMs)
                    } catch (_: Exception) {}
                }
            }
            ACTION_SET_WORD_HIGHLIGHT -> {
                val enabled = intent.getBooleanExtra(EXTRA_WORD_HIGHLIGHT_ENABLED, true)
                _ttsState.value = _ttsState.value.copy(
                    isWordHighlightEnabled = enabled,
                    currentWordStart = if (!enabled) -1 else _ttsState.value.currentWordStart,
                    currentWordEnd = if (!enabled) -1 else _ttsState.value.currentWordEnd,
                    currentSpokenWord = if (!enabled) "" else _ttsState.value.currentSpokenWord
                )
                serviceScope.launch {
                    try {
                        com.aura.reader.data.preferences.PreferencesManager(applicationContext).setTtsWordHighlightEnabled(enabled)
                    } catch (_: Exception) {}
                }
            }
        }

        return START_NOT_STICKY
    }

    private fun speakCurrentParagraph() {
        if (!isTtsReady || paragraphs.isEmpty()) return
        val firstText = customFirstText
        customFirstText = null
        val charOffset = customFirstCharOffset
        customFirstCharOffset = 0
        currentBlockCharOffset = charOffset

        val fullText = paragraphs.getOrNull(currentIndex)?.trim() ?: return
        val textToSpeak = (firstText ?: fullText).trim()
        if (textToSpeak.isBlank()) {
            nextParagraph()
            return
        }

        // Check if we already pre-synthesized this exact paragraph with matching speed/pitch/voice
        val cached = prefetchedParagraph
        val canUsePrefetched = cached != null &&
            cached.index == currentIndex &&
            cached.charOffset == charOffset &&
            cached.textToSpeak == textToSpeak &&
            cached.speed == speechRate &&
            cached.pitch == speechPitch &&
            cached.voice == selectedVoice &&
            cached.wavFile.exists()

        releaseMediaPlayer()
        tts?.stop()
        drainHighlightChannel()
        currentActiveUtteranceId = null

        val sessionId = synthSessionId.incrementAndGet()
        playbackJob?.cancel()
        preSynthJob?.cancel()
        if (!canUsePrefetched) {
            prefetchedParagraph?.wavFile?.delete()
            prefetchedParagraph = null
        } else {
            prefetchedParagraph = null
        }

        _ttsState.value = _ttsState.value.copy(
            isPlaying = true,
            currentParagraphIndex = currentIndex,
            currentOriginalBlockIndex = originalBlockIndices.getOrNull(currentIndex) ?: currentIndex,
            currentText = fullText,
            currentWordStart = -1,
            currentWordEnd = -1,
            currentWordProgress = 0f,
            currentSpokenWord = ""
        )

        val notification = buildNotification(isPlaying = true)
        safeStartForeground(notification)
        updateMediaSessionState(isPlaying = true)

        if (canUsePrefetched && cached != null) {
            playPreparedParagraph(cached, sessionId)
            return
        }

        val targetIdx = currentIndex
        playbackJob = serviceScope.launch(Dispatchers.IO) {
            val prepared = synthesizeParagraphToFile(
                index = targetIdx,
                fullText = fullText,
                textToSpeak = textToSpeak,
                charOffset = charOffset
            )
            serviceScope.launch(Dispatchers.Main) {
                if (sessionId != synthSessionId.get() || !_ttsState.value.isPlaying) {
                    prepared?.wavFile?.delete()
                    return@launch
                }
                if (prepared != null) {
                    playPreparedParagraph(prepared, sessionId)
                } else {
                    speakCurrentParagraphFallback(fullText, textToSpeak)
                }
            }
        }
    }

    private fun speakCurrentParagraphFallback(fullText: String, textToSpeak: String) {
        val utteranceId = "aura_utterance_${utteranceCounter.incrementAndGet()}_$currentIndex"
        currentActiveUtteranceId = utteranceId

        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
        }
        tts?.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    private fun safeStartForeground(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            android.util.Log.e("BookTtsService", "Failed to start foreground service", e)
        }
    }

    private fun drainHighlightChannel() {
        while (!highlightChannel.isEmpty) {
            highlightChannel.tryReceive()
        }
    }

    private fun pausePlayback() {
        val mp = mediaPlayer
        if (mp != null) {
            try {
                if (mp.isPlaying) {
                    mp.pause()
                }
                isPausedInPlace = true
            } catch (_: Throwable) {
                releaseMediaPlayer()
            }
        } else {
            currentActiveUtteranceId = null
            tts?.stop()
            drainHighlightChannel()
        }
        abandonAudioFocus()
        _ttsState.value = _ttsState.value.copy(isPlaying = false)

        val notification = buildNotification(isPlaying = false)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, notification)
        updateMediaSessionState(isPlaying = false)
    }

    private fun resumePlayback() {
        requestAudioFocus()
        val mp = mediaPlayer
        val prepared = activePrepared
        if (isPausedInPlace && mp != null && prepared != null && prepared.index == currentIndex &&
            prepared.pitch == speechPitch && prepared.voice == selectedVoice
        ) {
            try {
                isPausedInPlace = false
                val ratio = (speechRate / prepared.speed.coerceAtLeast(0.5f)).coerceIn(0.25f, 4.0f)
                try { mp.playbackParams = mp.playbackParams.setSpeed(ratio) } catch (_: Throwable) {}
                mp.start()
                _ttsState.value = _ttsState.value.copy(isPlaying = true)
                val notification = buildNotification(isPlaying = true)
                safeStartForeground(notification)
                updateMediaSessionState(isPlaying = true)
                return
            } catch (_: Throwable) {
                releaseMediaPlayer()
            }
        }
        _ttsState.value = _ttsState.value.copy(isPlaying = true)
        speakCurrentParagraph()
    }

    private fun nextParagraph() {
        currentBlockCharOffset = 0
        drainHighlightChannel()
        if (currentIndex < paragraphs.size - 1) {
            currentIndex++
            speakCurrentParagraph()
        } else {
            // Finished chapter
            _ttsState.value = _ttsState.value.copy(
                chapterFinishedEvent = System.currentTimeMillis()
            )
            pausePlayback()
        }
    }

    private fun previousParagraph() {
        currentBlockCharOffset = 0
        drainHighlightChannel()
        if (currentIndex > 0) {
            currentIndex--
            speakCurrentParagraph()
        } else {
            speakCurrentParagraph()
        }
    }

    private fun stopPlayback() {
        cancelAllSynthesis()
        releaseMediaPlayer()
        activePrepared?.wavFile?.delete()
        activePrepared = null
        cleanupSynthCache()
        currentActiveUtteranceId = null
        tts?.stop()
        drainHighlightChannel()
        abandonAudioFocus()
        _ttsState.value = TtsState(isPlaying = false, isServiceRunning = false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun initMediaSession() {
        mediaSession = MediaSession(this, "AuraReaderTts").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { resumePlayback() }
                override fun onPause() { pausePlayback() }
                override fun onSkipToNext() { nextParagraph() }
                override fun onSkipToPrevious() { previousParagraph() }
                override fun onStop() { stopPlayback() }
            })
            isActive = true
        }
    }

    private fun updateMediaSessionState(isPlaying: Boolean) {
        val state = if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        val actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_NEXT or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_STOP

        mediaSession?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(actions)
                .setState(state, currentIndex.toLong(), speechRate)
                .build()
        )
    }

    private fun buildNotification(isPlaying: Boolean): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val prevIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BookTtsService::class.java).apply { action = ACTION_PREV },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val playPauseIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, BookTtsService::class.java).apply { action = ACTION_PLAY_PAUSE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val nextIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, BookTtsService::class.java).apply { action = ACTION_NEXT },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            4,
            Intent(this, BookTtsService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val currentSnippet = paragraphs.getOrNull(currentIndex)?.take(120) ?: ""

        val playPauseIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseTitle = if (isPlaying) getString(R.string.tts_action_pause) else getString(R.string.tts_action_play)
        val prevTitle = getString(R.string.tts_action_prev)
        val nextTitle = getString(R.string.tts_action_next)
        val stopTitle = getString(R.string.tts_action_stop)

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle(bookTitle.ifBlank { "Aura Reader" })
            .setContentText(currentSnippet.ifBlank { chapterTitle })
            .setSubText(chapterTitle)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(contentIntent)
            .setOngoing(isPlaying)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, android.R.drawable.ic_media_previous), prevTitle, prevIntent).build())
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, playPauseIcon), playPauseTitle, playPauseIntent).build())
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, android.R.drawable.ic_media_next), nextTitle, nextIntent).build())
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel), stopTitle, stopIntent).build())
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(mediaSession?.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )

        return builder.build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Aura Reader Озвучка",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Управление воспроизведением озвучки книг"
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (audioFocusRequest == null) {
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()

                audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(audioAttributes)
                    .setAcceptsDelayedFocusGain(true)
                    .setOnAudioFocusChangeListener { focusChange ->
                        when (focusChange) {
                            AudioManager.AUDIOFOCUS_LOSS -> pausePlayback()
                            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pausePlayback()
                            AudioManager.AUDIOFOCUS_GAIN -> if (_ttsState.value.isPlaying) resumePlayback()
                        }
                    }
                    .build()
            }

            audioFocusRequest?.let { audioManager?.requestAudioFocus(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager?.requestAudioFocus(
                { focusChange ->
                    if (focusChange == AudioManager.AUDIOFOCUS_LOSS || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        pausePlayback()
                    }
                },
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager?.abandonAudioFocus(null)
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(noisyReceiver)
        } catch (e: Exception) {}

        cancelAllSynthesis()
        releaseMediaPlayer()
        activePrepared?.wavFile?.delete()
        activePrepared = null
        cleanupSynthCache()
        mediaSession?.release()
        tts?.stop()
        tts?.shutdown()
        abandonAudioFocus()
        _ttsState.value = TtsState()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
