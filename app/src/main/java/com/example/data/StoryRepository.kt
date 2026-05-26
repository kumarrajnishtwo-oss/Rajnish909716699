package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class StoryRepository(
    private val storyDao: StoryDao,
    private val recordingDao: RecordingDao,
    private val apiService: GeminiApiService = GeminiRetrofitClient.apiService
) {
    val allStories: Flow<List<Story>> = storyDao.getAllStories()
    val allRecordings: Flow<List<RecordingLog>> = recordingDao.getAllRecordings()

    private val apiKey: String
        get() = BuildConfig.GEMINI_API_KEY

    suspend fun insertStory(story: Story): Long = withContext(Dispatchers.IO) {
        storyDao.insertStory(story)
    }

    suspend fun deleteStory(id: Long) = withContext(Dispatchers.IO) {
        storyDao.deleteStoryById(id)
    }

    suspend fun clearStories() = withContext(Dispatchers.IO) {
        storyDao.clearAllStories()
    }

    suspend fun insertRecording(transcribedText: String) = withContext(Dispatchers.IO) {
        recordingDao.insertRecording(RecordingLog(transcribedText = transcribedText))
    }

    suspend fun deleteRecording(id: Long) = withContext(Dispatchers.IO) {
        recordingDao.deleteRecordingById(id)
    }

    // Topic Story Generation
    suspend fun generateStoryText(topic: String, mood: String): String = withContext(Dispatchers.IO) {
        val systemPrompt = "You are a professional cinematic storyteller. Create engaging, short, emotional, immersive stories with rich dialogue and dynamic narrative depth."
        val userPrompt = """
            Create a rich cinematic story about the topic: "$topic".
            Mood and Atmosphere: $mood.
            
            Keep the story engaging, visually descriptive, and complete around 120-200 words suitable for reading aloud.
            Include a creative title at the very beginning starting with "TITLE: <Story Title>" followed by "---" and then the story narrative.
        """.trimIndent()

        val request = GenerateContentRequest(
            contents = listOf(
                Content(parts = listOf(Part(text = userPrompt)))
            ),
            systemInstruction = Content(parts = listOf(Part(text = systemPrompt))),
            generationConfig = GenerationConfig(temperature = 0.8f)
        )

        try {
            val response = apiService.generateContent(
                model = "gemini-3.5-flash",
                apiKey = apiKey,
                request = request
            )
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: "No story content generated. Try another prompt or check your API configuration."
        } catch (e: Exception) {
            e.printStackTrace()
            "Failed to generate story: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    // TTS Speech Synthesis
    suspend fun synthesizeSpeech(text: String, voiceName: String): String? = withContext(Dispatchers.IO) {
        val request = GenerateContentRequest(
            contents = listOf(
                Content(parts = listOf(Part(text = text)))
            ),
            generationConfig = GenerationConfig(
                responseModalities = listOf("AUDIO"),
                speechConfig = SpeechConfig(
                    voiceConfig = VoiceConfig(
                        prebuiltVoiceConfig = PrebuiltVoiceConfig(voiceName = voiceName)
                    )
                )
            )
        )

        try {
            val response = apiService.generateContent(
                model = "gemini-2.5-flash-preview-tts",
                apiKey = apiKey,
                request = request
            )
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.inlineData?.data
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Speech to Text transcription via Audio bytes base64
    suspend fun transcribeAudio(audioBase64: String, mimeType: String): String = withContext(Dispatchers.IO) {
        val request = GenerateContentRequest(
            contents = listOf(
                Content(
                    parts = listOf(
                        Part(inlineData = InlineData(mimeType = mimeType, data = audioBase64)),
                        Part(text = "Please transcribe this spoken audio into text exactly. Only return the transcribed text, nothing else.")
                    )
                )
            )
        )

        try {
            val response = apiService.generateContent(
                model = "gemini-3.5-flash",
                apiKey = apiKey,
                request = request
            )
            val result = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()
                ?: "Could not transcribe audio. Check API configuration."
            
            if (result.isNotEmpty() && !result.startsWith("Could not") && !result.startsWith("Failed")) {
                insertRecording(result)
            }
            result
        } catch (e: Exception) {
            e.printStackTrace()
            "Failed to transcribe audio: ${e.localizedMessage ?: "Unknown error"}"
        }
    }
}
