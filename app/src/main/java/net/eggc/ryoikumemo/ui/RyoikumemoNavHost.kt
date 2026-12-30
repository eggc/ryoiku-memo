package net.eggc.ryoikumemo.ui

import android.app.Activity
import android.content.Intent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.eggc.ryoikumemo.AppContainer
import net.eggc.ryoikumemo.AuthActivity
import net.eggc.ryoikumemo.ui.feature.graph.createGraphPdf
import net.eggc.ryoikumemo.ui.feature.memo.MemoScreen
import net.eggc.ryoikumemo.ui.feature.memo.MemoViewModel
import net.eggc.ryoikumemo.ui.feature.note.NoteScreen
import net.eggc.ryoikumemo.ui.feature.note.NoteViewModel
import net.eggc.ryoikumemo.ui.feature.review.ReviewScreen
import net.eggc.ryoikumemo.ui.feature.review.ReviewViewModel
import net.eggc.ryoikumemo.ui.feature.settings.PrivacyPolicyScreen
import net.eggc.ryoikumemo.ui.feature.settings.SettingsScreen
import net.eggc.ryoikumemo.ui.feature.settings.SettingsViewModel
import net.eggc.ryoikumemo.ui.feature.settings.TermsScreen
import net.eggc.ryoikumemo.ui.feature.stamp.StampAddScreen
import net.eggc.ryoikumemo.ui.feature.stamp.StampAddViewModel
import net.eggc.ryoikumemo.ui.feature.stamp.StampEditScreen
import net.eggc.ryoikumemo.ui.feature.stamp.StampEditTarget
import net.eggc.ryoikumemo.ui.feature.stamp.StampEditViewModel
import net.eggc.ryoikumemo.ui.feature.task.TaskScreen
import net.eggc.ryoikumemo.ui.feature.task.TaskViewModel
import net.eggc.ryoikumemo.ui.feature.timeline.TimelineScreen
import net.eggc.ryoikumemo.ui.feature.timeline.TimelineViewModel
import net.eggc.ryoikumemo.ui.feature.timer.TimerScreen
import net.eggc.ryoikumemo.ui.feature.tools.ToolsScreen

/** 画面の一覧。各画面の ViewModel は、その画面が戻る先に残っている間だけ生きる */
@Composable
fun RyoikumemoNavHost(
    navController: NavHostController,
    mainViewModel: MainViewModel,
    container: AppContainer,
    screenModifier: Modifier,
) {
    val context = LocalContext.current
    val currentNote = container.noteSession.currentNote
    val selectedMonth by mainViewModel.selectedMonth.collectAsState()

    fun navigateTo(destination: AppDestinations) = mainViewModel.navigateTo(destination.route)
    fun editStamp(target: StampEditTarget) = mainViewModel.navigateTo(StampEditRoute.of(target))
    fun openAuth(linksGoogleAccount: Boolean) {
        val intent = Intent(context, AuthActivity::class.java)
        if (linksGoogleAccount) intent.putExtra(AuthActivity.EXTRA_LINK_GOOGLE_ACCOUNT, true)
        context.startActivity(intent)
        if (!linksGoogleAccount) (context as? Activity)?.finish()
    }

    NavHost(
        navController = navController,
        startDestination = AppDestinations.TIMELINE.route,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
    ) {
        composable(AppDestinations.TIMELINE.route) {
            TimelineScreen(
                modifier = screenModifier,
                viewModel = viewModel {
                    TimelineViewModel(container.timelineRepository, container.appPreferences, currentNote)
                },
                currentMonth = selectedMonth,
                onMonthChange = mainViewModel::setMonth,
                onCopyStampClick = { editStamp(StampEditTarget.Copy(it)) },
                onEditStampClick = { editStamp(StampEditTarget.Edit(it)) },
                onAddStampClick = { navigateTo(AppDestinations.STAMP_ADD) },
            )
        }

        composable(AppDestinations.STAMP_ADD.route) {
            StampAddScreen(
                modifier = screenModifier,
                viewModel = viewModel {
                    StampAddViewModel(container.timelineRepository, container.appPreferences, currentNote)
                },
                onBack = mainViewModel::navigateBack,
                onStampSelected = { editStamp(StampEditTarget.Add(it, "", System.currentTimeMillis())) },
                onShortcutSelected = { editStamp(StampEditTarget.Add(it.type, it.note, it.timestamp)) },
            )
        }

        composable(AppDestinations.EDIT_STAMP.route, StampEditRoute.arguments) { entry ->
            StampEditScreen(
                viewModel = viewModel {
                    val target = StampEditRoute.targetOf(entry.arguments!!)
                    StampEditViewModel(target, container.timelineRepository, currentNote)
                },
                onUnsavedChangesChange = mainViewModel::setUnsavedChanges,
                onBack = mainViewModel::navigateBack,
                onSaved = { navigateTo(AppDestinations.TIMELINE) },
            )
        }

        composable(AppDestinations.TOOLS.route) {
            ToolsScreen(
                modifier = screenModifier,
                onTaskClick = { navigateTo(AppDestinations.TASK) },
                onMemoClick = { navigateTo(AppDestinations.MEMO) },
                onSleepGraphClick = { navigateTo(AppDestinations.REVIEW) },
                onTimerClick = { navigateTo(AppDestinations.TIMER) },
            )
        }

        composable(AppDestinations.TIMER.route) { TimerScreen(modifier = screenModifier) }

        composable(AppDestinations.MEMO.route) {
            MemoScreen(
                modifier = screenModifier,
                viewModel = viewModel {
                    MemoViewModel(createSavedStateHandle(), container.memoRepository, currentNote)
                },
                onUnsavedChangesChange = mainViewModel::setUnsavedChanges,
                requestLeave = mainViewModel::requestLeave,
            )
        }

        composable(AppDestinations.TASK.route) {
            TaskScreen(
                modifier = screenModifier,
                viewModel = viewModel { TaskViewModel(container.taskRepository, currentNote) },
            )
        }

        composable(AppDestinations.REVIEW.route) {
            ReviewScreen(
                modifier = screenModifier,
                viewModel = viewModel {
                    ReviewViewModel(
                        container.timelineRepository,
                        container.roomClimateRepository,
                        container.appPreferences,
                        currentNote,
                        createPdf = { month, items, types ->
                            withContext(Dispatchers.IO) { createGraphPdf(container.cacheDir, month, items, types) }
                        },
                    )
                },
                currentMonth = selectedMonth,
                onMonthChange = mainViewModel::setMonth,
            )
        }

        composable(AppDestinations.NOTE.route) {
            NoteScreen(
                modifier = screenModifier,
                viewModel = viewModel {
                    NoteViewModel(container.noteRepository, container.noteSession, container.authRepository)
                },
                onNoteSelected = { navigateTo(AppDestinations.TIMELINE) },
            )
        }

        composable(AppDestinations.SETTINGS.route) {
            val viewModel = viewModel {
                SettingsViewModel(
                    container.authRepository,
                    container.noteSession.notes,
                    exportCsv = container.csvExportManager::exportCsv,
                    importCsv = container.csvImportManager::importCsv,
                    importSwitchBotCsv = container.switchBotImportManager::importCsv,
                )
            }
            SettingsScreen(
                modifier = screenModifier,
                viewModel = viewModel,
                onLogoutClick = {
                    viewModel.signOut()
                    openAuth(linksGoogleAccount = false)
                },
                onLoginClick = { openAuth(linksGoogleAccount = false) },
                onLinkGoogleAccountClick = { openAuth(linksGoogleAccount = true) },
                onTermsClick = { navigateTo(AppDestinations.TERMS) },
                onPrivacyPolicyClick = { navigateTo(AppDestinations.PRIVACY_POLICY) },
            )
        }

        composable(AppDestinations.TERMS.route) {
            TermsScreen(modifier = screenModifier, onNavigateUp = mainViewModel::navigateBack)
        }

        composable(AppDestinations.PRIVACY_POLICY.route) {
            PrivacyPolicyScreen(modifier = screenModifier, onNavigateUp = mainViewModel::navigateBack)
        }
    }

    // NavHost が経路を登録した後でないと移動できない
    LaunchedEffect(navController) {
        mainViewModel.navigation.collect(navController::execute)
    }
}
