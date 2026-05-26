package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.RecordingLog
import com.example.data.Story

// Cosmic Theme Palette Variables
val CosmicPurpleDark = Color(0xFF0F0B1E)   // Background deep plum
val CosmicCardBg = Color(0xFF1B142F)       // Solid container plum
val CosmicAccentCyan = Color(0xFF00F0FF)   // Tech accent electric cyan
val CosmicAccentMagenta = Color(0xFFFF2A85)// Story vibe dynamic magenta
val CosmicAccentYellow = Color(0xFFFFB800) // Golden amber glow
val CosmicMutedText = Color(0xFFA59EC9)

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceStoryApp(viewModel: VoiceStoryViewModel) {
    val context = LocalContext.current

    // UI State Observers
    val stories by viewModel.stories.collectAsState()
    val recordings by viewModel.recordings.collectAsState()

    val isGeneratingStory by viewModel.isGeneratingStory.collectAsState()
    val isSynthesizingSpeech by viewModel.isSynthesizingSpeech.collectAsState()
    val isTranscribingAudio by viewModel.isTranscribingAudio.collectAsState()
    val apiError by viewModel.apiError.collectAsState()

    val selectedVoice by viewModel.selectedVoiceName.collectAsState()
    val selectedMood by viewModel.selectedMood.collectAsState()
    val customVoiceId by viewModel.customVoiceId.collectAsState()

    val storyTitle by viewModel.currentStoryTitle.collectAsState()
    val storyText by viewModel.currentStoryText.collectAsState()
    val storyAudioBase64 by viewModel.currentStoryAudioBase64.collectAsState()

    val isRecording by viewModel.isRecording.collectAsState()
    val recordingDuration by viewModel.recordingDuration.collectAsState()

    val playbackState by viewModel.playbackState.collectAsState()
    val currentlyPlayingId by viewModel.currentlyPlayingId.collectAsState()

    // Temporary view state inputs
    var topicInput by remember { mutableStateOf("") }
    var voiceCloningExpanded by remember { mutableStateOf(false) }

    // Quick Select Topic Suggestions
    val suggestions = listOf(
        Pair("🌌 Cyber Tokyo", "A cybernetic neon cyber cat finding secret relics in old Tokyo archives."),
        Pair("⚔️ Ancient Gladiator", "An ancient warrior battling in a grand dark colosseum for true glory."),
        Pair("🧸 Pixie Forest", "A cute woodland creature discovering a glowing golden door in safe deep woods."),
        Pair("🕰️ Time Traveler", "A nervous historian accidentally slipping into an ancient library in 1890."),
        Pair("🎭 Cosmic Spy", "A covert stellar spy stealing a glowing space-battery from an cosmic vault.")
    )

    // Voice Prebuilt Cast descriptions
    val voiceCast = listOf(
        Pair("Kore", "Youthful Golden Star (Cheerful & Lively)"),
        Pair("Aoede", "Cinematic Deep Muse (Mysterious & Emotional)"),
        Pair("Puck", "Cozy Fireside Narrator (Warm & Narrative)"),
        Pair("Fenrir", "Savage Beastly Whispers (Low Pitch & Gruff)")
    )

    // Audio record runtime permission launcher
    val requestPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            viewModel.startRecording()
        } else {
            Toast.makeText(context, "Microphone access is required for Speech-to-Text dynamic prompt typing", Toast.LENGTH_SHORT).show()
        }
    }

    // Handle incoming general API errors
    LaunchedEffect(apiError) {
        apiError?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearError()
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Voice Story AI",
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        fontSize = 22.sp,
                        letterSpacing = 1.sp
                    )
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = CosmicPurpleDark
                ),
                actions = {
                    if (stories.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.clearAllStories() },
                            modifier = Modifier.testTag("clear_library_button")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Clear library", tint = CosmicAccentMagenta)
                        }
                    }
                }
            )
        },
        containerColor = CosmicPurpleDark
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Section 1: Brand Banner Header
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(CosmicCardBg, Color(0xFF281E46))
                            )
                        )
                        .border(1.dp, Brush.linearGradient(colors = listOf(CosmicAccentMagenta, CosmicAccentCyan)), RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "AI Audio Status",
                                tint = CosmicAccentCyan,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "COSMIC SOUND ENGINE",
                                fontWeight = FontWeight.SemiBold,
                                color = CosmicAccentCyan,
                                letterSpacing = 1.sp,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Weave immersive, hyper-emotional voice stories on any topic instantly.",
                            color = Color.White,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            // Section 2: Generation controls
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CosmicCardBg),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "1. DEFINE YOUR STORY TOPIC",
                            fontWeight = FontWeight.Bold,
                            color = CosmicAccentCyan,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = topicInput,
                                onValueChange = { topicInput = it },
                                placeholder = { Text("What saga should unfold today?", color = CosmicMutedText) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("topic_input_field"),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CosmicAccentMagenta,
                                    unfocusedBorderColor = Color(0xFF3B2E5C),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                trailingIcon = {
                                    if (topicInput.isNotEmpty()) {
                                        IconButton(onClick = { topicInput = "" }) {
                                            Icon(Icons.Default.Delete, "Clear topic", tint = CosmicMutedText)
                                        }
                                    }
                                }
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            // Interactive Mic Button for Voice Typing / STT dictation
                            val recordingPulse by rememberInfiniteTransition().animateFloat(
                                initialValue = 1f,
                                targetValue = 1.25f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(800, easing = LinearEasing),
                                    repeatMode = RepeatMode.Reverse
                                )
                            )

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isRecording) CosmicAccentMagenta else Color(0xFF281F43)
                                    )
                                    .clickable {
                                        if (isRecording) {
                                            viewModel.stopRecordingAndTranscribe { transcription ->
                                                topicInput = transcription
                                            }
                                        } else {
                                            // Request hardware mic recording permissions
                                            val permission = Manifest.permission.RECORD_AUDIO
                                            if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                                                viewModel.startRecording()
                                            } else {
                                                requestPermissionLauncher.launch(permission)
                                            }
                                        }
                                    }
                                    .testTag("mic_recording_fab")
                            ) {
                                if (isRecording) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .drawBehind {
                                                drawCircle(
                                                    color = CosmicAccentMagenta.copy(alpha = 0.3f),
                                                    radius = size.minDimension * recordingPulse / 2
                                                )
                                            }
                                    )
                                }
                                Icon(
                                    imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = "Voice Input",
                                    tint = if (isRecording) Color.White else CosmicAccentCyan,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        // Recording timer display
                        AnimatedVisibility(visible = isRecording) {
                            Row(
                                modifier = Modifier.padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color.Red)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Capturing prompt speech: ${recordingDuration}s (tap stop to transcribe...)",
                                    fontSize = 12.sp,
                                    color = Color.Red,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        AnimatedVisibility(visible = isTranscribingAudio) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                color = CosmicAccentCyan,
                                trackColor = Color(0xFF281F43)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Curated Quick-Suggest Tags Flow
                        Text(
                            text = "Or tap a dynamic curated tag:",
                            color = CosmicMutedText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(end = 16.dp)
                        ) {
                            items(suggestions) { (tag, promptText) ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(
                                            if (topicInput == promptText) CosmicAccentMagenta.copy(alpha = 0.2f)
                                            else Color(0xFF251A40)
                                        )
                                        .border(
                                            1.dp,
                                            if (topicInput == promptText) CosmicAccentMagenta else Color(0xFF3C2C64),
                                            RoundedCornerShape(20.dp)
                                        )
                                        .clickable {
                                            topicInput = promptText
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = tag,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Section 2B: Choose Mood
                        Text(
                            text = "2. STORY ATMOSPHERE / MOOD",
                            fontWeight = FontWeight.Bold,
                            color = CosmicAccentCyan,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        val moods = listOf("Cinematic Action", "Deep Dramatic Narrator", "Spooky Mystery", "Cozy Bedtime Care")
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(moods) { moodOption ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (selectedMood == moodOption) CosmicAccentCyan.copy(alpha = 0.2f)
                                            else Color(0xFF21173C)
                                        )
                                        .border(
                                            1.dp,
                                            if (selectedMood == moodOption) CosmicAccentCyan else Color(0xFF382662),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable { viewModel.updateMood(moodOption) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = moodOption,
                                        color = if (selectedMood == moodOption) Color.White else CosmicMutedText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Section 2C: Cast Emotional Voices
                        Text(
                            text = "3. SELECT VOICE ACTOR CAST",
                            fontWeight = FontWeight.Bold,
                            color = CosmicAccentCyan,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            voiceCast.forEach { (voiceName, description) ->
                                val isChosen = selectedVoice == voiceName
                                val animatedBorderColor by animateColorAsState(
                                    targetValue = if (isChosen) CosmicAccentMagenta else Color(0xFF33255C),
                                    animationSpec = tween(250)
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isChosen) Color(0xFF281E48) else Color(0xFF1E1636))
                                        .border(
                                            width = 1.5.dp,
                                            color = animatedBorderColor,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { viewModel.updateVoiceName(voiceName) }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.radialGradient(
                                                    colors = listOf(CosmicAccentMagenta, Color.Blue)
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = voiceName.substring(0, 1),
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 16.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = voiceName,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = description,
                                            color = CosmicMutedText,
                                            fontSize = 12.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    // Pre-listen to emotional actor voice
                                    Button(
                                        onClick = {
                                            viewModel.synthesizeStoryAudio(
                                                title = "Sound Check",
                                                text = "Hello story explorer! I am $voiceName. I am ready to bring your spectacular legends to life.",
                                                forceVoiceName = voiceName
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38296A)),
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.PlayArrow,
                                            contentDescription = "Test voice",
                                            modifier = Modifier.size(14.dp),
                                            tint = CosmicAccentCyan
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Test", fontSize = 11.sp, color = CustomColorTheme.primaryLight)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Curated Voice Cloning Slot (Ready-State)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { voiceCloningExpanded = !voiceCloningExpanded }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "👑 ADVANCED VOICE CLONING STRUCTURE",
                                fontWeight = FontWeight.SemiBold,
                                color = CosmicAccentYellow,
                                fontSize = 11.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (voiceCloningExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = "Toggle advanced panel",
                                tint = CosmicAccentYellow
                            )
                        }

                        if (voiceCloningExpanded) {
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                Text(
                                    text = "To clone custom human voices, input your specialized Voice ID below. (Structure aligns directly to ElevenLabs / ElevenTTS standards).",
                                    color = CosmicMutedText,
                                    fontSize = 12.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = customVoiceId,
                                    onValueChange = { viewModel.updateCustomVoiceId(it) },
                                    placeholder = { Text("e.g. AZgshE12U75KopWJqOsp", color = CosmicMutedText.copy(alpha = 0.5f)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = CosmicAccentYellow,
                                        unfocusedBorderColor = Color(0xFF4C3D2B),
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Primary Generate Button
                        Button(
                            onClick = { viewModel.generateStory(topicInput) },
                            enabled = !isGeneratingStory && !isSynthesizingSpeech,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("orchestrate_story_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CosmicAccentMagenta,
                                disabledContainerColor = Color(0xFF4E293F)
                            )
                        ) {
                            if (isGeneratingStory) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("AIs Assembly Line Playing...", color = Color.White, fontWeight = FontWeight.Bold)
                            } else if (isSynthesizingSpeech) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = CosmicAccentCyan)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Synthesizing Emotion Voice...", color = Color.White, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("ORCHESTRATE AI STORYTELLING", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Section 3: Active Canvas Story Reader Board
            if (storyTitle.isNotEmpty()) {
                item {
                    Column {
                        Text(
                            text = "NARRATIVE CAROUSEL",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = CosmicAccentCyan,
                            letterSpacing = 1.5.sp,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("story_draft_board"),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF231B39)),
                            border = BorderStroke(1.dp, Color(0xFF38295D))
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                // Title Banner
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Book,
                                        contentDescription = null,
                                        tint = CosmicAccentYellow,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = storyTitle,
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 18.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Divider(
                                    color = Color(0xFF3E3166),
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )

                                Text(
                                    text = storyText,
                                    fontSize = 14.sp,
                                    color = Color.White.copy(alpha = 0.9f),
                                    lineHeight = 22.sp,
                                    fontFamily = FontFamily.Serif
                                )

                                Spacer(modifier = Modifier.height(18.dp))

                                // Dynamic Deck Media Player for synthesize loop
                                storyAudioBase64?.let { base64 ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF130F21))
                                            .padding(12.dp)
                                    ) {
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                val isPlaying = playbackState == PlaybackState.PLAYING && currentlyPlayingId == null
                                                IconButton(
                                                    onClick = {
                                                        if (isPlaying) {
                                                            viewModel.pauseAudio()
                                                        } else if (playbackState == PlaybackState.PAUSED && currentlyPlayingId == null) {
                                                            viewModel.resumeAudio()
                                                        } else {
                                                            viewModel.playAudio(base64, null)
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .size(46.dp)
                                                        .clip(CircleShape)
                                                        .background(CosmicAccentCyan)
                                                        .testTag("control_play_stream_button")
                                                ) {
                                                    Icon(
                                                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                        contentDescription = "Playback Control",
                                                        tint = CosmicPurpleDark,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }

                                                Spacer(modifier = Modifier.width(12.dp))

                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Cast Actor Narrating: $selectedVoice",
                                                        fontWeight = FontWeight.Bold,
                                                        color = CosmicAccentCyan,
                                                        fontSize = 12.sp
                                                    )
                                                    Text(
                                                        text = if (isPlaying) "Active Voice Playing..." else "Audio Synthesized & Ready",
                                                        color = CosmicMutedText,
                                                        fontSize = 11.sp
                                                    )
                                                }

                                                if (playbackState != PlaybackState.IDLE && currentlyPlayingId == null) {
                                                    IconButton(onClick = { viewModel.stopPlayback() }) {
                                                        Icon(Icons.Default.Stop, "Stop playback", tint = Color.White)
                                                    }
                                                }
                                            }

                                            // Visual feedback - wave visualizer widget when playing
                                            if (playbackState == PlaybackState.PLAYING && currentlyPlayingId == null) {
                                                Spacer(modifier = Modifier.height(8.dp))
                                                WaveformVisualizer()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 4: My Saved Audio Stories (SQLite Library Archives)
            item {
                Text(
                    text = "SAVED AUDIO STORIES LIBRARY (${stories.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CosmicAccentCyan,
                    letterSpacing = 1.5.sp
                )
            }

            if (stories.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1E1736))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = "Empty Library",
                                tint = CosmicMutedText,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Your personal sound library is empty.",
                                color = CosmicMutedText,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Enter a prompt theme above and tap Orchestrate to populate saved files.",
                                color = CosmicMutedText.copy(alpha = 0.6f),
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            } else {
                items(stories) { story ->
                    val isRunningThis = currentlyPlayingId == story.id
                    val colorBorder = if (isRunningThis) CosmicAccentCyan else Color(0xFF281E48)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1B142F))
                            .border(1.dp, colorBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                story.audioBase64?.let { base64 ->
                                    if (isRunningThis && playbackState == PlaybackState.PLAYING) {
                                        viewModel.pauseAudio()
                                    } else if (isRunningThis && playbackState == PlaybackState.PAUSED) {
                                        viewModel.resumeAudio()
                                    } else {
                                        viewModel.playAudio(base64, story.id)
                                    }
                                }
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                story.audioBase64?.let { base64 ->
                                    if (isRunningThis && playbackState == PlaybackState.PLAYING) {
                                        viewModel.pauseAudio()
                                    } else if (isRunningThis && playbackState == PlaybackState.PAUSED) {
                                        viewModel.resumeAudio()
                                    } else {
                                        viewModel.playAudio(base64, story.id)
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isRunningThis) CosmicAccentMagenta else Color(0xFF291E47))
                        ) {
                            Icon(
                                imageVector = if (isRunningThis && playbackState == PlaybackState.PLAYING) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play story",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = story.title,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = story.voiceName,
                                    color = CosmicAccentCyan,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "•",
                                    color = CosmicMutedText,
                                    fontSize = 11.sp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = story.mood,
                                    color = CosmicMutedText,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(
                            onClick = { viewModel.deleteStory(story.id) },
                            modifier = Modifier.testTag("delete_story_button_${story.id}")
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete item",
                                tint = CosmicMutedText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Section 5: Voice Sandbox Transcription logs (STT Logs)
            item {
                Text(
                    text = "MIC DICTATION ARCHIVE / SANDBOX LOGS (${recordings.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CosmicAccentCyan,
                    letterSpacing = 1.5.sp,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }

            if (recordings.isEmpty()) {
                item {
                    Text(
                        text = "No audio dictations transcribed yet. Tap and hold the mic icon to voice-command stories.",
                        fontSize = 11.sp,
                        color = CosmicMutedText.copy(alpha = 0.5f),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                }
            } else {
                items(recordings) { recorderLog ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF17112E)),
                        border = BorderStroke(1.dp, Color(0xFF2C1F55))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Mic,
                                contentDescription = "STT Log",
                                tint = CosmicAccentCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = recorderLog.transcribedText,
                                color = Color.White,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(onClick = { viewModel.deleteRecording(recorderLog.id) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete log",
                                    tint = CosmicMutedText,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// Aesthetic animated audio visualizer waves
@Composable
fun WaveformVisualizer() {
    val duration = 800
    val infiniteTransition = rememberInfiniteTransition()

    val height1 by infiniteTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(duration, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    val height2 by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(duration + 200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    val height3 by infiniteTransition.animateFloat(
        initialValue = 0.1f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(duration - 150, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    val height4 by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(duration + 400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    val height5 by infiniteTransition.animateFloat(
        initialValue = 0.05f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(duration - 50, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val bars = listOf(height1, height2, height3, height4, height5, height3, height1, height4, height2, height5)
        bars.forEach { heightScale ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight(heightScale)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(CosmicAccentCyan, CosmicAccentMagenta)
                        )
                    )
                    .padding(horizontal = 2.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
        }
    }
}

// Visual layout helper for colors if Theme parameters can be configured custom
object CustomColorTheme {
    val primaryLight = Color(0xFFD3C8FC)
}
