package com.example.tonight.feature.feed.domain.usecase

import com.example.tonight.feature.feed.domain.result.toActivityResultError
import com.example.tonight.feature.auth.domain.session.SessionManager
import com.example.tonight.feature.feed.domain.model.ActivityListItem
import com.example.tonight.feature.feed.domain.model.MyActivitiesPage
import com.example.tonight.feature.feed.domain.model.MyActivitiesScope
import com.example.tonight.feature.feed.domain.model.MyActivity
import com.example.tonight.feature.feed.domain.repository.ActivitiesRepository
import com.example.tonight.feature.feed.domain.result.ActivityResult
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject

private const val HISTORY_DETAILS_CONCURRENCY = 4

class GetMyActivitiesUseCase @Inject constructor(
    private val repository: ActivitiesRepository,
    private val sessionManager: SessionManager,
    private val getActivityDetailsUseCase: GetActivityDetailsUseCase,
) {

    suspend operator fun invoke(
        scope: MyActivitiesScope,
        limit: Int,
        offset: Int,
    ): ActivityResult<MyActivitiesPage> {
        val result = sessionManager.requestWithAccessToken(ActivityResult.Error.Unauthorized, { it.toActivityResultError() }) { accessToken ->
            repository.getMyActivities(accessToken, scope, limit, offset)
        }
        return when (result) {
            is ActivityResult.Error -> result
            is ActivityResult.Success -> {
                val page = result.data
                val items = if (scope == MyActivitiesScope.History) {
                    loadHistory(page.items)
                } else {
                    page.items.map { MyActivity(it) }
                }
                ActivityResult.Success(
                    MyActivitiesPage(
                        items = items,
                        nextOffset = if (page.hasMore) page.offset + page.limit else null,
                    ),
                )
            }
        }
    }

    private suspend fun loadHistory(items: List<ActivityListItem>): List<MyActivity> = coroutineScope {
        val requests = Semaphore(HISTORY_DETAILS_CONCURRENCY)
        items.map { activity ->
            async {
                requests.withPermit {
                    val result = getActivityDetailsUseCase(activity.id)
                    MyActivity(
                        activity = activity,
                        isCancelled = when (result) {
                            is ActivityResult.Success -> result.data.cancelledAt != null
                            is ActivityResult.Error -> null
                        },
                    )
                }
            }
        }.awaitAll()
    }
}
