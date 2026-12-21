package com.neversink.impermanence.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.neversink.impermanence.R
import com.neversink.impermanence.service.BellAlarmScheduler
import com.neversink.impermanence.service.SessionEngine
import com.neversink.impermanence.service.TimingService
import com.neversink.impermanence.util.LaunchedWhileStarted
import kotlinx.coroutines.delay

/** Things on the device that would stop bells from being heard on time. */
data class BellHealth(
    val alarmVolumeOff: Boolean,
    val exactAlarmsOff: Boolean,
    val notificationsOff: Boolean,
    val batteryOptimized: Boolean = false
) {
    val hasProblem: Boolean get() = alarmVolumeOff || exactAlarmsOff || notificationsOff || batteryOptimized

    companion object {
        fun check(context: Context): BellHealth {
            val audio = context.getSystemService(AudioManager::class.java)
            val alarmVolume = runCatching { audio?.getStreamVolume(AudioManager.STREAM_ALARM) ?: 1 }.getOrDefault(1)
            val maxVolume = runCatching { audio?.getStreamMaxVolume(AudioManager.STREAM_ALARM) ?: 7 }.getOrDefault(7)
            return BellHealth(
                // Off, or low enough (under a fifth) that a bell could go unheard.
                alarmVolumeOff = alarmVolume * 5 < maxVolume || alarmVolume == 0,
                exactAlarmsOff = !BellAlarmScheduler.canScheduleExact(context),
                notificationsOff = !NotificationManagerCompat.from(context).areNotificationsEnabled(),
                batteryOptimized = runCatching {
                    context.getSystemService(PowerManager::class.java)
                        ?.isIgnoringBatteryOptimizations(context.packageName) == false
                }.getOrDefault(false)
            )
        }
    }
}

/** Shows a warning card while something would keep bells from ringing, rechecked every two seconds. */
@Composable
fun BellHealthBanner(modifier: Modifier = Modifier, timing: Boolean = false) {
    val context = LocalContext.current
    var health by remember { mutableStateOf(BellHealth.check(context)) }
    LaunchedWhileStarted {
        while (true) {
            health = BellHealth.check(context)
            delay(2_000L)
        }
    }
    val nextWake by SessionEngine.nextWakeMillis.collectAsState()
    val mode by SessionEngine.alarmMode.collectAsState()
    val alarmDegraded = nextWake != null && (mode == null || mode == BellAlarmScheduler.Mode.INEXACT)
    if (!health.hasProblem && !alarmDegraded) return
    val urgent = health.alarmVolumeOff || health.exactAlarmsOff || alarmDegraded
    // Routine setup advice shouldn't follow the person through the entire sit.
    // Muted alarms and a degraded wake-up path still appear immediately.
    if (timing && !urgent) return
    if (!urgent && !health.notificationsOff) {
        Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Info, null, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Battery saver may delay bells.", Modifier.weight(1f).padding(start = 7.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { openBatteryOptimizationSettings(context) }) { Text("Review") }
        }
        return
    }
    Surface(
        color = if (urgent) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (urgent) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val actionColors = ButtonDefaults.textButtonColors(contentColor = if (urgent) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary)
            if (health.alarmVolumeOff) {
                Text(stringResource(R.string.warning_alarm_volume_off), style = MaterialTheme.typography.bodyMedium)
            }
            if (alarmDegraded && !health.exactAlarmsOff) {
                Text("Android couldn't set an exact alarm. Keep the app open for the next bell.")
            }
            if (health.exactAlarmsOff) {
                Text(stringResource(R.string.warning_exact_alarms_off), style = MaterialTheme.typography.bodyMedium)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    TextButton(colors = actionColors, onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }) { Text(stringResource(R.string.warning_exact_alarms_action)) }
                }
            }
            if (!timing && health.batteryOptimized) {
                Text(stringResource(R.string.warning_battery_optimized), style = MaterialTheme.typography.bodyMedium)
                TextButton(colors = actionColors, onClick = { openBatteryOptimizationSettings(context) }) {
                    Text(stringResource(R.string.warning_battery_optimized_action))
                }
            }
            if (!timing && health.notificationsOff) {
                Text(stringResource(R.string.warning_notifications_off), style = MaterialTheme.typography.bodyMedium)
                // Ask only on an explicit tap. After denial the system may suppress further prompts.
                var requested by rememberSaveable { mutableStateOf(false) }
                val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                    requested = true
                    health = BellHealth.check(context)
                }
                val canRequest = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !requested
                TextButton(colors = actionColors, onClick = {
                    if (canRequest) {
                        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                        }
                    }
                }) { Text(if (canRequest) "Allow timer controls" else "Notification settings") }
            }
        }
    }
}

/**
 * Returns a callback for when the person starts a day or a sit. The first time, on Android 13 and later,
 * it asks for the notification permission, so the lock screen countdown and Stop work. It never asks
 * again on its own; the health card keeps offering it.
 */
@Composable
fun rememberTimerControlsRequest(): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // The timer notification was posted before the permission existed, so post it again.
        if (granted && SessionEngine.session.value != null) TimingService.Controller.ensureRunning(context)
    }
    return remember(context, launcher) {
        {
            val prefs = context.getSharedPreferences("prompts", Context.MODE_PRIVATE)
            val needed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !NotificationManagerCompat.from(context).areNotificationsEnabled()
            if (needed && !prefs.getBoolean("timer_controls_asked", false)) {
                prefs.edit().putBoolean("timer_controls_asked", true).apply()
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

private fun openBatteryOptimizationSettings(context: Context) {
    val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
    val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    for (intent in listOf(direct, list)) {
        if (runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    }
}
