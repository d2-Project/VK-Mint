package com.vkmint.common.util.coroutines

import com.vkmint.common.Common
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

object CoroutinesUtils {
    @Volatile
    var toastErrorHandler: ((Throwable) -> Unit)? = null

    val coroutineExceptionHandlerWithToast = CoroutineExceptionHandler { _, throwable ->
        throwable.printStackTrace()
        toastErrorHandler?.invoke(throwable)
    }

    val coroutineExceptionHandlerEmpty = CoroutineExceptionHandler { _, throwable ->
        if (Common.isDebug) {
            throwable.printStackTrace()
        }
    }

    inline fun <reified T> Flow<T>.fromIOToMain(
        crossinline onSuccess: suspend CoroutineScope.(result: T) -> Unit,
        crossinline onError: suspend CoroutineScope.(exception: Throwable) -> Unit
    ): Job {
        return CoroutineScope(Dispatchers.IO + coroutineExceptionHandlerEmpty).launch {
            catch {
                withContext(Dispatchers.Main) {
                    try {
                        onError(it)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        if (Common.isDebug) {
                            e.printStackTrace()
                        }
                    }
                }
            }.collect {
                withContext(Dispatchers.Main) {
                    try {
                        onSuccess(it)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        try {
                            onError(e)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (inner: Throwable) {
                            if (Common.isDebug) {
                                inner.printStackTrace()
                            }
                        }
                    }
                }
            }
        }
    }

    inline fun <reified T> Flow<T>.fromIOToMain(
        crossinline onSuccess: suspend CoroutineScope.(result: T) -> Unit,
    ): Job {
        return CoroutineScope(Dispatchers.IO + coroutineExceptionHandlerEmpty).launch {
            catch {
                if (Common.isDebug) {
                    it.printStackTrace()
                }
            }.collect {
                withContext(Dispatchers.Main) {
                    try {
                        onSuccess(it)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        if (Common.isDebug) {
                            e.printStackTrace()
                        }
                    }
                }
            }
        }
    }

    inline fun <reified T> Flow<T>.fromIO(crossinline onSuccess: suspend CoroutineScope.(result: T) -> Unit): Job {
        return CoroutineScope(Dispatchers.IO + coroutineExceptionHandlerEmpty).launch {
            catch {
                if (Common.isDebug) {
                    it.printStackTrace()
                }
            }.collect {
                onSuccess(it)
            }
        }
    }

    inline fun <reified T> Flow<T>.hiddenIO(): Job {
        return CoroutineScope(Dispatchers.IO + coroutineExceptionHandlerEmpty).launch {
            catch {
                if (Common.isDebug) {
                    it.printStackTrace()
                }
            }.collect {}
        }
    }

    inline fun <reified T> Flow<T>.toMain(
        crossinline onSuccess: suspend CoroutineScope.(result: T) -> Unit
    ): Job {
        return CoroutineScope(Dispatchers.Main + coroutineExceptionHandlerEmpty).launch {
            catch {
                if (Common.isDebug) {
                    it.printStackTrace()
                }
            }.collect {
                try {
                    onSuccess(it)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    if (Common.isDebug) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    inline fun inMainThread(crossinline block: suspend CoroutineScope.() -> Unit): Job {
        return CoroutineScope(Dispatchers.Main + coroutineExceptionHandlerEmpty).launch {
            block.invoke(this)
        }
    }

    suspend inline fun isActive(): Boolean = currentCoroutineContext().isActive

    inline fun <reified T> emptyListFlow(): Flow<List<T>> {
        return flow {
            emit(emptyList())
        }
    }

    inline fun <reified T, reified R> emptyMapFlow(): Flow<Map<T, R>> {
        return flow {
            emit(emptyMap())
        }
    }

    fun emptyTaskFlow(): Flow<Boolean> {
        return flow {
            emit(false)
        }
    }

    fun delayTaskFlow(timeMillis: Long): Flow<Boolean> {
        return flow {
            delay(timeMillis.milliseconds)
            emit(true)
        }
    }

    inline fun <reified T> Flow<T>.delayedFlow(timeMillis: Long): Flow<T> {
        val t = this
        return flow {
            delay(timeMillis.milliseconds)
            if (isActive()) {
                emit(t.single())
            }
        }
    }

    inline fun <reified T, reified R> Flow<T>.andThen(flow: Flow<R>): Flow<R> {
        return flatMapConcat {
            flow
        }
    }

    inline fun <reified T> dummy(): suspend CoroutineScope.(T) -> Unit = {}
    fun ignore(): suspend CoroutineScope.(Throwable) -> Unit = {
        if (Common.isDebug) {
            it.printStackTrace()
        }
    }

    fun Flow<Int>.checkInt(): Flow<Boolean> {
        return map { it == 1 }
    }

    fun Flow<Int>.checkIntOverZero(): Flow<Boolean> {
        return map { it > 0 }
    }

    inline fun <reified T> Flow<T>.ignoreElement(): Flow<Boolean> {
        return map { true }
    }

    inline fun <reified T> Flow<T>.repeatUntil(
        crossinline needRepeat: () -> Boolean,
        delayMS: Long
    ): Flow<Boolean> {
        val t = this
        return flow {
            while (needRepeat() && isActive()) {
                t.single()
                if (delayMS > 0) {
                    delay(delayMS.milliseconds)
                }
            }
            emit(true)
        }
    }

    inline fun <reified T> toFlow(p: T): Flow<T> {
        return flow {
            emit(p)
        }
    }

    inline fun <reified T> toFlowThrowable(p: Throwable): Flow<T> {
        return flow {
            throw p
        }
    }

    inline fun <reified T> List<Flow<T>>.mergeFlows(): Flow<Boolean> {
        val th = this
        return flow {
            for (i in th) {
                if (!isActive()) {
                    break
                }
                i.single()
            }
            emit(true)
        }
    }

    inline fun <reified T> Flow<T>.fromScopeToMain(
        scope: CoroutineScope,
        crossinline onSuccess: suspend CoroutineScope.(result: T) -> Unit,
        crossinline onError: suspend CoroutineScope.(exception: Throwable) -> Unit
    ): Job {
        return scope.launch {
            catch {
                withContext(Dispatchers.Main) {
                    onError(it)
                }
            }.collect {
                withContext(Dispatchers.Main) {
                    onSuccess(it)
                }
            }
        }
    }

    inline fun <reified T> Flow<T>.fromScopeToMain(
        scope: CoroutineScope,
        crossinline onSuccess: suspend CoroutineScope.(result: T) -> Unit,
    ): Job {
        return scope.launch {
            catch {
                if (Common.isDebug) {
                    it.printStackTrace()
                }
            }.collect {
                withContext(Dispatchers.Main) {
                    onSuccess(it)
                }
            }
        }
    }

    inline fun <reified T> Flow<T>.syncSingle(): T {
        return runBlocking(Dispatchers.IO) {
            single()
        }
    }

    inline fun <reified T> Flow<T>.syncSingleSafe(): T? {
        try {
            return runBlocking(Dispatchers.IO) {
                single()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (Common.isDebug) {
                e.printStackTrace()
            }
            return null
        }
    }

    inline fun <reified T> Flow<T>.syncSingleSafe(default: T): T {
        return try {
            runBlocking(Dispatchers.IO) {
                single()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (Common.isDebug) {
                e.printStackTrace()
            }
            default
        }
    }

    inline fun <reified T> Flow<T>.sharedFlowToMain(
        crossinline onSuccess: suspend CoroutineScope.(result: T) -> Unit
    ): Job {
        return CoroutineScope(Dispatchers.IO + coroutineExceptionHandlerEmpty).launch {
            collect {
                withContext(Dispatchers.Main) {
                    try {
                        onSuccess(it)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        if (Common.isDebug) {
                            e.printStackTrace()
                        }
                    }
                }
            }
        }
    }

    inline fun <reified T> MutableSharedFlow<T>.myEmit(value: T): Job {
        return CoroutineScope(Dispatchers.IO + coroutineExceptionHandlerEmpty).launch {
            emit(value)
        }
    }

    inline fun <reified T> createPublishSubject(): MutableSharedFlow<T> {
        return MutableSharedFlow(
            replay = 0,
            extraBufferCapacity = 0, BufferOverflow.SUSPEND
        )
    }
}