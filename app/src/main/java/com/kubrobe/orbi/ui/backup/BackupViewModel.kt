package com.kubrobe.orbi.ui.backup

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.ai.AiProblem
import com.kubrobe.orbi.data.ai.AiResult
import com.kubrobe.orbi.data.backup.BackupRepository
import com.kubrobe.orbi.data.backup.CloudBackupClient
import com.kubrobe.orbi.data.backup.CloudBackupInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.kubrobe.orbi.domain.BackupException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface BackupOutcome {
    data object BackupSaved : BackupOutcome
    data object CloudUploaded : BackupOutcome
    data class CloudProblem(val problem: AiProblem) : BackupOutcome
    data object CsvSaved : BackupOutcome
    data class Restored(val rows: Int) : BackupOutcome
    data class Failed(val reason: BackupException.Reason?) : BackupOutcome
}

/** What the cloud card shows about the stored copy. */
sealed interface CloudState {
    data object Checking : CloudState
    data object NotSetUp : CloudState
    data object Empty : CloudState
    data class Has(val info: CloudBackupInfo) : CloudState
    data class Problem(val problem: AiProblem) : CloudState
}

class BackupViewModel(
    app: Application,
    private val backups: BackupRepository,
    private val cloud: CloudBackupClient,
) : AndroidViewModel(app) {

    private val _cloudState = MutableStateFlow<CloudState>(CloudState.Checking)
    val cloudState: StateFlow<CloudState> = _cloudState.asStateFlow()

    fun refreshCloud() {
        _cloudState.value = CloudState.Checking
        viewModelScope.launch {
            _cloudState.value = when (val r = cloud.info()) {
                is AiResult.Ok -> r.value?.let { CloudState.Has(it) } ?: CloudState.Empty
                is AiResult.Failed -> if (r.problem == AiProblem.NOT_SET_UP) CloudState.NotSetUp else CloudState.Problem(r.problem)
            }
        }
    }

    /** Builds the encrypted backup and replaces the stored copy. The password never leaves the phone. */
    fun uploadToCloud(password: CharArray, onDone: (BackupOutcome) -> Unit) = run(onDone) {
        val bytes = backups.createBackup(password)
        when (val r = cloud.upload(bytes)) {
            is AiResult.Ok -> {
                refreshCloud()
                BackupOutcome.CloudUploaded
            }
            is AiResult.Failed -> BackupOutcome.CloudProblem(r.problem)
        }
    }

    fun restoreFromCloud(password: CharArray, onDone: (BackupOutcome) -> Unit) = run(onDone) {
        when (val r = cloud.download()) {
            is AiResult.Ok -> BackupOutcome.Restored(backups.restore(r.value, password))
            is AiResult.Failed -> BackupOutcome.CloudProblem(r.problem)
        }
    }

    fun saveBackup(target: Uri, password: CharArray, onDone: (BackupOutcome) -> Unit) = run(onDone) {
        val bytes = backups.createBackup(password)
        write(target, bytes)
        BackupOutcome.BackupSaved
    }

    fun saveCsv(target: Uri, onDone: (BackupOutcome) -> Unit) = run(onDone) {
        write(target, backups.exportCsv().toByteArray(Charsets.UTF_8))
        BackupOutcome.CsvSaved
    }

    fun restore(source: Uri, password: CharArray, onDone: (BackupOutcome) -> Unit) = run(onDone) {
        val bytes = withContext(Dispatchers.IO) {
            val stream = getApplication<Application>().contentResolver.openInputStream(source) ?: throw BackupException(BackupException.Reason.NOT_A_BACKUP)
            stream.use { input ->
                // Never read more than a backup can be: a huge file is refused, not loaded.
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(32 * 1024)
                var total = 0
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    total += n
                    if (total > com.kubrobe.orbi.domain.BackupCrypto.MAX_PLAIN_BYTES) throw BackupException(BackupException.Reason.TOO_BIG)
                    out.write(buffer, 0, n)
                }
                out.toByteArray()
            }
        }
        BackupOutcome.Restored(backups.restore(bytes, password))
    }

    private suspend fun write(target: Uri, bytes: ByteArray) = withContext(Dispatchers.IO) {
        val stream = getApplication<Application>().contentResolver.openOutputStream(target, "wt") ?: error("cannot open file")
        stream.use { it.write(bytes) }
    }

    private fun run(onDone: (BackupOutcome) -> Unit, block: suspend () -> BackupOutcome) {
        viewModelScope.launch {
            val outcome = try {
                block()
            } catch (e: BackupException) {
                BackupOutcome.Failed(e.reason)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                BackupOutcome.Failed(null)
            }
            onDone(outcome)
        }
    }
}
