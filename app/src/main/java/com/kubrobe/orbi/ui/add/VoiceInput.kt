package com.kubrobe.orbi.ui.add

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.kubrobe.orbi.R

/** What the voice chips need: whether Orbi is listening, a problem to show, and how to start for a language tag. */
class VoiceInput(
    val listening: Boolean,
    @StringRes val problem: Int?,
    /** The speech engine's own error number, shown so a failure can be reported precisely. */
    val errorCode: Int?,
    val start: (String) -> Unit,
)

/**
 * Speech to text in two steps. First the phone's own speech dialog (RecognizerIntent), which needs no
 * permission. If the phone has none, Orbi listens itself with the system recognition service, which asks
 * for the microphone once. The microphone is only used right after a tap, and no audio is kept.
 */
@Composable
fun rememberVoiceInput(onHeard: (String) -> Unit): VoiceInput {
    val context = LocalContext.current
    val heardNow by rememberUpdatedState(onHeard)
    var listening by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<Int?>(null) }
    var errorCode by remember { mutableStateOf<Int?>(null) }
    var pendingTag by remember { mutableStateOf<String?>(null) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    val prompt = stringResource(R.string.voice_prompt)

    DisposableEffect(Unit) { onDispose { recognizer?.destroy() } }

    fun intentFor(tag: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)

    fun listenInApp(tag: String) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            problem = R.string.voice_missing
            return
        }
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onError(error: Int) {
                listening = false
                // Silence or an unclear phrase isn't a failure worth a message; the user just taps again.
                if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    errorCode = error
                    problem = when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> R.string.voice_denied
                        // 12 and 13 (Android 12+): the speech engine has no model for this language.
                        12, 13 -> R.string.voice_language
                        else -> R.string.voice_failed
                    }
                }
            }
            override fun onResults(results: Bundle?) {
                listening = false
                results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { heardNow(it) }
            }
        })
        problem = null
        errorCode = null
        listening = true
        r.startListening(intentFor(tag).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false))
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val tag = pendingTag
        pendingTag = null
        if (granted && tag != null) listenInApp(tag) else problem = R.string.voice_denied
    }

    val dialogLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && heard != null) heardNow(heard)
    }

    val start: (String) -> Unit = start@{ tag ->
        problem = null
        if (listening) return@start
        try {
            dialogLauncher.launch(intentFor(tag).putExtra(RecognizerIntent.EXTRA_PROMPT, prompt))
        } catch (_: ActivityNotFoundException) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                listenInApp(tag)
            } else {
                pendingTag = tag
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
    return VoiceInput(listening, problem, errorCode, start)
}
