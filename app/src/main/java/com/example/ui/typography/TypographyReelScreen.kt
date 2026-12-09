package com.example.ui.typography

import android.net.Uri
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.media.VideoExportEngine
import com.example.ui.components.VideoPlayerBox
import com.example.ui.theme.FontCatalog
import com.example.ui.theme.SunsetOrange
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private data class ReelPalettePreset(
    val name: String,
    val bg: Color,
    val accent: Color,
    val text: Color
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TypographyReelScreen(
    viewModel: TypographyReelViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val suggestionState by viewModel.suggestionState.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val exportProgress by viewModel.exportProgress.collectAsStateWithLifecycle()

    val palettes = remember {
        listOf(
            ReelPalettePreset("Purple Flame", Color(0xFF150A28), Color(0xFFFF6B2C), Color.White),
            ReelPalettePreset("Gold Noir", Color(0xFF0E0E12), Color(0xFFFACC15), Color(0xFFFFFBEB)),
            ReelPalettePreset("Neon Cyber", Color(0xFF0D0826), Color(0xFFA855F7), Color(0xFF38BDF8)),
            ReelPalettePreset("Crimson Sunset", Color(0xFF28091B), Color(0xFFFB7185), Color.White),
            ReelPalettePreset("Emerald Vibe", Color(0xFF062319), Color(0xFF22C55E), Color(0xFFECFDF5))
        )
    }

    var quoteText by remember { mutableStateOf("Maa Meri Duniya, Papa Mere Aasmaan") }
    var selectedFont by remember { mutableStateOf(FontCatalog.allReelFonts.first()) }
    var selectedAnim by remember { mutableStateOf("JUMP") }
    var selectedPalette by remember { mutableStateOf(palettes.first()) }
    var bpm by remember { mutableIntStateOf(115) }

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

    LaunchedEffect(suggestionState) {
        val style = (suggestionState as? UiState.Success)?.data ?: return@LaunchedEffect
        selectedFont = FontCatalog.allReelFonts.firstOrNull { it.id == style.fontId }
            ?: selectedFont
        selectedAnim = style.animationStyle
        bpm = style.musicTempoBpm
        val parsedBg = runCatching { Color(android.graphics.Color.parseColor(style.bgHex)) }.getOrNull()
        val parsedAccent = runCatching { Color(android.graphics.Color.parseColor(style.accentHex)) }.getOrNull()
        val parsedText = runCatching { Color(android.graphics.Color.parseColor(style.textHex)) }.getOrNull()
        if (parsedBg != null && parsedAccent != null && parsedText != null) {
            selectedPalette = ReelPalettePreset("AI Custom", parsedBg, parsedAccent, parsedText)
        }
    }

    // Real-time beat clock for kinetic typography preview
    val infiniteTransition = rememberInfiniteTransition(label = "typo_beat")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (60_000 / bpm.coerceAtLeast(60)), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beat_phase"
    )
    val pulse = abs(sin(phase * PI)).toFloat()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Typography Reel Maker", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${FontCatalog.allReelFonts.size} Fonts • Kinetic Text + Music Sync",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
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
            // Live Animated 9:16 Kinetic Reel Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                selectedPalette.bg,
                                selectedPalette.bg.copy(alpha = 0.85f),
                                selectedPalette.accent.copy(alpha = 0.25f)
                            )
                        )
                    )
                    .border(1.5.dp, selectedPalette.accent.copy(alpha = 0.6f), MaterialTheme.shapes.large)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                val jumpOffsetPx = if (selectedAnim == "JUMP") (-pulse * 36f).roundToInt() else 0
                val scaleVal = when (selectedAnim) {
                    "WORD_POP", "JUMP" -> 0.96f + pulse * 0.10f
                    "NEON_PULSE" -> 1.0f + pulse * 0.05f
                    else -> 1.0f
                }
                val displayedText = when (selectedAnim) {
                    "TYPEWRITER" -> {
                        val len = (quoteText.length * (0.25f + phase * 0.75f)).toInt().coerceIn(1, quoteText.length.coerceAtLeast(1))
                        quoteText.take(len)
                    }
                    else -> quoteText
                }

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${selectedFont.displayName} • $selectedAnim",
                        style = MaterialTheme.typography.labelMedium,
                        color = selectedPalette.accent
                    )

                    Text(
                        text = displayedText.ifBlank { "Type your quote..." },
                        style = TextStyle(
                            fontFamily = selectedFont.composeFamily,
                            fontSize = 30.sp,
                            lineHeight = 38.sp,
                            color = selectedPalette.text,
                            textAlign = TextAlign.Center,
                            shadow = if (selectedAnim == "NEON_PULSE") {
                                Shadow(color = selectedPalette.accent, blurRadius = 24f * pulse + 8f)
                            } else null
                        ),
                        modifier = Modifier
                            .offset { IntOffset(0, jumpOffsetPx) }
                            .scale(scaleVal)
                    )

                    // Music Beat Visualizer Bars
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.height(34.dp)
                    ) {
                        for (i in 0 until 16) {
                            val h = 8.dp + (abs(sin((phase * 2 * PI) + i * 0.5)).toFloat() * 24f).dp
                            Box(
                                modifier = Modifier
                                    .width(6.dp)
                                    .height(h)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(selectedPalette.accent)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = quoteText,
                onValueChange = { quoteText = it },
                label = { Text("Reel Text / Shayari / Quote") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("typo_quote_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { viewModel.generateAiStyle(quoteText) },
                    enabled = suggestionState !is UiState.Loading,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (suggestionState is UiState.Loading) "Styling..." else "AI Style Magic")
                }
                OutlinedButton(
                    onClick = {
                        tts.speak(quoteText, TextToSpeech.QUEUE_FLUSH, null, "typo_tts")
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Speak + Beat")
                }
            }

            if (suggestionState is UiState.Error) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("typo_ai_error_banner")
                ) {
                    Text(
                        text = (suggestionState as UiState.Error).message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // 24+ Fonts Horizontal Selector
            Text("Select Font (${FontCatalog.allReelFonts.size} Bundled Google Fonts)", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FontCatalog.allReelFonts.forEach { fontItem ->
                    val isSelected = selectedFont.id == fontItem.id
                    Box(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .background(
                                if (isSelected) SunsetOrange.copy(alpha = 0.25f)
                                else MaterialTheme.colorScheme.surfaceContainer
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) SunsetOrange else MaterialTheme.colorScheme.outline,
                                shape = MaterialTheme.shapes.small
                            )
                            .clickable { selectedFont = fontItem }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Aa",
                                fontFamily = fontItem.composeFamily,
                                fontSize = 20.sp,
                                color = Color.White
                            )
                            Text(
                                text = fontItem.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) SunsetOrange else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Animation Style Selector
            Text("Animation Style", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "JUMP" to "Bounce Jump",
                    "WORD_POP" to "Word Pop",
                    "TYPEWRITER" to "Typewriter",
                    "NEON_PULSE" to "Neon Pulse",
                    "SLIDE_UP" to "Kinetic Slide"
                ).forEach { (styleId, label) ->
                    FilterChip(
                        selected = selectedAnim == styleId,
                        onClick = { selectedAnim = styleId },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SunsetOrange)
                    )
                }
            }

            // Color Palettes
            Text("Color Theme", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                palettes.forEach { palette ->
                    val selected = selectedPalette.name == palette.name
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(
                                1.5.dp,
                                if (selected) SunsetOrange else MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(99.dp)
                            )
                            .clickable { selectedPalette = palette }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                        )
                        Text(palette.name, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Button(
                onClick = {
                    viewModel.exportTypographyReel(
                        context = context,
                        quoteText = quoteText,
                        fontId = selectedFont.id,
                        fontResId = selectedFont.fontResId,
                        animationStyle = selectedAnim,
                        bgColorInt = selectedPalette.bg.toArgb(),
                        accentColorInt = selectedPalette.accent.toArgb(),
                        textColorInt = selectedPalette.text.toArgb(),
                        bpm = bpm
                    )
                },
                enabled = exportState !is UiState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = SunsetOrange),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("typo_export_btn")
            ) {
                Icon(Icons.Filled.MovieCreation, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Render 9:16 Typography Reel MP4")
            }

            when (val state = exportState) {
                is UiState.Loading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Rendering Kinetic Reel... $exportProgress%", fontWeight = FontWeight.SemiBold)
                        LinearProgressIndicator(
                            progress = { exportProgress / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = SunsetOrange
                        )
                    }
                }
                is UiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("typo_export_error_banner")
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
                    Text("Typography Reel Ready!", style = MaterialTheme.typography.titleLarge, color = SunsetOrange)
                    VideoPlayerBox(
                        videoUri = Uri.fromFile(file),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(9f / 16f)
                            .clip(MaterialTheme.shapes.large)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val res = VideoExportEngine.saveVideoToGallery(context, file, "typo_reel")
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
                                VideoExportEngine.shareFile(context, file, "video/mp4", "Share Typography Reel")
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
