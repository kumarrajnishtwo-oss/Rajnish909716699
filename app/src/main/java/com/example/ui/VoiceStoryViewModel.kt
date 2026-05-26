package com.example.ui

import android.app.Application
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.RecordingLog
import com.example.data.Story
import com.example.data.StoryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface PlaybackState {
    object IDLE : PlaybackState
    object PLAYING : PlaybackState
    object PAUSED : PlaybackState
}

class VoiceStoryViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = StoryRepository(
        storyDao = database.storyDao(),
        recordingDao = database.recordingDao()
    )

    // Stories and Logs archives
    val stories: StateFlow<List<Story>> = repository.allStories
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val recordings: StateFlow<List<RecordingLog>> = repository.allRecordings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Production-ready UI state management
    private val _isGeneratingStory = MutableStateFlow(false)
    val isGeneratingStory = _isGeneratingStory.asStateFlow()

    private val _isSynthesizingSpeech = MutableStateFlow(false)
    val isSynthesizingSpeech = _isSynthesizingSpeech.asStateFlow()

    private val _isTranscribingAudio = MutableStateFlow(false)
    val isTranscribingAudio = _isTranscribingAudio.asStateFlow()

    private val _apiError = MutableStateFlow<String?>(null)
    val apiError = _apiError.asStateFlow()

    // Interactive selections
    private val _selectedVoiceName = MutableStateFlow("Kore") // "Kore", "Aoede", "Puck", "Fenrir"
    val selectedVoiceName = _selectedVoiceName.asStateFlow()

    private val _selectedMood = MutableStateFlow("Cinematic Action")
    val selectedMood = _selectedMood.asStateFlow()

    private val _customVoiceId = MutableStateFlow("") // Custom Voice ID cloning readiness
    val customVoiceId = _customVoiceId.asStateFlow()

    // Generated target draft in current active draft session
    private val _currentStoryTitle = MutableStateFlow("")
    val currentStoryTitle = _currentStoryTitle.asStateFlow()

    private val _currentStoryText = MutableStateFlow("")
    val currentStoryText = _currentStoryText.asStateFlow()

    private val _currentStoryAudioBase64 = MutableStateFlow<String?>(null)
    val currentStoryAudioBase64 = _currentStoryAudioBase64.asStateFlow()

    // Native Recording implementation variables
    private var mediaRecorder: MediaRecorder? = null
    private var activeRecordingFile: File? = null

    private val _isRecording = MutableStateFlow(false)
    val isRecording = _isRecording.asStateFlow()

    private val _recordingDuration = MutableStateFlow(0)
    val recordingDuration = _recordingDuration.asStateFlow()

    private var recordTimerJob: Job? = null

    // Native Playback implementation variables
    private var mediaPlayer: MediaPlayer? = null
    private var activeTempAudioFile: File? = null

    private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.IDLE)
    val playbackState = _playbackState.asStateFlow()

    private val _currentlyPlayingId = MutableStateFlow<Long?>(null)
    val currentlyPlayingId = _currentlyPlayingId.asStateFlow()

    private val _transcriptionResult = MutableStateFlow("")
    val transcriptionResult = _transcriptionResult.asStateFlow()

    fun updateVoiceName(name: String) {
        _selectedVoiceName.value = name
    }

    fun updateMood(mood: String) {
        _selectedMood.value = mood
    }

    fun updateCustomVoiceId(voiceId: String) {
        _customVoiceId.value = voiceId
    }

    fun clearError() {
        _apiError.value = null
    }

    // Story generation via Gemini 3.5 Flash
    fun generateStory(topic: String) {
        if (topic.isBlank()) {
            _apiError.value = "Please enter a narrative topic first!"
            return
        }
        viewModelScope.launch {
            _isGeneratingStory.value = true
            _apiError.value = null
            _currentStoryTitle.value = "Weaving your story..."
            _currentStoryText.value = "Calling AI agents to assemble dynamic narrative components..."
            _currentStoryAudioBase64.value = null

            val rawResult = repository.generateStoryText(topic, _selectedMood.value)

            // Parse title if tag present, e.g. "TITLE: Ancient Legend"
            var parsedTitle = "Midnight Legend"
            var parsedText = rawResult

            if (rawResult.contains("TITLE:")) {
                try {
                    val index = rawResult.indexOf("TITLE:")
                    val lineBreakIndex = rawResult.indexOf("\n", index)
                    if (lineBreakIndex > -1) {
                        parsedTitle = rawResult.substring(index + 6, lineBreakIndex).trim()
                            .replace("---", "").trim()
                        parsedText = rawResult.substring(lineBreakIndex).trim()
                        if (parsedText.startsWith("---")) {
                            parsedText = parsedText.substring(3).trim()
                        }
                    }
                } catch (e: Exception) {
                    parsedTitle = "A Story of $topic"
                }
            } else {
                parsedTitle = "The Quest of $topic"
            }

            _currentStoryTitle.value = parsedTitle
            _currentStoryText.value = parsedText
            _isGeneratingStory.value = false

            // Auto-synthesize custom audio narrated with selected emotional voice
            synthesizeStoryAudio(parsedTitle, parsedText)
        }
    }

    // TTS synthesis using gemini-2.5-flash-preview-tts
    fun synthesizeStoryAudio(title: String, text: String, forceVoiceName: String? = null) {
        if (text.isBlank()) return
        val targetVoice = forceVoiceName ?: _selectedVoiceName.value

        viewModelScope.launch {
            _isSynthesizingSpeech.value = true
            _apiError.value = null

            // Speak topic and subtitle beautifully
            val textToRead = "Title: $title. \n\n. $text"
            val base64Audio = repository.synthesizeSpeech(textToRead, targetVoice)

            if (base64Audio != null) {
                _currentStoryAudioBase64.value = base64Audio
                // Auto-save the story inside database
                val newStory = Story(
                    topic = _selectedMood.value,
                    title = title,
                    content = text,
                    mood = _selectedMood.value,
                    voiceName = targetVoice,
                    audioBase64 = base64Audio
                )
                repository.insertStory(newStory)
            } else {
                _apiError.value = "Failed to synthesize speech audio. Using system mute text display instead."
            }
            _isSynthesizingSpeech.value = false
        }
    }

    // Native Media Recorder (Speech limits/checks)
    fun startRecording() {
        val context = getApplication<Application>()
        _apiError.value = null
        try {
            stopPlayback()
            val outputDir = context.cacheDir
            activeRecordingFile = File.createTempFile("voice_prompt", ".m4a", outputDir)

            mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(activeRecordingFile!!.absolutePath)
                prepare()
                start()
            }

            _isRecording.value = true
            _recordingDuration.value = 0
            startRecordingTimer()
        } catch (e: Exception) {
            e.printStackTrace()
            _apiError.value = "Microphone error: Verify recording permission in device setting"
            _isRecording.value = false
        }
    }

    fun stopRecordingAndTranscribe(onSuccess: (String) -> Unit = {}) {
        if (!_isRecording.value) return
        stopRecordingTimer()
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            _isRecording.value = false

            val file = activeRecordingFile
            if (file != null && file.exists()) {
                val bytes = file.readBytes()
                val base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP)
                
                viewModelScope.launch {
                    _isTranscribingAudio.value = true
                    val transcription = repository.transcribeAudio(base64Data, "audio/mp4")
                    _transcriptionResult.value = transcription
                    _isTranscribingAudio.value = false
                    onSuccess(transcription)
                }
            } else {
                _apiError.value = "Recording file error"
            }
        } catch (e: Exception) {
            e.printStackTrace()
            _apiError.value = "Failed to finalize microphone recording gracefully"
            _isRecording.value = false
        }
    }

    private fun startRecordingTimer() {
        recordTimerJob?.cancel()
        recordTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _recordingDuration.value += 1
            }
        }
    }

    private fun stopRecordingTimer() {
        recordTimerJob?.cancel()
        recordTimerJob = null
    }

    // MediaPlayer Playback controls
    fun playAudio(base64Audio: String, storyId: Long? = null) {
        if (base64Audio.isBlank()) return
        val context = getApplication<Application>()
        try {
            stopPlayback()
            val decodedBytes = Base64.decode(base64Audio, Base64.DEFAULT)
            activeTempAudioFile = File.createTempFile("temp_playing_story", ".wav", context.cacheDir)
            activeTempAudioFile!!.writeBytes(decodedBytes)

            mediaPlayer = MediaPlayer().apply {
                setDataSource(activeTempAudioFile!!.absolutePath)
                prepare()
                setOnCompletionListener {
                    _playbackState.value = PlaybackState.IDLE
                    _currentlyPlayingId.value = null
                    stopPlayback()
                }
                start()
            }
            _playbackState.value = PlaybackState.PLAYING
            _currentlyPlayingId.value = storyId
        } catch (e: Exception) {
            e.printStackTrace()
            _apiError.value = "Media Player: Audio format decode failed."
            _playbackState.value = PlaybackState.IDLE
            _currentlyPlayingId.value = null
        }
    }

    fun pauseAudio() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
                _playbackState.value = PlaybackState.PAUSED
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun resumeAudio() {
        try {
            if (mediaPlayer != null && _playbackState.value == PlaybackState.PAUSED) {
                mediaPlayer?.start()
                _playbackState.value = PlaybackState.PLAYING
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun stopPlayback() {
        try {
            mediaPlayer?.apply {
                if (isPlaying) stop()
                release()
            }
            mediaPlayer = null
            _playbackState.value = PlaybackState.IDLE
            _currentlyPlayingId.value = null
            
            activeTempAudioFile?.apply {
                if (exists()) delete()
            }
            activeTempAudioFile = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // Room item deletion operations
    fun deleteStory(storyId: Long) {
        viewModelScope.launch {
            if (_currentlyPlayingId.value == storyId) {
                stopPlayback()
            }
            repository.deleteStory(storyId)
        }
    }

    fun deleteRecording(recordingId: Long) {
        viewModelScope.launch {
            repository.deleteRecording(recordingId)
        }
    }

    fun clearAllStories() {
        viewModelScope.launch {
            stopPlayback()
            repository.clearStories()
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopPlayback()
        mediaRecorder?.release()
        recordTimerJob?.cancel()
    }
}
