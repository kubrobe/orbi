package com.kubrobe.orbi.ui.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kubrobe.orbi.data.ai.AiProblem
import com.kubrobe.orbi.ui.components.aiProblemRes
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.domain.BackupCrypto
import com.kubrobe.orbi.domain.BackupException
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.LocalSnackbarHost
import com.kubrobe.orbi.ui.components.BackTopBar
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.components.enterAnimation
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class Step { NONE, BACKUP_PASSWORD, RESTORE_WARNING, RESTORE_PASSWORD, CLOUD_UPLOAD_PASSWORD, CLOUD_RESTORE_WARNING, CLOUD_RESTORE_PASSWORD }

@Composable
fun BackupScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    viewModel: BackupViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val g = LocalGlass.current
    val snackbar = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(Step.NONE) }
    var busy by remember { mutableStateOf(false) }
    // The password only lives in memory until the file is written; it is wiped right after.
    var pendingPassword by remember { mutableStateOf<CharArray?>(null) }
    var pendingSource by remember { mutableStateOf<android.net.Uri?>(null) }

    val msgBackupSaved = stringResource(R.string.backup_saved)
    val msgCsvSaved = stringResource(R.string.backup_csv_saved)
    val msgNotBackup = stringResource(R.string.backup_error_not_backup)
    val msgWrong = stringResource(R.string.backup_error_wrong_password)
    val msgTooNew = stringResource(R.string.backup_error_too_new)
    val msgFailed = stringResource(R.string.backup_error_failed)
    val restoredTemplate = stringResource(R.string.backup_restored)
    val msgCloudSaved = stringResource(R.string.backup_cloud_saved)
    val cloudState by viewModel.cloudState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refreshCloud() }
    val problemTexts = AiProblem.entries.associateWith { stringResource(aiProblemRes(it)) }

    fun report(outcome: BackupOutcome) {
        busy = false
        pendingPassword?.fill('\u0000')
        pendingPassword = null
        pendingSource = null
        val text = when (outcome) {
            BackupOutcome.BackupSaved -> msgBackupSaved
            BackupOutcome.CsvSaved -> msgCsvSaved
            BackupOutcome.CloudUploaded -> msgCloudSaved
            is BackupOutcome.CloudProblem -> problemTexts.getValue(outcome.problem)
            is BackupOutcome.Restored -> restoredTemplate.format(outcome.rows)
            is BackupOutcome.Failed -> when (outcome.reason) {
                BackupException.Reason.NOT_A_BACKUP -> msgNotBackup
                BackupException.Reason.WRONG_PASSWORD_OR_DAMAGED -> msgWrong
                BackupException.Reason.TOO_NEW -> msgTooNew
                else -> msgFailed
            }
        }
        scope.launch { snackbar.showSnackbar(text) }
    }

    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val password = pendingPassword
        if (uri == null || password == null) {
            pendingPassword?.fill('\u0000'); pendingPassword = null
        } else {
            busy = true
            viewModel.saveBackup(uri, password, ::report)
        }
    }
    val createCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            busy = true
            viewModel.saveCsv(uri, ::report)
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingSource = uri
            step = Step.RESTORE_PASSWORD
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "top") { BackTopBar(stringResource(R.string.backup_title), onBack) }
        item(key = "backup") {
            ActionCard(
                icon = Icons.Rounded.Backup,
                title = stringResource(R.string.backup_create_title),
                body = stringResource(R.string.backup_create_body),
                button = stringResource(R.string.backup_create_button),
                enabled = !busy,
                onClick = { step = Step.BACKUP_PASSWORD },
                modifier = Modifier.enterAnimation(1),
            )
        }
        item(key = "restore") {
            ActionCard(
                icon = Icons.Rounded.Restore,
                title = stringResource(R.string.backup_restore_title),
                body = stringResource(R.string.backup_restore_body),
                button = stringResource(R.string.backup_restore_button),
                enabled = !busy,
                onClick = { step = Step.RESTORE_WARNING },
                modifier = Modifier.enterAnimation(2),
            )
        }
        item(key = "cloud") {
            CloudCard(
                state = cloudState,
                enabled = !busy,
                onUpload = { step = Step.CLOUD_UPLOAD_PASSWORD },
                onRestore = { step = Step.CLOUD_RESTORE_WARNING },
                modifier = Modifier.enterAnimation(3),
            )
        }
        item(key = "csv") {
            ActionCard(
                icon = Icons.Rounded.TableChart,
                title = stringResource(R.string.backup_csv_title),
                body = stringResource(R.string.backup_csv_body),
                button = stringResource(R.string.backup_csv_button),
                enabled = !busy,
                onClick = { createCsv.launch("orbi-transactions-${LocalDate.now()}.csv") },
                modifier = Modifier.enterAnimation(3),
            )
        }
        item(key = "note") {
            Text(stringResource(R.string.backup_password_note), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
        }
    }

    when (step) {
        Step.BACKUP_PASSWORD -> PasswordDialog(
            title = stringResource(R.string.backup_create_title),
            confirmField = true,
            onDismiss = { step = Step.NONE },
            onConfirm = { password ->
                step = Step.NONE
                pendingPassword = password
                createBackup.launch("orbi-backup-${LocalDate.now()}.orbi")
            },
        )
        Step.RESTORE_WARNING -> AlertDialog(
            onDismissRequest = { step = Step.NONE },
            title = { Text(stringResource(R.string.backup_restore_title)) },
            text = { Text(stringResource(R.string.backup_restore_warning)) },
            confirmButton = {
                TextButton(onClick = { step = Step.NONE; openBackup.launch(arrayOf("*/*")) }) {
                    Text(stringResource(R.string.backup_choose_file), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { step = Step.NONE }) { Text(stringResource(R.string.action_cancel)) } },
        )
        Step.RESTORE_PASSWORD -> PasswordDialog(
            title = stringResource(R.string.backup_restore_title),
            confirmField = false,
            onDismiss = { step = Step.NONE; pendingSource = null },
            onConfirm = { password ->
                step = Step.NONE
                val source = pendingSource
                if (source != null) {
                    pendingPassword = password
                    busy = true
                    viewModel.restore(source, password, ::report)
                }
            },
        )
        Step.CLOUD_UPLOAD_PASSWORD -> PasswordDialog(
            title = stringResource(R.string.backup_cloud_upload_title),
            confirmField = true,
            onDismiss = { step = Step.NONE },
            onConfirm = { password ->
                step = Step.NONE
                pendingPassword = password
                busy = true
                viewModel.uploadToCloud(password, ::report)
            },
        )
        Step.CLOUD_RESTORE_WARNING -> AlertDialog(
            onDismissRequest = { step = Step.NONE },
            title = { Text(stringResource(R.string.backup_cloud_restore_title)) },
            text = { Text(stringResource(R.string.backup_restore_warning)) },
            confirmButton = {
                TextButton(onClick = { step = Step.CLOUD_RESTORE_PASSWORD }) {
                    Text(stringResource(R.string.action_continue), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { step = Step.NONE }) { Text(stringResource(R.string.action_cancel)) } },
        )
        Step.CLOUD_RESTORE_PASSWORD -> PasswordDialog(
            title = stringResource(R.string.backup_cloud_restore_title),
            confirmField = false,
            onDismiss = { step = Step.NONE },
            onConfirm = { password ->
                step = Step.NONE
                pendingPassword = password
                busy = true
                viewModel.restoreFromCloud(password, ::report)
            },
        )
        Step.NONE -> Unit
    }
}

/** Upload to or restore from the single copy kept in the user's own cloud storage. */
@Composable
private fun CloudCard(
    state: CloudState,
    enabled: Boolean,
    onUpload: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val g = LocalGlass.current
    val status = when (state) {
        CloudState.Checking -> stringResource(R.string.backup_cloud_checking)
        CloudState.NotSetUp -> stringResource(R.string.backup_cloud_not_set_up)
        CloudState.Empty -> stringResource(R.string.backup_cloud_empty)
        is CloudState.Has -> stringResource(R.string.backup_cloud_last, state.info.uploaded.take(16).replace('T', ' ') + " UTC")
        is CloudState.Problem -> stringResource(aiProblemRes(state.problem))
    }
    val ready = enabled && state != CloudState.NotSetUp && state != CloudState.Checking
    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.CloudUpload, g.accent, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.backup_cloud_title), style = MaterialTheme.typography.titleSmall, color = g.textPrimary)
            }
            Text(stringResource(R.string.backup_cloud_body), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            Text(status, style = MaterialTheme.typography.bodySmall, color = g.textPrimary, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Button(
                onClick = onUpload,
                enabled = ready,
                colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = g.onAccent),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.backup_cloud_upload_button)) }
            androidx.compose.material3.OutlinedButton(
                onClick = onRestore,
                enabled = ready && state is CloudState.Has,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.backup_cloud_restore_button)) }
        }
    }
}

@Composable
private fun ActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    button: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val g = LocalGlass.current
    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon, g.accent, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, color = g.textPrimary)
            }
            Text(body, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            Button(
                onClick = onClick,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = g.onAccent),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(button) }
        }
    }
}

/** Password entry; when [confirmField] is set it asks twice and checks the minimum length. */
@Composable
private fun PasswordDialog(title: String, confirmField: Boolean, onDismiss: () -> Unit, onConfirm: (CharArray) -> Unit) {
    var password by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val errShort = stringResource(R.string.backup_error_short, BackupCrypto.MIN_PASSWORD_LENGTH)
    val errMismatch = stringResource(R.string.backup_error_mismatch)
    val errEmpty = stringResource(R.string.backup_error_empty)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = { Text(stringResource(R.string.backup_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    isError = error != null && !confirmField,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (confirmField) {
                    OutlinedTextField(
                        value = again,
                        onValueChange = { again = it; error = null },
                        label = { Text(stringResource(R.string.backup_password_again)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(R.string.backup_password_warning), style = MaterialTheme.typography.bodySmall)
                }
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    password.isEmpty() -> error = errEmpty
                    confirmField && password.length < BackupCrypto.MIN_PASSWORD_LENGTH -> error = errShort
                    confirmField && password != again -> error = errMismatch
                    else -> onConfirm(password.toCharArray())
                }
            }) { Text(stringResource(R.string.action_continue)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
