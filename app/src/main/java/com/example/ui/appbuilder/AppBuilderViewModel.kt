package com.example.ui.appbuilder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.UiState
import com.example.data.repository.AiRepository
import com.example.data.repository.AppBuilderResult
import com.example.data.repository.StudioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class AppBuilderViewModel(
    private val aiRepository: AiRepository,
    private val studioRepository: StudioRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<AppBuilderResult>>(UiState.Idle)
    val uiState: StateFlow<UiState<AppBuilderResult>> = _uiState.asStateFlow()

    fun buildApp(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            try {
                val result = aiRepository.buildAppFromPrompt(prompt)
                val payload = JSONObject().apply {
                    put("appTitle", result.appTitle)
                    put("templateType", result.templateType)
                    put("primaryHex", result.primaryHex)
                    put("actionLabels", JSONArray(result.actionLabels))
                }.toString()

                studioRepository.saveStudioProject(
                    userId = currentUserId,
                    kind = "APP_BUILDER",
                    title = result.appTitle,
                    summary = "${result.templateType} • ${result.tagline}",
                    payloadJson = payload,
                    aspectRatio = "9:16"
                )
                _uiState.value = UiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                _uiState.value = UiState.Error("App generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = UiState.Error(e.localizedMessage ?: "App Builder failed.")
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
                AppBuilderViewModel(aiRepository, studioRepository, currentUserId)
            }
        }
    }
}
