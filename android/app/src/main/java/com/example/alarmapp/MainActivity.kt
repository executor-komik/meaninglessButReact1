package com.example.alarmapp

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Window
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.alarmapp.data.AlarmDao
import com.example.alarmapp.data.AlarmDatabase
import com.example.alarmapp.data.AlarmEntity
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var openingHour = 0
    private var openingMinute = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val openingTime = if (
            savedInstanceState?.containsKey(STATE_OPENING_HOUR) == true &&
            savedInstanceState.containsKey(STATE_OPENING_MINUTE)
        ) {
            LocalTime.of(
                savedInstanceState.getInt(STATE_OPENING_HOUR),
                savedInstanceState.getInt(STATE_OPENING_MINUTE),
            )
        } else {
            LocalTime.now()
        }
        openingHour = openingTime.hour
        openingMinute = openingTime.minute
        styleSystemBars(window)
        setContent {
            AlarmTheme {
                AlarmScreen(openingHour, openingMinute)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(STATE_OPENING_HOUR, openingHour)
        outState.putInt(STATE_OPENING_MINUTE, openingMinute)
        super.onSaveInstanceState(outState)
    }

    companion object {
        private const val STATE_OPENING_HOUR = "zalarm.opening_hour"
        private const val STATE_OPENING_MINUTE = "zalarm.opening_minute"
    }
}

@Composable
private fun AlarmScreen(openingHour: Int, openingMinute: Int) {
    val context = LocalContext.current
    val dao = remember { AlarmDatabase.getInstance(context).alarmDao() }
    val alarms by dao.observeAlarms().collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    var selectedHour by rememberSaveable { mutableIntStateOf(openingHour) }
    var selectedMinute by rememberSaveable { mutableIntStateOf(openingMinute) }
    var youtubeUrl by remember { mutableStateOf("") }
    var editingAlarmId by remember { mutableStateOf<Int?>(null) }
    var pendingSave by remember { mutableStateOf<PendingAlarmSave?>(null) }
    var pendingEnableAlarmId by remember { mutableStateOf<Int?>(null) }
    var deleteCandidate by remember { mutableStateOf<AlarmEntity?>(null) }

    fun resetForm() {
        selectedHour = openingHour
        selectedMinute = openingMinute
        youtubeUrl = ""
        editingAlarmId = null
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Turn on notifications so sound alarms can reach you.",
                )
            }
        }
    }
    val fullScreenSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        val hasAccess = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        scope.launch {
            snackbarHostState.showSnackbar(
                if (hasAccess) {
                    "Full-screen alarm access is on."
                } else {
                    "Tap the alarm notification to open your link and controls."
                },
            )
        }
    }
    val exactAlarmSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        if (AlarmScheduler.canScheduleExactAlarms(context)) {
            pendingSave?.let { save ->
                pendingSave = null
                scope.launch {
                    try {
                        saveAlarmChange(dao, context, save)
                        resetForm()
                        snackbarHostState.showSnackbar("Alarm saved.")
                        requestFullScreenAlarmAccess(context, fullScreenSettingsLauncher)
                    } catch (error: IllegalStateException) {
                        snackbarHostState.showSnackbar(error.message ?: "Could not save this alarm.")
                    } catch (error: SecurityException) {
                        snackbarHostState.showSnackbar("Allow alarm access and try again.")
                    }
                }
            }
            pendingEnableAlarmId?.let { id ->
                pendingEnableAlarmId = null
                scope.launch {
                    try {
                        dao.getAlarmById(id)?.let { alarm ->
                            val enabledAlarm = alarm.copy(isEnabled = true)
                            dao.update(enabledAlarm)
                            AlarmScheduler.schedule(context, enabledAlarm)
                            requestFullScreenAlarmAccess(context, fullScreenSettingsLauncher)
                        }
                    } catch (error: IllegalStateException) {
                        snackbarHostState.showSnackbar(
                            error.message ?: "Could not enable this alarm.",
                        )
                    } catch (error: SecurityException) {
                        snackbarHostState.showSnackbar("Allow alarm access and try again.")
                    }
                }
            }
        } else {
            pendingSave = null
            pendingEnableAlarmId = null
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Allow Alarms & reminders access to schedule alarms.",
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun requestExactAlarmAccess() {
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            .setData(Uri.parse("package:${context.packageName}"))
        try {
            exactAlarmSettingsLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            scope.launch {
                snackbarHostState.showSnackbar("Unable to open Alarms & reminders settings.")
            }
        }
    }

    val validLink = isYouTubeLink(youtubeUrl)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZalarmPaper),
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { contentPadding ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .padding(horizontal = 20.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    top = 26.dp,
                    bottom = 36.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Column {
                        Text(
                            "TIME TO\nGET UP.",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 36.sp,
                            lineHeight = 40.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Set a daily alarm. Keep it simple.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

                item {
                    BrutalistCard(containerColor = ZalarmYellow) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                        ) {
                            Text(
                                "SET ALARM",
                                color = ZalarmInk,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Black,
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "HOUR",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(Modifier.width(32.dp))
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "MINUTE",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TimeWheelPicker(
                                    value = selectedHour,
                                    range = 0..23,
                                    label = "Hour",
                                    onValueChange = { selectedHour = it },
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    ":",
                                    color = ZalarmInk,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Black,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(32.dp),
                                )
                                TimeWheelPicker(
                                    value = selectedMinute,
                                    range = 0..59,
                                    label = "Minute",
                                    onValueChange = { selectedMinute = it },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Scroll or tap a value · any minute, any hour.",
                                color = ZalarmInk,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(16.dp))
                            OutlinedTextField(
                                value = youtubeUrl,
                                onValueChange = { youtubeUrl = it },
                                label = { Text("YouTube link · optional") },
                                placeholder = { Text("youtube.com/watch?v=...") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Done,
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ZalarmInk,
                                    unfocusedBorderColor = ZalarmInk,
                                    focusedLabelColor = ZalarmInk,
                                    unfocusedLabelColor = ZalarmInk,
                                    focusedTextColor = ZalarmInk,
                                    unfocusedTextColor = ZalarmInk,
                                    cursorColor = ZalarmInk,
                                    focusedContainerColor = ZalarmPaper,
                                    unfocusedContainerColor = ZalarmPaper,
                                ),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (!validLink) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Use a standard YouTube video link, like youtube.com/watch?v=...",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "⚠️ In-app playback loops when YouTube allows embedding. Age, region, sign-in, network, or autoplay restrictions may still require a tap or prevent looping.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    if (!validLink) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                "That link doesn’t look like YouTube yet.",
                                            )
                                        }
                                    } else {
                                        val save = PendingAlarmSave(
                                            alarmId = editingAlarmId,
                                            hour = selectedHour,
                                            minute = selectedMinute,
                                            youtubeUrl = youtubeUrl.trim(),
                                        )
                                        if (AlarmScheduler.canScheduleExactAlarms(context)) {
                                            scope.launch {
                                                try {
                                                    saveAlarmChange(dao, context, save)
                                                    resetForm()
                                                    snackbarHostState.showSnackbar(
                                                        if (save.alarmId == null) {
                                                            "Alarm saved."
                                                        } else {
                                                            "Alarm updated."
                                                        },
                                                    )
                                                    requestFullScreenAlarmAccess(
                                                        context,
                                                        fullScreenSettingsLauncher,
                                                    )
                                                } catch (error: IllegalStateException) {
                                                    snackbarHostState.showSnackbar(
                                                        error.message ?: "Could not save this alarm.",
                                                    )
                                                } catch (error: SecurityException) {
                                                    snackbarHostState.showSnackbar(
                                                        "Allow alarm access and try again.",
                                                    )
                                                }
                                            }
                                        } else {
                                            pendingSave = save
                                            requestExactAlarmAccess()
                                        }
                                    }
                                },
                                enabled = validLink,
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ZalarmYellow,
                                    contentColor = ZalarmInk,
                                    disabledContainerColor = ZalarmYellow,
                                    disabledContentColor = ZalarmInk.copy(alpha = 0.45f),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .border(2.dp, ZalarmInk, RoundedCornerShape(4.dp)),
                            ) {
                                Text(
                                    if (editingAlarmId == null) "SAVE ALARM" else "UPDATE ALARM",
                                    fontWeight = FontWeight.Black,
                                )
                            }
                            if (editingAlarmId != null) {
                                TextButton(
                                    onClick = { resetForm() },
                                    colors = ButtonDefaults.textButtonColors(contentColor = ZalarmInk),
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                ) {
                                    Text("Never mind · cancel edit")
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "YOUR ALARMS",
                            color = MaterialTheme.colorScheme.onBackground,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            "${alarms.count { it.isEnabled }} ACTIVE",
                            color = ZalarmInk,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                if (alarms.isEmpty()) {
                    item {
                        BrutalistCard(containerColor = ZalarmYellow) {
                            Text(
                                "No alarms yet. Add one above to get started.",
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                            )
                        }
                    }
                } else {
                    items(alarms, key = { it.id }) { alarm ->
                        AlarmCard(
                            alarm = alarm,
                            onEnabledChange = { enabled ->
                                scope.launch {
                                    if (enabled &&
                                        !AlarmScheduler.canScheduleExactAlarms(context)
                                    ) {
                                        pendingEnableAlarmId = alarm.id
                                        requestExactAlarmAccess()
                                    } else {
                                        val updatedAlarm = alarm.copy(isEnabled = enabled)
                                        dao.update(updatedAlarm)
                                        if (enabled) {
                                            try {
                                                AlarmScheduler.schedule(context, updatedAlarm)
                                                requestFullScreenAlarmAccess(
                                                    context,
                                                    fullScreenSettingsLauncher,
                                                )
                                            } catch (error: IllegalStateException) {
                                                dao.update(alarm.copy(isEnabled = false))
                                                snackbarHostState.showSnackbar(
                                                    error.message ?: "Could not enable this alarm.",
                                                )
                                            } catch (error: SecurityException) {
                                                dao.update(alarm.copy(isEnabled = false))
                                                snackbarHostState.showSnackbar(
                                                    "Allow alarm access and try again.",
                                                )
                                            }
                                        } else {
                                            AlarmScheduler.cancel(context, alarm)
                                        }
                                    }
                                }
                            },
                            onEdit = {
                                selectedHour = alarm.hour
                                selectedMinute = alarm.minute
                                youtubeUrl = alarm.youtubeUrl
                                editingAlarmId = alarm.id
                                scope.launch { listState.animateScrollToItem(0) }
                            },
                            onDelete = { deleteCandidate = alarm },
                        )
                    }
                }

                item {
                    Text(
                        "Video alarms open in Zalarm after unlock. YouTube may still require a tap. No link? Sound and vibration.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    )
                }
            }
        }
    }

    deleteCandidate?.let { alarm ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            shape = RoundedCornerShape(4.dp),
            containerColor = ZalarmPaper,
            title = { Text("Delete this alarm?") },
            text = { Text("This alarm and its schedule will be removed.") },
            confirmButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = ZalarmInk),
                    onClick = {
                        scope.launch {
                            AlarmScheduler.cancel(context, alarm)
                            dao.delete(alarm)
                            if (editingAlarmId == alarm.id) resetForm()
                            deleteCandidate = null
                        }
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteCandidate = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = ZalarmInk),
                ) {
                    Text("Keep it")
                }
            },
        )
    }
}

@Composable
private fun AlarmCard(
    alarm: AlarmEntity,
    onEnabledChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    BrutalistCard(containerColor = ZalarmPaper) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    String.format(Locale.getDefault(), "%02d:%02d", alarm.hour, alarm.minute),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Black,
                )
                Switch(
                    checked = alarm.isEnabled,
                    onCheckedChange = onEnabledChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ZalarmInk,
                        checkedTrackColor = ZalarmYellow,
                        checkedBorderColor = ZalarmInk,
                        uncheckedThumbColor = ZalarmPaper,
                        uncheckedTrackColor = ZalarmPaper,
                        uncheckedBorderColor = ZalarmInk,
                    ),
                )
            }
            Text(
                if (alarm.youtubeUrl.isNotBlank()) "VIDEO ALARM · IN-APP PLAYER"
                else "SOUND ALARM · SOUND + VIBRATION",
                color = ZalarmInk,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (alarm.isEnabled) "DAILY · ON" else "PAUSED",
                color = if (alarm.isEnabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onEdit,
                    colors = ButtonDefaults.textButtonColors(contentColor = ZalarmInk),
                ) {
                    Text("EDIT", color = ZalarmInk, fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = ZalarmInk),
                ) {
                    Text("DELETE", color = ZalarmInk, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun BrutalistCard(
    containerColor: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 4.dp, bottom = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 4.dp, y = 4.dp)
                .background(ZalarmInk, shape),
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = containerColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = BorderStroke(2.dp, ZalarmInk),
            content = content,
        )
    }
}

private data class PendingAlarmSave(
    val alarmId: Int?,
    val hour: Int,
    val minute: Int,
    val youtubeUrl: String,
)

private suspend fun saveAlarmChange(
    dao: AlarmDao,
    context: android.content.Context,
    save: PendingAlarmSave,
) {
    if (save.alarmId == null) {
        val alarm = AlarmEntity(
            hour = save.hour,
            minute = save.minute,
            youtubeUrl = save.youtubeUrl,
        )
        val id = dao.insert(alarm)
        AlarmScheduler.schedule(context, alarm.copy(id = id.toInt()))
        return
    }

    val oldAlarm = dao.getAlarmById(save.alarmId)
        ?: throw IllegalStateException("That alarm no longer exists.")
    val updatedAlarm = oldAlarm.copy(
        hour = save.hour,
        minute = save.minute,
        youtubeUrl = save.youtubeUrl,
    )
    dao.update(updatedAlarm)
    if (updatedAlarm.isEnabled) {
        AlarmScheduler.schedule(context, updatedAlarm)
    } else {
        AlarmScheduler.cancel(context, oldAlarm)
    }
}

private fun isYouTubeLink(rawUrl: String): Boolean {
    if (rawUrl.isBlank()) return true
    return YouTubeVideoUrl.extractVideoId(rawUrl) != null
}

private fun requestFullScreenAlarmAccess(
    context: android.content.Context,
    launcher: ActivityResultLauncher<Intent>,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
        context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    ) {
        return
    }
    val intent = Intent(
        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
        Uri.parse("package:${context.packageName}"),
    )
    try {
        launcher.launch(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(
            context,
            "Tap the alarm notification to open your link and controls.",
            Toast.LENGTH_LONG,
        ).show()
    }
}

@Suppress("DEPRECATION")
private fun styleSystemBars(window: Window) {
    window.statusBarColor = ZalarmPaper.toArgb()
    window.navigationBarColor = ZalarmPaper.toArgb()
    WindowInsetsControllerCompat(window, window.decorView).apply {
        isAppearanceLightStatusBars = true
        isAppearanceLightNavigationBars = true
    }
}
