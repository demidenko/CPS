package com.demich.cps.platforms.utils.codeforces

import com.demich.cps.platforms.api.codeforces.models.CodeforcesBlogEntry
import com.demich.cps.platforms.utils.parseHtmlElement
import kotlin.time.Instant

data class CodeforcesWebBlogEntry(
    override val id: Int,
    override val title: String,
    override val author: CodeforcesHandle,
    val creationTime: Instant,
    val rating: Int,
    val commentsCount: Int?
): CodeforcesWebBlogEntryHeader

interface CodeforcesWebBlogEntryHeader {
    val id: Int
    val title: String
    val author: CodeforcesHandle
}

fun CodeforcesBlogEntry.extractTitle(): String =
    title.parseHtmlElement().text()

fun CodeforcesBlogEntry.toWebBlogEntry(tag: CodeforcesUserTag) =
    CodeforcesWebBlogEntry(
        id = id,
        title = extractTitle(),
        author = CodeforcesHandle(handle = authorHandle, userTag = tag),
        creationTime = creationTime,
        rating = rating,
        commentsCount = null
    )