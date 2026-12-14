package app.tostrr.testing

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import app.tostrr.domain.appearance.usecase.ObserveThemeModeUseCase
import app.tostrr.domain.appearance.usecase.SetThemeModeUseCase
import app.tostrr.domain.auth.usecase.CompleteLoginUseCase
import app.tostrr.domain.auth.usecase.LoadTeslaAccountUseCase
import app.tostrr.domain.auth.usecase.LogoutUseCase
import app.tostrr.domain.auth.usecase.ObserveLoggedInUseCase
import app.tostrr.domain.auth.usecase.ObserveTeslaAccountUseCase
import app.tostrr.domain.auth.usecase.StartLoginUseCase
import app.tostrr.domain.checklist.usecase.AnswerChecklistQuestionUseCase
import app.tostrr.domain.checklist.usecase.CreateChecklistPhotoFileUseCase
import app.tostrr.domain.checklist.usecase.CreateChecklistReportUseCase
import app.tostrr.domain.checklist.usecase.DeleteChecklistPhotoUseCase
import app.tostrr.domain.checklist.usecase.DeleteChecklistUseCase
import app.tostrr.domain.checklist.usecase.ExtendChecklistUseCase
import app.tostrr.domain.checklist.usecase.ImportChecklistPhotoUseCase
import app.tostrr.domain.checklist.usecase.LockChecklistUseCase
import app.tostrr.domain.checklist.usecase.MoveChecklistUseCase
import app.tostrr.domain.checklist.usecase.ObserveChecklistModelUseCase
import app.tostrr.domain.checklist.usecase.ObserveChecklistUseCase
import app.tostrr.domain.checklist.usecase.ReopenChecklistUseCase
import app.tostrr.domain.checklist.usecase.StartChecklistUseCase
import app.tostrr.domain.checklist.usecase.UpdateChecklistAnswerUseCase
import app.tostrr.domain.deliverycenter.DeliveryCenter
import app.tostrr.domain.deliverycenter.usecase.FindDeliveryCenterUseCase
import app.tostrr.domain.vin.usecase.DecodeVinUseCase
import app.tostrr.domain.layout.usecase.MoveDetailBlockUseCase
import app.tostrr.domain.layout.usecase.ObserveDetailLayoutUseCase
import app.tostrr.domain.layout.usecase.ResetDetailLayoutUseCase
import app.tostrr.domain.layout.usecase.ToggleDetailBlockExpandedUseCase
import app.tostrr.domain.layout.usecase.ToggleDetailBlockUseCase
import app.tostrr.domain.notification.usecase.ObserveLiveUpdatePromotionUseCase
import app.tostrr.domain.notification.usecase.ObserveNotificationSettingsUseCase
import app.tostrr.domain.notification.usecase.RecheckLiveUpdatePromotionUseCase
import app.tostrr.domain.notification.usecase.SetLiveUpdateModeUseCase
import app.tostrr.domain.notification.usecase.SetNotificationEnabledUseCase
import app.tostrr.domain.onboarding.usecase.CompleteOnboardingUseCase
import app.tostrr.domain.onboarding.usecase.ObserveOnboardingDoneUseCase
import app.tostrr.domain.order.usecase.ExportOrderUseCase
import app.tostrr.domain.order.usecase.ObserveOptionCodesUseCase
import app.tostrr.domain.order.usecase.ObserveOrderHistoryUseCase
import app.tostrr.domain.order.usecase.ObserveOrdersSyncingUseCase
import app.tostrr.domain.order.usecase.ObserveOrdersUseCase
import app.tostrr.domain.order.usecase.RefreshOrdersUseCase
import app.tostrr.domain.shipping.usecase.ObserveShipSnapshotUseCase
import app.tostrr.domain.sync.usecase.ObserveSyncSettingsUseCase
import app.tostrr.domain.sync.usecase.SetAutoSyncUseCase
import app.tostrr.domain.sync.usecase.SetSyncIntervalUseCase
import app.tostrr.domain.sync.usecase.StartBackgroundSyncUseCase
import app.tostrr.domain.update.usecase.CheckForUpdateNowUseCase
import app.tostrr.domain.update.usecase.CheckForUpdateUseCase
import app.tostrr.domain.update.usecase.DownloadUpdateUseCase
import app.tostrr.domain.update.usecase.ObserveAvailableUpdateUseCase
import app.tostrr.domain.update.usecase.ObserveUpdateToOfferUseCase
import app.tostrr.domain.update.usecase.SkipUpdateUseCase
import app.tostrr.ui.MainViewModel
import app.tostrr.ui.onboarding.OnboardingViewModel
import app.tostrr.ui.checklist.ChecklistViewModel
import app.tostrr.ui.detail.DetailViewModel
import app.tostrr.ui.login.LoginViewModel
import app.tostrr.ui.orders.OrdersViewModel
import app.tostrr.ui.navigation.Screen
import app.tostrr.ui.settings.SettingsViewModel
import app.tostrr.ui.ship.ShipViewModel
import app.tostrr.ui.update.UpdateViewModel
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * The app's real ViewModels and use cases, wired by hand on top of the fakes as Koin would: what a test changes in a
 * fake reaches the screen through the same use cases as in the app.
 */
class TestGraph(
    /** Where the first sync after login runs; a test scope makes it run before the test checks. */
    private val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
) {
    val auth = FakeAuthRepository()
    val scheduler = FakeSyncScheduler()
    val syncSettings = FakeSyncSettingsRepository()
    val appearance = FakeAppearanceRepository()
    val notificationSettings = FakeNotificationSettingsRepository()
    val liveUpdates = FakeLiveUpdatePublisher()
    val onboarding = FakeOnboardingRepository()
    val account = FakeAccountRepository()
    val updates = FakeUpdateRepository()
    val orders = FakeOrderRepository()
    val options = FakeOptionRepository()
    val deliveryCenters = mutableListOf<DeliveryCenter>()
    val layout = FakeDetailLayoutRepository()
    val ships = FakeShipTrackingRepository()
    val vinCodes = FakeVinCodeRepository()
    val checklists = FakeChecklistRepository(Files.createTempDirectory("photos").toFile())
    val reports = FakeChecklistReportWriter(Files.createTempDirectory("reports").toFile())
    val exports = FakeOrderExportWriter(Files.createTempDirectory("exports").toFile())

    private val startBackgroundSync get() = StartBackgroundSyncUseCase(auth, scheduler, syncSettings)
    private val logout get() = LogoutUseCase(auth, scheduler, orders, account)

    fun mainViewModel() = MainViewModel(
        ObserveLoggedInUseCase(auth),
        ObserveOrdersUseCase(orders),
        ObserveThemeModeUseCase(appearance),
        ObserveUpdateToOfferUseCase(updates),
        ObserveOnboardingDoneUseCase(onboarding),
        CheckForUpdateUseCase(updates),
    )

    fun onboardingViewModel() = OnboardingViewModel(
        ObserveLiveUpdatePromotionUseCase(liveUpdates),
        RecheckLiveUpdatePromotionUseCase(liveUpdates),
        CompleteOnboardingUseCase(onboarding),
    )

    fun updateViewModel() = UpdateViewModel(
        ObserveAvailableUpdateUseCase(updates),
        DownloadUpdateUseCase(updates),
        SkipUpdateUseCase(updates),
    )

    fun loginViewModel() = LoginViewModel(
        ObserveLoggedInUseCase(auth),
        StartLoginUseCase(auth),
        CompleteLoginUseCase(auth, startBackgroundSync),
        RefreshOrdersUseCase(orders),
        appScope,
    )

    fun ordersViewModel() = OrdersViewModel(
        ObserveOrdersUseCase(orders),
        ObserveOrdersSyncingUseCase(orders),
        RefreshOrdersUseCase(orders),
        logout,
    )

    fun detailViewModel(reference: String) = DetailViewModel(
        reference,
        ObserveOrdersUseCase(orders),
        ObserveOrderHistoryUseCase(orders),
        ObserveOptionCodesUseCase(options),
        ObserveChecklistUseCase(checklists),
        ObserveDetailLayoutUseCase(layout),
        ObserveShipSnapshotUseCase(ships),
        FindDeliveryCenterUseCase(FakeDeliveryCenterRepository(deliveryCenters)),
        DecodeVinUseCase(vinCodes),
        MoveDetailBlockUseCase(layout),
        ToggleDetailBlockUseCase(layout),
        ResetDetailLayoutUseCase(layout),
        ToggleDetailBlockExpandedUseCase(layout),
        ExportOrderUseCase(orders, exports),
        Dispatchers.Unconfined,
    )

    fun shipViewModel(key: Screen.Ship) = ShipViewModel(key, ObserveOrdersUseCase(orders), ObserveShipSnapshotUseCase(ships), Dispatchers.Unconfined)

    fun checklistViewModel(reference: String, context: Context, handle: SavedStateHandle = SavedStateHandle()) =
        ChecklistViewModel(
            reference,
            context,
            handle,
            ObserveChecklistUseCase(checklists),
            ObserveChecklistModelUseCase(orders),
            StartChecklistUseCase(checklists, orders),
            ExtendChecklistUseCase(checklists),
            MoveChecklistUseCase(checklists),
            ReopenChecklistUseCase(checklists),
            AnswerChecklistQuestionUseCase(checklists),
            UpdateChecklistAnswerUseCase(checklists),
            DeleteChecklistUseCase(checklists),
            CreateChecklistPhotoFileUseCase(checklists),
            ImportChecklistPhotoUseCase(checklists),
            DeleteChecklistPhotoUseCase(checklists),
            LockChecklistUseCase(checklists),
            CreateChecklistReportUseCase(checklists, orders, reports),
        )

    fun settingsViewModel() = SettingsViewModel(
        ObserveThemeModeUseCase(appearance),
        ObserveSyncSettingsUseCase(syncSettings),
        ObserveNotificationSettingsUseCase(notificationSettings),
        ObserveTeslaAccountUseCase(account),
        ObserveAvailableUpdateUseCase(updates),
        ObserveLiveUpdatePromotionUseCase(liveUpdates),
        LoadTeslaAccountUseCase(auth, account),
        SetThemeModeUseCase(appearance),
        SetAutoSyncUseCase(syncSettings, startBackgroundSync),
        SetSyncIntervalUseCase(syncSettings, startBackgroundSync),
        SetNotificationEnabledUseCase(notificationSettings),
        SetLiveUpdateModeUseCase(notificationSettings),
        logout,
        CheckForUpdateNowUseCase(updates),
        RecheckLiveUpdatePromotionUseCase(liveUpdates),
    )
}
