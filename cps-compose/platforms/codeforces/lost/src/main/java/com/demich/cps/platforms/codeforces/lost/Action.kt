package com.demich.cps.platforms.codeforces.lost

import com.demich.cps.platforms.api.codeforces.CodeforcesApi
import com.demich.cps.platforms.api.codeforces.CodeforcesPageContentProvider
import com.demich.cps.platforms.api.codeforces.getBlogEntryOrNull
import com.demich.cps.platforms.api.codeforces.getRecentActions
import com.demich.cps.platforms.api.codeforces.models.CodeforcesBlogEntry
import com.demich.cps.platforms.utils.codeforces.CodeforcesRatingColorTag
import com.demich.cps.platforms.utils.codeforces.CodeforcesRecentFeedBlogEntry
import com.demich.cps.platforms.utils.codeforces.CodeforcesRecentFeedPageParser
import com.demich.cps.platforms.utils.codeforces.CodeforcesUnratedTag
import com.demich.cps.platforms.utils.codeforces.CodeforcesUserTag
import com.demich.cps.platforms.utils.codeforces.fromRating
import com.demich.cps.platforms.utils.codeforces.getUsersCatchingFilterFound
import kotlin.time.Instant


suspend fun CodeforcesLostStorage.updateEntries(
    api: CodeforcesApi,
    pageContentProvider: CodeforcesPageContentProvider,
    hintStorage: CodeforcesLostHintStorage,
    freshAfter: Instant,
    staleUntil: Instant,
    trustColorTags: Boolean
) {
    updateEntries(
        api = api,
        pageContentProvider = pageContentProvider,
        hintStorage = hintStorage,
        isFresh = { it > freshAfter },
        isStale = { it < staleUntil },
        trustColorTags = trustColorTags
    )
}

private suspend fun CodeforcesLostStorage.updateEntries(
    api: CodeforcesApi,
    pageContentProvider: CodeforcesPageContentProvider,
    hintStorage: CodeforcesLostHintStorage,
    isFresh: (Instant) -> Boolean,
    isStale: (Instant) -> Boolean,
    trustColorTags: Boolean
) {
    val hintStorage = CheckedHintStorage(
        storage = hintStorage,
        isFresh = isFresh
    )

    val delayedStorage = DelayedTransactionsLostStorage(this)

    val api = api
        .withBeforeGetCall { delayedStorage.pushChanges() }
        .withBlogEntriesCache { blogEntry ->
            hintStorage.update(blogEntry.id, blogEntry.creationTime)
        }

    val recent = pageContentProvider.getRecentCatching().onFailure {
        val blogEntries = api.getRecentActionsBlogEntries()
            .mapNotNull {
                if (isFresh(it.creationTime)) {
                    it.toFresh(authorUserTag = null)
                } else {
                    null
                }
            }

        addFresh(blogEntries)
    }.getOrThrow()

    delayedStorage.use {
        updateEntries(
            api = api,
            recent = recent,
            hint = hintStorage.getHint(),
            isFresh = { isFresh(it.creationTime) },
            isStale = { isStale(it.creationTime) },
            trustColorTags = trustColorTags
        )
    }
}

private suspend fun CodeforcesLostStorage.updateEntries(
    api: CodeforcesApi,
    recent: List<CodeforcesRecentFeedBlogEntry>,
    hint: CodeforcesLostHint?,
    isFresh: (CodeforcesBlogEntry) -> Boolean,
    isStale: (CodeforcesBlogEntry) -> Boolean,
    trustColorTags: Boolean
) {
    updateSuspects(
        recent = recent,
        hint = hint,
        trustColorTags = trustColorTags
    )

    updateFresh(
        api = api,
        isFresh = isFresh
    )

    updateLost(
        recent = recent,
        api = api,
        isFresh = isFresh,
        isStale = isStale
    )
}

private suspend fun CodeforcesLostStorage.updateSuspects(
    recent: List<CodeforcesRecentFeedBlogEntry>,
    hint: CodeforcesLostHint?,
    trustColorTags: Boolean
) {
    editEntries {
        removeValuesOf<CodeforcesLostBlogEntrySuspect> {
            isNotFresh(it.blogEntryId, hint)
        }

        recent.forEach { blogEntry ->
            if (!isNotFresh(blogEntry.id, hint)) {
                upsert(blogEntry.toSuspect(trustColorTag = trustColorTags))
            }
        }
    }
}

private suspend fun CodeforcesLostStorage.addFresh(
    blogEntries: List<CodeforcesLostBlogEntryFresh>
) {
    if (blogEntries.isEmpty()) return

    editEntries {
        blogEntries.forEach {
            upsert(it)
        }
    }
}

private suspend fun CodeforcesLostStorage.updateFresh(
    api: CodeforcesApi,
    isFresh: (CodeforcesBlogEntry) -> Boolean
) {
    editEntries {
        removeValuesOf<CodeforcesLostBlogEntryFresh> {
            !isFresh(it.blogEntry)
        }
    }

    val suspects = getEntriesOf<CodeforcesLostBlogEntrySuspect>()

    if (suspects.size > 1) {
        val _ = api.runCatching { getRecentActions() }
            .unwrapCancellation()
    }

    suspects.upgradeToFresh(
        getBlogEntry = { api.getBlogEntryOrNull(blogEntryId = it) },
        isFresh = isFresh,
        upgrade = {
            editEntries { put(it) }
        },
        remove = {
            editEntries { remove(it.blogEntryId) }
        }
    )
}

private inline fun List<CodeforcesLostBlogEntrySuspect>.upgradeToFresh(
    getBlogEntry: (Int) -> CodeforcesBlogEntry?,
    isFresh: (CodeforcesBlogEntry) -> Boolean,
    upgrade: (CodeforcesLostBlogEntryFresh) -> Unit,
    remove: (CodeforcesLostBlogEntrySuspect) -> Unit
) {
    var notFresh = false
    sortedByDescending { it.blogEntryId }.forEach { suspect ->
        if (notFresh) {
            remove(suspect)
        } else {
            val blogEntry = getBlogEntry(suspect.blogEntryId)

            if (blogEntry != null && isFresh(blogEntry)) {
                upgrade(blogEntry.toFresh(authorUserTag = suspect.authorUserTag))
            } else {
                remove(suspect)
            }

            if (blogEntry != null && !isFresh(blogEntry)) notFresh = true
        }
    }
}

private suspend fun CodeforcesLostStorage.updateLost(
    recent: List<CodeforcesRecentFeedBlogEntry>,
    api: CodeforcesApi,
    isFresh: (CodeforcesBlogEntry) -> Boolean,
    isStale: (CodeforcesBlogEntry) -> Boolean
) {
    val recentIds = recent.map { it.id }

    editEntries {
        replaceValuesOf<CodeforcesLostBlogEntry> {
            when {
                isStale(it.blogEntry) -> null
                it.blogEntryId in recentIds -> {
                    if (isFresh(it.blogEntry)) {
                        it.toFresh()
                    } else {
                        null
                    }
                }
                else -> it
            }
        }

        // fresh become lost
        replaceValuesOf<CodeforcesLostBlogEntryFresh> {
            if (it.blogEntryId !in recentIds) {
                it.toLost()
            } else {
                it
            }
        }
    }

    val entries = getEntries().values

    if (entries.any { it is CodeforcesLostBlogEntry && it.authorUserTag == null }) {
        val users = api.getUsersCatchingFilterFound(
            handles = entries.mapNotNull {
                if (it.authorUserTag == null) it.authorHandle
                else null
            },
            checkHistoricHandles = false
        )

        editNullColorTags(
            tag = {
                users[it.authorHandle]
                    ?.let { user ->
                        val rating = user.rating
                        if (rating == null) CodeforcesUnratedTag
                        else CodeforcesRatingColorTag.fromRating(rating)
                    }
            }
        )
    }
}

private suspend inline fun CodeforcesLostStorage.editNullColorTags(
    crossinline tag: (CodeforcesLostEntry) -> CodeforcesUserTag?
) {
    editEntries {
        replaceValues {
            if (it.authorUserTag == null) {
                val tag = tag(it)
                if (tag != null) {
                    return@replaceValues when (it) {
                        is CodeforcesLostBlogEntry -> it.copy(authorUserTag = tag)
                        is CodeforcesLostBlogEntryFresh -> it.copy(authorUserTag = tag)
                        is CodeforcesLostBlogEntrySuspect -> it.copy(authorUserTag = tag)
                    }
                }
            }
            it
        }
    }
}

private val CodeforcesLostEntry.authorHandle
    get() = when (this) {
        is CodeforcesLostBlogEntrySuspect -> null
        is CodeforcesLostBlogEntryFresh -> blogEntry.authorHandle
        is CodeforcesLostBlogEntry -> blogEntry.authorHandle
    }

private suspend fun CodeforcesPageContentProvider.getRecentCatching(): Result<List<CodeforcesRecentFeedBlogEntry>> {
    suspend fun extractFrom(page: suspend () -> String) =
        CodeforcesRecentFeedPageParser().parseRecentFeedBlogEntries(page = page())

    // "/groups" has less size than "/recent" and hopefully will be cached by cf
    return runCatching {
        extractFrom(::getGroupsPage)
    }.recoverCatching {
        extractFrom(::getRecentActionsPage)
    }.unwrapCancellation()
}

private fun isNotFresh(blogEntryId: Int, hint: CodeforcesLostHint?) =
    hint != null && blogEntryId <= hint.blogEntryId

private class DelayedTransactionsLostStorage(
    private val origin: CodeforcesLostStorage
): CodeforcesLostStorage {
    private typealias UpdateLambda = (Map<Int, CodeforcesLostEntry>) -> Map<Int, CodeforcesLostEntry>
    private var blocks = mutableListOf<UpdateLambda>()

    override suspend fun update(transform: UpdateLambda) {
        blocks.add(transform)
    }

    override suspend fun getEntries(): Map<Int, CodeforcesLostEntry> {
        pushChanges()
        return origin.getEntries()
    }

    suspend fun pushChanges() {
        if (blocks.isNotEmpty()) {
            origin.update {
                blocks.fold(initial = it) { map, block -> block(map) }
            }
            blocks.clear()
        }
    }
}

private suspend inline fun DelayedTransactionsLostStorage.use(block: DelayedTransactionsLostStorage.() -> Unit) {
    try {
        block()
    } finally {
        pushChanges()
    }
}

private fun <T> Result<T>.unwrapCancellation(): Result<T> =
    onFailure { if (it is kotlin.coroutines.cancellation.CancellationException) throw it }