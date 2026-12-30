package com.vkmint.android.fragment.messages.importantmessages

import android.os.Bundle
import com.vkmint.android.domain.Repository.messages
import com.vkmint.android.domain.interfaces.IMessagesRepository
import com.vkmint.android.fragment.messages.AbsMessageListPresenter
import com.vkmint.android.model.Message
import com.vkmint.common.nonNullNoEmpty
import com.vkmint.android.util.Utils
import com.vkmint.android.util.Utils.getSelected
import com.vkmint.common.util.coroutines.CompositeJob
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain
import com.vkmint.common.util.coroutines.CoroutinesUtils.hiddenIO

class ImportantMessagesPresenter(accountId: Long, savedInstanceState: Bundle?) :
    AbsMessageListPresenter<IImportantMessagesView>(accountId, savedInstanceState) {
    private val fInteractor: IMessagesRepository = messages
    private val actualDataDisposable = CompositeJob()
    private var actualDataReceived = false
    private var endOfContent = false
    private var actualDataLoading = false
    override fun onDestroyed() {
        actualDataDisposable.cancel()
        super.onDestroyed()
    }

    private fun loadActualData(offset: Int) {
        actualDataLoading = true
        resolveRefreshingView()
        actualDataDisposable.add(
            fInteractor.getImportantMessages(accountId, 50, offset)
                .fromIOToMain({ data ->
                    onActualDataReceived(
                        offset,
                        data
                    )
                }) { t -> onActualDataGetError(t) })
    }

    fun fireMessageRestoreClick(message: Message) {
        val cmId = message.cmId
        appendJob(
            fInteractor.restoreMessage(accountId, accountId, cmId)
                .fromIOToMain({ onMessageRestoredSuccessfully(cmId) }) { t ->
                    showError(t)
                })
    }

    fun fireImportantMessageClick(message: Message, position: Int) {
        val actionModeActive = Utils.countOfSelection(data)
        if (actionModeActive > 0) {
            message.isSelected = !message.isSelected
            resolveActionMode()
            safeNotifyItemChanged(position)
        } else {
            view?.goToMessagesLookup(
                accountId,
                message.peerId,
                message.cmId
            )
        }
    }

    private fun onMessageRestoredSuccessfully(cmId: Int) {
        val message = findById(cmId)
        if (message != null) {
            message.setDeleted(false)
            safeNotifyDataChanged()
        }
    }

    private fun onActualDataReceived(offset: Int, recv: List<Message>) {
        actualDataLoading = false
        endOfContent = data.isEmpty()
        actualDataReceived = true
        if (offset == 0) {
            data.clear()
            data.addAll(recv)
            safeNotifyDataChanged()
        } else {
            val startSize = data.size
            data.addAll(recv)
            view?.notifyItemsAdded(
                startSize,
                recv.size
            )
        }
        resolveRefreshingView()
    }

    private fun onActualDataGetError(t: Throwable) {
        actualDataLoading = false
        showError(t)
        resolveRefreshingView()
    }

    override fun onActionModeForwardClick() {
        super.onActionModeForwardClick()
        val selected: ArrayList<Message> = getSelected(data)
        if (selected.isNotEmpty()) {
            view?.forwardMessages(
                accountId,
                selected
            )
        }
    }

    override fun onActionModeDeleteClick() {
        super.onActionModeDeleteClick()
        val ids = ArrayList<Int>(data.size)
        for (i in data) {
            if (i.isSelected) {
                ids.add(i.cmId)
            }
        }
        if (ids.nonNullNoEmpty()) {
            appendJob(
                fInteractor.deleteMessages(
                    accountId,
                    accountId,
                    ids,
                    deleteForAll = false,
                    spam = false
                )
                    .fromIOToMain({ onMessagesDeleteSuccessfully(ids) }) { t ->
                        showError(t)
                    })
        }
    }

    override fun onActionModeSpamClick() {
        super.onActionModeDeleteClick()
        val ids = ArrayList<Int>(data.size)
        for (i in data) {
            if (i.isSelected) {
                ids.add(i.cmId)
            }
        }
        if (ids.nonNullNoEmpty()) {
            appendJob(
                fInteractor.deleteMessages(
                    accountId, accountId, ids,
                    deleteForAll = false, spam = true
                )
                    .fromIOToMain({ onMessagesDeleteSuccessfully(ids) }) { t ->
                        showError(t)
                    })
        }
    }

    private fun onMessagesDeleteSuccessfully(ids: Collection<Int>) {
        for (id in ids) {
            findById(id)?.setDeleted(true)
        }
        safeNotifyDataChanged()
    }

    override fun onGuiResumed() {
        super.onGuiResumed()
        resolveRefreshingView()
    }

    private fun resolveRefreshingView() {
        resumedView?.showRefreshing(
            actualDataLoading
        )
    }

    fun fireScrollToEnd(): Boolean {
        if (!endOfContent && data.nonNullNoEmpty() && actualDataReceived && !actualDataLoading) {
            loadActualData(data.size)
            return false
        }
        return true
    }

    private fun checkPosition(position: Int): Boolean {
        return position >= 0 && data.size > position
    }

    fun fireRemoveImportant(position: Int) {
        if (!checkPosition(position)) {
            return
        }
        val msg = data[position]
        appendJob(
            fInteractor.markAsImportant(
                accountId,
                msg.peerId,
                setOf(msg.cmId),
                0
            )
                .fromIOToMain({
                    data.removeAt(position)
                    safeNotifyDataChanged()
                }) { })
    }

    fun fireRefresh() {
        actualDataDisposable.clear()
        actualDataLoading = false
        loadActualData(0)
    }

    fun fireTranscript(voiceMessageId: String?, peerId: Long, cmId: Int) {
        appendJob(
            fInteractor.recogniseAudioMessage(accountId, voiceMessageId, cmId, peerId)
                .hiddenIO()
        )
    }

    init {
        loadActualData(0)
    }
}