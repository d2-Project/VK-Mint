package com.vkmint.android.fragment.communities.groupchats

import android.os.Bundle
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.Repository
import com.vkmint.android.domain.interfaces.IOwnersRepository
import com.vkmint.android.domain.interfaces.IUtilsInteractor
import com.vkmint.android.fragment.base.AccountDependencyPresenter
import com.vkmint.android.model.GroupChats
import com.vkmint.android.model.LoadMoreState
import com.vkmint.common.util.coroutines.CompositeJob
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain

class GroupChatsPresenter(accountId: Long, private val groupId: Long, savedInstanceState: Bundle?) :
    AccountDependencyPresenter<IGroupChatsView>(accountId, savedInstanceState) {
    private val chats: MutableList<GroupChats> = ArrayList()
    private val utilsInteractor: IUtilsInteractor = InteractorFactory.utils
    private val owners: IOwnersRepository = Repository.owners
    private val netDisposable = CompositeJob()
    private var endOfContent = false
    private var actualDataReceived = false
    private var cacheLoadingNow = false
    private var netLoadingNow = false
    private var netLoadingNowOffset = 0
    private fun requestActualData(offset: Int) {
        netLoadingNow = true
        netLoadingNowOffset = offset
        resolveRefreshingView()
        resolveLoadMoreFooter()
        netDisposable.add(
            owners.getGroupChats(accountId, groupId, offset, COUNT_PER_REQUEST)
                .fromIOToMain({ rec_chats ->
                    onActualDataReceived(
                        offset,
                        rec_chats
                    )
                }) { t -> onActualDataGetError(t) })
    }

    private fun onActualDataGetError(t: Throwable) {
        netLoadingNow = false
        resolveRefreshingView()
        resolveLoadMoreFooter()
        showError(t)
    }

    private fun onActualDataReceived(offset: Int, rec_chats: List<GroupChats>) {
        cacheLoadingNow = false
        netLoadingNow = false
        resolveRefreshingView()
        resolveLoadMoreFooter()
        actualDataReceived = true
        endOfContent = rec_chats.isEmpty()
        if (offset == 0) {
            chats.clear()
            chats.addAll(rec_chats)
            view?.notifyDataSetChanged()
        } else {
            val startCount = chats.size
            chats.addAll(rec_chats)
            view?.notifyDataAdd(
                startCount,
                rec_chats.size
            )
        }
    }

    override fun onGuiCreated(viewHost: IGroupChatsView) {
        super.onGuiCreated(viewHost)
        viewHost.displayData(chats)
        resolveRefreshingView()
        resolveLoadMoreFooter()
    }

    override fun onDestroyed() {
        netDisposable.cancel()
        super.onDestroyed()
    }

    private fun resolveRefreshingView() {
        view?.showRefreshing(netLoadingNow)
    }

    private fun resolveLoadMoreFooter() {
        if (netLoadingNow && netLoadingNowOffset > 0) {
            view?.setupLoadMore(
                LoadMoreState.LOADING
            )
            return
        }
        if (actualDataReceived && !netLoadingNow) {
            view?.setupLoadMore(
                LoadMoreState.CAN_LOAD_MORE
            )
        }
        view?.setupLoadMore(LoadMoreState.END_OF_LIST)
    }

    fun fireLoadMoreClick() {
        if (canLoadMore()) {
            requestActualData(chats.size)
        }
    }

    private fun canLoadMore(): Boolean {
        return actualDataReceived && !cacheLoadingNow && !endOfContent && chats.isNotEmpty()
    }

    fun fireRefresh() {
        netDisposable.clear()
        netLoadingNow = false
        cacheLoadingNow = false
        requestActualData(0)
    }

    fun fireGroupChatsClick(chat: GroupChats) {
        netDisposable.add(
            utilsInteractor.joinChatByInviteLink(accountId, chat.invite_link)
                .fromIOToMain({ t ->
                    view?.goToChat(
                        accountId,
                        t.chat_id
                    )
                }) { t -> onActualDataGetError(t) })
    }

    fun fireScrollToEnd() {
        if (canLoadMore()) {
            requestActualData(chats.size)
        }
    }

    companion object {
        private const val COUNT_PER_REQUEST = 20
    }

    init {
        requestActualData(0)
    }
}