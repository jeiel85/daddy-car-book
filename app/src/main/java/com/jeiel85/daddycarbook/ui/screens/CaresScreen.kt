package com.jeiel85.daddycarbook.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jeiel85.daddycarbook.data.Care
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.domain.Book
import com.jeiel85.daddycarbook.domain.CarBook
import com.jeiel85.daddycarbook.domain.CareStatus
import com.jeiel85.daddycarbook.domain.Cares
import com.jeiel85.daddycarbook.domain.DateInput
import com.jeiel85.daddycarbook.domain.Days
import com.jeiel85.daddycarbook.domain.Level
import com.jeiel85.daddycarbook.domain.Money
import com.jeiel85.daddycarbook.ui.components.AppIcons
import com.jeiel85.daddycarbook.ui.components.Card
import com.jeiel85.daddycarbook.ui.components.Centered
import com.jeiel85.daddycarbook.ui.components.Choices
import com.jeiel85.daddycarbook.ui.components.DateField
import com.jeiel85.daddycarbook.ui.components.Empty
import com.jeiel85.daddycarbook.ui.components.Line
import com.jeiel85.daddycarbook.ui.components.LineField
import com.jeiel85.daddycarbook.ui.components.NumberField
import com.jeiel85.daddycarbook.ui.components.PrimaryButton
import com.jeiel85.daddycarbook.ui.components.SecondaryButton
import com.jeiel85.daddycarbook.ui.components.SectionTitle
import com.jeiel85.daddycarbook.ui.components.TopBar
import com.jeiel85.daddycarbook.ui.components.UsedBar
import com.jeiel85.daddycarbook.ui.components.color
import com.jeiel85.daddycarbook.ui.theme.LocalInk
import com.jeiel85.daddycarbook.viewmodel.LedgerActions

private val Level.title get() = when (this) { Level.OVERDUE -> "지났어요"; Level.SOON -> "곧 할 일"; Level.OK -> "아직 괜찮아요"; Level.UNKNOWN -> "마지막으로 바꾼 때를 몰라요" }

@Composable
fun CaresScreen(book: Book, car: CarBook?, actions: LedgerActions, go: Navigator) {
    if (car == null) return NoCar(go)
    Column(Modifier.fillMaxSize()) {
        CarSwitcher(book, car, actions, go) { SecondaryButton("추가", { go.care() }, icon = AppIcons.Plus) }
        Centered(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
                if (car.cares.isEmpty()) item {
                    Empty("챙길 일이 없어요", "엔진오일이나 보험 만기를 넣어 두면 때가 됐을 때 알려 드려요.") { PrimaryButton("챙길 일 추가", { go.care() }) }
                }
                Level.entries.forEach { level ->
                    val group = car.cares.filter { it.level == level }
                    if (group.isNotEmpty()) {
                        item(level.name) { SectionTitle(level.title) }
                        items(group, { it.care.id }) { CareCard(it, book.today, actions, go) }
                    }
                }
                if (car.doneCares.isNotEmpty()) {
                    item("done") { SectionTitle("끝낸 일") }
                    items(car.doneCares, { it.id }) { care ->
                        Column(Modifier.clickable { go.care(care.id) }) {
                            Text(care.name, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), style = MaterialTheme.typography.bodyLarge, color = LocalInk.current.soft)
                            Line(Modifier.padding(horizontal = 20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CareCard(s: CareStatus, today: String, actions: LedgerActions, go: Navigator) {
    val ink = LocalInk.current
    Card(Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
        Column(Modifier.clickable { go.care(s.care.id) }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(s.care.name, style = MaterialTheme.typography.titleMedium)
                    Text(if (s.level == Level.UNKNOWN) cycle(s.care) else Cares.left(s), style = MaterialTheme.typography.bodyLarge, color = s.color())
                }
                SecondaryButton(
                    when { s.care.fixed -> "끝냈어요"; s.level == Level.UNKNOWN -> "적기"; else -> "바꿨어요" },
                    { if (s.care.fixed) actions.completeCare(s.care) else go.entry(kind = EntryKind.SERVICE, care = s.care.id) },
                )
            }
            if (!s.care.fixed && s.last != null) UsedBar(s)
            val detail = listOfNotNull(
                s.last?.let { "${Days.dotted(it.date)}에 바꿈" + (it.odometer?.let { km -> " (${Money.grouped(km.toLong())}km)" } ?: "") },
                if (s.care.fixed) s.dueDate?.let(Days::long) else s.expected?.takeIf { s.level == Level.OK || s.level == Level.SOON }?.let { (if (s.guessed) "지금처럼 타면 " else "") + "${Days.rough(it, today)}쯤" },
            )
            if (detail.isNotEmpty()) Text(detail.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = ink.soft)
        }
    }
}

private fun cycle(care: Care): String = listOfNotNull(
    care.everyKm?.let { "${Money.grouped(it.toLong())}km" }, care.everyMonths?.let { if (it % 12 == 0) "${it / 12}년" else "${it}개월" },
).joinToString(" 또는 ").let { if (it.isEmpty()) "" else "${it}마다" }

@Composable
fun NoCar(go: Navigator) = Centered(Modifier.fillMaxSize()) {
    Empty("먼저 차를 등록해 주세요", "차 이름만 적어도 시작할 수 있어요.") { PrimaryButton("내 차 등록하기", { go.car() }) }
}

@Composable
fun CareEditScreen(book: Book, current: CarBook?, actions: LedgerActions, go: Navigator, id: Long) {
    val old = remember(id) { book.ledger.cares.firstOrNull { it.id == id } }
    val car = (if (old != null) book.cars.firstOrNull { it.car.id == old.carId } else current) ?: return
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var fixed by rememberSaveable { mutableStateOf(old?.fixed ?: false) }
    var everyKm by rememberSaveable { mutableStateOf(old?.everyKm?.toString().orEmpty()) }
    var everyMonths by rememberSaveable { mutableStateOf(old?.everyMonths?.toString().orEmpty()) }
    var dueDate by rememberSaveable { mutableStateOf(old?.dueDate?.takeIf { it.isNotEmpty() }?.let(Days::dotted).orEmpty()) }
    var dueKm by rememberSaveable { mutableStateOf(old?.dueKm?.toString().orEmpty()) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val known = Cares.TEMPLATES.firstOrNull { it.name == name }
    val parsedDue = DateInput.parseLoose(dueDate, book.today)
    val same = car.cares.any { it.care.id != id && it.care.name == name.trim() }
    val nameError = if (name.isBlank()) "무엇을 챙길지 적어 주세요" else if (same) "이미 챙기고 있는 일이에요" else ""
    val timeError = when {
        fixed && parsedDue == null && dueKm.isEmpty() -> "날짜나 주행거리 가운데 하나는 적어 주세요"
        !fixed && everyKm.isEmpty() && everyMonths.isEmpty() -> "거리나 기간 가운데 하나는 적어 주세요"
        else -> ""
    }

    fun save() {
        tried = true
        if (nameError.isNotEmpty() || timeError.isNotEmpty() || (fixed && dueDate.isNotBlank() && parsedDue == null) || saving) return
        saving = true
        actions.saveCare(
            Care(
                id, car.car.id, name.trim(), fixed, if (fixed) null else everyKm.toIntOrNull(), everyMonths.toIntOrNull(),
                if (fixed) parsedDue.orEmpty() else "", if (fixed) dueKm.toIntOrNull() else null, isDone = false,
            ),
            go::back,
        ) { saving = false }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(if (old == null) "챙길 일 추가" else old.name, go::back, close = true) {
            if (old != null) IconButton({ go.back(); actions.deleteCare(old) }) { Icon(AppIcons.Trash, "챙길 일 지우기") }
        }
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Choices(listOf(CYCLE, FIXED), if (fixed) FIXED else CYCLE, { fixed = it == FIXED })
                if (old == null) {
                    val taken = car.cares.map { it.care.name }
                    val names = (if (fixed) listOf(Cares.INSURANCE, Cares.INSPECTION, "자동차세 내기") else Cares.TEMPLATES.filter { car.car.fuel in it.fuels }.map { it.name }).filter { it !in taken }
                    Choices(names, name, { picked ->
                        name = picked
                        Cares.TEMPLATES.firstOrNull { it.name == picked }?.let { everyKm = it.everyKm?.toString().orEmpty(); everyMonths = it.everyMonths?.toString().orEmpty() }
                        if (fixed) everyMonths = when (picked) { Cares.INSPECTION -> "24"; "자동차세 내기" -> "6"; else -> "12" }
                    })
                }
                LineField(name, { name = it.replace("\n", "").take(30) }, "이름", error = if (tried) nameError else "", help = known?.note.orEmpty())
                if (fixed) {
                    DateField(dueDate, { dueDate = it }, book.today, label = "할 날", optional = true)
                    NumberField(everyMonths, { everyMonths = it }, "끝내면 다시 챙길 간격 (한 번뿐이면 비워 두세요)", "개월마다", max = 3)
                    NumberField(dueKm, { dueKm = it }, "할 주행거리 (안 적어도 돼요)", "km", max = 7)
                } else {
                    NumberField(everyKm, { everyKm = it }, "거리", "km마다", max = 6)
                    NumberField(everyMonths, { everyMonths = it }, "기간", "개월마다", max = 3)
                    Text("둘 다 적으면 먼저 오는 쪽으로 알려 드려요. 처음 들어 있는 주기는 흔한 값이에요. 차마다 다르니 취급설명서를 확인해 주세요.", style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
                }
                if (tried && timeError.isNotEmpty()) Text(timeError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                val history = car.entries.filter { it.kind == EntryKind.SERVICE && old != null && old.name in it.itemList }
                if (history.isNotEmpty()) {
                    Text("지금까지 바꾼 때", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall)
                    Card { history.forEach { EntryRow(it, car, withYear = true) { go.entry(it.id) } } }
                }
                Column(Modifier.padding(bottom = 16.dp)) {}
            }
        }
        Centered { PrimaryButton("저장", ::save, Modifier.fillMaxWidth().padding(16.dp), enabled = !saving) }
    }
}

private const val CYCLE = "주기마다 바꾸기"
private const val FIXED = "정한 날에 하기"
