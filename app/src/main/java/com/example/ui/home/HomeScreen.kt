package com.example.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.StudioProject
import com.example.data.model.UiState
import com.example.permissions.PermissionStatusItem
import com.example.permissions.StartupPermissions
import com.example.ui.navigation.AppRoute
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.RadiantAmber
import com.example.ui.theme.SunsetOrange

private data class StudioFeatureCardData(
    val number: Int,
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector,
    val gradientStart: Color,
    val gradientEnd: Color,
    val route: AppRoute,
    val testTag: String
)

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigate: (AppRoute) -> Unit,
    onRequestPermissionsAgain: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    var showPermissionsDialog by remember { mutableStateOf(false) }

    val profile = (profileState as? UiState.Success)?.data
    val igConnected = profile?.instagramConnected == true
    val igHandle = profile?.instagramHandle?.takeIf { it.isNotBlank() } ?: "himanshu"
    val rawName = profile?.displayName?.trim().orEmpty()
    val firstName = rawName.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Himanshu"
    val greetingName = if (firstName.equals("Himanshu", ignoreCase = true)) "Himanshu" else firstName

    val features = remember {
        listOf(
            StudioFeatureCardData(
                number = 1,
                title = "AI Chat",
                subtitle = "Claude-style Hindi, Hinglish, Voice, Vision & Image Gen",
                badge = "GEMINI 4",
                icon = Icons.Filled.AutoAwesome,
                gradientStart = Color(0xFF3E1C75),
                gradientEnd = Color(0xFF7B2CBF),
                route = AppRoute.AiChat,
                testTag = "btn_ai_chat"
            ),
            StudioFeatureCardData(
                number = 2,
                title = "Video Maker",
                subtitle = "Text & Photos to AI Video + Voiceover & Music",
                badge = "AUTO REEL",
                icon = Icons.Filled.MovieCreation,
                gradientStart = Color(0xFF5D210B),
                gradientEnd = Color(0xFFFF6B2C),
                route = AppRoute.VideoMaker,
                testTag = "btn_video_maker"
            ),
            StudioFeatureCardData(
                number = 3,
                title = "Video Editor",
                subtitle = "Cut, Trim, Filter, Slow-Mo, HD Boost & 9:16 / 16:9",
                badge = "CAPCUT PRO",
                icon = Icons.Filled.VideoSettings,
                gradientStart = Color(0xFF28134E),
                gradientEnd = Color(0xFF9333EA),
                route = AppRoute.VideoEditor,
                testTag = "btn_video_editor"
            ),
            StudioFeatureCardData(
                number = 4,
                title = "Typography Reel Maker",
                subtitle = "Animated Jump Text, 24+ Fonts & Music Sync",
                badge = "CANVA KINETIC",
                icon = Icons.Filled.TextFields,
                gradientStart = Color(0xFF4B193D),
                gradientEnd = Color(0xFFFF7A3D),
                route = AppRoute.TypographyReel,
                testTag = "btn_typography_reel"
            ),
            StudioFeatureCardData(
                number = 5,
                title = "Instagram Connect",
                subtitle = "Meta Login, Publish Reels/Story & Live Analytics",
                badge = "GRAPH API",
                icon = Icons.Filled.CameraAlt,
                gradientStart = Color(0xFF1B2B4B),
                gradientEnd = Color(0xFFD946EF),
                route = AppRoute.InstagramConnect,
                testTag = "btn_instagram_connect"
            ),
            StudioFeatureCardData(
                number = 6,
                title = "App Builder",
                subtitle = "AI Builds App Code, Design & Live Interactive Preview",
                badge = "CODE + UI",
                icon = Icons.Filled.Code,
                gradientStart = Color(0xFF381654),
                gradientEnd = Color(0xFFF97316),
                route = AppRoute.AppBuilder,
                testTag = "btn_app_builder"
            )
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val columns = if (maxWidth >= 700.dp) 3 else 2

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top Brand Header: Himanshu AI Logo + Hello Himanshu!
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_himanshu_logo_1796788667268),
                                contentDescription = "Himanshu AI Logo",
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.5.dp, SunsetOrange, RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Column {
                                Text(
                                    text = "HIMANSHU AI",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SunsetOrange,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Hello $greetingName!",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = { showPermissionsDialog = true },
                                modifier = Modifier.testTag("home_permissions_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = "Permissions Status",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("home_sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Sign Out",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Instagram Connected Banner with Green Dot
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate(AppRoute.InstagramConnect) }
                            .border(
                                width = 1.dp,
                                color = if (igConnected) NeonEmerald.copy(alpha = 0.65f) else SunsetOrange.copy(alpha = 0.55f),
                                shape = MaterialTheme.shapes.medium
                            )
                            .testTag("instagram_status_banner"),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = if (igConnected) Color(0xFF0E291C) else MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(if (igConnected) NeonEmerald else RadiantAmber)
                                )
                                Column {
                                    Text(
                                        text = if (igConnected) {
                                            "Connected to Instagram @$igHandle"
                                        } else {
                                            "Connect Instagram @$igHandle"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (igConnected) {
                                            "${profile?.instagramFollowers ?: 0} followers • Tap for Graph Analytics & Publish"
                                        } else {
                                            "Tap to link Meta Login & Instagram Graph API"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                color = if (igConnected) NeonEmerald.copy(alpha = 0.2f) else SunsetOrange.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(99.dp)
                            ) {
                                Text(
                                    text = if (igConnected) "LIVE" else "CONNECT",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (igConnected) NeonEmerald else SunsetOrange,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Studio Hero Banner
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                            .clip(MaterialTheme.shapes.large)
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                MaterialTheme.shapes.large
                            )
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_studio_banner_1796788666073),
                            contentDescription = "Himanshu AI Creative Studio Banner",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color(0xE60C0518),
                                            Color(0x991E1038),
                                            Color(0x40FF6B2C)
                                        )
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.align(Alignment.CenterStart),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "All-in-One Creator Suite",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Chat • AI Reels • Pro Video Edit • Typography • IG • Apps",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFE6DCF8)
                                )
                            }
                        }
                    }
                }

                // 6 Big Studio Buttons Grid
                item {
                    Text(
                        text = "Creative AI Studios",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                val rows = features.chunked(columns)
                items(rows) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { card ->
                            BigStudioButtonCard(
                                data = card,
                                onClick = { onNavigate(card.route) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Cloud Saved Projects from Firestore
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Saved Cloud Projects",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                when (val state = projectsState) {
                    is UiState.Loading -> {
                        item {
                            Text(
                                text = "Syncing your creative workspace...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.SmartDisplay,
                                            contentDescription = null,
                                            tint = SunsetOrange
                                        )
                                        Text(
                                            text = "Your AI Videos, Typography Reels & Built Apps will sync here automatically.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(state.data.take(6), key = { it.id }) { project ->
                                SavedProjectRow(
                                    project = project,
                                    onOpen = {
                                        val targetRoute = when (project.kind) {
                                            "VIDEO_MAKER" -> AppRoute.VideoMaker
                                            "VIDEO_EDITOR" -> AppRoute.VideoEditor
                                            "TYPOGRAPHY_REEL" -> AppRoute.TypographyReel
                                            "APP_BUILDER" -> AppRoute.AppBuilder
                                            else -> AppRoute.Home
                                        }
                                        onNavigate(targetRoute)
                                    },
                                    onDelete = { viewModel.deleteProject(project.id) }
                                )
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    if (showPermissionsDialog) {
        val summary = remember(showPermissionsDialog) {
            StartupPermissions.getPermissionSummary(context)
        }
        PermissionsDialog(
            items = summary,
            onRequestRuntime = {
                showPermissionsDialog = false
                onRequestPermissionsAgain()
            },
            onOpenAllFiles = { StartupPermissions.openManageAllFilesSettings(context) },
            onOpenOverlay = { StartupPermissions.openOverlaySettings(context) },
            onDismiss = { showPermissionsDialog = false }
        )
    }
}

@Composable
private fun BigStudioButtonCard(
    data: StudioFeatureCardData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(166.dp)
            .clip(MaterialTheme.shapes.large)
            .background(
                Brush.linearGradient(
                    colors = listOf(data.gradientStart, data.gradientEnd)
                )
            )
            .border(
                1.dp,
                Color.White.copy(alpha = 0.16f),
                MaterialTheme.shapes.large
            )
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag(data.testTag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = data.icon,
                        contentDescription = data.title,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.30f),
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Text(
                        text = data.badge,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${data.number}. ${data.title}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = data.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.86f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SavedProjectRow(
    project: StudioProject,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${project.kind.replace('_', ' ')} • ${project.aspectRatio}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricPurple
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete project",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PermissionsDialog(
    items: List<PermissionStatusItem>,
    onRequestRuntime: () -> Unit,
    onOpenAllFiles: () -> Unit,
    onOpenOverlay: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = "Device Permissions",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (item.granted) "Granted" else "Pending",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (item.granted) NeonEmerald else SunsetOrange
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenAllFiles, modifier = Modifier.weight(1f)) {
                        Text("All Files", maxLines = 1)
                    }
                    OutlinedButton(onClick = onOpenOverlay, modifier = Modifier.weight(1f)) {
                        Text("Overlay", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onRequestRuntime,
                colors = ButtonDefaults.buttonColors(containerColor = SunsetOrange)
            ) {
                Text("Request All")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
