package com.example.ui.videomaker

import android.net.Uri
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.media.VideoExportEngine
import com.example.ui.components.VideoPlayerBox
import com.example.ui.theme.SunsetOrange
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoMakerScreen(
    viewModel: VideoMakerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val progressPct by viewModel.progressPercent.collectAsStateWithLifecycle()

    var prompt by remember { mutableStateOf("Mera ek motivational video banao") }
    var selectedPhotos by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var aspectRatio by remember { mutableStateOf("9:16") }
    var languageMode by remember { mutableStateOf("HINGLISH") }
    var musicMood by remember { mutableStateOf("Epic Motivation") }
    var autoVoiceover by remember { mutableStateOf(true) }

    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale("hi", "IN")
            }
        }
        engine
    }
    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedPhotos = uris
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("AI Video Maker") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Video Topic / Script Idea") },
                placeholder = { Text("e.g., Mera ek motivational video banao") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_maker_prompt"),
                shape = MaterialTheme.shapes.medium
            )

            // Photo to Video Picker
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        multiPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (selectedPhotos.isEmpty()) "Add Photos (Optional)"
                        else "${selectedPhotos.size} Photos Selected"
                    )
                }
                if (selectedPhotos.isNotEmpty()) {
                    OutlinedButton(onClick = { selectedPhotos = emptyList() }) {
                        Text("Clear")
                    }
                }
            }

            // Aspect ratio + Language
            Text("Format & Language", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("9:16" to "Reels 9:16", "16:9" to "YouTube 16:9").forEach { (ratio, label) ->
                    FilterChip(
                        selected = aspectRatio == ratio,
                        onClick = { aspectRatio = ratio },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SunsetOrange)
                    )
                }
                listOf("HINGLISH", "HINDI", "ENGLISH").forEach { lang ->
                    FilterChip(
                        selected = languageMode == lang,
                        onClick = { languageMode = lang },
                        label = { Text(lang) }
                    )
                }
            }

            // Music mood
            Text("Music Vibe & Auto Voiceover", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Epic Motivation", "Lo-Fi Chill", "Trap Beat", "Acoustic Warm").forEach { mood ->
                    FilterChip(
                        selected = musicMood == mood,
                        onClick = { musicMood = mood },
                        label = { Text(mood) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("AI Voiceover Narration", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = autoVoiceover, onCheckedChange = { autoVoiceover = it })
            }

            Button(
                onClick = {
                    viewModel.generateAiVideo(
                        context = context,
                        prompt = prompt,
                        selectedPhotoUris = selectedPhotos,
                        aspectRatio = aspectRatio,
                        languageMode = languageMode,
                        musicMood = musicMood,
                        autoVoiceover = autoVoiceover
                    )
                },
                enabled = uiState !is UiState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = SunsetOrange),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("video_maker_generate_btn")
            ) {
                Icon(Icons.Filled.MovieCreation, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Generate AI Video")
            }

            when (val state = uiState) {
                is UiState.Loading -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(statusMsg, style = MaterialTheme.typography.titleMedium)
                            LinearProgressIndicator(
                                progress = { progressPct / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = SunsetOrange
                            )
                            Text("$progressPct%", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                is UiState.Error -> {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_maker_error_banner")
                    ) {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    val out = state.data
                    Text(out.plan.title, style = MaterialTheme.typography.titleLarge, color = SunsetOrange)
                    VideoPlayerBox(
                        videoUri = Uri.fromFile(out.exportedVideoFile),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(if (aspectRatio == "16:9") 16f / 9f else 9f / 16f)
                            .clip(MaterialTheme.shapes.large)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val res = VideoExportEngine.saveVideoToGallery(context, out.exportedVideoFile, out.plan.title)
                                    Toast.makeText(
                                        context,
                                        if (res.isSuccess) "Saved to Movies/HimanshuAI!" else "Save failed: ${res.exceptionOrNull()?.message}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Save Gallery")
                        }
                        OutlinedButton(
                            onClick = {
                                VideoExportEngine.shareFile(context, out.exportedVideoFile, "video/mp4", "Share AI Video")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }

                    if (autoVoiceover) {
                        OutlinedButton(
                            onClick = {
                                val fullScript = out.plan.scenes.joinToString(". ") { it.voiceoverScript }
                                tts.speak(fullScript, TextToSpeech.QUEUE_FLUSH, null, "video_vo")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.RecordVoiceOver, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Play AI Voiceover Track")
                        }
                    }

                    out.plan.scenes.forEachIndexed { idx, scene ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Scene ${idx + 1} (${scene.durationSec}s)", style = MaterialTheme.typography.labelMedium, color = SunsetOrange)
                                Text(scene.overlayText, style = MaterialTheme.typography.titleMedium)
                                Text(scene.voiceoverScript, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}
