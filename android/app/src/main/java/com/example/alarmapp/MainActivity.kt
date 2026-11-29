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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        styleSystemBars(window)
        setContent {
            AlarmTheme {
                AlarmScreen()
            }
        }
    }
}

@Composable
private fun AlarmScreen() {
    val context = LocalContext.current
    val dao = remember { AlarmDatabase.getInstance(context).alarmDao() }
    val alarms by dao.observeAlarms().collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    var hourInput by remember { mutableStateOf("07") }
    var minuteInput by remember { mutableStateOf("00") }
    var youtubeUrl by remember { mutableStateOf("") }
    var editingAlarmId by remember { mutableStateOf<Int?>(null) }
    var pendingSave by remember { mutableStateOf<PendingAlarmSave?>(null) }
    var pendingEnableAlarmId by remember { mutableStateOf<Int?>(null) }
    var deleteCandidate by remember { mutableStateOf<AlarmEntity?>(null) }

    fun resetForm() {
        hourInput = "07"
        minuteInput = "00"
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
                    "Full-screen alarm access is on ✨"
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
                        snackbarHostState.showSnackbar("Alarm saved. You’re so set ✨")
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

    val hour = hourInput.toIntOrNull()
    val minute = minuteInput.toIntOrNull()
    val validTime = hour != null && hour in 0..23 && minute != null && minute in 0..59
    val validLink = isYouTubeLink(youtubeUrl)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF171422), Color(0xFF21162E), Color(0xFF11101B)),
                ),
            ),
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
                            "WAKE UP,\nBESTIE ✨",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 36.sp,
                            lineHeight = 40.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Your main-character morning starts here.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                        ) {
                            Text(
                                "SET YOUR VIBE",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Black,
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TimeField(
                                    value = hourInput,
                                    label = "HH",
                                    onValueChange = { hourInput = it.filter(Char::isDigit).take(2) },
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    ":",
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Black,
                                )
                                TimeField(
                                    value = minuteInput,
                                    label = "MM",
                                    onValueChange = { minuteInput = it.filter(Char::isDigit).take(2) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Any minute, your schedule your rules.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            if (!validTime) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Use an hour from 00–23 and a minute from 00–59.",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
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
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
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
                                "⚠️ Plays inside Zalarm’s YouTube web player. Age, region, sign-in, network, or autoplay restrictions may still require a tap or prevent playback.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    if (!validTime) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                "Enter an hour from 00–23 and a minute from 00–59.",
                                            )
                                        }
                                    } else if (!validLink) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                "That link doesn’t look like YouTube yet.",
                                            )
                                        }
                                    } else {
                                        val save = PendingAlarmSave(
                                            alarmId = editingAlarmId,
                                            hour = hour!!,
                                            minute = minute!!,
                                            youtubeUrl = youtubeUrl.trim(),
                                        )
                                        if (AlarmScheduler.canScheduleExactAlarms(context)) {
                                            scope.launch {
                                                try {
                                                    saveAlarmChange(dao, context, save)
                                                    resetForm()
                                                    snackbarHostState.showSnackbar(
                                                        if (save.alarmId == null) {
                                                            "Alarm saved. You’re so set ✨"
                                                        } else {
                                                            "Alarm updated. It’s giving punctual ✨"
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
                                enabled = validTime && validLink,
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp),
                            ) {
                                Text(
                                    if (editingAlarmId == null) "SAVE THIS VIBE ✨" else "UPDATE ALARM ✨",
                                    fontWeight = FontWeight.Black,
                                )
                            }
                            if (editingAlarmId != null) {
                                TextButton(
                                    onClick = { resetForm() },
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
                            "${alarms.count { it.isEnabled }} ON",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                if (alarms.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            ),
                            shape = RoundedCornerShape(24.dp),
                        ) {
                            Text(
                                "No alarms yet. Your sleep schedule is currently winning 💤",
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
                                hourInput = String.format(Locale.getDefault(), "%02d", alarm.hour)
                                minuteInput = String.format(Locale.getDefault(), "%02d", alarm.minute)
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
                        "Link alarms load YouTube inside Zalarm when unlocked. YouTube may still require a tap. No link? Expect sound + vibration. ⏰",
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
            title = { Text("Delete this alarm?") },
            text = { Text("This alarm and its schedule will be removed.") },
            confirmButton = {
                TextButton(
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
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Keep it")
                }
            },
        )
    }
}

@Composable
private fun TimeField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Next,
        ),
        textStyle = MaterialTheme.typography.headlineMedium.copy(
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
        ),
        modifier = modifier,
    )
}

@Composable
private fun AlarmCard(
    alarm: AlarmEntity,
    onEnabledChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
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
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
            Text(
                if (alarm.youtubeUrl.isNotBlank()) "VIDEO ALARM · in-app player 🎧"
                else "SOUND ALARM · sound + vibration 🔊",
                color = MaterialTheme.colorScheme.tertiary,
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
                TextButton(onClick = onEdit) {
                    Text("✏️ Edit")
                }
                TextButton(onClick = onDelete) {
                    Text("🗑 Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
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
    window.statusBarColor = android.graphics.Color.rgb(23, 20, 34)
    window.navigationBarColor = android.graphics.Color.rgb(17, 16, 27)
    WindowInsetsControllerCompat(window, window.decorView).apply {
        isAppearanceLightStatusBars = false
        isAppearanceLightNavigationBars = false
    }
}
