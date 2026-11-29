package com.kubrobe.orbi.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kubrobe.orbi.R
import com.kubrobe.orbi.domain.Streak
import com.kubrobe.orbi.ui.components.AccentSparkles
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.LocalReducedMotion

/** "5-day streak": days in a row with something logged. The second line says what to do today. */
@Composable
fun StreakCard(streak: Streak, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    GlassCard(modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                // Sparkles only twinkle once today's entry is in, so they read as a small reward.
                if (streak.loggedToday) AccentSparkles(color = g.accent, reduced = LocalReducedMotion.current, modifier = Modifier.matchParentSize())
                IconBadge(Icons.Rounded.LocalFireDepartment, g.accent, size = 40.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(stringResource(R.string.streak_title, streak.current), style = MaterialTheme.typography.titleSmall, color = g.textPrimary)
                Text(
                    stringResource(if (streak.loggedToday) R.string.streak_done else R.string.streak_keep),
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary,
                )
            }
        }
    }
}
