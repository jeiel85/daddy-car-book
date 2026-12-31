package com.jeiel85.daddycarbook.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.jeiel85.daddycarbook.data.Car
import com.jeiel85.daddycarbook.data.Care
import com.jeiel85.daddycarbook.data.Fuel
import com.jeiel85.daddycarbook.domain.Book
import com.jeiel85.daddycarbook.domain.Cares
import com.jeiel85.daddycarbook.domain.DateInput
import com.jeiel85.daddycarbook.ui.components.AppIcons
import com.jeiel85.daddycarbook.ui.components.Centered
import com.jeiel85.daddycarbook.ui.components.Choices
import com.jeiel85.daddycarbook.ui.components.Confirm
import com.jeiel85.daddycarbook.ui.components.DateField
import com.jeiel85.daddycarbook.ui.components.LineField
import com.jeiel85.daddycarbook.ui.components.NumberField
import com.jeiel85.daddycarbook.ui.components.Plate
import com.jeiel85.daddycarbook.ui.components.PrimaryButton
import com.jeiel85.daddycarbook.ui.components.TopBar
import com.jeiel85.daddycarbook.ui.theme.LocalInk
import com.jeiel85.daddycarbook.viewmodel.LedgerActions

@Composable
fun CarEditScreen(book: Book, actions: LedgerActions, go: Navigator, id: Long) {
    val old = remember(id) { book.ledger.cars.firstOrNull { it.id == id } }
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var plate by rememberSaveable { mutableStateOf(old?.plate.orEmpty()) }
    var fuel by rememberSaveable { mutableStateOf(old?.fuel ?: Fuel.GASOLINE) }
    var maker by rememberSaveable { mutableStateOf(old?.maker.orEmpty()) }
    var model by rememberSaveable { mutableStateOf(old?.model.orEmpty()) }
    var year by rememberSaveable { mutableStateOf(old?.year?.takeIf { it > 0 }?.toString().orEmpty()) }
    var odometer by rememberSaveable { mutableStateOf("") }
    var insurance by rememberSaveable { mutableStateOf("") }
    var inspection by rememberSaveable { mutableStateOf("") }
    var starters by rememberSaveable { mutableStateOf(true) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    fun date(text: String) = DateInput.parseLoose(text, book.today)

    fun save() {
        tried = true
        val badDate = listOf(insurance, inspection).any { it.isNotBlank() && date(it) == null }
        if (name.isBlank() || badDate || saving) return
        saving = true
        val car = (old ?: Car(name = "")).copy(name = name.trim(), plate = plate.trim(), maker = maker.trim(), model = model.trim(), year = year.toIntOrNull() ?: 0, fuel = fuel)
        val failed = { saving = false }
        if (old != null) return actions.updateCar(car, go::back, failed)
        val cares = listOfNotNull(
            date(insurance)?.let { Care(carId = 0, name = Cares.INSURANCE, fixed = true, everyMonths = 12, dueDate = it) },
            date(inspection)?.let { Care(carId = 0, name = Cares.INSPECTION, fixed = true, everyMonths = 24, dueDate = it) },
        ) + if (starters) Cares.starters(fuel) else emptyList()
        actions.addCar(car, book.today, odometer.toIntOrNull(), cares, go::back, failed)
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(if (old == null) "내 차 등록" else "차 정보", go::back, close = true) {
            if (old != null) IconButton({ deleting = true }) { Icon(AppIcons.Trash, "차 지우기") }
        }
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Plate(Car(name = name.ifBlank { "차 이름" }, plate = plate, fuel = fuel), Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp), large = true)
                LineField(name, { name = it.take(20) }, "차 이름", placeholder = "예: 아반떼, 출퇴근 차", error = if (tried && name.isBlank()) "차 이름을 적어 주세요" else "")
                LineField(plate, { plate = it.take(12) }, "차 번호 (안 적어도 돼요)", placeholder = "예: 12가 3456")
                Text("연료", style = MaterialTheme.typography.titleSmall)
                Choices(Fuel.entries.map { it.label }, fuel.label, { picked -> fuel = Fuel.entries.first { it.label == picked } })
                if (old == null) {
                    NumberField(odometer, { odometer = it }, "지금 계기판 주행거리", "km", max = 7, help = "나중에 적어도 돼요")
                    DateField(insurance, { insurance = it }, book.today, label = "자동차보험 만기 (안 적어도 돼요)", optional = true)
                    DateField(inspection, { inspection = it }, book.today, label = "정기검사 날짜 (안 적어도 돼요)", optional = true)
                    Check(
                        "자주 바꾸는 소모품 챙기기",
                        Cares.starters(fuel).joinToString(", ") { it.name } + "을 '챙길 일'에 넣어요. 주기는 차마다 다르니 설명서를 보고 고쳐 주세요", starters,
                    ) { starters = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LineField(maker, { maker = it.take(20) }, "제조사", Modifier.weight(1f))
                    LineField(model, { model = it.take(30) }, "모델", Modifier.weight(1f))
                }
                LineField(year, { typed -> year = typed.filter { it in '0'..'9' }.take(4) }, "연식", Modifier.padding(bottom = 24.dp), keyboard = KeyboardOptions(keyboardType = KeyboardType.Number), help = "제조사, 모델, 연식은 정비 이력 PDF에 들어가요")
            }
        }
        Centered { PrimaryButton(if (old == null) "등록하기" else "저장", ::save, Modifier.fillMaxWidth().padding(16.dp), enabled = !saving) }
    }
    if (deleting && old != null) Confirm(
        "${old.name}을(를) 지울까요?", "이 차의 기록 ${book.ledger.entries.count { it.carId == id }}건과 챙길 일도 함께 지워져요.", "지우기", { go.back(); actions.deleteCar(old) }, { deleting = false },
    )
}
