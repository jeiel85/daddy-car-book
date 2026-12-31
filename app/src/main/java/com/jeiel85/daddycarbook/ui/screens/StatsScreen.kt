package com.jeiel85.daddycarbook.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jeiel85.daddycarbook.domain.Book
import com.jeiel85.daddycarbook.domain.CarBook
import com.jeiel85.daddycarbook.domain.Days
import com.jeiel85.daddycarbook.domain.FuelMath
import com.jeiel85.daddycarbook.domain.Money
import com.jeiel85.daddycarbook.domain.Segment
import com.jeiel85.daddycarbook.domain.YearStats
import com.jeiel85.daddycarbook.ui.components.AppIcons
import com.jeiel85.daddycarbook.ui.components.Card
import com.jeiel85.daddycarbook.ui.components.Centered
import com.jeiel85.daddycarbook.ui.components.Empty
import com.jeiel85.daddycarbook.ui.components.Figure
import com.jeiel85.daddycarbook.ui.components.Figures
import com.jeiel85.daddycarbook.ui.components.SectionTitle
import com.jeiel85.daddycarbook.ui.components.color
import com.jeiel85.daddycarbook.ui.theme.LocalInk
import com.jeiel85.daddycarbook.viewmodel.LedgerActions

@Composable
fun StatsScreen(book: Book, car: CarBook?, actions: LedgerActions, go: Navigator) {
    if (car == null) return NoCar(go)
    val years = remember(car) { YearStats.years(car) }
    var picked by rememberSaveable(car.car.id) { mutableIntStateOf(years.first()) }
    val at = years.indexOf(picked).coerceAtLeast(0)
    val stats = remember(car, at) { YearStats(car, years[at]) }
    Column(Modifier.fillMaxSize()) {
        CarSwitcher(book, car, actions, go)
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ picked = years[at + 1] }, enabled = at < years.lastIndex) { Icon(AppIcons.Back, "앞 해") }
                    Text("${years[at]}년", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    IconButton({ picked = years[at - 1] }, enabled = at > 0) { Icon(AppIcons.Forward, "다음 해") }
                }
                if (stats.total == 0L && stats.km == 0) Empty("이 해의 기록이 없어요", "기록이 쌓이면 달마다 쓴 돈과 연비의 흐름을 보여 드려요.")
                else {
                    Card(Modifier.padding(horizontal = 16.dp)) {
                        Figures {
                            Figure("쓴 돈", "${Money.grouped(stats.total)}원")
                            Figure("달린 거리", "${Money.grouped(stats.km.toLong())}km")
                            Figure("1km마다", stats.perKm?.let { "${Money.grouped(it)}원" } ?: "–")
                        }
                    }
                    SectionTitle("달마다 쓴 돈")
                    MonthBars(stats, car.today)
                    SectionTitle("어디에 썼나")
                    Card(Modifier.padding(horizontal = 16.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            val most = stats.shares.maxOfOrNull { it.amount } ?: 1
                            stats.shares.forEach { share ->
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row {
                                        Text(share.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                                        Text("${Money.grouped(share.amount)}원 · ${percent(share.amount, stats.total)}", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Box(Modifier.fillMaxWidth((share.amount.toFloat() / most).coerceAtLeast(0.01f)).height(8.dp).clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)).background(share.kind.color()))
                                }
                            }
                        }
                    }
                }
                SectionTitle("연비 흐름", trailing = car.average?.let { "평균 ${FuelMath.one(it)}km/${car.unit}" }.orEmpty())
                if (car.segments.size < 2) Text(
                    "가득 채운 ${car.car.fuel.verb}를 세 번 적으면 흐름을 볼 수 있어요.", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodyMedium, color = LocalInk.current.soft,
                ) else EfficiencyLine(car.segments.takeLast(24), car)
            }
        }
    }
}

private fun percent(part: Long, all: Long): String = Math.round(part * 100.0 / all).let { if (it == 0L) "1% 미만" else "$it%" }

@Composable
private fun MonthBars(stats: YearStats, today: String) {
    val ink = LocalInk.current
    val start = if (stats.year == today.take(4).toInt()) today.substring(5, 7).toInt() - 1 else stats.months.indexOf(stats.months.max())
    var chosen by rememberSaveable(stats.year) { mutableIntStateOf(start) }
    val most = stats.months.max().coerceAtLeast(1)
    Card(Modifier.padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("${chosen + 1}월 ${Money.grouped(stats.months[chosen])}원", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth().height(150.dp).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                stats.months.forEachIndexed { i, amount ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clickable(onClickLabel = "이 달 보기") { chosen = i }
                            .clearAndSetSemantics { contentDescription = "${i + 1}월 ${Money.grouped(amount)}원" },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                            Box(
                                Modifier.widthIn(max = 24.dp).fillMaxWidth(0.72f).fillMaxHeight(if (amount == 0L) 0.008f else (amount.toFloat() / most).coerceAtLeast(0.03f))
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(if (i == chosen) ink.ink else ink.soft.copy(alpha = 0.45f)),
                            )
                        }
                        // 열두 칸이 좁아 글자 크기를 키우지 않는다. 고른 달은 위에 크게 적힌다.
                        Text("${i + 1}", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall, fontSize = with(LocalDensity.current) { 11.dp.toSp() }, color = if (i == chosen) ink.ink else ink.soft, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun EfficiencyLine(segments: List<Segment>, car: CarBook) {
    val ink = LocalInk.current
    var chosen by rememberSaveable(car.car.id, segments.size) { mutableIntStateOf(segments.lastIndex) }
    val values = segments.map { it.efficiency.toFloat() }
    val low = values.min()
    val high = values.max()
    val room = maxOf((high - low) * 0.15f, 0.5f)
    val average = (car.average ?: 0.0).toFloat()
    Card(Modifier.padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp)) {
            val s = segments[chosen.coerceIn(segments.indices)]
            Text("${FuelMath.one(s.efficiency)}km/${car.unit}", style = MaterialTheme.typography.titleMedium)
            Text("${Days.dotted(s.date)} · ${Money.grouped(s.km.toLong())}km를 ${FuelMath.volume(s.volume)}${car.unit}로", style = MaterialTheme.typography.bodySmall, color = ink.soft)
            Canvas(
                Modifier.fillMaxWidth().height(140.dp).padding(vertical = 10.dp)
                    .pointerInput(segments) { detectTapGestures { tap -> chosen = Math.round((tap.x - 8.dp.toPx()) / ((size.width - 16.dp.toPx()) / segments.lastIndex)).coerceIn(segments.indices) } }
                    .clearAndSetSemantics { contentDescription = "연비 ${segments.size}번. 가장 낮을 때 ${FuelMath.one(low.toDouble())}, 가장 높을 때 ${FuelMath.one(high.toDouble())}, 평균 ${FuelMath.one(average.toDouble())}" },
            ) {
                val inset = 8.dp.toPx()
                fun x(i: Int) = inset + (size.width - inset * 2) * i / segments.lastIndex
                fun y(v: Float) = size.height * (1 - (v - low + room) / (high - low + room * 2))
                if (average in (low - room)..(high + room)) drawLine(ink.soft, Offset(0f, y(average)), Offset(size.width, y(average)), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
                val path = Path().apply { values.forEachIndexed { i, v -> if (i == 0) moveTo(x(0), y(v)) else lineTo(x(i), y(v)) } }
                drawPath(path, ink.fuel, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                val p = Offset(x(chosen), y(values[chosen]))
                drawLine(ink.line, Offset(p.x, 0f), Offset(p.x, size.height), 1.dp.toPx())
                drawCircle(ink.sheet, 7.dp.toPx(), p)
                drawCircle(ink.fuel, 5.dp.toPx(), p)
            }
            Row {
                Text(Days.dotted(segments.first().date), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = ink.soft)
                Text("점선은 평균", style = MaterialTheme.typography.labelSmall, color = ink.soft)
                Text(Days.dotted(segments.last().date), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = ink.soft, textAlign = TextAlign.End)
            }
        }
    }
}
