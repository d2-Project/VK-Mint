package com.vkmint.android.fragment.logs

import android.os.Bundle
import com.vkmint.android.Includes
import com.vkmint.android.R
import com.vkmint.android.db.TempDataHelper
import com.vkmint.android.db.interfaces.ITempDataStorage
import com.vkmint.android.fragment.base.RxSupportPresenter
import com.vkmint.android.model.LogEvent
import com.vkmint.android.model.LogEventType
import com.vkmint.android.model.LogEventWrapper
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain

class LogsPresenter(savedInstanceState: Bundle?) :
    RxSupportPresenter<ILogsView>(savedInstanceState) {
    private val types: MutableList<LogEventType> = createTypes()
    private val events: MutableList<LogEventWrapper> = ArrayList()
    private val store: ITempDataStorage = Includes.stores.tempStore()
    private var loadingNow = false
    private fun resolveEmptyTextVisibility() {
        view?.setEmptyTextVisible(events.isEmpty())
    }

    private fun setLoading(loading: Boolean) {
        loadingNow = loading
        resolveRefreshingView()
    }

    override fun onGuiCreated(viewHost: ILogsView) {
        super.onGuiCreated(viewHost)
        viewHost.displayData(events)
        viewHost.displayTypes(types)
        resolveEmptyTextVisibility()
    }

    override fun onGuiResumed() {
        super.onGuiResumed()
        resolveRefreshingView()
    }

    private fun resolveRefreshingView() {
        resumedView?.showRefreshing(loadingNow)
    }

    fun fireClear() {
        TempDataHelper.helper.clearLogs()
        loadAll()
    }

    private fun loadAll() {
        val type = selectedType
        setLoading(true)
        appendJob(
            store.getLogAll(type)
                .fromIOToMain({ events -> onDataReceived(events) }) { throwable ->
                    onDataReceiveError(
                        throwable
                    )
                })
    }

    private fun onDataReceiveError(throwable: Throwable) {
        setLoading(false)
        view?.showThrowable(throwable)
    }

    private fun onDataReceived(events: List<LogEvent>) {
        setLoading(false)
        this.events.clear()
        for (event in events) {
            this.events.add(LogEventWrapper(event))
        }
        view?.notifyEventDataChanged()
        resolveEmptyTextVisibility()
    }

    private val selectedType: Int
        get() {
            var type = LogEvent.Type.ERROR
            for (t in types) {
                if (t.isActive) {
                    type = t.getType()
                }
            }
            return type
        }

    fun fireTypeClick(entry: LogEventType) {
        if (selectedType == entry.getType()) {
            return
        }
        for (t in types) {
            t.setActive(t.getType() == entry.getType())
        }
        view?.notifyTypesDataChanged()
        loadAll()
    }

    fun fireRefresh() {
        loadAll()
    }

    companion object {
        internal fun createTypes(): MutableList<LogEventType> {
            val types: MutableList<LogEventType> = ArrayList()
            types.add(LogEventType(LogEvent.Type.ERROR, R.string.log_type_error).setActive(true))
            return types
        }
    }

    init {
        loadAll()
    }
}