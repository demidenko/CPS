package com.demich.cps.community.codeforces

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.Divider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.demich.cps.community.LocalCommunityUnitsFactory
import com.demich.cps.community.follow.CodeforcesUserBlogPreview
import com.demich.cps.features.codeforces.follow.database.CodeforcesFollowRepository
import com.demich.cps.features.codeforces.follow.database.blog
import com.demich.cps.fetchstate.FetchResult
import com.demich.cps.fetchstate.FetchState
import com.demich.cps.fetchstate.fetchResultOf
import com.demich.cps.navigation.CPSNavigator
import com.demich.cps.navigation.Screen
import com.demich.cps.navigation.ScreenStaticTitleState
import com.demich.cps.platforms.api.codeforces.CodeforcesPageContentProvider
import com.demich.cps.platforms.clients.codeforces.CodeforcesClient
import com.demich.cps.platforms.clients.niceMessage
import com.demich.cps.platforms.codeforces.follow.storage.CodeforcesUserBlogInfo
import com.demich.cps.platforms.utils.codeforces.CodeforcesRatingColorTag
import com.demich.cps.platforms.utils.codeforces.CodeforcesUnratedTag
import com.demich.cps.platforms.utils.codeforces.CodeforcesUserTag
import com.demich.cps.platforms.utils.codeforces.CodeforcesWebBlogEntry
import com.demich.cps.platforms.utils.codeforces.fromRating
import com.demich.cps.platforms.utils.codeforces.getUserTagOrNull
import com.demich.cps.platforms.utils.codeforces.toWebBlogEntry
import com.demich.cps.profiles.userinfo.CodeforcesUserInfo
import com.demich.cps.profiles.userinfo.ProfileResult
import com.demich.cps.profiles.userinfo.handle
import com.demich.cps.ui.LoadingContentBox
import com.demich.cps.ui.filter.FilterIconButton
import com.demich.cps.ui.filter.FilterState
import com.demich.cps.ui.filter.FilterTextField
import com.demich.cps.ui.filter.filterByTokensAsSubsequence
import com.demich.cps.ui.filter.rememberFilterState
import com.demich.cps.utils.ProvideSystemTimeEachMinute
import com.demich.cps.utils.backgroundFetchStateHost
import com.demich.cps.utils.rememberUUIDState
import com.sebaslogen.resaca.viewModelScoped
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

@Composable
fun CPSNavigator.ScreenScope<Screen.CommunityCodeforcesBlog>.NavContentCodeforcesBlog() {
    screenTitle = ScreenStaticTitleState("community", "codeforces", "blog")

    val filterState = rememberFilterState()
    ProvideSystemTimeEachMinute {
        CodeforcesUserBlogScreen(
            blogId = screen.blogId,
            filterState = filterState
        )
    }

    bottomBar = {
        FilterIconButton(filterState = filterState)
    }
}

@Composable
private fun CodeforcesUserBlogScreen(
    blogId: Long,
    filterState: FilterState
) {
    val unitsFactory = LocalCommunityUnitsFactory.current
    val viewModel = viewModelScoped { BlogLoadingViewModel() }

    val uuidState = rememberUUIDState()

    val blogEntries by viewModel
        .flowOfFetchBlogEntries(blogId = blogId, repository = unitsFactory::followRepository, key = uuidState.value)
        .collectAsState()

    val userBlogInfo by remember(blogId) {
        unitsFactory.followRepository().flowOfUserBlogInfo(blogId = blogId)
    }.collectAsStateWithLifecycle(initialValue = null) // TODO: nullable starts with null

    CodeforcesUserBlogScreen(
        userBlogInfo = userBlogInfo,
        blogEntries = blogEntries,
        onRetry = uuidState::reset,
        filterState = filterState
    )
}

@Composable
private fun CodeforcesUserBlogScreen(
    userBlogInfo: CodeforcesUserBlogInfo?,
    blogEntries: FetchState<List<CodeforcesWebBlogEntry>>,
    onRetry: () -> Unit,
    filterState: FilterState
) {
    Column {
        userBlogInfo?.let {
            CodeforcesUserBlogPreview(
                modifier = Modifier.fillMaxWidth(),
                userBlogInfo = it
            )
            Divider()
        }
        BlogEntriesLoadingBox(
            blogEntries = blogEntries,
            onRetry = onRetry,
            filterState = filterState,
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
    }
}

@Composable
private fun BlogEntriesLoadingBox(
    blogEntries: FetchState<List<CodeforcesWebBlogEntry>>,
    onRetry: () -> Unit,
    filterState: FilterState,
    modifier: Modifier = Modifier
) {
    LoadingContentBox(
        fetchState = blogEntries,
        failedText = { it.niceMessage ?: "Failed to get blog" },
        onRetry = onRetry,
        modifier = modifier
    ) { blogEntries ->
        BlogEntriesList(
            blogEntries = blogEntries,
            filterState = filterState,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun BlogEntriesList(
    blogEntries: List<CodeforcesWebBlogEntry>,
    filterState: FilterState,
    modifier: Modifier = Modifier
) {
    filterState.available = blogEntries.isNotEmpty()

    val filtered by remember(blogEntries, filterState) {
        derivedStateOf { blogEntries.filterBy(filterState) }
    }

    Column(modifier = modifier) {
        CodeforcesBlogEntries(
            blogEntries = filtered,
            newEntriesState = remember { object : CodeforcesNewEntriesState() {} },
            showType = DATE,
            scrollBarEnabled = true,
            scrollUpButtonEnabled = true,
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        FilterTextField(
            filterState = filterState,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun List<CodeforcesWebBlogEntry>.filterBy(state: FilterState) =
    filterByTokensAsSubsequence(state) {
        sequenceOf(title)
    }

private class BlogLoadingViewModel: ViewModel() {

    private val host = backgroundFetchStateHost<List<CodeforcesWebBlogEntry>>()

    fun flowOfFetchBlogEntries(
        blogId: Long,
        repository: () -> CodeforcesFollowRepository,
        key: Any
    ) = host.executeFlow(key = Pair(blogId, key)) {
            val repository = repository()
            val user = repository.blog(blogId = blogId).userProfile
            combine(
                flow = flow {
                    emit(repository.getAndReloadBlogEntries(handle = user.handle).getOrThrow())
                },
                flow2 = CodeforcesClient().flowOfColorTag(profile = user)
            ) { blogEntries, tag ->
                blogEntries.map {
                    it.toWebBlogEntry(tag = tag ?: CodeforcesUnratedTag)
                }
            }.let { emitAll(it) }
        }
}

private fun CodeforcesPageContentProvider.flowOfColorTag(
    profile: ProfileResult<CodeforcesUserInfo>
): Flow<CodeforcesUserTag?> =
    flow {
        val startTag =
            if (profile is ProfileResult.Success) {
                val rating = profile.userInfo.rating
                if (rating == null) CodeforcesUnratedTag
                else CodeforcesRatingColorTag.fromRating(rating)
            } else {
                null
            }
        emit(startTag)

        val result = fetchResultOf { getUserTagOrNull(profile.handle) }
        if (result is FetchResult.Success) result.value?.let { emit(it) }
    }
