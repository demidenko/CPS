package com.demich.cps.platforms.utils.codeforces

import com.demich.cps.platforms.utils.EvaluatorTagWithClass
import com.demich.cps.platforms.utils.expectFirst
import com.demich.cps.platforms.utils.href
import com.demich.cps.platforms.utils.parseDocument
import com.demich.cps.platforms.utils.selectSequence
import com.demich.cps.platforms.utils.values
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.select.Evaluator
import kotlin.time.Instant

class CodeforcesCommentsPageParser:
    CodeforcesRatedUserSelector by CodeforcesRatedUserSelectorImpl(),
    CodeforcesDivInfoSelector by CodeforcesDivInfoSelectorImpl(),
    CodeforcesHumanTimeSelector by CodeforcesHumanTimeSelectorImpl(),
    CodeforcesHrefBlogEntrySelector by CodeforcesHrefBlogEntrySelectorImpl(),
    CodeforcesPageDateTimeParser by CodeforcesPageDateTimeParserImpl()
{
    private val evaluatorAvatar = Evaluator.Class("avatar")
    private val evaluatorAttrCommentId = Evaluator.Attribute("commentid")
    private val evaluatorDivTypography = EvaluatorTagWithClass(tag = "div", className = "ttypography")

    private fun Element.extractComment(): CodeforcesWebComment {
        val commentator = expectFirst(evaluatorAvatar)
            .expectRatedUser().extractRatedUser()

        val blogEntryId: Int
        val blogEntryTitle: String
        val blogEntryAuthor: CodeforcesHandle
        val commentId: Long
        val commentCreationTime: Instant
        val commentRating: Int
        expectDivInfo().let { info ->
            blogEntryAuthor = info.expectRatedUser().extractRatedUser()
            commentCreationTime = info.expectHumanTime().extractTime()
            info.expectBlogEntryHref().let { commentLink ->
                blogEntryTitle = commentLink.text()
                blogEntryId = commentLink.href.extractBlogEntryIdFromBlogEntryHref()
            }
            info.expectFirst(evaluatorAttrCommentId).let { ratingBox ->
                commentId = ratingBox.attr("commentid").toLong()
                commentRating = ratingBox.text().toInt()
            }
        }

        //<span class="notice">Пользователь создал или обновил текст</span>
        //<span class="notice">Комментарий удален по причине нарушения правил Codeforces</span>
        //TODO: use outerHtml() to match api response
        val commentHtml = selectFirst(evaluatorDivTypography)?.html().orEmpty()

        return CodeforcesWebComment(
            id = commentId,
            author = commentator,
            html = commentHtml,
            rating = commentRating,
            creationTime = commentCreationTime,
            blogEntry = BlogEntryHeader(
                id = blogEntryId,
                title = blogEntryTitle,
                author = blogEntryAuthor
            )
        )
    }

    private fun Document.selectComments() =
        expectContent().selectSequence(Evaluator.Class("comment-table"))

    internal fun extractComments(document: Document): Sequence<Result<CodeforcesWebComment>> =
        document.selectComments()
            .map { runCatching { it.extractComment() } }

    fun parseComments(page: String): List<CodeforcesWebComment> =
        extractComments(page.parseDocument()).values().toList()
}

private data class BlogEntryHeader(
    override val id: Int,
    override val title: String,
    override val author: CodeforcesHandle
): CodeforcesWebBlogEntryHeader