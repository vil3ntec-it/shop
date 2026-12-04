package ir.vil3ntec.tohid.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Drain work that can publish counts, dispatch a slip or write a sale before replacing the open ledger. */
internal class OrderWorkspace {
  private val jobs = mutableSetOf<Job>()
  private val handoff = Mutex()
  private var changing = false
  private val version = MutableStateFlow(0L)
  val revision = version.asStateFlow()

  suspend fun <T> run(block: suspend () -> T): T = coroutineScope {
    val job = coroutineContext.job
    synchronized(jobs) {
      if (changing) throw CancellationException("Order workspace changed")
      jobs.add(job)
    }
    try {
      block()
    } finally {
      synchronized(jobs) { jobs.remove(job) }
    }
  }

  suspend fun <T> change(block: suspend () -> T): T = handoff.withLock {
    val pending = synchronized(jobs) {
      changing = true
      jobs.toList()
    }
    try {
      pending.forEach { it.cancel() }
      pending.joinAll()
      block()
    } finally {
      synchronized(jobs) { changing = false }
      version.value++
    }
  }
}
