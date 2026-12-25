package com.vkmint.android.fragment.shortcutsview

import android.content.Context
import android.os.Bundle
import com.vkmint.android.Includes
import com.vkmint.android.db.interfaces.ITempDataStorage
import com.vkmint.android.domain.FetchMode
import com.vkmint.android.domain.Repository
import com.vkmint.android.fragment.base.RxSupportPresenter
import com.vkmint.android.model.ShortcutStored
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.android.util.ShortcutUtils
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.coroutines.CoroutinesUtils.hiddenIO

class ShortcutsViewPresenter(savedInstanceState: Bundle?) :
    RxSupportPresenter<IShortcutsView>(savedInstanceState) {
    private val pInteractor: ITempDataStorage = Includes.stores.tempStore()
    private val shortcuts: MutableList<ShortcutStored> = ArrayList()

    private val PATTERN_ACCOUNT: Regex = Regex("vkmint_account_(-?\\d*)")
    private val PATTERN_WALL: Regex = Regex("vkmint_wall_(-?\\d*)_aid_(-?\\d*)")
    private val PATTERN_PEER: Regex = Regex("vkmint_peer_(-?\\d*)_aid_(-?\\d*)")

    override fun onGuiCreated(viewHost: IShortcutsView) {
        super.onGuiCreated(viewHost)
        viewHost.displayData(shortcuts)
    }

    private fun requestData() {
        appendJob(
            pInteractor.getShortcutAll()
                .fromIOToMain({ onDataReceived(it) }) { t ->
                    onDataGetError(
                        t
                    )
                })
    }

    private fun onDataGetError(t: Throwable) {
        showError(t)
    }

    private fun onDataReceived(shortcuts: List<ShortcutStored>) {
        this.shortcuts.clear()
        this.shortcuts.addAll(shortcuts)
        view?.notifyDataSetChanged()
    }

    private fun tryAccount(context: Context, shortcut: ShortcutStored): Boolean {
        try {
            val matcher = PATTERN_ACCOUNT.find(shortcut.action)
            if (matcher != null) {
                val id = matcher.groupValues.getOrNull(1)?.toLong() ?: return false
                appendJob(
                    Repository.owners.getBaseOwnerInfo(
                        id,
                        id,
                        FetchMode.NET
                    )
                        .fromIOToMain({ its ->
                            appendJob(
                                ShortcutUtils.createAccountShortcutRx(
                                    context,
                                    id,
                                    its.fullName.nonNullNoEmpty({ it }, { shortcut.name }),
                                    its.maxSquareAvatar.nonNullNoEmpty({ it }, { shortcut.cover })
                                ).hiddenIO()
                            )
                        }, {
                            appendJob(
                                ShortcutUtils.createAccountShortcutRx(
                                    context,
                                    id,
                                    shortcut.name,
                                    shortcut.cover
                                ).hiddenIO()
                            )
                        })
                )
                return true
            }
        } catch (_: Exception) {
        }
        return false
    }

    private fun tryWall(context: Context, shortcut: ShortcutStored): Boolean {
        try {
            val matcher = PATTERN_WALL.find(shortcut.action)
            if (matcher != null) {
                val id = matcher.groupValues.getOrNull(1)?.toLong() ?: return false
                val account_id = matcher.groupValues.getOrNull(2)?.toLong() ?: return false
                appendJob(
                    Repository.owners.getBaseOwnerInfo(
                        account_id,
                        id,
                        FetchMode.NET
                    )
                        .fromIOToMain({ its ->
                            appendJob(
                                ShortcutUtils.createWallShortcutRx(
                                    context,
                                    account_id,
                                    id,
                                    its.fullName.nonNullNoEmpty({ it }, { shortcut.name }),
                                    its.maxSquareAvatar.nonNullNoEmpty({ it }, { shortcut.cover })
                                ).hiddenIO()
                            )
                        }, {
                            appendJob(
                                ShortcutUtils.createWallShortcutRx(
                                    context,
                                    account_id,
                                    id,
                                    shortcut.name,
                                    shortcut.cover
                                ).hiddenIO()
                            )
                        })
                )
                return true
            }
        } catch (_: Exception) {
        }
        return false
    }

    private fun tryPeer(context: Context, shortcut: ShortcutStored): Boolean {
        try {
            val matcher = PATTERN_PEER.find(shortcut.action)
            if (matcher != null) {
                val id = matcher.groupValues.getOrNull(1)?.toLong() ?: return false
                val account_id = matcher.groupValues.getOrNull(2)?.toLong() ?: return false
                appendJob(
                    ShortcutUtils.createChatShortcutRx(
                        context,
                        shortcut.cover,
                        account_id,
                        id,
                        shortcut.name
                    ).hiddenIO()
                )
                return true
            }
        } catch (_: Exception) {
        }
        return false
    }

    fun fireShortcutClick(context: Context, shortcut: ShortcutStored) {
        when {
            tryAccount(context, shortcut) -> {
                return
            }

            tryWall(context, shortcut) -> {
                return
            }

            tryPeer(context, shortcut) -> {
                return
            }
        }
    }

    fun fireShortcutDeleted(pos: Int, shortcut: ShortcutStored) {
        appendJob(
            pInteractor.deleteShortcut(shortcut.action).fromIOToMain {
                shortcuts.removeAt(pos)
                view?.notifyItemRemoved(pos)
            }
        )
    }

    init {
        requestData()
    }
}
