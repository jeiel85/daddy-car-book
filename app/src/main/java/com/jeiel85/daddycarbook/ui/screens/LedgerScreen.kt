package com.jeiel85.daddycarbook.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.domain.Book
import com.jeiel85.daddycarbook.domain.CarBook
import com.jeiel85.daddycarbook.domain.Cares
import com.jeiel85.daddycarbook.domain.Days
import com.jeiel85.daddycarbook.domain.FuelMath
import com.jeiel85.daddycarbook.domain.Level
import com.jeiel85.daddycarbook.domain.Money
import com.jeiel85.daddycarbook.domain.title
import com.jeiel85.daddycarbook.ui.components.AppIcons
import com.jeiel85.daddycarbook.ui.components.Card
import com.jeiel85.daddycarbook.ui.components.Centered
import com.jeiel85.daddycarbook.ui.components.Drum
import com.jeiel85.daddycarbook.ui.components.Empty
import com.jeiel85.daddycarbook.ui.components.Figure
import com.jeiel85.daddycarbook.ui.components.Figures
import com.jeiel85.daddycarbook.ui.components.KindMark
import com.jeiel85.daddycarbook.ui.components.Line
import com.jeiel85.daddycarbook.ui.components.Plate
import com.jeiel85.daddycarbook.ui.components.PrimaryButton
import com.jeiel85.daddycarbook.ui.components.SecondaryButton
import com.jeiel85.daddycarbook.ui.components.SectionTitle
import com.jeiel85.daddycarbook.ui.components.color
import com.jeiel85.daddycarbook.ui.theme.LocalInk
import com.jeiel85.daddycarbook.viewmodel.LedgerActions

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LedgerScreen(book: Book, car: CarBook?, actions: LedgerActions, go: Navigator, openBackup: () -> Unit) {
    if (car == null) return FirstRun(go, openBackup)
    val months = remember(car) { car.entries.groupBy { it.date.take(7) }.toList() }
    Column(Modifier.fillMaxSize()) {
        CarSwitcher(book, car, actions, go)
        Centered(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 104.dp)) {
                item { Cluster(car, go) }
                val urgent = car.cares.filter { it.level == Level.OVERDUE || it.level == Level.SOON }
                if (urgent.isNotEmpty()) item {
                    Card(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                        urgent.take(3).forEachIndexed { i, s ->
                            if (i > 0) Line()
                            Row(Modifier.fillMaxWidth().clickable { go.tab(Tab.CARES) }.heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(AppIcons.Wrench, null, Modifier.size(20.dp), tint = s.color())
                                FlowRow(Modifier.weight(1f).padding(start = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(s.care.name, Modifier.padding(end = 12.dp), style = MaterialTheme.typography.bodyLarge)
                                    Text(Cares.left(s), style = MaterialTheme.typography.titleSmall, color = s.color())
                                }
                            }
                        }
                        if (urgent.size > 3) Text("그 밖에 ${urgent.size - 3}개", Modifier.padding(start = 48.dp, bottom = 12.dp), style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
                    }
                }
                if (months.isEmpty()) item {
                    Empty("아직 기록이 없어요", "${car.car.fuel.verb}하고 나면 금액과 계기판의 주행거리를 적어 보세요. 가득 채운 기록이 두 번 쌓이면 연비가 나와요.")
                }
                months.forEach { (month, entries) ->
                    item(month) { SectionTitle(monthName(month, book.today), trailing = "${Money.grouped(entries.sumOf { it.amount })}원") }
                    items(entries, { it.id }) { EntryRow(it, car) { go.entry(it.id) } }
                }
            }
        }
    }
}

private fun monthName(month: String, today: String): String {
    val (y, m) = month.split("-").map { it.toInt() }
    return if (y == today.take(4).toInt()) "${m}월" else "${y}년 ${m}월"
}

@Composable
private fun Cluster(car: CarBook, go: Navigator) {
    val ink = LocalInk.current
    val month = car.today.take(7)
    val km = car.distance("$month-01", car.today)
    Card(Modifier.padding(horizontal = 16.dp)) {
        Column(Modifier.fillMaxWidth().clickable { go.entry(kind = EntryKind.ODO) }.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Drum(car.reading?.odometer)
            val seen = car.reading?.let { Days.between(it.date, car.today) }
            Text(
                when { seen == null -> "눌러서 지금 주행거리 적기"; seen <= 0 -> "오늘 적은 주행거리"; seen < 60 -> "${seen}일 전에 적은 주행거리"; else -> "${seen / 30}달 전에 적은 주행거리" },
                Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = ink.soft,
            )
        }
        Line()
        Figures {
            Figure("평균 연비", car.average?.let(FuelMath::one) ?: "–", "km/${car.unit}")
            Figure("이번 달 쓴 돈", "${Money.grouped(car.month(month))}원", if (km > 0) "${Money.grouped(km.toLong())}km 달림" else "")
            Figure("최근 연비", car.segments.lastOrNull()?.let { FuelMath.one(it.efficiency) } ?: "–", "km/${car.unit}")
        }
    }
}

@Composable
fun EntryRow(entry: Entry, car: CarBook, withYear: Boolean = false, onClick: () -> Unit) {
    val ink = LocalInk.current
    val fuel = entry.kind == EntryKind.FUEL
    val details = listOfNotNull(
        (if (withYear) Days.dotted(entry.date) else Days.monthDay(entry.date)) + "(" + Days.weekday(entry.date) + ")",
        entry.odometer?.let { "${Money.grouped(it.toLong())}km" },
        entry.volume?.let { FuelMath.volume(it) + car.unit },
        entry.place.takeIf { !fuel && it.isNotBlank() },
        "가득 아님".takeIf { fuel && !entry.full },
    )
    Column(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            KindMark(entry.kind)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(entry.title(car.car), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = ink.soft)
            }
            Column(horizontalAlignment = Alignment.End) {
                if (entry.amount > 0) Text("${Money.grouped(entry.amount)}원", style = MaterialTheme.typography.titleMedium)
                car.segmentOf[entry.id]?.let { Text("${FuelMath.one(it.efficiency)}km/${car.unit}", style = MaterialTheme.typography.titleSmall, color = ink.fuel) }
            }
        }
        Line(Modifier.padding(start = 74.dp))
    }
}

/** 번호판을 눌러 다른 차로 바꾼다. */
@Composable
fun CarSwitcher(book: Book, car: CarBook, actions: LedgerActions, go: Navigator, trailing: @Composable () -> Unit = {}) = Centered {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Row(Modifier.clickable(onClickLabel = "차 바꾸기") { open = true }.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Plate(car.car)
                if (car.car.plate.isNotBlank()) Text(car.car.name, Modifier.weight(1f, false).padding(start = 10.dp), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(AppIcons.Down, null, Modifier.padding(start = 4.dp).size(20.dp), tint = LocalInk.current.soft)
            }
            DropdownMenu(open, { open = false }) {
                book.cars.forEach { other ->
                    DropdownMenuItem(
                        { Text(listOf(other.car.name, other.car.plate).filter { it.isNotBlank() }.joinToString("  "), style = MaterialTheme.typography.bodyLarge) },
                        { open = false; if (other.car.id != car.car.id) actions.selectCar(other.car.id) },
                        leadingIcon = { if (other.car.id == car.car.id) Icon(AppIcons.Check, "보고 있는 차") },
                    )
                }
                DropdownMenuItem({ Text("이 차 정보 고치기", style = MaterialTheme.typography.bodyLarge) }, { open = false; go.car(car.car.id) }, leadingIcon = { Icon(AppIcons.Edit, null) })
                DropdownMenuItem({ Text("차 추가", style = MaterialTheme.typography.bodyLarge) }, { open = false; go.car() }, leadingIcon = { Icon(AppIcons.Plus, null) })
            }
        }
        trailing()
    }
}

@Composable
private fun FirstRun(go: Navigator, openBackup: () -> Unit) = Centered(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        item { Box(Modifier.padding(top = 40.dp, bottom = 8.dp)) { Drum(null) } }
        item { Text("주유와 정비를 적어 두면\n연비와 교체할 때를 알려 드려요", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center) }
        item { Text("기록은 이 휴대폰에만 저장돼요. 가입도 광고도 없어요.", style = MaterialTheme.typography.bodyMedium, color = LocalInk.current.soft, textAlign = TextAlign.Center) }
        item { PrimaryButton("내 차 등록하기", { go.car() }, Modifier.fillMaxWidth()) }
        item { SecondaryButton("백업 파일로 되살리기", openBackup, Modifier.fillMaxWidth()) }
    }
}
