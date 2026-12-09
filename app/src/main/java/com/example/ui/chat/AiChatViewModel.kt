package com.example.ui.chat

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.ChatMessageRecord
import com.example.data.model.UiState
import com.example.data.repository.AiRepository
import com.example.data.repository.StudioRepository
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LocalGeneratedImage(
    val id: String,
    val prompt: String,
    val bitmap: Bitmap
)

class AiChatViewModel(
    private val aiRepository: AiRepository,
    private val studioRepository: StudioRepository,
    private val currentUserId: String
) : ViewModel() {

    val chatHistoryState: StateFlow<UiState<List<ChatMessageRecord>>> =
        studioRepository.observeChatHistory(currentUserId)
            .map<List<ChatMessageRecord>, UiState<List<ChatMessageRecord>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing chats", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load chat history"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val _generationState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val generationState: StateFlow<UiState<String>> = _generationState.asStateFlow()

    private val _imageGenState = MutableStateFlow<UiState<LocalGeneratedImage>>(UiState.Idle)
    val imageGenState: StateFlow<UiState<LocalGeneratedImage>> = _imageGenState.asStateFlow()

    private val _languageMode = MutableStateFlow("AUTO")
    val languageMode: StateFlow<String> = _languageMode.asStateFlow()

    private val _lastPrompt = MutableStateFlow("")
    private var lastBitmap: Bitmap? = null

    fun setLanguageMode(mode: String) {
        _languageMode.value = mode
    }

    fun sendMessage(
        prompt: String,
        attachedImage: Bitmap?,
        imageGenMode: Boolean
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank() && attachedImage == null) return

        if (imageGenMode) {
            generateImageFromChat(cleanPrompt)
            return
        }

        _lastPrompt.value = cleanPrompt
        lastBitmap = attachedImage

        viewModelScope.launch {
            _generationState.value = UiState.Loading
            val effectivePrompt = cleanPrompt.ifBlank { "Please analyze this image in detail." }
            studioRepository.saveChatMessage(
                userId = currentUserId,
                role = "user",
                text = effectivePrompt,
                hasImage = attachedImage != null,
                languageMode = _languageMode.value
            )

            try {
                val existing = (chatHistoryState.value as? UiState.Success)?.data.orEmpty()
                val geminiHistory: List<Content> = existing.takeLast(12).map { msg ->
                    content(if (msg.role == "model") "model" else "user") {
                        text(msg.text)
                    }
                }

                val fullReply = aiRepository.streamChatReply(
                    history = geminiHistory,
                    userPrompt = effectivePrompt,
                    attachedImage = attachedImage,
                    languageMode = _languageMode.value
                ) { partial ->
                    _generationState.value = UiState.Streaming(partial)
                }

                if (fullReply.isNotBlank()) {
                    studioRepository.saveChatMessage(
                        userId = currentUserId,
                        role = "model",
                        text = fullReply,
                        hasImage = false,
                        languageMode = _languageMode.value
                    )
                    _generationState.value = UiState.Idle
                } else {
                    _generationState.value = UiState.Error("Model returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _generationState.value = UiState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _generationState.value = UiState.Error(e.localizedMessage ?: "AI generation failed.")
            }
        }
    }

    fun regenerateLastReply(promptFallback: String) {
        val target = _lastPrompt.value.ifBlank { promptFallback }
        if (target.isBlank()) return
        sendMessage(target, lastBitmap, imageGenMode = false)
    }

    private fun generateImageFromChat(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _imageGenState.value = UiState.Loading
            studioRepository.saveChatMessage(
                userId = currentUserId,
                role = "user",
                text = "[Image Generation] $prompt",
                hasImage = false,
                languageMode = _languageMode.value
            )
            try {
                val bitmap = aiRepository.generateImage(prompt)
                if (bitmap != null) {
                    _imageGenState.value = UiState.Success(
                        LocalGeneratedImage(
                            id = System.currentTimeMillis().toString(),
                            prompt = prompt,
                            bitmap = bitmap
                        )
                    )
                    studioRepository.saveChatMessage(
                        userId = currentUserId,
                        role = "model",
                        text = "Generated artwork for: \"$prompt\" (displayed above).",
                        hasImage = true,
                        languageMode = _languageMode.value
                    )
                } else {
                    _imageGenState.value = UiState.Error("No image was returned by the model.")
                }
            } catch (e: TimeoutCancellationException) {
                _imageGenState.value = UiState.Error("Image generation timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageGenState.value = UiState.Error(e.localizedMessage ?: "Image generation failed.")
            }
        }
    }

    fun dismissGeneratedImage() {
        _imageGenState.value = UiState.Idle
    }

    fun clearHistory() {
        viewModelScope.launch {
            studioRepository.clearChatHistory(currentUserId)
        }
    }

    companion object {
        private const val TAG = "AiChatViewModel"

        fun provideFactory(
            aiRepository: AiRepository,
            studioRepository: StudioRepository,
            currentUserId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AiChatViewModel(aiRepository, studioRepository, currentUserId)
            }
        }
    }
}
