package com.thunder.lockstyles.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.thunder.lockstyles.di.AppContainer
import com.thunder.lockstyles.domain.model.ClockGeometry
import com.thunder.lockstyles.domain.model.FaceData
import com.thunder.lockstyles.ui.about.AboutScreen
import com.thunder.lockstyles.ui.components.DepthLayer
import com.thunder.lockstyles.ui.components.LocalClockGeometry
import com.thunder.lockstyles.ui.components.LocalDepth
import com.thunder.lockstyles.ui.components.LocalFaceData
import com.thunder.lockstyles.ui.components.LocalSampleFaceData
import com.thunder.lockstyles.ui.components.LocalWallpaper
import com.thunder.lockstyles.ui.editor.editorViewModelFactory
import com.thunder.lockstyles.ui.home.HomeScreen
import com.thunder.lockstyles.ui.home.homeViewModelFactory
import com.thunder.lockstyles.ui.screens.ScreensScreen
import com.thunder.lockstyles.ui.screens.screensViewModelFactory
import com.thunder.lockstyles.ui.licenses.LicensesScreen
import com.thunder.lockstyles.ui.licenses.licensesViewModelFactory
import com.thunder.lockstyles.ui.onboarding.OnboardingScreen
import com.thunder.lockstyles.ui.onboarding.onboardingViewModelFactory
import com.thunder.lockstyles.ui.settings.DepthSettingsScreen
import com.thunder.lockstyles.ui.settings.SettingsScreen
import com.thunder.lockstyles.ui.settings.SettingsSection
import com.thunder.lockstyles.ui.settings.WeatherSettingsScreen
import com.thunder.lockstyles.ui.settings.settingsViewModelFactory
import com.thunder.lockstyles.ui.status.StatusScreen
import com.thunder.lockstyles.ui.status.statusViewModelFactory

private val SLIDE_DISTANCE = 30.dp

@Composable
fun AppNavigation(container: AppContainer, wallpaper: ImageBitmap?, depth: DepthLayer?, geometry: ClockGeometry, faceData: FaceData, sampleFaceData: FaceData, openScreens: Boolean = false) {
    val backStack = rememberNavBackStack(if (openScreens) ScreensRoute else HomeRoute) // system app: no root / framework / scope setup, the engine is part of the ROM

    fun reset(route: NavKey) {
        backStack.clear()
        backStack.add(route)
    }

    // opened from Thunder Styles straight on Screens: backing out of the only page closes the app
    val activity = androidx.activity.compose.LocalActivity.current
    fun back() {
        if (backStack.size > 1) backStack.removeLastOrNull() else activity?.finish()
    }

    val slide = with(LocalDensity.current) { SLIDE_DISTANCE.roundToPx() }

    CompositionLocalProvider(
        LocalWallpaper provides wallpaper,
        LocalDepth provides depth,
        LocalClockGeometry provides geometry,
        LocalFaceData provides faceData,
        LocalSampleFaceData provides sampleFaceData
    ) {
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.fillMaxSize(),
            onBack = { back() },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator()
            ),
            transitionSpec = { sharedAxisX(forward = true, slideDistance = slide) },
            popTransitionSpec = { sharedAxisX(forward = false, slideDistance = slide) },
            predictivePopTransitionSpec = { sharedAxisX(forward = false, slideDistance = slide) },
            entryProvider = entryProvider {
                entry<OnboardingRoute> {
                    OnboardingScreen(
                        viewModel = viewModel(factory = onboardingViewModelFactory(container)),
                        onFinished = { reset(HomeRoute) }
                    )
                }
                entry<HomeRoute> {
                    HomeScreen(
                        viewModel = viewModel(factory = homeViewModelFactory(container)),
                        editor = viewModel(factory = editorViewModelFactory(container)),
                        onOpenStatus = { backStack.add(StatusRoute) },
                        onOpenSettings = { backStack.add(SettingsRoute) },
                        onOpenAbout = { backStack.add(AboutRoute) },
                        onOpenScreens = { backStack.add(ScreensRoute) }
                    )
                }
                entry<ScreensRoute> {
                    ScreensScreen(
                        viewModel = viewModel(factory = screensViewModelFactory(container)),
                        onBack = { back() },
                        // Home takes the pending edit request and opens the editor: back to it when it is underneath, else open it on top
                        onEdit = { if (backStack.contains(HomeRoute)) backStack.removeLastOrNull() else backStack.add(HomeRoute) }
                    )
                }
                entry<StatusRoute> {
                    StatusScreen(viewModel(factory = statusViewModelFactory(container)), onBack = { back() })
                }
                entry<SettingsRoute> {
                    SettingsScreen(
                        viewModel = viewModel(factory = settingsViewModelFactory(container)),
                        onOpen = { section ->
                            backStack.add(
                                when (section) {
                                    SettingsSection.DEPTH -> SettingsDepthRoute
                                    SettingsSection.WEATHER -> SettingsWeatherRoute
                                }
                            )
                        },
                        onBack = { back() }
                    )
                }
                entry<SettingsDepthRoute> {
                    DepthSettingsScreen(viewModel(factory = settingsViewModelFactory(container)), onBack = { back() })
                }
                entry<SettingsWeatherRoute> {
                    WeatherSettingsScreen(viewModel(factory = settingsViewModelFactory(container)), onBack = { back() })
                }
                entry<AboutRoute> {
                    AboutScreen(onBack = { back() }, onOpenLicenses = { backStack.add(LicensesRoute) })
                }
                entry<LicensesRoute> {
                    LicensesScreen(viewModel(factory = licensesViewModelFactory(container)), onBack = { back() })
                }
            }
        )
    }
}
