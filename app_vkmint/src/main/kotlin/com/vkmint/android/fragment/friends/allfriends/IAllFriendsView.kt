package com.vkmint.android.fragment.friends.allfriends

import com.vkmint.android.fragment.base.core.IErrorView
import com.vkmint.android.fragment.base.core.IMvpView
import com.vkmint.android.model.Owner
import com.vkmint.android.model.User
import com.vkmint.android.model.UsersPart

interface IAllFriendsView : IMvpView, IErrorView {
    fun notifyDatasetChanged(grouping: Boolean)
    fun setSwipeRefreshEnabled(enabled: Boolean)
    fun displayData(data: List<UsersPart>, grouping: Boolean)
    fun notifyItemRangeInserted(position: Int, count: Int)
    fun showUserWall(accountId: Long, user: User)
    fun showRefreshing(refreshing: Boolean)
    fun showModFriends(add: List<Owner>, remove: List<Owner>, accountId: Long, ownerId: Long)
}
