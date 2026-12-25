package com.vkmint.android.util.coroutines

import com.vkmint.android.util.coroutines.CoroutinesUtils.syncSingleSafe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoroutinesUtilsTest {
    @Test
    fun syncSingleSafe_returnsValueOnSuccess() {
        assertEquals(42, flowOf(42).syncSingleSafe())
        assertEquals(42, flowOf(42).syncSingleSafe(default = -1))
    }

    @Test
    fun syncSingleSafe_returnsNullOrDefaultOnRegularException() {
        val failing = flow<Int> { throw IllegalStateException("boom") }
        assertNull(failing.syncSingleSafe())
        assertEquals(-1, failing.syncSingleSafe(default = -1))
    }

    @Test(expected = CancellationException::class)
    fun syncSingleSafe_nullableRethrowsCancellationException() {
        flow<Int> { throw CancellationException("cancelled") }.syncSingleSafe()
    }

    @Test(expected = CancellationException::class)
    fun syncSingleSafe_defaultRethrowsCancellationException() {
        flow<Int> { throw CancellationException("cancelled") }.syncSingleSafe(default = -1)
    }
}
