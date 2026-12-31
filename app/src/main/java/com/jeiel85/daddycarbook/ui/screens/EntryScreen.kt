package com.jeiel85.daddycarbook.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.jeiel85.daddycarbook.data.Entry
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.domain.Book
import com.jeiel85.daddycarbook.domain.COST_CATEGORIES
import com.jeiel85.daddycarbook.domain.CarBook
import com.jeiel85.daddycarbook.domain.Cares
import com.jeiel85.daddycarbook.domain.DateInput
import com.jeiel85.daddycarbook.domain.Days
import com.jeiel85.daddycarbook.domain.FillInput
import com.jeiel85.daddycarbook.domain.FuelMath
import com.jeiel85.daddycarbook.domain.Money
import com.jeiel85.daddycarbook.domain.Odometer
import com.jeiel85.daddycarbook.domain.Receipt
import com.jeiel85.daddycarbook.domain.ReceiptParser
import com.jeiel85.daddycarbook.ui.components.AppIcons
import com.jeiel85.daddycarbook.ui.components.Card
import com.jeiel85.daddycarbook.ui.components.Centered
import com.jeiel85.daddycarbook.ui.components.Choice
import com.jeiel85.daddycarbook.ui.components.Choices
import com.jeiel85.daddycarbook.ui.components.Confirm
import com.jeiel85.daddycarbook.ui.components.DateField
import com.jeiel85.daddycarbook.ui.components.DecimalField
import com.jeiel85.daddycarbook.ui.components.LineField
import com.jeiel85.daddycarbook.ui.components.NumberField
import com.jeiel85.daddycarbook.ui.components.PrimaryButton
import com.jeiel85.daddycarbook.ui.components.SecondaryButton
import com.jeiel85.daddycarbook.ui.components.TopBar
import com.jeiel85.daddycarbook.ui.theme.LocalInk
import com.jeiel85.daddycarbook.viewmodel.LedgerActions

private val FillSaver = listSaver<FillInput, Any>(
    { listOf(it.amount, it.price, it.volume, it.edited.joinToString(",") { f -> f.name }) },
    { s -> FillInput(s[0] as String, s[1] as String, s[2] as String, (s[3] as String).split(",").filter { it.isNotEmpty() }.map { FillInput.Field.valueOf(it) }) },
)

/** 주유·정비·지출·주행거리를 적는 한 화면. [shared]는 다른 앱에서 공유받은 글. */
@Composable
fun EntryScreen(book: Book, current: CarBook?, actions: LedgerActions, go: Navigator, id: Long, startKind: EntryKind, careId: Long, shared: String) {
    val old = remember(id) { book.ledger.entries.firstOrNull { it.id == id } }
    val car = (if (old != null) book.cars.firstOrNull { it.car.id == old.carId } else current) ?: return
    val received = remember(shared) { if (shared.isEmpty()) null else ReceiptParser.parse(shared, book.today) }
    val context = LocalContext.current

    var kind by rememberSaveable { mutableStateOf(old?.kind ?: received?.kind ?: startKind) }
    var date by rememberSaveable { mutableStateOf(Days.dotted(old?.date ?: received?.date ?: book.today)) }
    var odometer by rememberSaveable { mutableStateOf(old?.odometer?.toString().orEmpty()) }
    var fill by rememberSaveable(stateSaver = FillSaver) { mutableStateOf(received?.let(::fillOf) ?: old?.let(::fillOf) ?: FillInput()) }
    var full by rememberSaveable { mutableStateOf(old?.full ?: true) }
    var missed by rememberSaveable { mutableStateOf(old?.missed ?: false) }
    var items by rememberSaveable { mutableStateOf(old?.takeIf { it.kind == EntryKind.SERVICE }?.items ?: book.ledger.cares.firstOrNull { it.id == careId }?.name.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(old?.takeIf { it.kind == EntryKind.COST }?.items ?: received?.category.orEmpty()) }
    var place by rememberSaveable { mutableStateOf(old?.place ?: received?.place.orEmpty()) }
    var memo by rememberSaveable { mutableStateOf(old?.memo.orEmpty()) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf<Entry?>(null) }

    val fuel = kind == EntryKind.FUEL
    val parsedDate = DateInput.parseLoose(date, book.today)
    val km = odometer.toIntOrNull()
    val problem = if (km != null && parsedDate != null) Odometer.problem(car.entries, parsedDate, km, id) else null
    val missing = when (kind) {
        EntryKind.FUEL -> if ((fill.amount.toLongOrNull() ?: 0) == 0L && (fill.volume.toDoubleOrNull() ?: 0.0) == 0.0) "금액이나 ${car.car.fuel.verb}량을 적어 주세요" else ""
        EntryKind.SERVICE -> if (items.isBlank()) "무엇을 정비했는지 골라 주세요" else ""
        EntryKind.COST -> if ((fill.amount.toLongOrNull() ?: 0) == 0L) "금액을 적어 주세요" else if (category.isBlank()) "어디에 쓴 돈인지 골라 주세요" else ""
        EntryKind.ODO -> if (km == null) "계기판의 숫자를 적어 주세요" else ""
    }

    fun store(entry: Entry) { saving = true; actions.saveEntry(entry, go::back) { saving = false } }
    fun save() {
        tried = true
        if (missing.isNotEmpty() || parsedDate == null || saving) return
        val entry = Entry(
            id, car.car.id, kind, parsedDate, km, if (kind == EntryKind.ODO) 0 else fill.amount.toLongOrNull() ?: 0,
            if (fuel) fill.volume.toDoubleOrNull()?.takeIf { it > 0 } else null, !fuel || full, fuel && missed,
            when (kind) { EntryKind.SERVICE -> items; EntryKind.COST -> category; else -> "" }, if (kind == EntryKind.ODO) "" else place.trim(), memo.trim(),
        )
        if (problem != null) asking = entry else store(entry)
    }
    fun paste() {
        val text = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        val read = ReceiptParser.parse(text.take(3_000), book.today)
        if (read.amount == null && read.volume.isEmpty()) return actions.notify("복사한 글에서 금액을 찾지 못했어요")
        kind = read.kind
        fill = fillOf(read)
        read.date?.let { date = Days.dotted(it) }
        if (read.place.isNotEmpty()) place = read.place
        if (read.category.isNotEmpty()) category = read.category
        actions.notify(if (read.cancelled) "취소된 결제 문자예요. 확인해 주세요" else "복사한 문자에서 읽었어요. 맞는지 봐 주세요")
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(if (old == null) "기록하기" else "기록 고치기", go::back, close = true) {
            if (old == null) IconButton(::paste) { Icon(AppIcons.Paste, "복사한 카드 문자 읽기") }
            else IconButton({ go.back(); actions.deleteEntry(old) }) { Icon(AppIcons.Trash, "기록 지우기") }
        }
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Choices(EntryKind.entries.map { label(it, car) }, label(kind, car), { picked -> kind = EntryKind.entries.first { label(it, car) == picked } })
                if (book.cars.size > 1) Text(listOf(car.car.name, car.car.plate).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.titleSmall, color = LocalInk.current.soft)
                if (received != null) Card {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (received.cancelled) "취소된 결제 문자예요" else "받은 글에서 읽었어요. 맞는지 봐 주세요", style = MaterialTheme.typography.titleSmall)
                        Text(shared.take(300), style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
                    }
                }

                if (kind == EntryKind.SERVICE) ItemPicker(items, { items = it }, Cares.serviceNames(car.cares.map { it.care }, car.car.fuel), if (tried) missing else "")
                if (kind == EntryKind.COST) {
                    Choices((COST_CATEGORIES + category).filter { it.isNotBlank() }.distinct(), category, { category = it })
                    if (tried && category.isBlank()) Text("어디에 쓴 돈인지 골라 주세요", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                NumberField(
                    odometer, { odometer = it }, if (kind == EntryKind.FUEL || kind == EntryKind.ODO) "계기판 주행거리" else "계기판 주행거리 (몰라도 돼요)", "km", max = 7, large = kind == EntryKind.ODO,
                    error = if (kind == EntryKind.ODO && tried && km == null) missing else problem.orEmpty(),
                    help = car.reading?.let { "마지막 기록 ${Money.grouped(it.odometer!!.toLong())}km · ${Days.dotted(it.date)}" }.orEmpty(),
                )
                if (kind != EntryKind.ODO) NumberField(
                    fill.amount, { fill = if (fuel) fill.edit(FillInput.Field.AMOUNT, it) else fill.copy(amount = it) }, "금액", "원", large = true,
                    error = if (tried && kind != EntryKind.SERVICE && "금액" in missing) missing else "",
                )
                if (fuel) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NumberField(fill.price, { fill = fill.edit(FillInput.Field.PRICE, it) }, "1${car.unit}당", "원", Modifier.weight(1f), max = 6)
                        DecimalField(fill.volume, { fill = fill.edit(FillInput.Field.VOLUME, it) }, "${car.car.fuel.verb}량", car.unit, Modifier.weight(1f))
                    }
                    Text("셋 중 둘만 적으면 나머지는 계산해 드려요", style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
                    Column {
                        Check("가득 채웠어요", "연비는 가득 채운 ${car.car.fuel.verb} 사이로 계산해요. 덜 채운 ${car.car.fuel.verb}도 다음에 함께 셈해요", full) { full = it }
                        Check("바로 앞에 적지 못한 ${car.car.fuel.verb}가 있어요", "그 구간은 연비에서 빼서 틀린 값이 나오지 않아요", missed) { missed = it }
                    }
                }
                if (kind != EntryKind.ODO) {
                    LineField(place, { place = it.take(40) }, when (kind) { EntryKind.FUEL -> "${car.car.fuel.verb}한 곳"; EntryKind.SERVICE -> "정비소"; else -> "쓴 곳" })
                    val often = car.places(kind).filter { it != place }
                    if (often.isNotEmpty()) Choices(often, "", { place = it })
                }
                DateField(date, { date = it }, book.today, showError = tried)
                LineField(memo, { memo = it.take(500) }, "메모", Modifier.padding(bottom = 24.dp), singleLine = false)
            }
        }
        Centered { PrimaryButton("저장", ::save, Modifier.fillMaxWidth().padding(16.dp), enabled = !saving) }
    }
    asking?.let { entry ->
        Confirm("주행거리를 다시 봐 주세요", "$problem.\n이대로 저장하면 연비와 교체 시기가 맞지 않을 수 있어요.", "그대로 저장", { store(entry) }, { asking = null })
    }
}

private fun label(kind: EntryKind, car: CarBook) = if (kind == EntryKind.FUEL) car.car.fuel.verb else kind.label

private fun fillOf(entry: Entry): FillInput = FillInput()
    .let { if (entry.volume != null) it.edit(FillInput.Field.VOLUME, FuelMath.volume(entry.volume)) else it }
    .let { if (entry.amount > 0) it.edit(FillInput.Field.AMOUNT, entry.amount.toString()) else it }

private fun fillOf(receipt: Receipt): FillInput = FillInput()
    .let { if (receipt.price.isNotEmpty()) it.edit(FillInput.Field.PRICE, receipt.price) else it }
    .let { if (receipt.volume.isNotEmpty()) it.edit(FillInput.Field.VOLUME, receipt.volume) else it }
    .let { if (receipt.amount != null) it.edit(FillInput.Field.AMOUNT, receipt.amount.toString()) else it }

/** 여러 항목을 한 번에 고른다. 목록에 없는 것은 직접 적는다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemPicker(items: String, onChange: (String) -> Unit, names: List<String>, error: String) {
    val chosen = items.split('\n').filter { it.isNotBlank() }
    var other by rememberSaveable { mutableStateOf("") }
    fun toggle(name: String) = onChange((if (name in chosen) chosen - name else chosen + name).joinToString("\n"))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("무엇을 했나요? 여러 개를 골라도 돼요", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (chosen.filter { it !in names } + names).forEach { name -> Choice(name, name in chosen, { toggle(name) }, multiple = true) }
        }
        if (error.isNotEmpty()) Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LineField(other, { other = it.replace("\n", "").take(30) }, "목록에 없으면 직접 적기", Modifier.weight(1f))
            if (other.isNotBlank()) SecondaryButton("넣기", { if (other.trim() !in chosen) toggle(other.trim()); other = "" })
        }
    }
}

@Composable
fun Check(title: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox, onValueChange = onChange).heightIn(min = 48.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Checkbox(on, null, Modifier.padding(end = 12.dp))
    Column {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
    }
}
