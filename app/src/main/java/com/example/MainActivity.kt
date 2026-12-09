package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.preferences.UserPreferencesStore
import com.example.data.repository.AiRepository
import com.example.data.repository.StudioRepository
import com.example.firebase.configureAppCheck
import com.example.firebase.isFirebaseConfigured
import com.example.permissions.StartupPermissions
import com.example.ui.appbuilder.AppBuilderScreen
import com.example.ui.appbuilder.AppBuilderViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.chat.AiChatScreen
import com.example.ui.chat.AiChatViewModel
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.instagram.InstagramConnectScreen
import com.example.ui.instagram.InstagramConnectViewModel
import com.example.ui.navigation.AppRoute
import com.example.ui.theme.HimanshuAiTheme
import com.example.ui.typography.TypographyReelScreen
import com.example.ui.typography.TypographyReelViewModel
import com.example.ui.videoeditor.VideoEditorScreen
import com.example.ui.videoeditor.VideoEditorViewModel
import com.example.ui.videomaker.VideoMakerScreen
import com.example.ui.videomaker.VideoMakerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val incomingOAuthUri = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure Firebase App Check before any Firebase SDK calls or ViewModels
        configureAppCheck(this, intent)
        captureOAuthIntent(intent)
        enableEdgeToEdge()

        setContent {
            HimanshuAiTheme {
                HimanshuAiAppRoot(
                    incomingOAuthUriFlow = incomingOAuthUri,
                    onConsumeOAuthUri = { incomingOAuthUri.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureOAuthIntent(intent)
    }

    private fun captureOAuthIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "himanshuai" && data.host == "instagram-callback") {
            incomingOAuthUri.value = data
        }
    }
}

@Composable
private fun HimanshuAiAppRoot(
    incomingOAuthUriFlow: MutableStateFlow<Uri?>,
    onConsumeOAuthUri: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseReady = remember(context) { isFirebaseConfigured(context) }

    if (!firebaseReady) {
        var offlineStudioActive by remember { mutableStateOf(false) }
        if (!offlineStudioActive) {
            AuthScreen(
                firebaseConfigured = false,
                onAuthSuccess = {},
                onOpenOfflineStudio = { offlineStudioActive = true }
            )
        } else {
            key("local_creator") {
                StudioShell(
                    uid = "local_creator",
                    displayName = "Himanshu",
                    email = "",
                    studioRepository = remember { StudioRepository.offlineFallback() },
                    incomingOAuthUriFlow = incomingOAuthUriFlow,
                    onConsumeOAuthUri = onConsumeOAuthUri,
                    onSignOut = { offlineStudioActive = false }
                )
            }
        }
        return
    }

    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            firebaseConfigured = true,
            onAuthSuccess = {
                currentUser = auth.currentUser
            }
        )
    } else {
        val appContext = context.applicationContext
        key(user.uid) {
            StudioShell(
                uid = user.uid,
                displayName = user.displayName.orEmpty().ifBlank { "Himanshu" },
                email = user.email.orEmpty(),
                studioRepository = remember(appContext) { StudioRepository(appContext) },
                incomingOAuthUriFlow = incomingOAuthUriFlow,
                onConsumeOAuthUri = onConsumeOAuthUri,
                onSignOut = {
                    val credentialManager = CredentialManager.create(context)
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { currentUser = null }
                    )
                }
            )
        }
    }
}

@Composable
private fun StudioShell(
    uid: String,
    displayName: String,
    email: String,
    studioRepository: StudioRepository,
    incomingOAuthUriFlow: MutableStateFlow<Uri?>,
    onConsumeOAuthUri: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()

    val aiRepository = remember(appContext) { AiRepository(appContext) }
    val prefsStore = remember(appContext) { UserPreferencesStore(appContext) }

    val pendingOAuthUri by incomingOAuthUriFlow.collectAsStateWithLifecycle()

    val runtimePermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        scope.launch {
            prefsStore.markRuntimePermissionsPrompted()
        }
    }

    // Request all runtime permissions (Camera, Mic, Gallery/Media, Notification, Location, Bluetooth) on first launch
    LaunchedEffect(uid) {
        val alreadyPrompted = prefsStore.runtimePermissionsPrompted.first()
        if (!alreadyPrompted && !StartupPermissions.hasAllCoreRuntimePermissions(context)) {
            runtimePermissionsLauncher.launch(StartupPermissions.runtimePermissionsList())
        }
    }

    // If returning from Meta OAuth browser flow, navigate to Instagram Connect screen automatically
    LaunchedEffect(pendingOAuthUri) {
        if (pendingOAuthUri != null) {
            navController.navigate(AppRoute.InstagramConnect) {
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = AppRoute.Home
    ) {
        composable<AppRoute.Home> {
            val vm: HomeViewModel = viewModel(
                key = "${uid}_home",
                factory = HomeViewModel.provideFactory(
                    repository = studioRepository,
                    currentUserId = uid,
                    displayName = displayName,
                    email = email
                )
            )
            HomeScreen(
                viewModel = vm,
                onNavigate = { route ->
                    navController.navigate(route) {
                        launchSingleTop = true
                    }
                },
                onRequestPermissionsAgain = {
                    runtimePermissionsLauncher.launch(StartupPermissions.runtimePermissionsList())
                },
                onSignOut = onSignOut
            )
        }

        composable<AppRoute.AiChat> {
            val vm: AiChatViewModel = viewModel(
                key = "${uid}_chat",
                factory = AiChatViewModel.provideFactory(
                    aiRepository = aiRepository,
                    studioRepository = studioRepository,
                    currentUserId = uid
                )
            )
            AiChatScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.VideoMaker> {
            val vm: VideoMakerViewModel = viewModel(
                key = "${uid}_video_maker",
                factory = VideoMakerViewModel.provideFactory(
                    aiRepository = aiRepository,
                    studioRepository = studioRepository,
                    currentUserId = uid
                )
            )
            VideoMakerScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.VideoEditor> {
            val vm: VideoEditorViewModel = viewModel(
                key = "${uid}_video_editor",
                factory = VideoEditorViewModel.provideFactory(
                    aiRepository = aiRepository,
                    studioRepository = studioRepository,
                    currentUserId = uid
                )
            )
            VideoEditorScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.TypographyReel> {
            val vm: TypographyReelViewModel = viewModel(
                key = "${uid}_typography_reel",
                factory = TypographyReelViewModel.provideFactory(
                    aiRepository = aiRepository,
                    studioRepository = studioRepository,
                    currentUserId = uid
                )
            )
            TypographyReelScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.InstagramConnect> {
            val vm: InstagramConnectViewModel = viewModel(
                key = "${uid}_instagram_connect",
                factory = InstagramConnectViewModel.provideFactory(
                    aiRepository = aiRepository,
                    studioRepository = studioRepository,
                    prefsStore = prefsStore,
                    currentUserId = uid
                )
            )
            LaunchedEffect(pendingOAuthUri) {
                val uri = pendingOAuthUri ?: return@LaunchedEffect
                vm.handleOAuthRedirectUri(uri)
                onConsumeOAuthUri()
            }
            InstagramConnectScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.AppBuilder> {
            val vm: AppBuilderViewModel = viewModel(
                key = "${uid}_app_builder",
                factory = AppBuilderViewModel.provideFactory(
                    aiRepository = aiRepository,
                    studioRepository = studioRepository,
                    currentUserId = uid
                )
            )
            AppBuilderScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
