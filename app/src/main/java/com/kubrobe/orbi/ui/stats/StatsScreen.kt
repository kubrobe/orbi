package com.kubrobe.orbi.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kubrobe.orbi.R
import com.kubrobe.orbi.ui.components.EmptyState
import com.kubrobe.orbi.ui.components.ScreenTitle
import com.kubrobe.orbi.ui.components.enterAnimation

/** Placeholder until Day 2 (budget, safe-to-spend, charts). Explains why it's empty instead of hiding the tab. */
@Composable
fun StatsScreen(contentPadding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle(stringResource(R.string.stats_title)) }
        item {
            EmptyState(
                icon = Icons.Rounded.PieChart,
                title = stringResource(R.string.stats_soon_title),
                body = stringResource(R.string.stats_soon_body),
                modifier = Modifier.enterAnimation(1),
            )
        }
    }
}
