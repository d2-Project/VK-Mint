package com.vkmint.android.fragment.search.dialogssearch

import android.os.Bundle
import com.vkmint.android.domain.Repository.messages
import com.vkmint.android.domain.interfaces.IMessagesRepository
import com.vkmint.android.fragment.search.abssearch.AbsSearchPresenter
import com.vkmint.android.fragment.search.criteria.DialogsSearchCriteria
import com.vkmint.android.fragment.search.nextfrom.IntNextFrom
import com.vkmint.common.getParcelableCompat
import com.vkmint.android.model.Conversation
import com.vkmint.android.model.Peer
import com.vkmint.common.trimmedNonNullNoEmpty
import com.vkmint.common.util.coroutines.CoroutinesUtils.toFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DialogsSearchPresenter(
    accountId: Long,
    criteria: DialogsSearchCriteria?,
    savedInstanceState: Bundle?
) : AbsSearchPresenter<IDialogsSearchView, DialogsSearchCriteria, Conversation, IntNextFrom>(
    accountId,
    criteria,
    savedInstanceState
) {
    private val messagesInteractor: IMessagesRepository = messages
    override val initialNextFrom: IntNextFrom
        get() = IntNextFrom(0)

    override fun readParcelSaved(savedInstanceState: Bundle, key: String): DialogsSearchCriteria? {
        return savedInstanceState.getParcelableCompat(key)
    }

    override fun isAtLast(startFrom: IntNextFrom): Boolean {
        return startFrom.offset == 0
    }

    override fun doSearch(
        accountId: Long,
        criteria: DialogsSearchCriteria,
        startFrom: IntNextFrom
    ): Flow<Pair<List<Conversation>, IntNextFrom>> {
        val offset = startFrom.offset
        if (offset > 0) {
            return toFlow(Pair(emptyList(), startFrom))
        }
        return messagesInteractor.searchConversations(accountId, 255, criteria.query)
            .map {
                Pair(
                    it,
                    startFrom
                )
            }
        // null because load more not supported
    }

    override fun instantiateEmptyCriteria(): DialogsSearchCriteria {
        return DialogsSearchCriteria("")
    }

    override fun canSearch(criteria: DialogsSearchCriteria?): Boolean {
        return criteria?.query.trimmedNonNullNoEmpty()
    }

    fun fireEntryClick(o: Conversation) {
        val messagesOwnerId = accountId // todo Community dialogs search !!!
        val peer =
            Peer(Peer.fromOwnerId(o.id)).setAvaUrl(o.imageUrl).setTitle(o.getDisplayTitle())
                .setAvaUrl(o.imageUrl)
        view?.openChatWith(
            accountId,
            messagesOwnerId,
            peer
        )
    }

}