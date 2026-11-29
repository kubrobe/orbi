package com.kubrobe.orbi.ui.backup

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.backup.BackupRepository
import com.kubrobe.orbi.domain.BackupException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface BackupOutcome {
    data object BackupSaved : BackupOutcome
    data object CsvSaved : BackupOutcome
    data class Restored(val rows: Int) : BackupOutcome
    data class Failed(val reason: BackupException.Reason?) : BackupOutcome
}

class BackupViewModel(app: Application, private val backups: BackupRepository) : AndroidViewModel(app) {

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
