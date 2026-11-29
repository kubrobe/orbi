package com.kubrobe.orbi.ui.home

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.domain.InsightMath
import com.kubrobe.orbi.domain.WeeklyInsights
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.components.categoryName
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass
import kotlin.math.abs

/** The sentence for the insight card and whether spending went up. Null when there is nothing worth saying. */
@Composable
fun insightText(insights: WeeklyInsights, categories: Map<Long, CategoryEntity>): Pair<String, Boolean>? {
    val top = insights.top
    val category = top?.let { categories[it.categoryId] }
    if (top != null && category != null) {
        val name = categoryName(category)
        return if (top.percent >= 0) stringResource(R.string.insight_more, top.percent, name) to true
        else stringResource(R.string.insight_less, -top.percent, name) to false
    }
    val total = insights.totalPercent
    if (total != null && insights.thisWeekTotal > 0 && abs(total) >= InsightMath.MIN_PERCENT) {
        return if (total >= 0) stringResource(R.string.weekly_total_more, total) to true
        else stringResource(R.string.weekly_total_less, -total) to false
    }
    return null
}

@Composable
fun InsightCard(text: String, up: Boolean, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    GlassCard(modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            // Direction is in the sentence too, so the icon colour is never the only signal.
            IconBadge(if (up) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown, if (up) g.expense else g.income, size = 40.dp)
            Spacer(Modifier.width(14.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
        }
    }
}
