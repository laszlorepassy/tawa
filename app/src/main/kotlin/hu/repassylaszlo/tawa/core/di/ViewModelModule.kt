package hu.repassylaszlo.tawa.core.di

import androidx.lifecycle.ViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityComponent
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap
import hu.repassylaszlo.tawa.core.ui.FirstRunGateViewModel
import hu.repassylaszlo.tawa.onboarding.OnboardingViewModel
import hu.repassylaszlo.tawa.portability.AutoBackupViewModel
import hu.repassylaszlo.tawa.portability.DataPortabilityViewModel
import hu.repassylaszlo.tawa.portability.MarkdownExportViewModel
import hu.repassylaszlo.tawa.practice.PracticeEditorViewModel
import hu.repassylaszlo.tawa.practice.PracticeListViewModel
import hu.repassylaszlo.tawa.reminding.SittingSettingsViewModel
import hu.repassylaszlo.tawa.reminding.SittingViewModel
import hu.repassylaszlo.tawa.sync.SyncViewModel
import hu.repassylaszlo.tawa.tracking.MantrasViewModel
import hu.repassylaszlo.tawa.tracking.PracticesTodayViewModel
import hu.repassylaszlo.tawa.tracking.StatisticsViewModel
import hu.repassylaszlo.tawa.tracking.TodayViewModel
import hu.repassylaszlo.tawa.update.UpdateViewModel

/** The shared ViewModels, for `HiltViewModelFactory`. */
@Module
@InstallIn(ActivityComponent::class)
@Suppress("TooManyFunctions") // One for each ViewModel.
interface ViewModelModule {
    @Binds
    @IntoMap
    @ClassKey(AutoBackupViewModel::class)
    fun bindAutoBackupViewModel(impl: AutoBackupViewModel): ViewModel

    @Binds
    @IntoMap
    @ClassKey(DataPortabilityViewModel::class)
    fun bindDataPortabilityViewModel(impl: DataPortabilityViewModel): ViewModel

    @Binds
    @IntoMap
    @ClassKey(FirstRunGateViewModel::class)
    fun bindFirstRunGateViewModel(impl: FirstRunGateViewModel): ViewModel

    @Binds
    @IntoMap
    @ClassKey(MantrasViewModel::class)
    fun bindMantrasViewModel(impl: MantrasViewModel): ViewModel

    @Binds
    @IntoMap
    @ClassKey(MarkdownExportViewModel::class)
    fun bindMarkdownExportViewModel(impl: MarkdownExportViewModel): ViewModel

    @Binds
    @IntoMap
    @ClassKey(OnboardingViewModel::class)
    fun bindOnboardingViewModel(impl: OnboardingViewModel): ViewModel

    @Binds
    @IntoMap
    @ClassKey(PracticeEditorViewModel::class)
    fun bindPracticeEditorViewModel(impl: PracticeEditorViewModel): ViewModel

    @Binds
    @IntoMap
    @ClassKey(PracticeListViewModel::class)
    fun bindPracticeListViewModel(impl: PracticeListViewModel): ViewModel

    @Binds
    @IntoMap
    @ClassKey(PracticesTodayViewModel::class)
    fun bindPracticesTodayViewModel(impl: PracticesTodayViewModel): ViewModel

    @Binds
    @IntoMap
    @ClassKey(SittingSettingsViewModel::class)
    fun bindSittingSettingsViewModel(impl: SittingSettingsViewModel): ViewModel

    @Binds
    @IntoMap
    @ClassKey(SittingViewModel::class)
    fun bindSittingViewModel(impl: SittingViewModel): ViewModel

    @Binds
    @IntoMap
    @ClassKey(StatisticsViewModel::class)
    fun bindStatisticsViewModel(impl: StatisticsViewModel): ViewModel

    @Binds
    @IntoMap
    @ClassKey(SyncViewModel::class)
    fun bindSyncViewModel(impl: SyncViewModel): ViewModel

    @Binds
    @IntoMap
    @ClassKey(TodayViewModel::class)
    fun bindTodayViewModel(impl: TodayViewModel): ViewModel

    @Binds
    @IntoMap
    @ClassKey(UpdateViewModel::class)
    fun bindUpdateViewModel(impl: UpdateViewModel): ViewModel
}
