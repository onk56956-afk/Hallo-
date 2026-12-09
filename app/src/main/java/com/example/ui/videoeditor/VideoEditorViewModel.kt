package com.example.ui.videoeditor

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.UiState
import com.example.data.repository.AiRepository
import com.example.data.repository.StudioRepository
import com.example.data.repository.VideoEditRecommendation
import com.example.media.VideoEditConfig
import com.example.media.VideoExportEngine
import com.example.media.VideoFilterPreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

class VideoEditorViewModel(
    private val aiRepository: AiRepository,
    private val studioRepository: StudioRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _exportState = MutableStateFlow<UiState<File>>(UiState.Idle)
    val exportState: StateFlow<UiState<File>> = _exportState.asStateFlow()

    private val _aiSuggestionState = MutableStateFlow<UiState<VideoEditRecommendation>>(UiState.Idle)
    val aiSuggestionState: StateFlow<UiState<VideoEditRecommendation>> = _aiSuggestionState.asStateFlow()

    private val _exportProgress = MutableStateFlow(0)
    val exportProgress: StateFlow<Int> = _exportProgress.asStateFlow()

    fun askAiAutoEdit(goalPrompt: String) {
        if (goalPrompt.isBlank()) return
        viewModelScope.launch {
            _aiSuggestionState.value = UiState.Loading
            try {
                val rec = aiRepository.suggestVideoEdits(goalPrompt)
                _aiSuggestionState.value = UiState.Success(rec)
            } catch (e: TimeoutCancellationException) {
                _aiSuggestionState.value = UiState.Error("AI suggestion timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiSuggestionState.value = UiState.Error(e.localizedMessage ?: "AI Auto-Edit failed.")
            }
        }
    }

    fun exportVideo(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        endMs: Long,
        filter: VideoFilterPreset,
        speedMultiplier: Float,
        aspectRatio: String,
        enhanceQuality: Boolean,
        removeAudio: Boolean,
        subtitleText: String
    ) {
        viewModelScope.launch {
            _exportState.value = UiState.Loading
            _exportProgress.value = 0
            try {
                val file = VideoExportEngine.exportEditedVideo(
                    context = context,
                    config = VideoEditConfig(
                        sourceUri = sourceUri,
                        startMs = startMs,
                        endMs = endMs,
                        filter = filter,
                        speedMultiplier = speedMultiplier,
                        aspectRatio = aspectRatio,
                        enhanceQuality = enhanceQuality,
                        removeAudio = removeAudio,
                        subtitleText = subtitleText
                    )
                ) { pct ->
                    _exportProgress.value = pct
                }

                val payload = JSONObject().apply {
                    put("filter", filter.name)
                    put("speed", speedMultiplier.toDouble())
                    put("enhanceQuality", enhanceQuality)
                    put("subtitleText", subtitleText)
                    put("startMs", startMs)
                    put("endMs", endMs)
                }.toString()

                studioRepository.saveStudioProject(
                    userId = currentUserId,
                    kind = "VIDEO_EDITOR",
                    title = "Edited ${aspectRatio} (${filter.label})",
                    summary = "${speedMultiplier}x • HD=$enhanceQuality",
                    payloadJson = payload,
                    aspectRatio = aspectRatio
                )

                _exportState.value = UiState.Success(file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _exportState.value = UiState.Error(e.localizedMessage ?: "Video export failed.")
            }
        }
    }

    companion object {
        fun provideFactory(
            aiRepository: AiRepository,
            studioRepository: StudioRepository,
            currentUserId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                VideoEditorViewModel(aiRepository, studioRepository, currentUserId)
            }
        }
    }
}
