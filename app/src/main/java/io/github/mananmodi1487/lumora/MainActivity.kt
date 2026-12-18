package io.github.mananmodi1487.lumora

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.mananmodi1487.lumora.ui.screens.CameraSettingsScreen
import io.github.mananmodi1487.lumora.ui.screens.CustomProfileManagerScreen
import io.github.mananmodi1487.lumora.ui.screens.DeviceCapabilitiesScreen
import io.github.mananmodi1487.lumora.ui.screens.GalleryScreen
import io.github.mananmodi1487.lumora.ui.screens.LooksScreen
import io.github.mananmodi1487.lumora.ui.screens.NightCameraScreen
import io.github.mananmodi1487.lumora.ui.screens.PhotoCameraScreen
import io.github.mananmodi1487.lumora.ui.screens.PhotoDetailsScreen
import io.github.mananmodi1487.lumora.ui.screens.PhotoEditorScreen
import io.github.mananmodi1487.lumora.ui.screens.PortraitCameraScreen
import io.github.mananmodi1487.lumora.ui.screens.PortraitEditorScreen
import io.github.mananmodi1487.lumora.ui.screens.ProCameraScreen
import io.github.mananmodi1487.lumora.ui.screens.VideoCameraScreen
import io.github.mananmodi1487.lumora.ui.theme.LumoraCameraTheme
import io.github.mananmodi1487.lumora.ui.viewmodel.CameraViewModel
import io.github.mananmodi1487.lumora.ui.viewmodel.EditorViewModel

object LumoraRoutes {
    const val PHOTO = "photo"
    const val PORTRAIT = "portrait"
    const val NIGHT = "night"
    const val VIDEO = "video"
    const val LOOKS = "looks"
    const val PRO = "pro"
    const val GALLERY = "gallery"
    const val PHOTO_DETAILS = "photo_details/{photoId}"
    const val PHOTO_EDITOR = "photo_editor/{photoId}"
    const val PORTRAIT_EDITOR = "portrait_editor/{photoId}"
    const val PROFILES = "profiles"
    const val SETTINGS = "settings"
    const val CAPABILITIES = "capabilities"

    fun details(photoId: String) = "photo_details/${Uri.encode(photoId)}"
    fun editor(photoId: String) = "photo_editor/${Uri.encode(photoId)}"
    fun portraitEditor(photoId: String) = "portrait_editor/${Uri.encode(photoId)}"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = LumoraAppContainer(applicationContext)
        setContent {
            LumoraCameraTheme {
                LumoraAppNavHost(container = container)
            }
        }
    }
}

@Composable
fun LumoraAppNavHost(container: LumoraAppContainer) {
    val navController = rememberNavController()
    val cameraViewModel: CameraViewModel = viewModel(
        factory = remember(container) { CameraViewModel.Factory(container) }
    )

    val uiState by cameraViewModel.uiState.collectAsStateWithLifecycle()
    val settings by cameraViewModel.settings.collectAsStateWithLifecycle()
    val customProfiles by cameraViewModel.customProfiles.collectAsStateWithLifecycle()
    val galleryItems by cameraViewModel.galleryItems.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = LumoraRoutes.PHOTO
    ) {
        composable(LumoraRoutes.PHOTO) {
            PhotoCameraScreen(
                viewModel = cameraViewModel,
                onOpenPortrait = { navController.navigate(LumoraRoutes.PORTRAIT) },
                onOpenNight = { navController.navigate(LumoraRoutes.NIGHT) },
                onOpenVideo = { navController.navigate(LumoraRoutes.VIDEO) },
                onOpenLooks = { navController.navigate(LumoraRoutes.LOOKS) },
                onOpenPro = { navController.navigate(LumoraRoutes.PRO) },
                onOpenGallery = { navController.navigate(LumoraRoutes.GALLERY) },
                onOpenSettings = { navController.navigate(LumoraRoutes.SETTINGS) }
            )
        }

        composable(LumoraRoutes.PORTRAIT) {
            PortraitCameraScreen(
                viewModel = cameraViewModel,
                onBackToPhoto = { navController.popBackStack() },
                onOpenPortraitEditor = { id -> navController.navigate(LumoraRoutes.portraitEditor(id)) },
                onOpenGallery = { navController.navigate(LumoraRoutes.GALLERY) },
                onOpenSettings = { navController.navigate(LumoraRoutes.SETTINGS) }
            )
        }

        composable(LumoraRoutes.NIGHT) {
            NightCameraScreen(
                viewModel = cameraViewModel,
                onBackToPhoto = { navController.popBackStack() },
                onOpenGallery = { navController.navigate(LumoraRoutes.GALLERY) },
                onOpenSettings = { navController.navigate(LumoraRoutes.SETTINGS) }
            )
        }

        composable(LumoraRoutes.VIDEO) {
            VideoCameraScreen(
                viewModel = cameraViewModel,
                onBackToPhoto = { navController.popBackStack() },
                onOpenGallery = { navController.navigate(LumoraRoutes.GALLERY) },
                onOpenSettings = { navController.navigate(LumoraRoutes.SETTINGS) }
            )
        }

        composable(LumoraRoutes.LOOKS) {
            LooksScreen(
                viewModel = cameraViewModel,
                onDone = { navController.popBackStack() }
            )
        }

        composable(LumoraRoutes.PRO) {
            ProCameraScreen(
                viewModel = cameraViewModel,
                onBackToPhoto = { navController.popBackStack() },
                onOpenGallery = { navController.navigate(LumoraRoutes.GALLERY) },
                onOpenSettings = { navController.navigate(LumoraRoutes.SETTINGS) }
            )
        }

        composable(LumoraRoutes.GALLERY) {
            GalleryScreen(
                items = galleryItems,
                onBack = { navController.popBackStack() },
                onSelectPhoto = { id -> navController.navigate(LumoraRoutes.details(id)) },
                onImportUri = { uri ->
                    cameraViewModel.importExternalPhoto(uri) { imported ->
                        navController.navigate(LumoraRoutes.editor(imported.id))
                    }
                }
            )
        }

        composable(
            route = LumoraRoutes.PHOTO_DETAILS,
            arguments = listOf(navArgument("photoId") { type = NavType.StringType })
        ) { backStackEntry ->
            val photoId = Uri.decode(backStackEntry.arguments?.getString("photoId") ?: "")
            PhotoDetailsScreen(
                photoId = photoId,
                container = container,
                onBack = { navController.popBackStack() },
                onEditPhoto = { id -> navController.navigate(LumoraRoutes.editor(id)) },
                onEditPortrait = { id -> navController.navigate(LumoraRoutes.portraitEditor(id)) },
                onDeletePhoto = { item ->
                    cameraViewModel.deletePhoto(item) {
                        navController.popBackStack()
                    }
                }
            )
        }

        composable(
            route = LumoraRoutes.PORTRAIT_EDITOR,
            arguments = listOf(navArgument("photoId") { type = NavType.StringType })
        ) { backStackEntry ->
            val photoId = Uri.decode(backStackEntry.arguments?.getString("photoId") ?: "")
            PortraitEditorScreen(
                photoId = photoId,
                container = container,
                exportQuality = settings.exportQuality,
                onBack = { navController.popBackStack() },
                onExported = { newId ->
                    navController.popBackStack()
                    navController.navigate(LumoraRoutes.details(newId))
                }
            )
        }

        composable(
            route = LumoraRoutes.PHOTO_EDITOR,
            arguments = listOf(navArgument("photoId") { type = NavType.StringType })
        ) { backStackEntry ->
            val photoId = Uri.decode(backStackEntry.arguments?.getString("photoId") ?: "")
            val editorViewModel: EditorViewModel = viewModel(
                factory = remember(container) { EditorViewModel.Factory(container) }
            )
            PhotoEditorScreen(
                photoId = photoId,
                viewModel = editorViewModel,
                customProfiles = customProfiles,
                onBack = { navController.popBackStack() },
                onExported = { newId ->
                    navController.popBackStack()
                    navController.navigate(LumoraRoutes.details(newId))
                }
            )
        }

        composable(LumoraRoutes.PROFILES) {
            CustomProfileManagerScreen(
                activeProfile = uiState.activeGradeParams,
                customProfiles = customProfiles,
                onBack = { navController.popBackStack() },
                onActivateBuiltIn = { look ->
                    cameraViewModel.selectLook(look, persist = true)
                    navController.popBackStack()
                },
                onActivateCustom = { profile ->
                    cameraViewModel.selectCustomProfile(profile)
                    navController.popBackStack()
                },
                onSaveProfile = cameraViewModel::saveOrDuplicateProfile,
                onDeleteProfile = cameraViewModel::deleteCustomProfile
            )
        }

        composable(LumoraRoutes.SETTINGS) {
            CameraSettingsScreen(
                settings = settings,
                onUpdateSettings = cameraViewModel::updateSettings,
                onOpenCapabilities = { navController.navigate(LumoraRoutes.CAPABILITIES) },
                onOpenProfileManager = { navController.navigate(LumoraRoutes.PROFILES) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(LumoraRoutes.CAPABILITIES) {
            DeviceCapabilitiesScreen(
                capabilities = uiState.capabilities,
                engineName = container.processingEngine.engineName,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
