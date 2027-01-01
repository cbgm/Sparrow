package com.cbgm.sparrow.feature.onboarding.presentation

import com.cbgm.sparrow.core.ui.locale.AppLanguage
import com.cbgm.sparrow.core.ui.theme.AppThemeMode
import com.cbgm.sparrow.core.ui.theme.currentAppThemeMode
import com.cbgm.sparrow.feature.messaging.domain.model.ConnectionMode
import com.cbgm.sparrow.feature.messaging.domain.repository.TransportPreferencesRepository
import com.cbgm.sparrow.feature.messaging.domain.usecase.CanConnectWhileClosedUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SetConnectionModeUseCase
import com.cbgm.sparrow.feature.onboarding.device.PermissionRequestResult
import com.cbgm.sparrow.feature.onboarding.presentation.model.OnboardingPage
import com.cbgm.sparrow.feature.onboarding.presentation.model.OnboardingUiEvent
import com.cbgm.sparrow.feature.onboarding.presentation.model.TourStep
import com.cbgm.sparrow.feature.settings.domain.model.BuildInfo
import com.cbgm.sparrow.feature.settings.domain.repository.SettingsRepository
import com.cbgm.sparrow.feature.settings.domain.usecase.GetAppThemeModeUseCase
import com.cbgm.sparrow.feature.settings.domain.usecase.SetAppThemeModeUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Swiping on past a page does what its action would, once; swiping back does nothing. */
@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    private val store = RecordingStore()
    private val settingsRepository = InMemorySettingsRepository()
    private val viewModel by lazy {
        OnboardingViewModel(
            setConnectionMode = SetConnectionModeUseCase(store),
            canConnectWhileClosed = CanConnectWhileClosedUseCase(),
            getAppThemeMode = GetAppThemeModeUseCase(settingsRepository),
            setAppThemeMode = SetAppThemeModeUseCase(settingsRepository)
        )
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theTourIsOfferedOnceTheIdentityExistsAndEndsAfterTheLastStep() {
        viewModel.onUiEvent(OnboardingUiEvent.IdentityCreated)
        assertTrue(viewModel.uiState.value.showsTourIntro)
        assertEquals(null, viewModel.uiState.value.tourStep)

        viewModel.onUiEvent(OnboardingUiEvent.TourStarted)
        assertFalse(viewModel.uiState.value.showsTourIntro)
        assertEquals(TourStep.RING, viewModel.uiState.value.tourStep)

        repeat(TourStep.entries.size - 1) { viewModel.onUiEvent(OnboardingUiEvent.TourNextClicked) }
        assertEquals(TourStep.SWIPE, viewModel.uiState.value.tourStep)
        assertFalse(viewModel.uiState.value.tourFinished)

        viewModel.onUiEvent(OnboardingUiEvent.TourNextClicked)
        assertTrue(viewModel.uiState.value.tourFinished)
    }

    @Test
    fun swipingBackGoesToThePreviousStepButNotBeforeTheFirst() {
        viewModel.onUiEvent(OnboardingUiEvent.IdentityCreated)
        viewModel.onUiEvent(OnboardingUiEvent.TourStarted)
        viewModel.onUiEvent(OnboardingUiEvent.TourNextClicked)
        viewModel.onUiEvent(OnboardingUiEvent.TourBackSwiped)
        assertEquals(TourStep.RING, viewModel.uiState.value.tourStep)

        viewModel.onUiEvent(OnboardingUiEvent.TourBackSwiped)
        assertEquals(TourStep.RING, viewModel.uiState.value.tourStep)
        assertFalse(viewModel.uiState.value.tourFinished)
    }

    @Test
    fun skippingEndsTheTourAtOnce() {
        viewModel.onUiEvent(OnboardingUiEvent.IdentityCreated)
        viewModel.onUiEvent(OnboardingUiEvent.TourSkipped)

        assertTrue(viewModel.uiState.value.tourFinished)
    }

    @Test
    fun choosingAColorSchemeAppliesAndSavesIt() = runBlocking {
        viewModel.onUiEvent(OnboardingUiEvent.ThemeModeChosen(AppThemeMode.DARK))

        assertEquals(AppThemeMode.DARK, viewModel.uiState.value.themeMode)
        assertEquals(AppThemeMode.DARK, currentAppThemeMode.value)
        assertEquals(AppThemeMode.DARK, settingsRepository.getThemeMode().getOrThrow())
    }

    @Test
    fun swipingPastThePermissionsAsksForThemOnce() {
        swipeTo(OnboardingPage.RECEIVING)
        swipeTo(OnboardingPage.PERMISSIONS)
        swipeTo(OnboardingPage.RECEIVING)

        assertEquals(1, viewModel.uiState.value.permissionRequestId)
    }

    @Test
    fun afterAllowSwipingOnDoesNotAskAgain() {
        swipeTo(OnboardingPage.PERMISSIONS)
        viewModel.onUiEvent(OnboardingUiEvent.RequestPermissionsClicked)
        swipeTo(OnboardingPage.RECEIVING)

        assertEquals(1, viewModel.uiState.value.permissionRequestId)
    }

    @Test
    fun swipingPastReceivingSavesThePreselectedAlwaysConnectedAndOpensTheBatteryListOnce() {
        swipeTo(OnboardingPage.PHONE)
        swipeTo(OnboardingPage.RECEIVING)
        swipeTo(OnboardingPage.PHONE)

        assertEquals(listOf(ConnectionMode.ALWAYS_CONNECTED), store.saved)
        assertEquals(1, viewModel.uiState.value.batteryExemptionRequestId)
    }

    @Test
    fun aChosenModeIsNotSavedAgainWhenSwipingOn() {
        swipeTo(OnboardingPage.RECEIVING)
        viewModel.onUiEvent(OnboardingUiEvent.ConnectionModeChosen(ConnectionMode.WHILE_OPEN))
        swipeTo(OnboardingPage.PHONE)

        assertEquals(listOf(ConnectionMode.WHILE_OPEN), store.saved)
        assertEquals(0, viewModel.uiState.value.batteryExemptionRequestId)
    }

    @Test
    fun swipingBackDoesNothing() {
        viewModel.onUiEvent(OnboardingUiEvent.PageShown(OnboardingPage.RECEIVING))
        viewModel.onUiEvent(OnboardingUiEvent.PageShown(OnboardingPage.PERMISSIONS))

        assertEquals(0, viewModel.uiState.value.permissionRequestId)
        assertNull(store.saved.firstOrNull())
    }

    @Test
    fun thePermissionAnswerMovesOnOnlyFromThePermissionsPage() {
        swipeTo(OnboardingPage.PERMISSIONS)
        viewModel.onPermissionsResult(ANSWER)
        assertEquals(OnboardingPage.RECEIVING, viewModel.uiState.value.page)

        swipeTo(OnboardingPage.PHONE)
        viewModel.onPermissionsResult(ANSWER)
        assertEquals(OnboardingPage.PHONE, viewModel.uiState.value.page)
        assertTrue(viewModel.uiState.value.permissionsRequested)
    }

    /** Like a person swiping page by page. */
    private fun swipeTo(page: OnboardingPage) {
        val from = viewModel.uiState.value.page.ordinal
        val steps = if (page.ordinal >= from) from..page.ordinal else from downTo page.ordinal
        steps.forEach { index -> viewModel.onUiEvent(OnboardingUiEvent.PageShown(OnboardingPage.entries[index])) }
    }

    private class RecordingStore : TransportPreferencesRepository {
        val saved = mutableListOf<ConnectionMode>()

        override fun observeCircuitCount(): Flow<Int> = error("Not used")

        override suspend fun setCircuitCount(circuitCount: Int) = error("Not used")

        override fun observeHopCount(): Flow<Int> = error("Not used")

        override suspend fun setHopCount(hopCount: Int) = error("Not used")

        override fun observeDecoyCount(): Flow<Int> = error("Not used")

        override suspend fun setDecoyCount(decoyCount: Int) = error("Not used")

        override fun observeSendsDirectly(): Flow<Boolean> = error("Not used")

        override suspend fun setSendsDirectly(sendsDirectly: Boolean) = error("Not used")

        override fun observePreferredNode(): Flow<String?> = error("Not used")

        override suspend fun setPreferredNode(nodeId: String?) = error("Not used")

        override fun observeConnectionMode(): Flow<ConnectionMode> = emptyFlow()

        override suspend fun setConnectionMode(mode: ConnectionMode) {
            saved += mode
        }
    }

    private companion object {
        val ANSWER =
            PermissionRequestResult(
                contactsGranted = true,
                cameraGranted = true,
                audioGranted = true,
                notificationsGranted = true,
                phoneNumberGranted = false
            )
    }
}

private class InMemorySettingsRepository : SettingsRepository {
    private var language = AppLanguage.fromLanguageTag("en")
    private var themeMode = AppThemeMode.SYSTEM
    private var developerModeEnabled = false

    override suspend fun getLanguage(): Result<AppLanguage> = Result.success(language)

    override suspend fun setLanguage(language: AppLanguage): Result<Unit> = Result.success(Unit).also { this.language = language }

    override suspend fun getThemeMode(): Result<AppThemeMode> = Result.success(themeMode)

    override suspend fun setThemeMode(mode: AppThemeMode): Result<Unit> = Result.success(Unit).also { themeMode = mode }

    override suspend fun isDeveloperModeEnabled(): Result<Boolean> = Result.success(developerModeEnabled)

    override suspend fun setDeveloperModeEnabled(enabled: Boolean): Result<Unit> =
        Result.success(Unit).also { developerModeEnabled = enabled }

    override suspend fun clearLocalData(): Result<Unit> = Result.success(Unit)

    override fun getBuildInfo(): Result<BuildInfo> = Result.success(BuildInfo("test", 1, "test", null))
}
