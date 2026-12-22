package dev.atok.mobile.outbox

import com.russhwolf.settings.Settings
import dev.atok.mobile.api.ApiException
import dev.atok.mobile.api.AtokJson
import dev.atok.mobile.api.LocationPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** A message written while offline. clientMessageId is the idempotency key the server deduplicates on. */
@Serializable
data class PendingMessage(val clientMessageId: String, val conversationId: String, val body: String, val createdAt: String)

/**
 * Durable FIFO queue persisted in key-value settings (SharedPreferences / NSUserDefaults).
 * Items leave the queue only after the server accepted them, so nothing is lost when the
 * network drops or the app is killed. Permanent rejections (4xx) are dropped so they cannot block the queue.
 */
class PersistentQueue<T>(
    private val settings: Settings,
    private val key: String,
    private val serializer: KSerializer<T>,
    private val capacity: Int,
) {
    private val mutex = Mutex()
    private val listSerializer = ListSerializer(serializer)
    private val _size = MutableStateFlow(load().size)
    val size: StateFlow<Int> = _size.asStateFlow()

    private fun load(): List<T> = settings.getStringOrNull(key)
        ?.let { runCatching { AtokJson.decodeFromString(listSerializer, it) }.getOrNull() }
        ?: emptyList()

    private fun store(items: List<T>) {
        settings.putString(key, AtokJson.encodeToString(listSerializer, items))
        _size.value = items.size
    }

    suspend fun add(item: T) = mutex.withLock {
        // Oldest items are dropped first when the device was offline for a very long time.
        store((load() + item).takeLast(capacity))
    }

    suspend fun snapshot(): List<T> = mutex.withLock { load() }

    /**
     * Sends items in batches of [batchSize] with [send]. Stops at the first retryable failure and keeps the
     * remaining items. Returns the number of items that left the queue.
     */
    suspend fun drain(batchSize: Int, send: suspend (List<T>) -> Unit): Int = mutex.withLock {
        var items = load()
        var removed = 0
        while (items.isNotEmpty()) {
            val batch = items.take(batchSize)
            try {
                send(batch)
            } catch (e: ApiException) {
                if (e.retryable || e.status == 401) break
                // permanent rejection: drop the batch so later items still go out
            }
            items = items.drop(batch.size)
            removed += batch.size
            store(items)
        }
        removed
    }

    suspend fun clear() = mutex.withLock { store(emptyList()) }
}

class Outboxes(settings: Settings) {
    val locations = PersistentQueue(settings, "outbox.locations", LocationPoint.serializer(), capacity = 20_000)
    val messages = PersistentQueue(settings, "outbox.messages", PendingMessage.serializer(), capacity = 2_000)
}
