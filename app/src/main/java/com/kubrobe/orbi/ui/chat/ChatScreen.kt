package com.kubrobe.orbi.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import com.kubrobe.orbi.ui.theme.LocalReducedMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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

    val reduced = LocalReducedMotion.current
    val side = contentPadding.calculateStartPadding(LocalLayoutDirection.current)
    val sideMod = Modifier.padding(horizontal = side)
    Column(
        Modifier.fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding())
            .imePadding(),
    ) {
        Box(sideMod) { BackTopBar(stringResource(R.string.chat_title), onBack) }
        if (!configured) {
            EmptyState(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.chat_not_set_up_title),
                body = stringResource(R.string.chat_not_set_up_body),
            )
            TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.chat_open_settings), color = g.accent) }
            return@Column
        }
        // One quiet line instead of a paragraph; tap to read exactly what is sent.
        var privacyOpen by rememberSaveable { mutableStateOf(false) }
        Row(
            sideMod.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { privacyOpen = !privacyOpen }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = g.textSecondary, modifier = Modifier.size(14.dp).padding(top = 2.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                stringResource(
                    if (privacyOpen) {
                        if (privacy == ChatPrivacy.WITH_DETAILS) R.string.chat_privacy_details else R.string.chat_privacy_totals
                    } else R.string.chat_privacy_short,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = g.textSecondary,
            )
        }
        val ideas = listOf(R.string.chat_idea_top, R.string.chat_idea_track, R.string.chat_idea_cut).map { stringResource(it) }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(start = side, end = side, top = 8.dp, bottom = 8.dp),
        ) {
            if (state.messages.isEmpty()) {
                item(key = "hello") {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
                            initialValue = 1f,
                            targetValue = if (reduced) 1f else 1.08f,
                            animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                            label = "pulseScale",
                        )
                        Box(
                            Modifier.size(56.dp).scale(pulse).clip(CircleShape).background(g.accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = g.accent, modifier = Modifier.size(28.dp)) }
                        Text(
                            stringResource(R.string.chat_hello),
                            style = MaterialTheme.typography.bodyMedium,
                            color = g.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                    }
                }
            }
            items(state.messages.size, key = { it }) { i ->
                Appear(reduced) {
                    when (val m = state.messages[i]) {
                        is ChatMessage.Mine -> Bubble(m.text, mine = true)
                        is ChatMessage.Answer -> Bubble(m.text, mine = false)
                        is ChatMessage.Problem -> Bubble(stringResource(aiProblemRes(m.problem)), mine = false, error = true)
                    }
                }
            }
            if (state.sending) {
                item(key = "typing") { Appear(reduced) { Bubble("", mine = false, typing = true) } }
            }
        }
        // Quick questions: one tap, always within reach above the input.
        if (!state.sending) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = side, vertical = 6.dp),
            ) {
                items(ideas) { text -> GlassChip(text, selected = false, onClick = { submit(text) }) }
            }
        }
        Row(sideMod.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.take(500) },
                placeholder = { Text(stringResource(R.string.chat_hint)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit(input) }),
                maxLines = 3,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = g.accent,
                    unfocusedBorderColor = g.glassBorderTop,
                    focusedTextColor = g.textPrimary,
                    unfocusedTextColor = g.textPrimary,
                    cursorColor = g.accent,
                    focusedContainerColor = g.glassFillTop,
                    unfocusedContainerColor = g.glassFillBottom,
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            val canSend = input.isNotBlank() && !state.sending
            val sendBg by animateColorAsState(if (canSend) g.accent else g.glassFillBottom, label = "sendBg")
            val sendScale by animateFloatAsState(if (canSend) 1f else 0.9f, spring(dampingRatio = 0.5f), label = "sendScale")
            IconButton(
                onClick = { submit(input) },
                enabled = canSend,
                modifier = Modifier.size(52.dp).scale(sendScale).clip(CircleShape).background(sendBg),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Send,
                    contentDescription = stringResource(R.string.chat_send),
                    tint = if (canSend) g.onAccent else g.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun Bubble(text: String, mine: Boolean, error: Boolean = false, typing: Boolean = false) {
    val g = LocalGlass.current
    val shape = RoundedCornerShape(
        topStart = 20.dp, topEnd = 20.dp,
        bottomStart = if (mine) 20.dp else 6.dp,
        bottomEnd = if (mine) 6.dp else 20.dp,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start, verticalAlignment = Alignment.Bottom) {
        if (!mine) {
            Box(
                Modifier.padding(end = 8.dp, bottom = 2.dp).size(26.dp).clip(CircleShape).background(g.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = g.accent, modifier = Modifier.size(15.dp)) }
        }
        Box(
            Modifier
                .widthIn(max = 300.dp)
                .clip(shape)
                .background(if (mine) g.accent.copy(alpha = 0.20f) else g.glassFillTop)
                .border(1.dp, if (mine) g.accent.copy(alpha = 0.30f) else g.glassBorderTop, shape),
        ) {
            if (typing) {
                TypingDots(Modifier.padding(horizontal = 16.dp, vertical = 16.dp))
            } else SelectionContainer {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (error) g.expense else g.textPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}

/** Fades and slides a new message in. Messages are only ever appended, so this plays once per message. */
@Composable
private fun Appear(reduced: Boolean, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(reduced) }
    LaunchedEffect(Unit) { shown = true }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(220)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 3 },
    ) { content() }
}

/** Three dots that rise one after another while the AI is thinking. */
@Composable
private fun TypingDots(modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val reduced = LocalReducedMotion.current
    val transition = rememberInfiniteTransition(label = "dots")
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { index ->
            val lift by transition.animateFloat(
                initialValue = 0f,
                targetValue = if (reduced) 0f else 1f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 1200
                        0f at 0
                        1f at 200 + index * 150
                        0f at 500 + index * 150
                        0f at 1200
                    },
                ),
                label = "dot$index",
            )
            Box(
                Modifier
                    .size(8.dp)
                    .graphicsLayer { translationY = -6.dp.toPx() * lift; alpha = 0.45f + 0.55f * lift }
                    .clip(CircleShape)
                    .background(g.accent),
            )
        }
    }
}
