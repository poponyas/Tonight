package com.example.tonight.navigation

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.example.tonight.R
import com.example.tonight.feature.auth.presentation.navigation.AuthGraph
import com.example.tonight.feature.auth.presentation.navigation.authGraph
import com.example.tonight.feature.auth.presentation.onboarding.OnboardingScreen
import com.example.tonight.feature.auth.presentation.registration.profile.CitySelectionScreen
import com.example.tonight.feature.auth.presentation.session.AuthSessionViewModel
import com.example.tonight.feature.auth.presentation.session.RestoreSessionScreen
import com.example.tonight.feature.auth.presentation.session.messageRes
import com.example.tonight.feature.chat.presentation.ActivityChatRoute
import com.example.tonight.feature.chat.presentation.ActivityChatScreen
import com.example.tonight.feature.chat.presentation.ActivityChatViewModel
import com.example.tonight.feature.feed.presentation.activity_form.ActivityFormScreen
import com.example.tonight.feature.feed.presentation.activity_form.CreateActivityViewModel
import com.example.tonight.feature.feed.presentation.activity_form.EditActivityScreen
import com.example.tonight.feature.feed.presentation.activity_form.EditActivityUiState
import com.example.tonight.feature.feed.presentation.activity_form.EditActivityViewModel
import com.example.tonight.feature.feed.presentation.category.CategoryRoute
import com.example.tonight.feature.feed.presentation.category.CategoryScreen
import com.example.tonight.feature.feed.presentation.category.CategoryViewModel
import com.example.tonight.feature.feed.presentation.feed.ActivityDetailsScreen
import com.example.tonight.feature.feed.presentation.feed.ActivityDetailsViewModel
import com.example.tonight.feature.feed.presentation.feed.FeedScreen
import com.example.tonight.feature.feed.presentation.feed.FeedViewModel
import com.example.tonight.feature.feed.presentation.filters.ActivityDate
import com.example.tonight.feature.feed.presentation.my_activities.MyActivitiesScreen
import com.example.tonight.feature.feed.presentation.my_activities.MyActivitiesViewModel
import com.example.tonight.feature.profile.presentation.edit_interests.EditProfileInterestsScreen
import com.example.tonight.feature.profile.presentation.edit_interests.EditProfileInterestsViewModel
import com.example.tonight.feature.profile.presentation.edit_profile.EditProfileCommand
import com.example.tonight.feature.profile.presentation.edit_profile.EditProfileRoute
import com.example.tonight.feature.profile.presentation.edit_profile.EditProfileScreen
import com.example.tonight.feature.profile.presentation.edit_profile.EditProfileViewModel
import com.example.tonight.feature.profile.presentation.profile.OtherProfileScreen
import com.example.tonight.feature.profile.presentation.profile.ProfileScreen
import com.example.tonight.feature.profile.presentation.profile.ProfileUiState
import com.example.tonight.feature.profile.presentation.profile.ProfileViewModel
import com.example.tonight.feature.statistics.presentation.ActivityStatisticsScreen
import com.example.tonight.feature.statistics.presentation.ActivityStatisticsViewModel
import com.example.tonight.feature.profile.domain.result.ProfileResult
import kotlinx.serialization.Serializable

@Serializable
private data object Onboarding

@Serializable
private data object MainGraph

@Serializable
private data object Feed

@Serializable
private data object MyActivitiesRoute

@Serializable
private data class ActivityStatisticsRoute(val admin: Boolean = false)

@Serializable
private data object StatisticsCityRoute

@Serializable
private data object CreateActivityRoute

@Serializable
private data object CreateActivityCityRoute

@Serializable
private data object FeedCityRoute

@Serializable
data class ActivityDetailsRoute(val activityId: Long)

@Serializable
internal data class EditActivityRoute(val activityId: Long)

@Serializable
private data object EditActivityCityRoute

private const val ACTIVITY_EDIT_SAVED = "activityEditSaved"

@Serializable
private data object ProfileRoute

@Serializable
private data class OtherProfileRoute(val userId: String)

@Serializable
private data object EditProfileInterestsRoute

@Serializable
private data object EditProfileCityRoute

@Composable
fun TonightNavigation(authSessionViewModel: AuthSessionViewModel = hiltViewModel()) {
    val sessionState = authSessionViewModel.uiState.collectAsStateWithLifecycle()
    val accountState = authSessionViewModel.account.collectAsStateWithLifecycle()
    val session = sessionState.value
    if (session.isRestoring || session.restoreError != null) {
        RestoreSessionScreen(
            session,
            onRetry = authSessionViewModel::restore,
            onClearSession = authSessionViewModel::clearLocalSession,
        )
        return
    }

    val account = accountState.value
    val target = when {
        account == null -> AuthGraph
        !account.onboardingComplete -> Onboarding
        else -> MainGraph
    }
    val navController = key("tonight-root-main-graph") { rememberNavController() }
    val startDestination = remember { target }

    val currentDestination = navController.currentBackStackEntryAsState().value?.destination
    val currentTab = when {
        currentDestination?.hasRoute<Feed>() == true -> MainTab.Feed
        currentDestination?.hasRoute<MyActivitiesRoute>() == true -> MainTab.MyActivities
        currentDestination?.hasRoute<ProfileRoute>() == true -> MainTab.Profile
        else -> null
    }

    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (account?.onboardingComplete == true && currentTab != null && !keyboardVisible) {
                TonightBottomBar(
                    selectedTab = currentTab,
                    onTabSelected = { tab ->
                        if (tab != currentTab) {
                            when (tab) {
                                MainTab.Feed -> navController.popBackStack<Feed>(inclusive = false)
                                MainTab.MyActivities -> navController.navigate(MyActivitiesRoute) {
                                    popUpTo<Feed>()
                                    launchSingleTop = true
                                }
                                MainTab.Profile -> navController.navigate(ProfileRoute) {
                                    popUpTo<Feed>()
                                    launchSingleTop = true
                                }
                            }
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
        ) {
            authGraph(navController)
            composable<Onboarding> {
                if (accountState.value?.onboardingComplete == false) {
                    Box(Modifier.fillMaxSize()) {
                        OnboardingScreen(onFinish = authSessionViewModel::finishOnboarding)
                        sessionState.value.actionError?.let { error ->
                            Surface(modifier = Modifier.align(Alignment.TopCenter).safeDrawingPadding()) {
                                Text(
                                    text = stringResource(error.messageRes()),
                                    modifier = Modifier.padding(12.dp),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
            navigation<MainGraph>(startDestination = Feed) {
                composable<Feed> { entry ->
                    val feedAccount = accountState.value
                    if (feedAccount?.onboardingComplete == true) {
                        val userId = feedAccount.userId
                        val canOpenAdmin = remember(userId) { mutableStateOf(false) }
                        LaunchedEffect(entry, userId) {
                            entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                                canOpenAdmin.value = false
                                canOpenAdmin.value = authSessionViewModel.hasAdminAccess(userId)
                            }
                        }
                        val feedViewModel = hiltViewModel<FeedViewModel>()
                        val feedState = feedViewModel.uiState.collectAsStateWithLifecycle().value
                        LifecycleResumeEffect(feedViewModel) {
                            feedViewModel.refreshRecommendationsIfStale()
                            onPauseOrDispose { }
                        }
                        FeedScreen(
                            uiState = feedState,
                            onRetry = feedViewModel::retry,
                            onRetrySection = feedViewModel::retrySection,
                            onRetryRecommendations = feedViewModel::loadRecommendations,
                            onOpenAdminStatistics = if (canOpenAdmin.value) {
                                {
                                    navController.navigate(ActivityStatisticsRoute(admin = true)) { launchSingleTop = true }
                                }
                            } else {
                                null
                            },
                            onCreateActivity = {
                                navController.navigate(CreateActivityRoute) { launchSingleTop = true }
                            },
                            onSearchChanged = feedViewModel::changeSearch,
                            onApplyFilters = feedViewModel::applyFilters,
                            onSelectCity = {
                                navController.navigate(FeedCityRoute) { launchSingleTop = true }
                            },
                            onOpenCategory = { category ->
                                val city = feedState.city
                                val query = feedState.query
                                if (city != null && query != null) {
                                    navController.navigate(
                                        CategoryRoute(
                                            categoryId = category.id,
                                            categoryName = category.name,
                                            cityName = city.name,
                                            cityId = query.cityId,
                                            cityTimeZone = city.timeZone,
                                            search = query.search,
                                            interestId = query.interestId?.toString(),
                                            sort = query.sort,
                                            startsFrom = query.startsFrom,
                                            startsTo = query.startsTo,
                                            interestName = feedState.filters.interest?.name,
                                            relativeDate = when (feedState.filters.date) {
                                                ActivityDate.Today -> "today"
                                                ActivityDate.Weekend -> "weekend"
                                                else -> null
                                            },
                                        )
                                    ) { launchSingleTop = true }
                                }
                            },
                            onActivityClick = { activityId ->
                                navController.navigate(ActivityDetailsRoute(activityId)) {
                                    launchSingleTop = true
                                }
                            },
                        )
                    }
                }
                composable<FeedCityRoute> { entry ->
                    if (accountState.value?.onboardingComplete == true) {
                        val feedEntry = remember(entry) { navController.getBackStackEntry<Feed>() }
                        val viewModel: FeedViewModel = hiltViewModel(feedEntry)
                        val state = viewModel.uiState.collectAsStateWithLifecycle().value
                        CitySelectionScreen(
                            selectedCityId = state.city?.id,
                            onBack = {
                                if (navController.currentBackStackEntry == entry) {
                                    navController.popBackStack()
                                }
                            },
                            onCitySelected = { city ->
                                if (navController.currentBackStackEntry == entry) {
                                    viewModel.selectCity(city)
                                    navController.popBackStack()
                                }
                            },
                        )
                    }
                }
                composable<CategoryRoute> { entry ->
                    if (accountState.value?.onboardingComplete == true) {
                        val viewModel = hiltViewModel<CategoryViewModel>(entry)
                        val state = viewModel.uiState.collectAsStateWithLifecycle().value
                        CategoryScreen(
                            state = state,
                            onBack = {
                                if (navController.currentBackStackEntry == entry) {
                                    navController.popBackStack()
                                }
                            },
                            onRetry = viewModel::retry,
                            onLoadMore = viewModel::loadMore,
                            onSearchChanged = viewModel::changeSearch,
                            onApplyFilters = viewModel::applyFilters,
                            onResetSearchAndFilters = viewModel::resetSearchAndFilters,
                            onActivityClick = { activityId ->
                                navController.navigate(ActivityDetailsRoute(activityId)) {
                                    launchSingleTop = true
                                }
                            },
                        )
                    }
                }
                composable<MyActivitiesRoute> { entry ->
                    if (accountState.value?.onboardingComplete == true) {
                        val viewModel = hiltViewModel<MyActivitiesViewModel>(entry)
                        val state = viewModel.uiState.collectAsStateWithLifecycle().value
                        MyActivitiesScreen(
                            state = state,
                            onScopeSelected = viewModel::selectScope,
                            onActivityClick = { activityId ->
                                navController.navigate(ActivityDetailsRoute(activityId)) {
                                    launchSingleTop = true
                                }
                            },
                            onLoadMore = viewModel::loadMore,
                            onRetry = viewModel::retry,
                            onOpenFeed = { navController.popBackStack<Feed>(inclusive = false) },
                            onOpenStatistics = {
                                navController.navigate(ActivityStatisticsRoute()) { launchSingleTop = true }
                            },
                        )
                    }
                }
                composable<CreateActivityRoute> { entry ->
                    val viewModel = hiltViewModel<CreateActivityViewModel>(entry)
                    val state = viewModel.uiState.collectAsStateWithLifecycle().value
                    val activityId = state.savedActivityId
                    val onBack = {
                        if (!viewModel.uiState.value.isLocked && navController.currentBackStackEntry == entry) {
                            navController.popBackStack()
                        }
                    }

                    BackHandler(enabled = state.isLocked) {}
                    LaunchedEffect(activityId) {
                        if (activityId != null && navController.currentBackStackEntry == entry) {
                            navController.navigate(ActivityDetailsRoute(activityId)) {
                                popUpTo<CreateActivityRoute> { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                    ActivityFormScreen(
                        title = R.string.activity_create_title,
                        submitLabel = R.string.activity_create,
                        state = state,
                        onDraftChange = viewModel::updateDraft,
                        onSelectCity = {
                            if (!viewModel.uiState.value.isLocked && navController.currentBackStackEntry == entry) {
                                navController.navigate(CreateActivityCityRoute) { launchSingleTop = true }
                            }
                        },
                        onRetryCity = viewModel::loadProfileCity,
                        onRetryCategories = viewModel::loadCategories,
                        onRetryInterests = viewModel::retryInterests,
                        onSubmit = viewModel::submit,
                        onBack = onBack,
                    )
                }
                composable<CreateActivityCityRoute> { entry ->
                    val formEntry = remember(entry) { navController.getBackStackEntry<CreateActivityRoute>() }
                    val viewModel = hiltViewModel<CreateActivityViewModel>(formEntry)
                    val state = viewModel.uiState.collectAsStateWithLifecycle().value
                    CitySelectionScreen(
                        selectedCityId = state.draft.city?.id,
                        onBack = {
                            if (navController.currentBackStackEntry == entry) navController.popBackStack()
                        },
                        onCitySelected = { city ->
                            if (navController.currentBackStackEntry == entry) {
                                viewModel.updateDraft { it.copy(city = city) }
                                navController.popBackStack()
                            }
                        },
                    )
                }
                composable<ActivityStatisticsRoute> { entry ->
                    val viewModel = hiltViewModel<ActivityStatisticsViewModel>(entry)
                    val state = viewModel.uiState.collectAsStateWithLifecycle().value
                    ActivityStatisticsScreen(
                        state = state,
                        onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                        onSection = viewModel::selectSection,
                        onMonth = viewModel::changeMonth,
                        onPeriod = viewModel::changePeriod,
                        onSelectCity = {
                            if (navController.currentBackStackEntry == entry) {
                                navController.navigate(StatisticsCityRoute) { launchSingleTop = true }
                            }
                        },
                        onClearCity = { viewModel.selectCity(null) },
                        onRetry = viewModel::retry,
                    )
                }
                composable<StatisticsCityRoute> { entry ->
                    val statisticsEntry = remember(entry) { navController.getBackStackEntry<ActivityStatisticsRoute>() }
                    val viewModel = hiltViewModel<ActivityStatisticsViewModel>(statisticsEntry)
                    val state = viewModel.uiState.collectAsStateWithLifecycle().value
                    CitySelectionScreen(
                        selectedCityId = state.cityId,
                        onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                        onCitySelected = { city ->
                            if (navController.currentBackStackEntry == entry) {
                                viewModel.selectCity(city)
                                navController.popBackStack()
                            }
                        },
                    )
                }
                composable<OtherProfileRoute> {
                    OtherProfileScreen(onBack = { navController.popBackStack() })
                }
                composable<ActivityDetailsRoute> { entry ->
                    val viewModel = hiltViewModel<ActivityDetailsViewModel>(entry)
                    val state = viewModel.uiState.collectAsStateWithLifecycle().value
                    val editSaved = entry.savedStateHandle.getStateFlow(ACTIVITY_EDIT_SAVED, false)
                        .collectAsStateWithLifecycle().value
                    LaunchedEffect(editSaved) {
                        if (editSaved) {
                            viewModel.refreshDetails()
                            entry.savedStateHandle[ACTIVITY_EDIT_SAVED] = false
                        }
                    }

                    val participants = viewModel.participants.collectAsStateWithLifecycle().value
                    ActivityDetailsScreen(
                        state = state,
                        participants = participants,
                        currentUserId = accountState.value?.userId,
                        onBack = {
                            if (navController.currentBackStackEntry == entry) {
                                navController.popBackStack()
                            }
                        },
                        onRetry = viewModel::retryDetails,
                        onRefresh = viewModel::refreshDetails,
                        onOpenChat = { activityId, title ->
                            if (navController.currentBackStackEntry == entry) {
                                navController.navigate(ActivityChatRoute(activityId, title)) { launchSingleTop = true }
                            }
                        },
                        onEdit = { activityId ->
                            if (navController.currentBackStackEntry == entry) {
                                navController.navigate(EditActivityRoute(activityId)) { launchSingleTop = true }
                            }
                        },
                        onOpenProfile = { userId ->
                            if (accountState.value?.userId != null && userId != accountState.value?.userId && navController.currentBackStackEntry == entry) {
                                navController.navigate(OtherProfileRoute(userId.toString())) { launchSingleTop = true }
                            }
                        },
                        onLoadParticipants = viewModel::loadParticipants,
                        onParticipationClick = { viewModel.onParticipationClick(accountState.value?.userId) },
                        onConfirmParticipationChange = {
                            viewModel.confirmParticipationChange(accountState.value?.userId)
                        },
                        onDismissParticipationDialog = viewModel::dismissParticipationDialog,
                        onRequestCancellation = { viewModel.requestCancellation(accountState.value?.userId) },
                        onConfirmCancellation = { viewModel.confirmCancellation(accountState.value?.userId) },
                        onDismissCancellation = viewModel::dismissCancellation,
                    )
                }
                composable<ActivityChatRoute> { entry ->
                    if (accountState.value != null) {
                        val viewModel = hiltViewModel<ActivityChatViewModel>(entry)
                        val state = viewModel.uiState.collectAsStateWithLifecycle().value
                        LifecycleResumeEffect(viewModel) {
                            viewModel.start()
                            onPauseOrDispose { viewModel.stop() }
                        }
                        ActivityChatScreen(
                            title = viewModel.activityTitle,
                            state = state,
                            currentUserId = viewModel.currentUserId,
                            onBack = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                            onReconnect = viewModel::reconnect,
                            onLoadOlder = viewModel::loadOlder,
                            onLoadAuthor = viewModel::loadAuthor,
                            onEditDraft = viewModel::editDraft,
                            onSend = viewModel::send,
                        )
                    }
                }
                composable<EditActivityRoute> { entry ->
                    val viewModel = hiltViewModel<EditActivityViewModel>(entry)
                    val state = viewModel.uiState.collectAsStateWithLifecycle().value
                    val savedActivityId = (state as? EditActivityUiState.Content)?.form?.savedActivityId
                    LaunchedEffect(savedActivityId) {
                        if (savedActivityId != null && navController.currentBackStackEntry == entry) {
                            navController.previousBackStackEntry?.savedStateHandle?.set(ACTIVITY_EDIT_SAVED, true)
                            navController.popBackStack()
                        }
                    }
                    EditActivityScreen(
                        state = state,
                        onDraftChange = viewModel::updateDraft,
                        onSelectCity = {
                            if (navController.currentBackStackEntry == entry) {
                                navController.navigate(EditActivityCityRoute) { launchSingleTop = true }
                            }
                        },
                        onRetryActivity = viewModel::retryActivity,
                        onRetryInterests = viewModel::retryInterests,
                        onSubmit = viewModel::submit,
                        onBack = {
                            if (navController.currentBackStackEntry == entry) navController.popBackStack()
                        },
                    )
                }
                composable<EditActivityCityRoute> { entry ->
                    val formEntry = remember(entry) { navController.getBackStackEntry<EditActivityRoute>() }
                    val viewModel = hiltViewModel<EditActivityViewModel>(formEntry)
                    val state = viewModel.uiState.collectAsStateWithLifecycle().value as? EditActivityUiState.Content
                    CitySelectionScreen(
                        selectedCityId = state?.form?.draft?.city?.id,
                        onBack = {
                            if (navController.currentBackStackEntry == entry) navController.popBackStack()
                        },
                        onCitySelected = { city ->
                            if (navController.currentBackStackEntry == entry) {
                                viewModel.updateDraft { draft ->
                                    if (draft.city?.id == city.id) draft else draft.copy(city = city)
                                }
                                navController.popBackStack()
                            }
                        },
                    )
                }
                composable<ProfileRoute> {
                    if (accountState.value?.onboardingComplete == true) {
                        ProfileScreen(
                            onEditProfile = { profile ->
                                navController.navigate(
                                    EditProfileRoute(
                                        name = profile.displayName,
                                        cityId = profile.city.id,
                                        cityName = profile.city.name,
                                        regionName = profile.city.regionName,
                                        bio = profile.bio.orEmpty(),
                                    ),
                                ) {
                                    launchSingleTop = true
                                }
                            },
                            onEditInterests = {
                                navController.navigate(EditProfileInterestsRoute) { launchSingleTop = true }
                            },
                            modifier = Modifier.safeDrawingPadding(),
                        )
                    }
                }
                composable<EditProfileRoute> { entry ->
                    if (accountState.value?.onboardingComplete == true) {
                        val viewModel: EditProfileViewModel = hiltViewModel(entry)
                        val state = viewModel.uiState.collectAsStateWithLifecycle().value
                        val profileEntry = remember(entry) {
                            navController.getBackStackEntry<ProfileRoute>()
                        }
                        val profileViewModel: ProfileViewModel = hiltViewModel(profileEntry)

                        val feedEntry = remember(entry) { navController.getBackStackEntry<Feed>() }
                        val feedViewModel = hiltViewModel<FeedViewModel>(feedEntry)

                        val onBack: () -> Unit = {
                            if (navController.currentBackStackEntry == entry && !viewModel.uiState.value.isSaving) {
                                if (viewModel.uiState.value.avatarNeedsRefresh) profileViewModel.loadProfile()
                                navController.popBackStack()
                            }
                        }
                        BackHandler(enabled = state.isSaving || state.avatarNeedsRefresh, onBack = onBack)
                        LaunchedEffect(state.persistedProfile, state.savedProfile) {
                            val savedProfile = state.savedProfile
                            val updatedProfile = savedProfile ?: state.persistedProfile
                            if (updatedProfile != null && navController.currentBackStackEntry == entry) {
                                profileViewModel.applySavedProfile(updatedProfile)
                                feedViewModel.onProfileCityChanged(updatedProfile.city)
                                if (savedProfile != null) navController.popBackStack()
                            }
                        }
                        val photoPicker = rememberLauncherForActivityResult(
                            ActivityResultContracts.PickVisualMedia(),
                        ) { uri ->
                            if (uri != null) {
                                viewModel.processCommand(EditProfileCommand.SelectPhoto(uri))
                            }
                        }
                        val profileState = profileViewModel.uiState.collectAsStateWithLifecycle().value
                        val currentProfile = (profileState as? ProfileUiState.Success)?.profile
                        val deleting = profileViewModel.deleting.collectAsStateWithLifecycle().value
                        val deleteError = profileViewModel.deleteError.collectAsStateWithLifecycle().value
                        EditProfileScreen(
                            onLogout = authSessionViewModel::logout,
                            onDeleteAccount = profileViewModel::deleteAccount,
                            isAccountActionWorking = deleting || sessionState.value.isWorking,
                            accountError = when (deleteError) {
                                ProfileResult.Error.ActiveOrganizedActivity -> stringResource(R.string.profile_delete_active_activity)
                                null -> sessionState.value.actionError?.let { stringResource(it.messageRes()) }
                                else -> stringResource(R.string.profile_delete_error)
                            },
                            name = state.name,
                            cityName = state.city.name,
                            bio = state.bio,
                            onNameChange = { viewModel.processCommand(EditProfileCommand.InputName(it)) },
                            onBioChange = { viewModel.processCommand(EditProfileCommand.InputBio(it)) },
                            onBackClick = onBack,
                            onEditAvatar = {
                                if (!viewModel.uiState.value.isSaving) {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                }
                            },
                            onSelectCity = {
                                if (!viewModel.uiState.value.isSaving) {
                                    navController.navigate(EditProfileCityRoute) { launchSingleTop = true }
                                }
                            },
                            onSave = { viewModel.processCommand(EditProfileCommand.Save(currentProfile)) },
                            isSaveEnabled = viewModel.canSave(state),
                            isSaving = state.isSaving,
                            saveError = state.saveError,
                            photoUri = state.selectedPhotoUri,
                            avatarUrl = currentProfile?.avatarUrl,
                            onToggleAvatarRemoval = if (currentProfile?.avatarUrl != null || state.avatarNeedsRefresh) {
                                { viewModel.processCommand(EditProfileCommand.ToggleAvatarRemoval) }
                            } else null,
                            removeAvatarOnSave = state.removeAvatarOnSave,
                            avatarDeleteError = state.avatarDeleteError,
                            avatarError = state.avatarError,
                            avatarRefreshFailed = state.avatarRefreshFailed,
                        )
                    }
                }
                composable<EditProfileCityRoute> { entry ->
                    if (accountState.value?.onboardingComplete == true) {
                        val editEntry = remember(entry) {
                            navController.getBackStackEntry<EditProfileRoute>()
                        }
                        val viewModel: EditProfileViewModel = hiltViewModel(editEntry)
                        val state = viewModel.uiState.collectAsStateWithLifecycle().value
                        CitySelectionScreen(
                            selectedCityId = state.city.id,
                            onBack = {
                                if (navController.currentBackStackEntry == entry) {
                                    navController.popBackStack()
                                }
                            },
                            onCitySelected = { city ->
                                if (navController.currentBackStackEntry == entry) {
                                    viewModel.processCommand(EditProfileCommand.UpdateCity(city))
                                    navController.popBackStack()
                                }
                            },
                        )
                    }
                }
                composable<EditProfileInterestsRoute> { entry ->
                    if (accountState.value?.onboardingComplete == true) {
                        val profileEntry = remember(entry) {
                            navController.getBackStackEntry<ProfileRoute>()
                        }
                        val profileViewModel: ProfileViewModel = hiltViewModel(profileEntry)
                        val profileState = profileViewModel.uiState.collectAsStateWithLifecycle().value
                        val viewModel: EditProfileInterestsViewModel = hiltViewModel(entry)
                        val state = viewModel.uiState.collectAsStateWithLifecycle().value

                        LaunchedEffect(profileState) {
                            when (profileState) {
                                is ProfileUiState.Success -> viewModel.initialize(profileState.profile.interests)
                                ProfileUiState.Error -> if (navController.currentBackStackEntry == entry) {
                                    navController.popBackStack()
                                }
                                ProfileUiState.Loading -> Unit
                            }
                        }
                        LaunchedEffect(state?.savedInterests) {
                            val interests = state?.savedInterests ?: return@LaunchedEffect
                            if (navController.currentBackStackEntry == entry) {
                                profileViewModel.applySavedInterests(interests)
                                navController.popBackStack()
                            }
                        }

                        if (state == null) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        } else {
                            EditProfileInterestsScreen(
                                state = state,
                                onToggle = viewModel::toggle,
                                onSave = viewModel::save,
                                onBack = {
                                    if (navController.currentBackStackEntry == entry &&
                                        viewModel.uiState.value?.isSaving != true
                                    ) {
                                        navController.popBackStack()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(target) {
        val alreadyInTarget = navController.currentDestination?.hierarchy?.any { it.hasRoute(target::class) }
        if (alreadyInTarget != true) {
            navController.navigate(target) {
                popUpTo(navController.graph.id)
                launchSingleTop = true
            }
        }
    }
}
