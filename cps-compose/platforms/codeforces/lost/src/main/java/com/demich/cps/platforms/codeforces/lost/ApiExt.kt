package com.demich.cps.platforms.codeforces.lost

import com.demich.cps.platforms.api.codeforces.CodeforcesApi
import com.demich.cps.platforms.api.codeforces.getRecentActions
import com.demich.cps.platforms.api.codeforces.models.CodeforcesBlogEntry

internal fun CodeforcesApi.withBlogEntriesCache(
    onNewBlogEntry: suspend (CodeforcesBlogEntry) -> Unit
): CodeforcesApi {
    val origin = this
    return object : CodeforcesApi by origin {
        private val cache = mutableMapOf<Int, CodeforcesBlogEntry>()

        private suspend inline fun getOrPut(id: Int, blogEntry: () -> CodeforcesBlogEntry): CodeforcesBlogEntry =
            cache.getOrPut(key = id) {
                blogEntry().also { onNewBlogEntry(it) }
            }

        override suspend fun getBlogEntry(blogEntryId: Int) =
            getOrPut(id = blogEntryId) {
                origin.getBlogEntry(blogEntryId)
            }

        override suspend fun getRecentActions(maxCount: Int) =
            origin.getRecentActions(maxCount = maxCount).apply {
                forEach {
                    it.blogEntry?.let { blogEntry ->
                        // TODO: multiple writes
                        val _ = getOrPut(id = blogEntry.id) { blogEntry }
                    }
                }
            }
    }
}

internal fun CodeforcesApi.withBeforeGetCall(
    beforeGet: suspend () -> Unit
): CodeforcesApi {
    val origin = this
    return object : CodeforcesApi by origin {
        override suspend fun getBlogEntry(blogEntryId: Int) = run {
            beforeGet()
            origin.getBlogEntry(blogEntryId = blogEntryId)
        }

        override suspend fun getRecentActions(maxCount: Int) = run {
            beforeGet()
            origin.getRecentActions(maxCount = maxCount)
        }
    }
}

internal suspend fun CodeforcesApi.getRecentActionsBlogEntries(): List<CodeforcesBlogEntry> =
    getRecentActions()
        .distinctBy { it.blogEntry?.id }
        .mapNotNull { it.blogEntry }