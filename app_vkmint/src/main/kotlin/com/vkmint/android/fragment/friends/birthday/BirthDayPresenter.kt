package com.vkmint.android.fragment.friends.birthday

import android.os.Bundle
import com.vkmint.android.domain.Repository
import com.vkmint.android.domain.interfaces.IOwnersRepository
import com.vkmint.android.fragment.base.AccountDependencyPresenter
import com.vkmint.android.model.BirthDay
import com.vkmint.android.model.User
import com.vkmint.common.util.coroutines.CompositeJob
import com.vkmint.android.util.coroutines.CoroutinesUtils.fromIOToMain
import java.util.Calendar

class BirthDayPresenter(accountId: Long, private val ownerId: Long, savedInstanceState: Bundle?) :
    AccountDependencyPresenter<IBirthDayView>(accountId, savedInstanceState) {
    private val users: MutableList<BirthDay> = ArrayList()
    private val cacheInteractor: IOwnersRepository = Repository.owners
    private val cacheDisposable = CompositeJob()
    private var cacheLoadingNow = false
    private fun loadCachedData() {
        cacheLoadingNow = true
        resolveRefreshingView()
        cacheDisposable.add(
            cacheInteractor.findFriendBirtday(ownerId)
                .fromIOToMain({ onCachedDataReceived(it) }, {
                    cacheLoadingNow = false
                    resolveRefreshingView()
                })
        )
    }

    private fun onCachedDataReceived(users: List<User>) {
        cacheLoadingNow = false
        resolveRefreshingView()
        this.users.clear()
        val ks = ArrayList<BirthDay>(users.size)
        for (i in users) {
            ks.add(BirthDay(i))
        }
        ks.sortBy {
            it.sortVt
        }
        this.users.addAll(ks)
        view?.notifyDataSetChanged()
        val ps = Calendar.getInstance().get(Calendar.MONTH) + 1
        var pos = 0
        for ([tmpPos, i] in this.users.withIndex()) {
            if (i.month == ps) {
                pos = tmpPos
                break
            }
        }
        view?.moveTo(pos)
    }

    override fun onGuiCreated(viewHost: IBirthDayView) {
        super.onGuiCreated(viewHost)
        viewHost.displayData(users)
        resolveRefreshingView()
    }

    override fun onDestroyed() {
        cacheDisposable.cancel()
        super.onDestroyed()
    }

    private fun resolveRefreshingView() {
        view?.showRefreshing(cacheLoadingNow)
    }

    fun fireRefresh() {
        cacheDisposable.clear()
        cacheLoadingNow = false
        loadCachedData()
    }

    fun fireUserClick(user: User) {
        view?.goToWall(accountId, user)
    }

    init {
        loadCachedData()
    }
}
