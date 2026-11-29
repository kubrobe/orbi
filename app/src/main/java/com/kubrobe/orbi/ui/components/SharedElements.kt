@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.kubrobe.orbi.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

/** Set once around the navigation host so any screen can take part in a shared-element transition. */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/**
 * Marks a wallet card so it morphs into the matching card on the wallet's detail screen (and back).
 * Does nothing when there is no transition scope, e.g. in previews.
 */
@Composable
fun Modifier.sharedWalletCard(walletId: Long, visibilityScope: AnimatedVisibilityScope?): Modifier {
    val shared = LocalSharedTransitionScope.current
    if (shared == null || visibilityScope == null) return this
    val self = this
    return with(shared) {
        self.sharedBounds(
            sharedContentState = rememberSharedContentState(key = "wallet-$walletId"),
            animatedVisibilityScope = visibilityScope,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        )
    }
}
