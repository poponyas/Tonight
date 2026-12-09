package com.example.tonight.feature.auth.presentation.onboarding

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tonight.R
import kotlinx.coroutines.launch

private data class OnboardingPage(
    @get:DrawableRes val image: Int,
    @get:StringRes val title: Int,
    @get:StringRes val description: Int
)

private val onboardingPages = listOf(
    OnboardingPage(
        image = R.drawable.onboarding_find_meeting,
        title = R.string.onboarding_find_title,
        description = R.string.onboarding_find_description
    ),
    OnboardingPage(
        image = R.drawable.onboarding_choose_activity,
        title = R.string.onboarding_choose_title,
        description = R.string.onboarding_choose_description
    ),
    OnboardingPage(
        image = R.drawable.onboarding_create_meeting,
        title = R.string.onboarding_create_title,
        description = R.string.onboarding_create_description
    )
)

@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { onboardingPages.size })
    val scope = rememberCoroutineScope()
    val settledPage = pagerState.settledPage
    val lastPage = settledPage == onboardingPages.lastIndex

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxSize()
            ) {
                OnboardingHeader(onSkip = onFinish)

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f)
                ) { index ->
                    OnboardingPageContent(onboardingPages[index])
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                        .heightIn(min = 54.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(pagerState.pageCount) { index ->
                            val selected = pagerState.currentPage == index
                            Box(
                                modifier = Modifier
                                    .width(if (selected) 22.dp else 8.dp)
                                    .height(8.dp)
                                    .background(
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                        shape = CircleShape
                                    )
                            )
                        }
                    }

                    if (lastPage) {
                        Button(
                            onClick = onFinish,
                            enabled = !pagerState.isScrollInProgress,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.onboarding_start))
                        }
                    } else {
                        FilledIconButton(
                            onClick = {
                                if (!pagerState.isScrollInProgress) {
                                    scope.launch {
                                        pagerState.animateScrollToPage(settledPage + 1)
                                    }
                                }
                            },
                            enabled = !pagerState.isScrollInProgress,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .size(54.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = stringResource(R.string.onboarding_next)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingHeader(onSkip: () -> Unit) {
    val brandName = stringResource(R.string.app_name)
    val letterSize = with(LocalDensity.current) { 21.sp.toDp() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 12.dp, top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .clearAndSetSemantics { contentDescription = brandName },
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_onboarding_brand_t),
                contentDescription = null,
                modifier = Modifier
                    .size(letterSize)
                    .alignBy { it.measuredHeight },
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.onboarding_brand_suffix),
                modifier = Modifier.alignByBaseline(),
                maxLines = 1,
                style = MaterialTheme.typography.headlineSmall
            )
        }

        TextButton(onClick = onSkip) {
            Text(
                text = stringResource(R.string.onboarding_skip),
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun OnboardingPageContent(page: OnboardingPage) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(page.image),
                contentDescription = null,
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .fillMaxWidth()
                    .aspectRatio(280f / 240f)
            )
            Text(
                text = stringResource(page.title),
                modifier = Modifier.padding(top = 24.dp),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(page.description),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
        }
    }
}
