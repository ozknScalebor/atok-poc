package dev.atok.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.atok.mobile.AppController
import dev.atok.mobile.api.Conversation
import dev.atok.mobile.api.LoginChallenge
import dev.atok.mobile.geo.CoordinateFormat
import dev.atok.mobile.geo.Coordinates
import dev.atok.mobile.i18n.Language
import dev.atok.mobile.i18n.Strings
import dev.atok.mobile.i18n.fmt
import dev.atok.mobile.i18n.stringsFor
import kotlinx.coroutines.launch

private val AtokColors = lightColorScheme(primary = Color(0xFF0D3B66), secondary = Color(0xFFEE964B), error = Color(0xFFD62828))

@Composable
fun App(controller: AppController) {
    val session by controller.session.collectAsState()
    val language by controller.language.collectAsState()
    val s = stringsFor(language)
    MaterialTheme(colorScheme = AtokColors) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
            if (session == null) LoginScreen(controller, s) else MainScreen(controller, s)
        }
    }
}

@Composable
private fun LanguageChips(controller: AppController) {
    val current by controller.language.collectAsState()
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Language.entries.forEach { lang ->
            FilterChip(selected = current == lang, onClick = { controller.setLanguage(lang) }, label = { Text(lang.code.uppercase()) })
        }
    }
}

@Composable
private fun LoginScreen(controller: AppController, s: Strings) {
    val scope = rememberCoroutineScope()
    val server by controller.serverUrl.collectAsState()
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var challenge by remember { mutableStateOf<LoginChallenge?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(s.appName, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            LanguageChips(controller)
        }
        val c = challenge
        if (c == null) {
            OutlinedTextField(server, controller::setServerUrl, label = { Text(s.serverUrl) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(username, { username = it }, label = { Text(s.username) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("username"))
            OutlinedTextField(
                password, { password = it }, label = { Text(s.password) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth().testTag("password"),
            )
            Button(
                enabled = !busy && username.isNotBlank() && password.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    busy = true; error = null
                    scope.launch {
                        runCatching { challenge = controller.login(username, password) }.onFailure { error = controller.describe(it) }
                        busy = false
                    }
                },
            ) { Text(s.signIn) }
        } else {
            Text(s.otpHint.fmt(c.maskedPhone))
            c.devOtp?.let { Text(s.devOtp.fmt(it), color = MaterialTheme.colorScheme.secondary) }
            OutlinedTextField(
                code, { code = it }, label = { Text(s.otp) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth(),
            )
            Button(enabled = !busy && code.isNotBlank(), modifier = Modifier.fillMaxWidth(), onClick = {
                busy = true; error = null
                scope.launch {
                    runCatching { controller.verifyOtp(c, code) }.onFailure { error = controller.describe(it) }
                    busy = false
                }
            }) { Text(s.verify) }
            TextButton(onClick = { challenge = null; code = "" }) { Text(s.cancel) }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

private enum class Tab { MAP, MESSAGES, TASKS, SETTINGS }

@Composable
private fun MainScreen(controller: AppController, s: Strings) {
    var tab by remember { mutableStateOf(Tab.MAP) }
    val online by controller.online.collectAsState()
    val pendingLocations by controller.outboxes.locations.size.collectAsState()
    val pendingMessages by controller.outboxes.messages.size.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var confirmSos by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).background(if (online) Color(0xFF2B9348) else Color(0xFFB0B0B0), CircleShape))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.appName, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(
                        if (online) s.online else s.offline,
                        color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall,
                    )
                    if (pendingLocations + pendingMessages > 0) {
                        Text(s.pendingUploads.fmt(pendingLocations, pendingMessages), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                    }
                }
                Button(onClick = { confirmSos = true }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                    Text(s.sos, fontWeight = FontWeight.Bold)
                }
            }
        },
        bottomBar = {
            NavigationBar {
                listOf(Tab.MAP to s.map, Tab.MESSAGES to s.messages, Tab.TASKS to s.tasks, Tab.SETTINGS to s.settings).forEach { (t, label) ->
                    NavigationBarItem(selected = tab == t, onClick = { tab = t }, icon = { Text(label.take(1)) }, label = { Text(label) })
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                Tab.MAP -> MapTab(controller, s)
                Tab.MESSAGES -> MessagesTab(controller, s)
                Tab.TASKS -> TasksTab(controller, s)
                Tab.SETTINGS -> SettingsTab(controller, s)
            }
        }
    }

    if (confirmSos) {
        AlertDialog(
            onDismissRequest = { confirmSos = false },
            title = { Text(s.sos) },
            text = { Text(s.sosConfirm) },
            confirmButton = {
                Button(onClick = {
                    confirmSos = false
                    scope.launch {
                        val text = runCatching { controller.sos() }.fold({ s.sosSent }, { controller.describe(it) })
                        snackbar.showSnackbar(text)
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(s.sos) }
            },
            dismissButton = { TextButton(onClick = { confirmSos = false }) { Text(s.cancel) } },
        )
    }
}

@Composable
private fun MapTab(controller: AppController, s: Strings) {
    val positions by controller.positions.collectAsState()
    val me by controller.myFix.collectAsState()
    val format by controller.coordinateFormat.collectAsState()
    Column(Modifier.fillMaxSize()) {
        PlatformMap(positions, me, Modifier.weight(1f).fillMaxWidth())
        Card(Modifier.fillMaxWidth().padding(8.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text(s.myPosition, style = MaterialTheme.typography.labelMedium)
                val fix = me
                Text(
                    if (fix == null) s.noPosition else Coordinates.format(fix.lat, fix.lon, format) + (fix.accuracyM?.let { " ±${it.toInt()} m" } ?: ""),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun MessagesTab(controller: AppController, s: Strings) {
    val scope = rememberCoroutineScope()
    val conversations by controller.conversations.collectAsState()
    val messages by controller.messages.collectAsState()
    val me by controller.session.collectAsState()
    var open by remember { mutableStateOf<Conversation?>(null) }
    var peer by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val current = open
    if (current == null) {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(peer, { peer = it }, label = { Text(s.personnelId) }, singleLine = true, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Button(enabled = peer.isNotBlank(), onClick = {
                    scope.launch {
                        runCatching { controller.startDirect(peer) }
                            .onSuccess { open = it; peer = ""; controller.openConversation(it.id) }
                            .onFailure { error = controller.describe(it) }
                    }
                }) { Text(s.start) }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (conversations.isEmpty()) Text(s.nothing, modifier = Modifier.padding(top = 16.dp))
            LazyColumn {
                items(conversations, key = { it.id }) { c ->
                    Column(Modifier.fillMaxWidth().clickable { open = c; scope.launch { controller.openConversation(c.id) } }.padding(vertical = 12.dp)) {
                        Text(c.title, fontWeight = FontWeight.SemiBold)
                        if (c.status == "PENDING_APPROVAL") Text(s.pendingApproval, color = MaterialTheme.colorScheme.secondary)
                    }
                    HorizontalDivider()
                }
            }
        }
    } else {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { open = null; controller.closeConversation() }) { Text("‹") }
                Text(current.title, style = MaterialTheme.typography.titleMedium)
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(messages, key = { it.id }) { m ->
                    val mine = m.senderId == me?.user?.id
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                        Card {
                            Column(Modifier.padding(8.dp)) {
                                if (!mine) Text(m.senderName, style = MaterialTheme.typography.labelSmall)
                                Text(m.body ?: "")
                                if (mine) Text(statusLabel(s, m.status), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(text, { text = it }, placeholder = { Text(s.typeMessage) }, modifier = Modifier.weight(1f), enabled = current.status == "ACTIVE")
                Spacer(Modifier.width(8.dp))
                Button(enabled = text.isNotBlank() && current.status == "ACTIVE", onClick = {
                    controller.sendMessage(current.id, text.trim())
                    text = ""
                }) { Text(s.send) }
            }
        }
    }
}

fun statusLabel(s: Strings, status: String): String = when (status) {
    "QUEUED" -> s.queued
    "SENT" -> s.sent
    "DELIVERED" -> s.delivered
    "READ" -> s.read
    else -> status
}

@Composable
private fun TasksTab(controller: AppController, s: Strings) {
    val scope = rememberCoroutineScope()
    val tasks by controller.tasks.collectAsState()
    LaunchedEffect(Unit) { controller.refreshTasks() }
    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (tasks.isEmpty()) item { Text(s.nothing) }
        items(tasks, key = { it.id }) { t ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(t.title, fontWeight = FontWeight.SemiBold)
                    Text("${t.taskType} · ${t.incidentId ?: ""} · ${t.masterSystem}", style = MaterialTheme.typography.labelSmall)
                    t.description?.let { Text(it) }
                    Text("${s.status}: ${s.taskStatus[t.status] ?: t.status}")
                    if (t.masterSystem == "ATOK") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("IN_PROGRESS", "DONE").filter { it != t.status }.forEach { next ->
                                TextButton(onClick = { scope.launch { runCatching { controller.setTaskStatus(t, next) } } }) {
                                    Text(s.taskStatus[next] ?: next)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(controller: AppController, s: Strings) {
    val tracking by controller.trackingEnabled.collectAsState()
    val config by controller.config.collectAsState()
    val format by controller.coordinateFormat.collectAsState()
    val session by controller.session.collectAsState()
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        session?.user?.let { u ->
            Text("${u.displayName} (${u.username})", fontWeight = FontWeight.SemiBold)
            u.licenseExpiresAt?.let { Text(s.license.fmt(it.take(10))) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.tracking)
                Text(if (tracking) s.trackingOn.fmt(config.locationIntervalSeconds) else s.trackingOff, style = MaterialTheme.typography.labelSmall)
                Text(s.interval, style = MaterialTheme.typography.labelSmall)
            }
            Switch(checked = tracking, onCheckedChange = controller::setTracking)
        }
        Text(s.language)
        LanguageChips(controller)
        Text(s.coordinateFormat)
        Column {
            CoordinateFormat.entries.forEach { f ->
                FilterChip(selected = f == format, onClick = { controller.setCoordinateFormat(f) }, label = { Text(f.name) })
            }
        }
        Button(onClick = controller::signOut) { Text(s.signOut) }
    }
}
