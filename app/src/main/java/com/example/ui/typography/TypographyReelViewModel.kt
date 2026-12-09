package com.example.ui.typography

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.UiState
import com.example.data.repository.AiRepository
import com.example.data.repository.StudioRepository
import com.example.data.repository.TypographySuggestion
import com.example.media.VideoExportEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

class TypographyReelViewModel(
    private val aiRepository: AiRepository,
    private val studioRepository: StudioRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _suggestionState = MutableStateFlow<UiState<TypographySuggestion>>(UiState.Idle)
    val suggestionState: StateFlow<UiState<TypographySuggestion>> = _suggestionState.asStateFlow()

    private val _exportState = MutableStateFlow<UiState<File>>(UiState.Idle)
    val exportState: StateFlow<UiState<File>> = _exportState.asStateFlow()

    private val _exportProgress = MutableStateFlow(0)
    val exportProgress: StateFlow<Int> = _exportProgress.asStateFlow()

    fun generateAiStyle(quoteText: String) {
        if (quoteText.isBlank()) return
        viewModelScope.launch {
            _suggestionState.value = UiState.Loading
            try {
                val style = aiRepository.suggestTypographyStyle(quoteText)
                _suggestionState.value = UiState.Success(style)
            } catch (e: TimeoutCancellationException) {
                _suggestionState.value = UiState.Error("AI styling timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _suggestionState.value = UiState.Error(e.localizedMessage ?: "AI style generation failed.")
            }
        }
    }

    fun exportTypographyReel(
        context: Context,
        quoteText: String,
        fontId: String,
        fontResId: Int,
        animationStyle: String,
        bgColorInt: Int,
        accentColorInt: Int,
        textColorInt: Int,
        bpm: Int
    ) {
        if (quoteText.isBlank()) return
        viewModelScope.launch {
            _exportState.value = UiState.Loading
            _exportProgress.value = 0
            try {
                val file = VideoExportEngine.renderTypographyReelToMp4(
                    context = context,
                    quoteText = quoteText,
                    fontResId = fontResId,
                    animationStyle = animationStyle,
                    bgColorInt = bgColorInt,
                    accentColorInt = accentColorInt,
                    textColorInt = textColorInt,
                    bpm = bpm,
                    durationSec = 5
                ) { pct ->
                    _exportProgress.value = pct
                }

                val payload = JSONObject().apply {
                    put("quoteText", quoteText)
                    put("fontId", fontId)
                    put("animationStyle", animationStyle)
                    put("bpm", bpm)
                }.toString()

                studioRepository.saveStudioProject(
                    userId = currentUserId,
                    kind = "TYPOGRAPHY_REEL",
                    title = quoteText.take(60),
                    summary = "$fontId • $animationStyle • ${bpm}BPM",
                    payloadJson = payload,
                    aspectRatio = "9:16"
                )

                _exportState.value = UiState.Success(file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _exportState.value = UiState.Error(e.localizedMessage ?: "Failed to render Typography Reel.")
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
                TypographyReelViewModel(aiRepository, studioRepository, currentUserId)
            }
        }
    }
}
