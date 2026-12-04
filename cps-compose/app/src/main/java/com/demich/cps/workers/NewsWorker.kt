package com.demich.cps.workers

import android.content.Context
import androidx.work.WorkerParameters
import com.demich.cps.R
import com.demich.cps.community.CommunityNewsFeed
import com.demich.cps.community.settings.settingsCommunity
import com.demich.cps.notifications.notificationChannels
import com.demich.cps.platforms.api.atcoder.AtCoderUrls
import com.demich.cps.platforms.api.projecteuler.ProjectEulerUrls
import com.demich.cps.platforms.clients.AtCoderClient
import com.demich.cps.platforms.clients.ProjectEulerClient
import com.demich.cps.platforms.utils.NewsPostEntry
import com.demich.cps.platforms.utils.ProjectEulerRssParser
import com.demich.cps.platforms.utils.atcoder.AtCoderNewsParser
import com.demich.cps.platforms.utils.scanNewsPostEntries
import com.demich.cps.utils.asHtmlToSpanned
import com.demich.cps.utils.containsSomethingExcept
import com.demich.cps.utils.jsonCPS
import com.demich.datastore_itemized.ItemizedDataStore
import com.demich.datastore_itemized.dataStoreWrapper
import com.demich.datastore_itemized.edit
import com.demich.datastore_itemized.flowOf
import com.demich.datastore_itemized.value
import kotlin.time.Duration.Companion.hours

class NewsWorker(
    context: Context,
    parameters: WorkerParameters
): CPSWorker(
    work = getWork(context),
    parameters = parameters
) {
    companion object : CPSPeriodicWorkProvider {
        override val workName get() = "news"

        override fun getWork(context: Context) = object : CPSPeriodicWork(name = workName, context = context) {
            override suspend fun requestBuilder() =
                if (context.settingsCommunity.enabledNewsFeeds().containsSomethingExcept(project_euler_problems)) {
                    CPSPeriodicWorkRequestBuilder<NewsWorker>(
                        repeatInterval = 6.hours,
                        batteryNotLow = true
                    )
                } else null

            override fun flowOfDevInfo() =
                NewsFeedStorage(context).flowOf {
                    newsFeedsLastIds.value.mapKeys { it.key.name }
                }
        }
    }

    override suspend fun runWork() {
        joinAllWithProgress {
            applicationContext.settingsCommunity.enabledNewsFeeds().let { enabled ->
                if (atcoder_news in enabled) add(::atcoderNews)
                if (project_euler_news in enabled) add(::projectEulerNews)
            }
        }
    }

    private suspend fun atcoderNews() {
        AtCoderNewsParser().parseNews(source = AtCoderClient().getMainPage()).scanNewsFeed(
            newsFeed = atcoder_news,
            storage = NewsFeedStorage(applicationContext)
        ) { post ->
            notificationChannels.atcoder.news(post.id).notify(applicationContext) {
                subText = "atcoder news"
                bigContent = post.title.trim() //TODO: title + content html
                smallIcon = R.drawable.ic_community
                time = post.time
                url = AtCoderUrls.post(post.id)
                //setColor
                autoCancel = true
            }
        }
    }

    private suspend fun projectEulerNews() {
        val rssParser = ProjectEulerRssParser(rssPage = ProjectEulerClient().getRSSPage())

        rssParser.parseNews().scanNewsFeed(
            newsFeed = project_euler_news,
            storage = NewsFeedStorage(applicationContext)
        ) { post ->
            notificationChannels.project_euler.news(post.id.toInt()).notify(applicationContext) {
                subText = "Project Euler news"
                contentTitle = post.title
                //TODO: still <p> .. </p>
                bigContent = post.descriptionHtml.asHtmlToSpanned()
                smallIcon = R.drawable.ic_community
                colorResId = R.color.project_euler_main
                time = post.date
                autoCancel = true
                url = ProjectEulerUrls.news
            }
        }

        if (ProjectEulerRecentProblemsWorker.getWork(applicationContext).isEnabled()) {
            ProjectEulerRecentProblemsWorker.extractAndSaveHint(parser = rssParser, context = applicationContext)
        }
    }
}

class NewsFeedStorage(context: Context): ItemizedDataStore(context.dataStore) {
    companion object {
        private val Context.dataStore by dataStoreWrapper(name = "news_feed")
    }

    val newsFeedsLastIds = jsonCPS.itemMap<CommunityNewsFeed, String>(name = "news_feeds_last_id")
}

suspend inline fun <T: NewsPostEntry> List<T>.scanNewsFeed(
    newsFeed: CommunityNewsFeed,
    storage: NewsFeedStorage,
    onNewPost: (T) -> Unit
) {
    val item = storage.newsFeedsLastIds
    scanNewsPostEntries(
        getLastId = {
            item()[newsFeed]
        },
        setLastId = {
            item.edit { set(key = newsFeed, value = it) }
        },
        onNewPost = onNewPost
    )
}