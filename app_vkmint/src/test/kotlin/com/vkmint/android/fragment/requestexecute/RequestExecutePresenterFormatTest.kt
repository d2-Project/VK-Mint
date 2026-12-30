package com.vkmint.android.fragment.requestexecute

import com.vkmint.android.api.interfaces.IOtherApi
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestExecutePresenterFormatTest {
    @Test
    fun toPrettyFormat_readsClosedRawResponseBytesSafely() {
        val raw = IOtherApi.RawResponse(
            bytes = """{"response":{"ok":1}}""".toByteArray(Charsets.UTF_8),
            isMsgPack = false
        )
        val pretty = RequestExecutePresenter.toPrettyFormat(raw)
        assertTrue(pretty.contains("\"ok\": 1"))
    }
}
