package com.example.ui.videomaker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.UiState
import com.example.data.repository.AiRepository
import com.example.data.repository.StudioRepository
import com.example.data.repository.VideoScenePlan
import com.example.media.SlideshowSceneInput
import com.example.media.VideoExportEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class VideoMakerProjectOutput(
    val plan: VideoScenePlan,
    val sceneBitmaps: List<Bitmap?>,
    val exportedVideoFile: File
)

class VideoMakerViewModel(
    private val aiRepository: AiRepository,
    private val studioRepository: StudioRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<VideoMakerProjectOutput>>(UiState.Idle)
    val uiState: StateFlow<UiState<VideoMakerProjectOutput>> = _uiState.asStateFlow()

    private val _statusMessage = MutableStateFlow("")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _progressPercent = MutableStateFlow(0)
    val progressPercent: StateFlow<Int> = _progressPercent.asStateFlow()

    fun generateAiVideo(
        context: Context,
        prompt: String,
        selectedPhotoUris: List<Uri>,
        aspectRatio: String,
        languageMode: String,
        musicMood: String,
        autoVoiceover: Boolean
    ) {
        if (prompt.isBlank() && selectedPhotoUris.isEmpty()) return

        viewModelScope.launch {
            _uiState.value = UiState.Loading
            _progressPercent.value = 5
            _statusMessage.value = "Writing AI storyboard & voiceover script..."

            try {
                val effectivePrompt = prompt.ifBlank { "Create a cinematic photo story reel" }
                val plan = aiRepository.generateVideoPlan(
                    prompt = "$effectivePrompt. Music mood: $musicMood",
                    languageMode = languageMode,
                    photoCount = selectedPhotoUris.size
                )
                _progressPercent.value = 25

                val userBitmaps = selectedPhotoUris.mapNotNull { loadBitmap(context, it) }
                val sceneBitmaps = mutableListOf<Bitmap?>()

                plan.scenes.forEachIndexed { idx, scene ->
                    if (userBitmaps.isNotEmpty()) {
                        sceneBitmaps.add(userBitmaps[idx % userBitmaps.size])
                    } else {
                        _statusMessage.value = "Generating AI scene ${idx + 1}/${plan.scenes.size}..."
                        val generated = runCatching {
                            aiRepository.generateImage("${scene.visualPrompt}, $musicMood aesthetic, cinematic lighting")
                        }.getOrNull()
                        sceneBitmaps.add(generated)
                    }
                    _progressPercent.value = 25 + ((idx + 1) * 40) / plan.scenes.size.coerceAtLeast(1)
                }

                _statusMessage.value = "Rendering MP4 video..."
                val inputs = plan.scenes.mapIndexed { idx, scene ->
                    SlideshowSceneInput(
                        bitmap = sceneBitmaps.getOrNull(idx),
                        overlayText = scene.overlayText,
                        durationSec = scene.durationSec
                    )
                }

                val outFile = VideoExportEngine.renderSlideshowVideoToMp4(
                    context = context,
                    scenes = inputs,
                    aspectRatio = aspectRatio
                ) { pct ->
                    _progressPercent.value = (65 + (pct * 35) / 100).coerceIn(65, 100)
                }

                val payload = JSONObject().apply {
                    put("title", plan.title)
                    put("hookLine", plan.hookLine)
                    put("musicMood", plan.musicMood)
                    put("autoVoiceover", autoVoiceover)
                    put("scenes", JSONArray().apply {
                        plan.scenes.forEach { s ->
                            put(JSONObject().apply {
                                put("overlayText", s.overlayText)
                                put("voiceoverScript", s.voiceoverScript)
                                put("durationSec", s.durationSec)
                            })
                        }
                    })
                }.toString()

                studioRepository.saveStudioProject(
                    userId = currentUserId,
                    kind = "VIDEO_MAKER",
                    title = plan.title,
                    summary = "${plan.scenes.size} scenes • ${plan.musicMood}",
                    payloadJson = payload,
                    aspectRatio = aspectRatio
                )

                _uiState.value = UiState.Success(
                    VideoMakerProjectOutput(
                        plan = plan,
                        sceneBitmaps = sceneBitmaps,
                        exportedVideoFile = outFile
                    )
                )
            } catch (e: TimeoutCancellationException) {
                _uiState.value = UiState.Error("Video planning timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = UiState.Error(e.localizedMessage ?: "Failed to create AI video.")
            }
        }
    }

    private fun loadBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                    decoder.isMutableRequired = true
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        fun provideFactory(
            aiRepository: AiRepository,
            studioRepository: StudioRepository,
            currentUserId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                VideoMakerViewModel(aiRepository, studioRepository, currentUserId)
            }
        }
    }
}
