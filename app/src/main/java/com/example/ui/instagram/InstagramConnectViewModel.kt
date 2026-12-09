package com.example.ui.instagram

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.InstagramPostRecord
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.network.IgMediaItem
import com.example.data.network.IgProfileResponse
import com.example.data.network.InstagramGraphClient
import com.example.data.preferences.UserPreferencesStore
import com.example.data.repository.AiRepository
import com.example.data.repository.InstagramCaptionSuggestion
import com.example.data.repository.StudioRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InstagramLiveAnalytics(
    val profile: IgProfileResponse,
    val mediaItems: List<IgMediaItem>,
    val totalViews: Long,
    val totalLikes: Long
)

class InstagramConnectViewModel(
    private val aiRepository: AiRepository,
    private val studioRepository: StudioRepository,
    private val prefsStore: UserPreferencesStore,
    private val currentUserId: String
) : ViewModel() {

    val userProfileState: StateFlow<UiState<UserProfile?>> = studioRepository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val postsHistoryState: StateFlow<UiState<List<InstagramPostRecord>>> =
        studioRepository.observeInstagramPosts(currentUserId)
            .map<List<InstagramPostRecord>, UiState<List<InstagramPostRecord>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.message ?: "Failed to load post logs"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val metaAppId: StateFlow<String> = prefsStore.metaAppId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "")

    val savedToken: StateFlow<String> = prefsStore.igAccessToken
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "")

    private val _analyticsState = MutableStateFlow<UiState<InstagramLiveAnalytics>>(UiState.Idle)
    val analyticsState: StateFlow<UiState<InstagramLiveAnalytics>> = _analyticsState.asStateFlow()

    private val _captionState = MutableStateFlow<UiState<InstagramCaptionSuggestion>>(UiState.Idle)
    val captionState: StateFlow<UiState<InstagramCaptionSuggestion>> = _captionState.asStateFlow()

    private val _publishState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val publishState: StateFlow<UiState<String>> = _publishState.asStateFlow()

    init {
        viewModelScope.launch {
            val token = prefsStore.igAccessToken.first()
            if (token.isNotBlank()) {
                connectWithAccessToken(metaAppId = prefsStore.metaAppId.first(), accessToken = token)
            }
        }
    }

    fun handleOAuthRedirectUri(uri: Uri) {
        // Meta Implicit OAuth returns access_token in fragment (#access_token=...) or query
        val fragment = uri.fragment.orEmpty()
        val tokenFromFragment = fragment.split("&")
            .mapNotNull {
                val parts = it.split("=", limit = 2)
                if (parts.size == 2 && parts[0] == "access_token") Uri.decode(parts[1]) else null
            }
            .firstOrNull()
        val tokenFromQuery = uri.getQueryParameter("access_token")
        val token = tokenFromFragment ?: tokenFromQuery
        if (!token.isNullOrBlank()) {
            viewModelScope.launch {
                val appId = prefsStore.metaAppId.first()
                connectWithAccessToken(appId, token)
            }
        }
    }

    fun saveMetaAppId(appId: String) {
        viewModelScope.launch {
            prefsStore.saveMetaAppId(appId)
        }
    }

    fun connectWithAccessToken(metaAppId: String, accessToken: String) {
        val cleanToken = accessToken.trim()
        if (cleanToken.isBlank()) {
            _analyticsState.value = UiState.Error("Please enter a valid Instagram / Meta Graph API access token.")
            return
        }

        viewModelScope.launch {
            _analyticsState.value = UiState.Loading
            try {
                // 1. Try Facebook Pages -> linked Instagram Business Account
                var igProfile: IgProfileResponse? = null
                var recentMedia: List<IgMediaItem> = emptyList()

                val pagesResult = runCatching {
                    InstagramGraphClient.facebookGraphApi.getConnectedPages(accessToken = cleanToken)
                }.getOrNull()

                val igBusinessId = pagesResult?.data
                    ?.firstOrNull { it.instagramBusinessAccount?.id?.isNotBlank() == true }
                    ?.instagramBusinessAccount?.id

                if (!igBusinessId.isNullOrBlank()) {
                    igProfile = InstagramGraphClient.facebookGraphApi.getIgProfile(
                        igUserId = igBusinessId,
                        accessToken = cleanToken
                    )
                    recentMedia = runCatching {
                        InstagramGraphClient.facebookGraphApi.getRecentMedia(
                            igUserId = igBusinessId,
                            accessToken = cleanToken
                        ).data
                    }.getOrDefault(emptyList())
                } else {
                    // 2. Fallback to Instagram Graph API /me endpoint for Instagram Login tokens
                    igProfile = InstagramGraphClient.instagramGraphApi.getInstagramMe(
                        accessToken = cleanToken
                    )
                    recentMedia = runCatching {
                        InstagramGraphClient.instagramGraphApi.getRecentMedia(
                            igUserId = igProfile.id,
                            accessToken = cleanToken
                        ).data
                    }.getOrDefault(emptyList())
                }

                val totalLikes = recentMedia.sumOf { it.likeCount }
                var totalViews = 0L
                recentMedia.take(5).forEach { media ->
                    val insights = runCatching {
                        InstagramGraphClient.facebookGraphApi.getMediaInsights(
                            mediaId = media.id,
                            accessToken = cleanToken
                        )
                    }.getOrNull()
                    val playsOrReach = insights?.data
                        ?.firstOrNull { it.name == "plays" || it.name == "reach" || it.name == "impressions" }
                        ?.values?.firstOrNull()?.value ?: 0L
                    totalViews += playsOrReach
                }

                prefsStore.saveInstagramCredentials(
                    metaAppId = metaAppId,
                    accessToken = cleanToken,
                    igUserId = igProfile.id,
                    igUsername = igProfile.username
                )

                studioRepository.updateInstagramConnection(
                    userId = currentUserId,
                    connected = true,
                    handle = igProfile.username,
                    accountId = igProfile.id,
                    followers = igProfile.followersCount,
                    mediaCount = igProfile.mediaCount,
                    totalViews = totalViews,
                    totalLikes = totalLikes
                )

                _analyticsState.value = UiState.Success(
                    InstagramLiveAnalytics(
                        profile = igProfile,
                        mediaItems = recentMedia,
                        totalViews = totalViews,
                        totalLikes = totalLikes
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Instagram Graph API connection failed", e)
                _analyticsState.value = UiState.Error(
                    e.localizedMessage ?: "Failed to connect Instagram Graph API. Check token permissions."
                )
            }
        }
    }

    fun disconnectInstagram() {
        viewModelScope.launch {
            prefsStore.clearInstagramCredentials()
            studioRepository.updateInstagramConnection(
                userId = currentUserId,
                connected = false,
                handle = "",
                accountId = "",
                followers = 0L,
                mediaCount = 0L,
                totalViews = 0L,
                totalLikes = 0L
            )
            _analyticsState.value = UiState.Idle
        }
    }

    fun generateAiCaption(topic: String, mediaType: String) {
        if (topic.isBlank()) return
        viewModelScope.launch {
            _captionState.value = UiState.Loading
            try {
                val suggestion = aiRepository.generateInstagramCaption(topic, mediaType)
                _captionState.value = UiState.Success(suggestion)
            } catch (e: TimeoutCancellationException) {
                _captionState.value = UiState.Error("Caption generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _captionState.value = UiState.Error(e.localizedMessage ?: "Failed to generate caption.")
            }
        }
    }

    fun publishToInstagramGraph(
        mediaType: String, // "REELS", "IMAGE", "STORIES"
        publicMediaUrl: String,
        caption: String,
        hashtags: String
    ) {
        viewModelScope.launch {
            val token = prefsStore.igAccessToken.first()
            val igUserId = prefsStore.igUserId.first()
            if (token.isBlank() || igUserId.isBlank()) {
                _publishState.value = UiState.Error("Connect your Instagram account first.")
                return@launch
            }
            if (!publicMediaUrl.startsWith("https://")) {
                _publishState.value = UiState.Error("Instagram Graph API requires a public https:// media URL. For local gallery files, use the Share to Instagram button below.")
                return@launch
            }

            _publishState.value = UiState.Loading
            try {
                val fullCaption = "$caption\n\n$hashtags".trim()
                val container = when (mediaType) {
                    "REELS" -> InstagramGraphClient.facebookGraphApi.createMediaContainer(
                        igUserId = igUserId,
                        mediaType = "REELS",
                        videoUrl = publicMediaUrl,
                        caption = fullCaption,
                        accessToken = token
                    )
                    "STORIES" -> InstagramGraphClient.facebookGraphApi.createMediaContainer(
                        igUserId = igUserId,
                        mediaType = "STORIES",
                        imageUrl = if (publicMediaUrl.endsWith(".mp4", true)) null else publicMediaUrl,
                        videoUrl = if (publicMediaUrl.endsWith(".mp4", true)) publicMediaUrl else null,
                        caption = null,
                        accessToken = token
                    )
                    else -> InstagramGraphClient.facebookGraphApi.createMediaContainer(
                        igUserId = igUserId,
                        mediaType = null,
                        imageUrl = publicMediaUrl,
                        caption = fullCaption,
                        accessToken = token
                    )
                }

                val published = InstagramGraphClient.facebookGraphApi.publishMediaContainer(
                    igUserId = igUserId,
                    creationId = container.id,
                    accessToken = token
                )

                studioRepository.recordInstagramPost(
                    userId = currentUserId,
                    mediaType = mediaType,
                    caption = caption,
                    hashtags = hashtags,
                    igMediaId = published.id,
                    status = "PUBLISHED"
                )
                _publishState.value = UiState.Success("Published to Instagram! Media ID: ${published.id}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _publishState.value = UiState.Error(e.localizedMessage ?: "Instagram publish failed.")
            }
        }
    }

    companion object {
        private const val TAG = "InstagramConnectVM"

        fun provideFactory(
            aiRepository: AiRepository,
            studioRepository: StudioRepository,
            prefsStore: UserPreferencesStore,
            currentUserId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                InstagramConnectViewModel(aiRepository, studioRepository, prefsStore, currentUserId)
            }
        }
    }
}
