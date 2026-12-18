package com.example.tonight.feature.profile.presentation.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.tonight.R
import com.example.tonight.feature.catalog.domain.model.City
import com.example.tonight.feature.catalog.domain.model.Interest
import com.example.tonight.feature.profile.domain.model.Profile
import com.example.tonight.feature.profile.presentation.components.ProfileAvatar
import com.example.tonight.navigation.MainTab
import com.example.tonight.navigation.TonightBottomBar
import com.example.tonight.ui.theme.TonightTheme
import java.util.UUID

@Composable
fun ProfileScreen(
    onEditProfile: (Profile) -> Unit,
    onEditInterests: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val uiState = viewModel.uiState.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        ProfileContent(
            state = uiState.value,
            onEditProfile = onEditProfile,
            onEditInterests = onEditInterests,
            onAvatarError = { viewModel.processCommand(ProfileCommand.RefreshAvatarLink(it)) },
            onRetry = { viewModel.processCommand(ProfileCommand.LoadProfile) },
            modifier = Modifier.weight(1f),
        )

    }
}

@Composable
private fun ProfileContent(
    state: ProfileUiState,
    onEditProfile: (Profile) -> Unit,
    onEditInterests: () -> Unit,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    onAvatarError: ((String) -> Unit)? = null,
) {
    when (state) {
        ProfileUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        ProfileUiState.Error -> Box(modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.profile_load_error), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onRetry) { Text(stringResource(R.string.feed_retry)) }
            }
        }
        is ProfileUiState.Success -> Column(
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            val profile = state.profile
            Box(modifier = Modifier.fillMaxWidth()) {
                ProfileInfo(
                    displayName = profile.displayName,
                    cityName = profile.city.name,
                    bio = profile.bio,
                    avatarUrl = profile.avatarUrl,
                    onAvatarError = onAvatarError,
                )
                IconButton(
                    onClick = { onEditProfile(profile) },
                    modifier = Modifier.align(Alignment.TopEnd).size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.profile_settings),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            ProfileInterests(
                interests = profile.interests,
                onEditInterests = onEditInterests,
            )
        }
    }
}

@Composable
fun ProfileInfo(
    displayName: String,
    cityName: String,
    bio: String?,
    modifier: Modifier = Modifier,
    avatarUrl: String? = null,
    showEmptyBio: Boolean = true,
    onAvatarError: ((String) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ProfileAvatar(
                displayName = displayName,
                imageSource = avatarUrl,
                onImageError = onAvatarError,
                initialStyle = typography.headlineSmall.copy(fontSize = 60.sp, lineHeight = 68.sp),
                modifier = Modifier.size(160.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = displayName,
                modifier = Modifier.fillMaxWidth(),
                style = typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = colors.onSurfaceVariant,
                )
                Text(
                    text = cityName,
                    style = typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (showEmptyBio || !bio.isNullOrBlank()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.profile_about_title),
                style = typography.headlineSmall.copy(
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                ),
            )
            Text(
                text = bio?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.profile_about_empty),
                style = typography.bodyLarge.copy(lineHeight = 22.sp),
                color = if (bio.isNullOrBlank()) {
                    colors.onSurfaceVariant
                } else {
                    colors.onSurface
                },
            )
        }
    }
}

@Composable
fun ProfileInterests(
    interests: List<Interest>,
    onEditInterests: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.profile_interests_title),
                style = typography.headlineSmall.copy(
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                ),
            )
            if (onEditInterests != null) TextButton(onClick = onEditInterests) {
                Text(
                    text = stringResource(R.string.profile_interests_edit),
                    style = typography.labelMedium,
                )
            }
        }

        if (interests.isEmpty()) {
            Text(
                text = stringResource(R.string.profile_interests_empty),
                style = typography.bodyMedium.copy(lineHeight = 22.sp),
                color = colors.onSurfaceVariant,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                interests.forEach { interest ->
                    Surface(
                        shape = CircleShape,
                        color = colors.tertiaryContainer,
                        contentColor = colors.onTertiaryContainer,
                    ) {
                        Text(
                            text = interest.name,
                            modifier = Modifier.padding(
                                horizontal = 12.dp,
                                vertical = 6.dp,
                            ),
                            style = typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ProfilePreview() {
    val profile = Profile(
        userId = UUID(0L, 1L),
        displayName = "Тарас",
        city = City(id = 1L, name = "Казань", regionName = "Татарстан"),
        bio = "Люблю играть в игры и настолки. переехал недавно. люблю танцы",
        interests = listOf(
            Interest(id = 1L, categoryId = 1L, name = "Настольные игры", isActive = true),
            Interest(id = 2L, categoryId = 2L, name = "Велосипед", isActive = true),
            Interest(id = 3L, categoryId = 3L, name = "Фотография", isActive = true),
            Interest(id = 1L, categoryId = 1L, name = "Настольнгры", isActive = true),
            Interest(id = 2L, categoryId = 2L, name = "Велосипед", isActive = true),
            Interest(id = 3L, categoryId = 3L, name = "Фотография", isActive = true),
        ),
        avatarUrl = null,
    )

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.Profile) }

    TonightTheme {
        Scaffold(
            bottomBar = {
                TonightBottomBar(
                    selectedTab = selectedTab,
                    onTabSelected = { selectedTab = it },
                )
            },
        ) { innerPadding ->
            ProfileContent(
                state = ProfileUiState.Success(profile),
                onEditProfile = {},
                onEditInterests = {},
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}
