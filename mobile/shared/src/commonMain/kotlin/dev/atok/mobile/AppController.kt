package dev.atok.mobile

import com.russhwolf.settings.Settings
import dev.atok.mobile.api.ApiException
import dev.atok.mobile.api.AppConfig
import dev.atok.mobile.api.AtokApi
import dev.atok.mobile.api.Conversation
import dev.atok.mobile.api.LocationPoint
import dev.atok.mobile.api.LoginChallenge
import dev.atok.mobile.api.LoginRequest
import dev.atok.mobile.api.Message
import dev.atok.mobile.api.Position
import dev.atok.mobile.api.SendMessageRequest
import dev.atok.mobile.api.Task
import dev.atok.mobile.api.UserView
import dev.atok.mobile.api.AtokJson
import dev.atok.mobile.geo.CoordinateFormat
import dev.atok.mobile.i18n.Language
import dev.atok.mobile.i18n.Strings
import dev.atok.mobile.i18n.stringsFor
import dev.atok.mobile.outbox.Outboxes
import dev.atok.mobile.outbox.PendingMessage
import dev.atok.mobile.platform.PlatformInfo
import dev.atok.mobile.platform.newId
import dev.atok.mobile.platform.nowIso
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class Session(val token: String, val user: UserView)

/**
 * The field app's state and use cases, shared by Android and iOS. UI observes the StateFlows;
 * platform code feeds GNSS fixes in through [onFix] and reads [trackingIntervalSeconds].
 */
class AppController(
    private val settings: Settings,
    private val platform: PlatformInfo,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob()),
    private val clockIso: () -> String = ::nowIso,
) {
    val outboxes = Outboxes(settings)

    private val _language = MutableStateFlow(Language.fromCode(settings.getStringOrNull(KEY_LANG)))
    val language: StateFlow<Language> = _language.asStateFlow()
    val strings: Strings get() = stringsFor(_language.value)

    private val _serverUrl = MutableStateFlow(settings.getString(KEY_SERVER, platform.defaultServerUrl))
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private val _session = MutableStateFlow(restoreSession())
    val session: StateFlow<Session?> = _session.asStateFlow()

    private val _config = MutableStateFlow(AppConfig())
    val config: StateFlow<AppConfig> = _config.asStateFlow()

    private val _trackingEnabled = MutableStateFlow(settings.getBoolean(KEY_TRACKING, true))
    val trackingEnabled: StateFlow<Boolean> = _trackingEnabled.asStateFlow()

    private val _myFix = MutableStateFlow<LocationPoint?>(null)
    val myFix: StateFlow<LocationPoint?> = _myFix.asStateFlow()

    private val _online = MutableStateFlow(true)
    val online: StateFlow<Boolean> = _online.asStateFlow()

    private val _positions = MutableStateFlow<List<Position>>(emptyList())
    val positions: StateFlow<List<Position>> = _positions.asStateFlow()

    private val _tasks = MutableStateFlow<List<Task>>(emptyList())
    val tasks: StateFlow<List<Task>> = _tasks.asStateFlow()

    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _coordinateFormat = MutableStateFlow(
        runCatching { CoordinateFormat.valueOf(settings.getString(KEY_COORDS, "WGS84_DD")) }.getOrDefault(CoordinateFormat.WGS84_DD),
    )
    val coordinateFormat: StateFlow<CoordinateFormat> = _coordinateFormat.asStateFlow()

    val api = AtokApi(platform.httpClient(), { _serverUrl.value }, { _session.value?.token })

    private val flushSignal = Channel<Unit>(Channel.CONFLATED)
    private var loops: Job? = null
    var openConversationId: String? = null
        private set

    val trackingIntervalSeconds: Int get() = _config.value.locationIntervalSeconds.coerceAtLeast(5)

    val deviceId: String = settings.getStringOrNull(KEY_DEVICE) ?: newId().also { settings.putString(KEY_DEVICE, it) }

    init {
        if (_session.value != null) startLoops()
    }

    // ---- settings ---------------------------------------------------------------------------------
    fun setLanguage(lang: Language) {
        settings.putString(KEY_LANG, lang.code)
        _language.value = lang
    }

    fun setServerUrl(url: String) {
        settings.putString(KEY_SERVER, url.trim())
        _serverUrl.value = url.trim()
    }

    fun setCoordinateFormat(format: CoordinateFormat) {
        settings.putString(KEY_COORDS, format.name)
        _coordinateFormat.value = format
    }

    fun setTracking(enabled: Boolean) {
        settings.putBoolean(KEY_TRACKING, enabled)
        _trackingEnabled.value = enabled
    }

    fun clearError() {
        _error.value = null
    }

    fun describe(e: Throwable): String {
        val s = strings
        return if (e is ApiException) s.errors[e.code] ?: "${s.errorPrefix}: ${e.code} ${e.message ?: ""}".trim()
        else "${s.errorPrefix}: ${e.message}"
    }

    // ---- sign in ----------------------------------------------------------------------------------
    suspend fun login(username: String, password: String): LoginChallenge =
        api.login(LoginRequest(username.trim(), password, deviceId, platform.name, platform.model))

    suspend fun verifyOtp(challenge: LoginChallenge, code: String) {
        val result = api.verifyOtp(challenge.challengeId, code.trim())
        val session = Session(result.accessToken, result.user)
        settings.putString(KEY_TOKEN, result.accessToken)
        settings.putString(KEY_USER, AtokJson.encodeToString(UserView.serializer(), result.user))
        _session.value = session
        startLoops()
    }

    fun signOut() {
        loops?.cancel()
        loops = null
        settings.remove(KEY_TOKEN)
        settings.remove(KEY_USER)
        _session.value = null
        _positions.value = emptyList()
        _tasks.value = emptyList()
        _conversations.value = emptyList()
        _messages.value = emptyList()
    }

    private fun restoreSession(): Session? {
        val token = settings.getStringOrNull(KEY_TOKEN) ?: return null
        val user = settings.getStringOrNull(KEY_USER)?.let { runCatching { AtokJson.decodeFromString(UserView.serializer(), it) }.getOrNull() }
            ?: return null
        return Session(token, user)
    }

    // ---- location ---------------------------------------------------------------------------------
    /** Called by the platform location service for every fix (also while the screen is locked). */
    fun onFix(lat: Double, lon: Double, accuracyM: Double?, altitudeM: Double?, speedMps: Double?, headingDeg: Double?) {
        val point = LocationPoint(lat, lon, accuracyM, altitudeM, speedMps, headingDeg, platform.batteryPct(), clockIso())
        _myFix.value = point
        if (_session.value == null || !_trackingEnabled.value) return
        scope.launch {
            outboxes.locations.add(point)
            flushSignal.trySend(Unit)
        }
    }

    // ---- messaging ---------------------------------------------------------------------------------
    suspend fun openConversation(id: String) {
        openConversationId = id
        _messages.value = emptyList()
        refreshMessages()
    }

    fun closeConversation() {
        openConversationId = null
        _messages.value = emptyList()
    }

    suspend fun startDirect(personnelId: String): Conversation {
        val c = api.direct(personnelId.trim())
        refreshConversations()
        return c
    }

    /** Queues the message first (offline safe), then tries to send it right away. */
    fun sendMessage(conversationId: String, body: String) {
        val pending = PendingMessage(newId(), conversationId, body, clockIso())
        val me = _session.value?.user
        _messages.value = _messages.value + Message(
            id = "local-${pending.clientMessageId}", conversationId = conversationId, senderId = me?.id ?: "",
            senderName = me?.displayName ?: "", clientMessageId = pending.clientMessageId, body = body,
            createdAt = pending.createdAt, status = "QUEUED",
        )
        scope.launch {
            outboxes.messages.add(pending)
            flushSignal.trySend(Unit)
        }
    }

    suspend fun sos() {
        val fix = _myFix.value ?: throw IllegalStateException(strings.noPosition)
        api.sos(fix.lat, fix.lon, null)
    }

    suspend fun setTaskStatus(task: Task, status: String) {
        api.setTaskStatus(task.id, status)
        refreshTasks()
    }

    // ---- sync ---------------------------------------------------------------------------------------
    /** Uploads everything queued. Returns true when the server was reachable. */
    suspend fun flush(): Boolean {
        var reachable = true
        outboxes.locations.drain(batchSize = 200) { batch ->
            try {
                api.uploadLocations(batch)
            } catch (e: ApiException) {
                if (e.retryable) reachable = false
                if (e.status == 401) signOut()
                throw e
            }
        }
        if (reachable) {
            outboxes.messages.drain(batchSize = 1) { batch ->
                val m = batch.single()
                try {
                    val sent = api.send(m.conversationId, SendMessageRequest(m.clientMessageId, "TEXT", m.body))
                    _messages.value = _messages.value.map { if (it.clientMessageId == sent.clientMessageId) sent else it }
                } catch (e: ApiException) {
                    if (e.retryable) reachable = false
                    throw e
                }
            }
        }
        _online.value = reachable
        return reachable
    }

    suspend fun refreshAll() {
        runCatching { _config.value = api.config() }.onFailure(::noteFailure)
        refreshPositions()
        refreshTasks()
        refreshConversations()
        refreshMessages()
    }

    suspend fun refreshPositions() = runCatching { _positions.value = api.positions() }.onFailure(::noteFailure)
    suspend fun refreshTasks() = runCatching { _tasks.value = api.tasks(mine = false) }.onFailure(::noteFailure)
    suspend fun refreshConversations() = runCatching { _conversations.value = api.conversations() }.onFailure(::noteFailure)

    suspend fun refreshMessages() {
        val id = openConversationId ?: return
        runCatching {
            val server = api.messages(id)
            val queued = _messages.value.filter { it.status == "QUEUED" && server.none { s -> s.clientMessageId == it.clientMessageId } }
            _messages.value = server + queued
            val me = _session.value?.user?.id
            val unread = server.filter { it.senderId != me && it.status != "READ" }.map { it.id }
            if (unread.isNotEmpty()) api.receipts(unread.take(500), "READ")
        }.onFailure(::noteFailure)
    }

    private fun noteFailure(e: Throwable) {
        if (e is ApiException) {
            if (e.retryable) _online.value = false
            if (e.status == 401) signOut()
        }
    }

    private fun startLoops() {
        loops?.cancel()
        loops = scope.launch {
            launch {
                while (isActive) {
                    runCatching { flush() }
                    // wake up on new data or every 15 s to retry queued items
                    withTimeoutOrNull(15_000) { flushSignal.receive() }
                }
            }
            launch {
                while (isActive) {
                    refreshAll()
                    delay(20_000)
                }
            }
        }
    }

    companion object {
        const val KEY_LANG = "lang"
        const val KEY_SERVER = "serverUrl"
        const val KEY_TOKEN = "token"
        const val KEY_USER = "user"
        const val KEY_TRACKING = "tracking"
        const val KEY_DEVICE = "deviceId"
        const val KEY_COORDS = "coords"
    }
}
