package com.adishura.octavia.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** Speed over the last few seconds, so it is steady but still drops when the network does. Pure, so it is unit-tested. */
class SpeedMeter(private val windowMs: Long = 3_000) {
    private companion object { const val MIN_SPAN_MS = 300L }
    private val samples = ArrayDeque<Pair<Long, Long>>()

    /** Adds the bytes done so far at [timeMs]; returns bytes per second. */
    fun sample(timeMs: Long, bytes: Long): Long {
        // A retried request starts again from zero.
        if (samples.isNotEmpty() && bytes < samples.last().second) samples.clear()
        samples.addLast(timeMs to bytes)
        while (samples.size > 2 && timeMs - samples.first().first > windowMs) samples.removeFirst()
        val (t, b) = samples.first()
        // Over a shorter time the first burst would read as an impossible speed.
        return if (timeMs - t >= MIN_SPAN_MS) (bytes - b) * 1000 / (timeMs - t) else 0
    }
}

/** Every upload and download since Octavia was opened, for the Progress pages. Kept in memory only. */
object Transfers {
    enum class Kind { Upload, Download }

    /** [Finishing]: every byte is sent and GitHub is saving the file. */
    enum class State { Waiting, Running, Finishing, Done, Failed }

    /** [total] is -1 while the size isn't known; speeds are bytes per second. [average] is set once done. */
    data class Item(
        val id: Int,
        val kind: Kind,
        val name: String,
        val place: String,
        val total: Long = -1,
        val done: Long = 0,
        val speed: Long = 0,
        val average: Long = 0,
        val state: State = State.Waiting,
        val error: String? = null,
    ) {
        val active get() = state != State.Done && state != State.Failed
        val progress: Float? get() = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else null
        /** null when it can't be told yet. */
        val secondsLeft: Long? get() = if (state == State.Running && speed > 0 && total > done) (total - done) / speed + 1 else null
    }

    private class Live(val cancel: () -> Unit) {
        val meter = SpeedMeter()
        @Volatile var startedAt = 0L
        @Volatile var done = 0L
        @Volatile var total = -1L
    }

    private const val KEEP_FINISHED = 50
    private const val TICK_MS = 400L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val live = ConcurrentHashMap<Int, Live>()
    private val ids = AtomicInteger()
    private var ticker: Job? = null
    private val _items = MutableStateFlow<List<Item>>(emptyList())
    /** Newest first. */
    val items: StateFlow<List<Item>> = _items

    private fun now() = System.nanoTime() / 1_000_000

    fun add(kind: Kind, name: String, place: String, total: Long, cancel: () -> Unit): Int {
        val id = ids.incrementAndGet()
        live[id] = Live(cancel).also { it.total = total }
        _items.update { old ->
            // Trying again replaces the failed line.
            val kept = old.filterNot { it.state == State.Failed && it.kind == kind && it.name == name && it.place == place }
            var finished = 0
            listOf(Item(id, kind, name, place, total)) + kept.filter { it.active || finished++ < KEEP_FINISHED }
        }
        return id
    }

    fun begin(id: Int) {
        val l = live[id] ?: return
        l.startedAt = now()
        l.meter.sample(l.startedAt, 0)
        set(id) { it.copy(state = State.Running) }
        synchronized(this) { if (ticker == null) ticker = scope.launch { tick() } }
    }

    /** Cheap: called for every piece of the file. The screen is refreshed by [tick]. */
    fun progress(id: Int, done: Long, total: Long) {
        val l = live[id] ?: return
        l.done = done
        if (total > 0) l.total = total
    }

    /** [error] null means it worked. */
    fun finish(id: Int, error: String? = null) {
        val l = live.remove(id) ?: return
        val ms = (now() - l.startedAt).coerceAtLeast(1)
        set(id) {
            if (error != null) it.copy(state = State.Failed, error = error, done = l.done, total = l.total, speed = 0)
            else it.copy(state = State.Done, done = l.done, total = l.done, speed = 0, average = l.done * 1000 / ms)
        }
    }

    fun cancel(id: Int) {
        live.remove(id)?.cancel?.invoke()
        _items.update { l -> l.filter { it.id != id } }
    }

    fun clearFinished(kind: Kind) = _items.update { l -> l.filter { it.active || it.kind != kind } }

    /** On sign-out: nothing more may be sent or fetched with the old token, and the names may be private. */
    fun cancelAll() {
        live.keys.toList().forEach(::cancel)
        _items.value = emptyList()
    }

    private suspend fun tick() {
        while (true) {
            delay(TICK_MS)
            val t = now()
            val running = live.filterValues { it.startedAt > 0 }
            val speeds = running.mapValues { (_, l) -> l.meter.sample(t, l.done) }
            _items.update { list ->
                list.map { item ->
                    val l = running[item.id]
                    if (l == null || !item.active) item
                    else item.copy(
                        done = l.done, total = l.total, speed = speeds[item.id] ?: 0,
                        state = if (item.kind == Kind.Upload && l.total > 0 && l.done >= l.total) State.Finishing else State.Running,
                    )
                }
            }
            synchronized(this) { if (live.values.none { it.startedAt > 0 }) { ticker = null; return } }
        }
    }

    private fun set(id: Int, f: (Item) -> Item) = _items.update { l -> l.map { if (it.id == id) f(it) else it } }
}
