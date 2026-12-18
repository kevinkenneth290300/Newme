package com.example.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class UiWriteQueue(private val scope: CoroutineScope, private val onError: (String) -> Unit, private val afterWrite: suspend () -> Unit = {}) {
    private val pending = mutableSetOf<Job>()
    private val maintenance = AtomicBoolean(false)
    val isMaintaining: Boolean get() = maintenance.get()

    fun launch(block: suspend () -> Unit): Job = launch({ true }, block)

    internal fun launch(shouldRefresh: () -> Boolean, block: suspend () -> Unit): Job {
        val job = synchronized(pending) {
            if (isMaintaining) null else scope.launch(start = CoroutineStart.LAZY) {
                try {
                    block()
                    if (shouldRefresh()) afterWrite()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    onError(SAVE_ERROR)
                }
            }.also { pending.add(it) }
        } ?: run {
            onError(MAINTENANCE_MESSAGE)
            return Job().apply { complete() }
        }
        job.invokeOnCompletion { synchronized(pending) { pending.remove(job) } }
        job.start()
        return job
    }

    suspend fun awaitIdle() {
        while (true) {
            val jobs = synchronized(pending) { pending.toList() }
            if (jobs.isEmpty()) return
            jobs.joinAll()
        }
    }

    suspend fun withMaintenance(block: suspend () -> Unit) {
        check(synchronized(pending) { maintenance.compareAndSet(false, true) }) { "Another local data operation is in progress." }
        try {
            awaitIdle()
            block()
        } finally {
            maintenance.set(false)
        }
    }

    companion object {
        const val MAINTENANCE_MESSAGE = "Wait for the backup, restore, or reset to finish before changing records."
        internal const val SAVE_ERROR = "Could not save locally. Please try again; existing records were kept."
    }
}