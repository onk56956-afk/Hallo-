package com.example.ui.instagram

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.data.network.InstagramGraphClient
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.SunsetOrange

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstagramConnectScreen(
    viewModel: InstagramConnectViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val analyticsState by viewModel.analyticsState.collectAsStateWithLifecycle()
    val captionState by viewModel.captionState.collectAsStateWithLifecycle()
    val publishState by viewModel.publishState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsHistoryState.collectAsStateWithLifecycle()
    val savedMetaAppId by viewModel.metaAppId.collectAsStateWithLifecycle()
    val savedToken by viewModel.savedToken.collectAsStateWithLifecycle()

    var metaAppIdInput by remember(savedMetaAppId) { mutableStateOf(savedMetaAppId) }
    var tokenInput by remember(savedToken) { mutableStateOf(savedToken) }
    var mediaType by remember { mutableStateOf("REELS") }
    var topicPrompt by remember { mutableStateOf("Motivational morning reel for creators") }
    var captionText by remember { mutableStateOf("") }
    var hashtagsText by remember { mutableStateOf("") }
    var publicMediaUrl by remember { mutableStateOf("") }

    val localSharePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = if (mediaType == "IMAGE") "image/*" else "video/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Post to Instagram"))
        }
    }

    LaunchedEffect(captionState) {
        val suggestion = (captionState as? UiState.Success)?.data ?: return@LaunchedEffect
        captionText = suggestion.caption
        hashtagsText = suggestion.hashtags
    }

    val userProfile = (profileState as? UiState.Success)?.data
    val igConnected = userProfile?.instagramConnected == true

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Instagram Connect") },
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
            // Connection Status Header
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (igConnected) Color(0xFF0E291C) else MaterialTheme.colorScheme.surfaceContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (igConnected) NeonEmerald else MaterialTheme.colorScheme.outline,
                        MaterialTheme.shapes.medium
                    )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(if (igConnected) NeonEmerald else SunsetOrange)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (igConnected) "Connected to Instagram @${userProfile?.instagramHandle}"
                            else "Connect Meta & Instagram Graph API",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (igConnected) "Redirect URI: ${InstagramGraphClient.REDIRECT_URI}"
                            else "Authenticate with Meta Login OAuth or Graph API Access Token",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (igConnected) {
                        OutlinedButton(onClick = { viewModel.disconnectInstagram() }) {
                            Text("Disconnect")
                        }
                    }
                }
            }

            // Meta Login + Graph API Token Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Meta OAuth & Graph API", style = MaterialTheme.typography.titleMedium, color = SunsetOrange)
                    OutlinedTextField(
                        value = metaAppIdInput,
                        onValueChange = { metaAppIdInput = it },
                        label = { Text("Meta App ID (for OAuth Login)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (metaAppIdInput.isBlank()) {
                                Toast.makeText(context, "Enter your Meta App ID first.", Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.saveMetaAppId(metaAppIdInput)
                                val url = InstagramGraphClient.buildMetaOAuthUrl(metaAppIdInput)
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("meta_oauth_login_btn")
                    ) {
                        Icon(Icons.Filled.Login, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Login with Meta / Instagram")
                    }

                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("Or Paste Instagram Graph Access Token") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.connectWithAccessToken(metaAppIdInput, tokenInput) },
                        enabled = analyticsState !is UiState.Loading,
                        colors = ButtonDefaults.buttonColors(containerColor = SunsetOrange),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ig_token_connect_btn")
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sync Live Analytics via Graph API")
                    }
                }
            }

            // Live Analytics Cards
            when (val aState = analyticsState) {
                is UiState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = SunsetOrange)
                        Text("Fetching Instagram Graph insights...")
                    }
                }
                is UiState.Error -> {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = aState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    val data = aState.data
                    Text("Live Account Analytics (@${data.profile.username})", style = MaterialTheme.typography.titleLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricBox("Followers", data.profile.followersCount.toString(), Modifier.weight(1f))
                        MetricBox("Views", data.totalViews.toString(), Modifier.weight(1f))
                        MetricBox("Likes", data.totalLikes.toString(), Modifier.weight(1f))
                        MetricBox("Posts", data.profile.mediaCount.toString(), Modifier.weight(1f))
                    }
                }
                else -> {
                    if (igConnected && userProfile != null) {
                        Text("Saved Account Analytics", style = MaterialTheme.typography.titleLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricBox("Followers", userProfile.instagramFollowers.toString(), Modifier.weight(1f))
                            MetricBox("Views", userProfile.instagramTotalViews.toString(), Modifier.weight(1f))
                            MetricBox("Likes", userProfile.instagramTotalLikes.toString(), Modifier.weight(1f))
                            MetricBox("Posts", userProfile.instagramMediaCount.toString(), Modifier.weight(1f))
                        }
                    }
                }
            }

            // AI Caption + Hashtag Generator & Direct Publish
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Publish Reels / Post / Story", style = MaterialTheme.typography.titleMedium, color = SunsetOrange)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("REELS", "IMAGE", "STORIES").forEach { type ->
                            FilterChip(
                                selected = mediaType == type,
                                onClick = { mediaType = type },
                                label = { Text(type) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SunsetOrange)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = topicPrompt,
                        onValueChange = { topicPrompt = it },
                        label = { Text("Content Topic for AI Caption & Hashtags") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.generateAiCaption(topicPrompt, mediaType) },
                        enabled = captionState !is UiState.Loading,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (captionState is UiState.Loading) "Writing..." else "AI Suggest Caption + Hashtags")
                    }

                    if (captionState is UiState.Error) {
                        Text(
                            text = (captionState as UiState.Error).message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("ig_caption_error_banner")
                        )
                    }

                    OutlinedTextField(
                        value = captionText,
                        onValueChange = { captionText = it },
                        label = { Text("Caption") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = hashtagsText,
                        onValueChange = { hashtagsText = it },
                        label = { Text("Hashtags") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = publicMediaUrl,
                        onValueChange = { publicMediaUrl = it },
                        label = { Text("Public Media HTTPS URL (Graph API Publish)") },
                        placeholder = { Text("https://.../reel.mp4") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                viewModel.publishToInstagramGraph(mediaType, publicMediaUrl, captionText, hashtagsText)
                            },
                            enabled = publishState !is UiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = SunsetOrange),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Publish API")
                        }
                        OutlinedButton(
                            onClick = {
                                val type = if (mediaType == "IMAGE") {
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                } else {
                                    ActivityResultContracts.PickVisualMedia.VideoOnly
                                }
                                localSharePicker.launch(PickVisualMediaRequest(type))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Share Local")
                        }
                    }

                    when (val pState = publishState) {
                        is UiState.Loading -> Text("Publishing to Instagram...", color = SunsetOrange)
                        is UiState.Success -> Text(pState.data, color = NeonEmerald)
                        is UiState.Error -> Text(pState.message, color = MaterialTheme.colorScheme.error)
                        else -> Unit
                    }
                }
            }

            // Recent Publish Logs from Firestore
            val postLogs = (postsState as? UiState.Success)?.data.orEmpty()
            if (postLogs.isNotEmpty()) {
                Text("Published History", style = MaterialTheme.typography.titleMedium)
                postLogs.take(5).forEach { post ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${post.mediaType} • ${post.status}", style = MaterialTheme.typography.labelMedium, color = NeonEmerald)
                            Text(post.caption.ifBlank { "Story Media" }, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = SunsetOrange, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
