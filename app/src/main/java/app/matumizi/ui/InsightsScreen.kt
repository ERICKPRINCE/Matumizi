@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.matumizi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.matumizi.HomeState
import app.matumizi.MainViewModel
import app.matumizi.core.Describe
import app.matumizi.core.Money
import app.matumizi.core.Period
import app.matumizi.core.Words
import java.time.LocalDate

@Composable
fun InsightsScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val state by vm.home.collectAsStateWithLifecycle()
    val period by vm.period.collectAsStateWithLifecycle()
    val categoryTotal = state.categories.sumOf { it.second }.coerceAtLeast(1L)
    val biggestLabel = (state.labels.firstOrNull()?.second ?: 1L).coerceAtLeast(1L)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Insights", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        // These chips choose the period for every card except the 14-day chart, which is always 14 days.
        item { PeriodChips(period, vm::setPeriod) }
        item { WordsCard(period, state) }
        item {
            InsightCard("Last 14 days") { DailyBars(state.days) }
        }
        item {
            InsightCard("Where it went · " + period.label) {
                if (state.categories.isEmpty()) EmptyNote("No spending in this period yet.")
                state.categories.forEach { (name, cents) ->
                    BarRow(
                        label = name,
                        value = Money.format(cents),
                        fraction = cents.toFloat() / categoryTotal.toFloat(),
                        note = Describe.share(cents, categoryTotal)
                    )
                }
            }
        }
        item {
            InsightCard("What it was for · " + period.label) {
                if (state.labels.isEmpty()) EmptyNote("Nothing yet.")
                state.labels.forEach { (label, cents, count) ->
                    BarRow(
                        label = label,
                        value = Money.format(cents),
                        fraction = cents.toFloat() / biggestLabel.toFloat(),
                        note = if (count == 1) "1 payment" else "$count payments"
                    )
                }
            }
        }
    }
}

/** How the period reads in the card's heading: "This month, in your words". */
private fun periodPhrase(period: Period): String = when (period) {
    Period.TODAY -> "Today"
    Period.WEEK -> "The last 7 days"
    Period.MONTH -> "This month"
    Period.ALL -> "Everything so far"
}

/**
 * The reasons you gave, as words sized by how much each one cost. Payments with no reason are not
 * guessed at; what they add up to is named underneath, so the gap is visible.
 */
@Composable
private fun WordsCard(period: Period, state: HomeState) {
    val words = state.reasons
    val biggest = (words.firstOrNull()?.second ?: 1L).coerceAtLeast(1L)
    val payments = if (state.count == 1) "1 payment" else state.count.toString() + " payments"
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Brand.Forest, contentColor = Brand.Cream)
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
            Text(
                (Money.format(state.spent) + " · " + payments).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Brand.Lime
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = buildAnnotatedString {
                    append(periodPhrase(period) + ", ")
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = Brand.Lime)) { append("in your words") }
                },
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Serif
            )
            Spacer(Modifier.height(12.dp))
            if (words.isEmpty()) {
                Text(
                    "Give a few payments a reason and they will show up here, biggest first.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Brand.SoftCream
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    words.forEachIndexed { index, (reason, cents, _) ->
                        val word = Words.display(reason)
                        Row(
                            modifier = Modifier
                                .padding(vertical = 4.dp)
                                .clearAndSetSemantics { contentDescription = word + ", " + Money.format(cents) }
                        ) {
                            Text(
                                word,
                                modifier = Modifier.alignByBaseline(),
                                fontSize = Words.sizeSp(cents, biggest).sp,
                                fontFamily = FontFamily.Serif,
                                fontWeight = if (index == 0) FontWeight.Medium else FontWeight.Normal,
                                color = if (index == 0) Brand.Lime else Brand.Cream
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                Words.compact(cents),
                                modifier = Modifier.alignByBaseline(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Brand.SoftCream
                            )
                        }
                    }
                }
            }
            if (state.unexplained > 0L) {
                Spacer(Modifier.height(10.dp))
                Text(
                    Money.format(state.unexplained) + " still has no reason.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Brand.SoftCream
                )
            }
        }
    }
}

@Composable
private fun InsightCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), colors = plainCardColors()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun EmptyNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * One bar per day, oldest first, with today's bar in the full colour and the rest softer. The softer bars
 * stay at 70% so they keep at least 3:1 against the card (the minimum for a chart mark). A screen reader
 * gets the same facts as one sentence, since the bars carry no text of their own.
 */
@Composable
private fun DailyBars(days: List<Pair<LocalDate, Long>>) {
    if (days.isEmpty()) return
    val most = days.maxOf { it.second }
    val scale = most.coerceAtLeast(1L).toFloat()
    val strong = MaterialTheme.colorScheme.primary
    val soft = strong.copy(alpha = 0.7f)
    val summary = Fmt.daysSummary(days)

    Column(Modifier.clearAndSetSemantics { contentDescription = summary }) {
        Text(
            if (most > 0L) "Most in one day: " + Money.format(most) else "Nothing spent in these days",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            days.forEachIndexed { index, (_, cents) ->
                val fraction = if (cents <= 0L) 0f else (cents.toFloat() / scale).coerceIn(0.03f, 1f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(fraction)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(if (index == days.lastIndex) strong else soft)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            days.forEachIndexed { index, (date, _) ->
                // Every second day is named, and today always is, so two-digit dates are never squeezed,
                // even on a narrow screen or with a large font. A name may spill into the empty slot beside it.
                val named = (days.lastIndex - index) % 2 == 0
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (named) {
                        Text(
                            text = date.dayOfMonth.toString(),
                            modifier = Modifier.wrapContentWidth(unbounded = true),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

/** A label and amount on one line with a thin bar underneath showing its share. */
@Composable
private fun BarRow(label: String, value: String, fraction: Float, note: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
