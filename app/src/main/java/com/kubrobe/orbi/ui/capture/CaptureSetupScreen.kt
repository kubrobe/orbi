package com.kubrobe.orbi.ui.capture

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.Sms
import com.kubrobe.orbi.ui.components.GlassChip
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.capture.CaptureAccess
import com.kubrobe.orbi.capture.InstalledApp
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.components.BackTopBar
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CaptureSetupScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    viewModel: CaptureSetupViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val context = LocalContext.current
    val g = LocalGlass.current
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val enabled by viewModel.enabled.collectAsStateWithLifecycle()
    var hasAccess by remember { mutableStateOf(CaptureAccess.hasNotificationAccess(context)) }
    var unrestricted by remember { mutableStateOf(CaptureAccess.isIgnoringBatteryOptimizations(context)) }
    var showAll by rememberSaveable { mutableStateOf(false) }

    // Re-check when coming back from system settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasAccess = CaptureAccess.hasNotificationAccess(context)
        unrestricted = CaptureAccess.isIgnoringBatteryOptimizations(context)
        if (hasAccess) CaptureAccess.requestRebind(context)
    }

    val list = apps
    val visible = when {
        list == null -> emptyList()
        showAll -> list
        else -> list.filter { it.suggested || it.packageName in enabled }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "bar") { BackTopBar(stringResource(R.string.capture_title), onBack) }

        item(key = "access") {
            StatusCard(
                icon = Icons.Rounded.NotificationsActive,
                title = stringResource(R.string.capture_access),
                ok = hasAccess,
                okLabel = stringResource(R.string.status_on),
                badLabel = stringResource(R.string.status_off),
                body = stringResource(R.string.capture_access_help) + "\n\n" + stringResource(R.string.capture_restricted_help),
                actionLabel = stringResource(R.string.capture_open_settings),
                onAction = { CaptureAccess.openNotificationAccessSettings(context) },
            )
        }
        item(key = "battery") {
            StatusCard(
                icon = Icons.Rounded.BatteryChargingFull,
                title = stringResource(R.string.capture_battery),
                ok = unrestricted,
                okLabel = stringResource(R.string.status_allowed),
                badLabel = stringResource(R.string.status_restricted),
                body = stringResource(R.string.capture_battery_help),
                actionLabel = stringResource(R.string.capture_allow),
                onAction = { CaptureAccess.requestIgnoreBatteryOptimizations(context) },
                secondaryLabel = stringResource(R.string.capture_app_info),
                onSecondary = { CaptureAccess.openAppInfo(context) },
            )
        }

        item(key = "sms") {
            val smsEnabled by viewModel.smsEnabled.collectAsStateWithLifecycle()
            val senders by viewModel.smsSenders.collectAsStateWithLifecycle()
            SmsCard(
                enabled = smsEnabled,
                senders = senders.sorted(),
                onEnabledChange = viewModel::setSmsEnabled,
                onAddSender = viewModel::addSender,
                onRemoveSender = viewModel::removeSender,
            )
        }

        item(key = "appsHeader") {
            Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                Text(stringResource(R.string.capture_apps), style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                Text(stringResource(R.string.capture_apps_help), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            }
        }
        if (list == null) {
            item(key = "loading") {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = g.accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.capture_loading), color = g.textSecondary)
                }
            }
        }
        items(visible, key = { it.packageName }) { app ->
            AppRow(app, checked = app.packageName in enabled, onChange = { viewModel.setEnabled(app.packageName, it) }, modifier = Modifier.animateItem())
        }
        if (list != null) {
            item(key = "toggleAll") {
                TextButton(onClick = { showAll = !showAll }) {
                    Text(stringResource(if (showAll) R.string.capture_show_fewer else R.string.capture_show_all), color = g.accent)
                }
            }
        }
        item(key = "privacy") {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = g.textSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.capture_privacy), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            }
        }
    }
}

@Composable
private fun StatusCard(
    icon: ImageVector,
    title: String,
    ok: Boolean,
    okLabel: String,
    badLabel: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    val g = LocalGlass.current
    val statusColor = if (ok) g.income else g.expense
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon, g.accent, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, color = g.textPrimary, modifier = Modifier.weight(1f))
                // Status pill: text + color, never color alone.
                Text(
                    if (ok) okLabel else badLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(statusColor.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            Row {
                if (!ok) TextButton(onClick = onAction) { Text(actionLabel, color = g.accent) }
                if (secondaryLabel != null && onSecondary != null) TextButton(onClick = onSecondary) { Text(secondaryLabel, color = g.accent) }
            }
        }
    }
}

@Composable
private fun AppRow(app: InstalledApp, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val context = LocalContext.current
    val description = stringResource(R.string.cd_read_app, app.label)
    val icon by produceState<ImageBitmap?>(initialValue = null, app.packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val d: Drawable = context.packageManager.getApplicationIcon(app.packageName)
                d.toBitmap(96, 96).asImageBitmap()
            }.getOrNull()
        }
    }
    GlassCard(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Switch) { onChange(!checked) }
                .semantics { contentDescription = description }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(g.glassFillTop), contentAlignment = Alignment.Center) {
                icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(32.dp).clip(CircleShape)) }
            }
            Spacer(Modifier.width(12.dp))
            Text(app.label, style = MaterialTheme.typography.titleSmall, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(checkedTrackColor = g.accent, checkedThumbColor = g.onAccent),
            )
        }
    }
}


/**
 * Bank text messages. Asks only for RECEIVE_SMS (new messages), never the inbox, and only
 * messages from the listed senders are looked at. Payments land in the review inbox.
 */
@Composable
private fun SmsCard(
    enabled: Boolean,
    senders: List<String>,
    onEnabledChange: (Boolean) -> Unit,
    onAddSender: (String, (Boolean) -> Unit) -> Unit,
    onRemoveSender: (String) -> Unit,
) {
    val g = LocalGlass.current
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECEIVE_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECEIVE_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        onEnabledChange(ok)
    }
    val on = enabled && granted
    var newSender by rememberSaveable { mutableStateOf("") }
    var senderError by remember { mutableStateOf(false) }

    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(androidx.compose.material.icons.Icons.Rounded.Sms, g.accent, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.sms_title), style = MaterialTheme.typography.titleSmall, color = g.textPrimary, modifier = Modifier.weight(1f))
                Switch(
                    checked = on,
                    onCheckedChange = { want ->
                        if (!want) onEnabledChange(false)
                        else if (granted) onEnabledChange(true)
                        else launcher.launch(android.Manifest.permission.RECEIVE_SMS)
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = g.accent, checkedThumbColor = g.onAccent),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.sms_help), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            if (enabled && !granted) {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.sms_permission_missing), style = MaterialTheme.typography.bodySmall, color = g.expense)
            }
            if (on) {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.sms_senders), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    senders.forEach { sender ->
                        GlassChip(
                            label = stringResource(R.string.sms_sender_remove, sender),
                            selected = false,
                            onClick = { onRemoveSender(sender) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = newSender,
                        onValueChange = { newSender = it.take(com.kubrobe.orbi.domain.SmsFilter.MAX_SENDER_LENGTH); senderError = false },
                        label = { Text(stringResource(R.string.sms_sender_add_hint)) },
                        singleLine = true,
                        isError = senderError,
                        supportingText = if (senderError) {
                            { Text(stringResource(R.string.sms_sender_error)) }
                        } else null,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        onAddSender(newSender) { ok -> if (ok) newSender = "" else senderError = true }
                    }) { Text(stringResource(R.string.sms_sender_add), color = g.accent) }
                }
            }
        }
    }
}
