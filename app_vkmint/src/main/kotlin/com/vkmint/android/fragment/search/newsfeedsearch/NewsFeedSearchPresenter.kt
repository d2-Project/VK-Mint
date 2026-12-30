package com.vkmint.android.fragment.search.newsfeedsearch

import android.os.Bundle
import com.vkmint.android.api.model.VKApiPost
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.Repository
import com.vkmint.android.domain.interfaces.IFeedInteractor
import com.vkmint.android.domain.interfaces.IWallsRepository
import com.vkmint.android.fragment.search.abssearch.AbsSearchPresenter
import com.vkmint.android.fragment.search.criteria.NewsFeedCriteria
import com.vkmint.android.fragment.search.nextfrom.StringNextFrom
import com.vkmint.android.fragment.search.options.SimpleGPSOption
import com.vkmint.common.getParcelableCompat
import com.vkmint.android.model.Commented
import com.vkmint.android.model.Post
import com.vkmint.android.settings.Settings
import com.vkmint.common.trimmedNonNullNoEmpty
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CoroutinesUtils.dummy
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NewsFeedSearchPresenter(
    accountId: Long,
    criteria: NewsFeedCriteria?,
    savedInstanceState: Bundle?
) : AbsSearchPresenter<INewsFeedSearchView, NewsFeedCriteria, Post, StringNextFrom>(
    accountId,
    criteria,
    savedInstanceState
) {
    private val feedInteractor: IFeedInteractor = InteractorFactory.feed
    private val walls: IWallsRepository = Repository.walls

    override fun readParcelSaved(savedInstanceState: Bundle, key: String): NewsFeedCriteria? {
        return savedInstanceState.getParcelableCompat(key)
    }

    override val initialNextFrom: StringNextFrom
        get() = StringNextFrom(null)

    override fun isAtLast(startFrom: StringNextFrom): Boolean {
        return startFrom.nextFrom.isNullOrEmpty()
    }

    override fun doSearch(
        accountId: Long,
        criteria: NewsFeedCriteria,
        startFrom: StringNextFrom
    ): Flow<Pair<List<Post>, StringNextFrom>> {
        return feedInteractor.search(accountId, criteria, 50, startFrom.nextFrom)
            .map { (val first, val second) ->
                Pair(
                    first,
                    StringNextFrom(second)
                )
            }
    }

    override fun instantiateEmptyCriteria(): NewsFeedCriteria {
        return NewsFeedCriteria("")
    }

    override fun firePostClick(post: Post) {
        if (post.postType == VKApiPost.Type.REPLY) {
            view?.openComments(
                accountId,
                Commented.from(post),
                post.vkid
            )
        } else {
            view?.openPost(
                accountId,
                post
            )
        }
    }

    override fun canSearch(criteria: NewsFeedCriteria?): Boolean {
        return criteria?.query.trimmedNonNullNoEmpty() || (criteria?.findOptionByKey<SimpleGPSOption>(
            NewsFeedCriteria.KEY_GPS
        ))?.has() == true
    }

    fun fireLikeClick(post: Post) {
        if (Settings.get().main().isDisable_likes || Utils.isHiddenAccount(
                accountId
            )
        ) {
            return
        }
        appendJob(
            walls.like(accountId, post.ownerId, post.vkid, !post.isUserLikes)
                .fromIOToMain(dummy()) { t ->
                    showError(t)
                })
    }
}