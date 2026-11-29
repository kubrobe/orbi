package com.kubrobe.orbi.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.components.BackTopBar
import com.kubrobe.orbi.ui.components.EmptyState
import com.kubrobe.orbi.ui.components.GlassChip
import com.kubrobe.orbi.ui.components.aiProblemRes
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass

@Composable
fun ChatScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ChatViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val g = LocalGlass.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val configured by viewModel.configured.collectAsStateWithLifecycle()
    val privacy by viewModel.privacy.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.size - 1)
    }
    fun submit(text: String) {
        viewModel.send(text)
        input = ""
    }

    Column(Modifier.fillMaxSize().padding(contentPadding).imePadding()) {
        BackTopBar(stringResource(R.string.chat_title), onBack)
        if (!configured) {
            EmptyState(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.chat_not_set_up_title),
                body = stringResource(R.string.chat_not_set_up_body),
            )
            TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.chat_open_settings), color = g.accent) }
            return@Column
        }
        Text(
            stringResource(if (privacy == ChatPrivacy.WITH_DETAILS) R.string.chat_privacy_details else R.string.chat_privacy_totals),
            style = MaterialTheme.typography.bodySmall,
            color = g.textSecondary,
            modifier = Modifier.padding(vertical = 6.dp),
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.messages.isEmpty()) {
                item(key = "hello") {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(stringResource(R.string.chat_hello), style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                            val ideas = listOf(R.string.chat_idea_top, R.string.chat_idea_track, R.string.chat_idea_cut)
                            ideas.forEach { res ->
                                val text = stringResource(res)
                                GlassChip(text, selected = false, onClick = { submit(text) })
                            }
                        }
                    }
                }
            }
            items(state.messages.size, key = { it }) { i ->
                when (val m = state.messages[i]) {
                    is ChatMessage.Mine -> Bubble(m.text, mine = true)
                    is ChatMessage.Answer -> Bubble(m.text, mine = false)
                    is ChatMessage.Problem -> Bubble(stringResource(aiProblemRes(m.problem)), mine = false, error = true)
                }
            }
            if (state.sending) {
                item(key = "typing") {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.height(20.dp), color = g.accent, strokeWidth = 2.dp)
                        Spacer(Modifier.padding(horizontal = 6.dp))
                        Text(stringResource(R.string.review_ai_thinking), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.take(500) },
                placeholder = { Text(stringResource(R.string.chat_hint)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit(input) }),
                maxLines = 3,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { submit(input) }, enabled = input.isNotBlank() && !state.sending) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = stringResource(R.string.chat_send), tint = g.accent)
            }
        }
    }
}

@Composable
private fun Bubble(text: String, mine: Boolean, error: Boolean = false) {
    val g = LocalGlass.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        GlassCard(Modifier.fillMaxWidth(0.88f)) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (error) g.expense else if (mine) g.accent else g.textPrimary,
                modifier = Modifier.padding(14.dp),
            )
        }
    }
}
