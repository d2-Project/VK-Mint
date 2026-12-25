package com.vkmint.android.fragment.communities.communitycontrol.communityinfolinks

import android.os.Bundle
import com.vkmint.android.Includes.networkInterfaces
import com.vkmint.android.api.interfaces.INetworker
import com.vkmint.android.api.model.VKApiCommunity
import com.vkmint.android.exception.NotFoundException
import com.vkmint.android.fragment.base.AccountDependencyPresenter
import com.vkmint.android.model.Community
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import kotlinx.coroutines.flow.map

class CommunityInfoLinksPresenter(
    accountId: Long,
    private val groupId: Community,
    savedInstanceState: Bundle?
) :
    AccountDependencyPresenter<ICommunityInfoLinksView>(accountId, savedInstanceState) {
    private val networker: INetworker = networkInterfaces
    private val links: MutableList<VKApiCommunity.Link> = ArrayList()
    private var loadingNow = false
    private fun setLoadingNow(loadingNow: Boolean) {
        this.loadingNow = loadingNow
        resolveRefreshingView()
    }

    override fun onGuiCreated(viewHost: ICommunityInfoLinksView) {
        super.onGuiCreated(viewHost)
        viewHost.displayData(links)
    }

    override fun onGuiResumed() {
        super.onGuiResumed()
        resolveRefreshingView()
    }

    private fun resolveRefreshingView() {
        resumedView?.displayRefreshing(
            loadingNow
        )
    }

    private fun requestLinks() {
        setLoadingNow(true)
        appendJob(
            networker.vkDefault(accountId)
                .groups()
                .getById(listOf(groupId.id), null, null, "links")
                .map { dtos ->
                    if (dtos.groups.isNullOrEmpty()) {
                        throw NotFoundException()
                    }
                    val links = dtos.groups?.get(0)?.links
                    links ?: emptyList()
                }
                .fromIOToMain({ onLinksReceived(it) }) { throwable ->
                    onRequestError(
                        throwable
                    )
                })
    }

    private fun onRequestError(throwable: Throwable) {
        setLoadingNow(false)
        showError(throwable)
    }

    private fun onLinksReceived(links: List<VKApiCommunity.Link>) {
        setLoadingNow(false)
        this.links.clear()
        this.links.addAll(links)
        view?.notifyDataSetChanged()
    }

    fun fireRefresh() {
        requestLinks()
    }

    fun fireLinkClick(link: VKApiCommunity.Link) {
        view?.openLink(link.url)
    }

    init {
        requestLinks()
    }
}