package com.example.ui.videoeditor

import android.net.Uri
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoFile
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
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.media.VideoFilterPreset
import com.example.ui.components.VideoPlayerBox
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.SunsetOrange
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoEditorScreen(
    viewModel: VideoEditorViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val aiSuggestionState by viewModel.aiSuggestionState.collectAsStateWithLifecycle()
    val exportProgress by viewModel.exportProgress.collectAsStateWithLifecycle()

    var selectedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var totalDurationMs by remember { mutableLongStateOf(15_000L) }
    var trimRange by remember { mutableStateOf(0f..1f) }
    var selectedFilter by remember { mutableStateOf(VideoFilterPreset.ORIGINAL) }
    var speedMultiplier by remember { mutableFloatStateOf(1.0f) }
    var aspectRatio by remember { mutableStateOf("9:16") }
    var enhanceQuality by remember { mutableStateOf(true) }
    var muteAudio by remember { mutableStateOf(false) }
    var subtitleText by remember { mutableStateOf("") }
    var aiPrompt by remember { mutableStateOf("Cinematic warm Reels edit with slow motion") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedVideoUri = uri
            totalDurationMs = VideoExportEngine.getVideoDurationMs(context, uri).coerceAtLeast(1000L)
            trimRange = 0f..1f
        }
    }

    LaunchedEffect(aiSuggestionState) {
        val rec = (aiSuggestionState as? UiState.Success)?.data ?: return@LaunchedEffect
        selectedFilter = VideoFilterPreset.entries.firstOrNull { it.name == rec.filterName }
            ?: VideoFilterPreset.WARM_SUNSET
        speedMultiplier = rec.speedMultiplier
        aspectRatio = if (rec.aspectRatio == "16:9") "16:9" else "9:16"
        enhanceQuality = rec.enhanceQuality
        if (rec.subtitleText.isNotBlank()) subtitleText = rec.subtitleText
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("AI Video Editor") },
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
            Button(
                onClick = {
                    videoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("video_editor_pick_btn")
            ) {
                Icon(Icons.Filled.VideoFile, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (selectedVideoUri == null) "Upload Video from Gallery" else "Change Source Video")
            }

            selectedVideoUri?.let { uri ->
                VideoPlayerBox(
                    videoUri = uri,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(MaterialTheme.shapes.large)
                )

                val startMs = (trimRange.start * totalDurationMs).toLong()
                val endMs = (trimRange.endInclusive * totalDurationMs).toLong()
                Text(
                    "Cut / Trim: ${startMs / 1000}s to ${endMs / 1000}s (Total ${totalDurationMs / 1000}s)",
                    style = MaterialTheme.typography.titleMedium
                )
                RangeSlider(
                    value = trimRange,
                    onValueChange = { trimRange = it },
                    valueRange = 0f..1f
                )
            }

            // AI Auto Edit Assistant
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("AI Auto-Edit Assistant", style = MaterialTheme.typography.titleMedium, color = SunsetOrange)
                    OutlinedTextField(
                        value = aiPrompt,
                        onValueChange = { aiPrompt = it },
                        label = { Text("Describe the vibe you want") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.askAiAutoEdit(aiPrompt) },
                        enabled = aiSuggestionState !is UiState.Loading,
                        colors = ButtonDefaults.buttonColors(containerColor = SunsetOrange),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (aiSuggestionState is UiState.Loading) "Analyzing..." else "Auto-Apply AI Edits")
                    }
                    when (val aiState = aiSuggestionState) {
                        is UiState.Success -> {
                            Text(
                                aiState.data.summaryNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is UiState.Error -> {
                            Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("video_editor_ai_error_banner")
                            )
                        }
                        else -> Unit
                    }
                }
            }

            // Filters
            Text("Color Filter", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoFilterPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = selectedFilter == preset,
                        onClick = { selectedFilter = preset },
                        label = { Text(preset.label) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SunsetOrange)
                    )
                }
            }

            // Slow Motion / Speed
            Text("Slow Motion / Speed", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0.5f to "0.5x Slow-Mo", 0.75f to "0.75x Smooth", 1.0f to "1.0x Normal", 1.5f to "1.5x Fast").forEach { (spd, label) ->
                    FilterChip(
                        selected = speedMultiplier == spd,
                        onClick = { speedMultiplier = spd },
                        label = { Text(label) }
                    )
                }
            }

            // Export Size: Reels 9:16 vs YouTube 16:9
            Text("Export Aspect Ratio", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("9:16" to "Reels 9:16", "16:9" to "YouTube 16:9").forEach { (ratio, label) ->
                    FilterChip(
                        selected = aspectRatio == ratio,
                        onClick = { aspectRatio = ratio },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ElectricPurple)
                    )
                }
            }

            OutlinedTextField(
                value = subtitleText,
                onValueChange = { subtitleText = it },
                label = { Text("Subtitle Overlay Text (Optional)") },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Quality Badhao (1080p HD + Contrast)", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = enhanceQuality, onCheckedChange = { enhanceQuality = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Mute Original Audio (Add Music Later)", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = muteAudio, onCheckedChange = { muteAudio = it })
            }

            Button(
                onClick = {
                    val uri = selectedVideoUri
                    if (uri == null) {
                        Toast.makeText(context, "Please select a video first.", Toast.LENGTH_SHORT).show()
                    } else {
                        val startMs = (trimRange.start * totalDurationMs).toLong()
                        val endMs = (trimRange.endInclusive * totalDurationMs).toLong().coerceAtLeast(startMs + 500L)
                        viewModel.exportVideo(
                            context = context,
                            sourceUri = uri,
                            startMs = startMs,
                            endMs = endMs,
                            filter = selectedFilter,
                            speedMultiplier = speedMultiplier,
                            aspectRatio = aspectRatio,
                            enhanceQuality = enhanceQuality,
                            removeAudio = muteAudio,
                            subtitleText = subtitleText
                        )
                    }
                },
                enabled = exportState !is UiState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = SunsetOrange),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("video_editor_export_btn")
            ) {
                Icon(Icons.Filled.MovieFilter, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Export $aspectRatio MP4")
            }

            when (val state = exportState) {
                is UiState.Loading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Rendering edited MP4... $exportProgress%")
                        LinearProgressIndicator(
                            progress = { exportProgress / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = SunsetOrange
                        )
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
                            .testTag("video_editor_error_banner")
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
                    val file = state.data
                    Text("Export Ready!", style = MaterialTheme.typography.titleLarge, color = SunsetOrange)
                    VideoPlayerBox(
                        videoUri = Uri.fromFile(file),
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
                                    val res = VideoExportEngine.saveVideoToGallery(context, file, "edited_video")
                                    Toast.makeText(
                                        context,
                                        if (res.isSuccess) "Saved to Movies/HimanshuAI!" else "Save failed",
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
                                VideoExportEngine.shareFile(context, file, "video/mp4", "Share Edited Video")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}
