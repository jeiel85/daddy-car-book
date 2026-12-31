package com.jeiel85.daddycarbook.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jeiel85.daddycarbook.domain.CarBook
import com.jeiel85.daddycarbook.ui.components.Card
import com.jeiel85.daddycarbook.ui.components.Centered
import com.jeiel85.daddycarbook.ui.components.PrimaryButton
import com.jeiel85.daddycarbook.ui.components.SecondaryButton
import com.jeiel85.daddycarbook.ui.components.SectionTitle
import com.jeiel85.daddycarbook.ui.components.TopBar
import com.jeiel85.daddycarbook.ui.theme.LocalInk
import com.jeiel85.daddycarbook.viewmodel.ImportState
import com.jeiel85.daddycarbook.viewmodel.LedgerActions

@Composable
fun ImportScreen(state: ImportState?, car: CarBook?, actions: LedgerActions, go: Navigator, pick: () -> Unit) {
    if (car == null) return NoCar(go)
    val soft = LocalInk.current.soft
    var saving by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        TopBar("엑셀·CSV 가져오기", { actions.closeImport(); go.back() }, close = true)
        Centered(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize()) {
                val preview = state?.preview
                if (preview == null) item {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (state != null) {
                            Text(state.fileName, style = MaterialTheme.typography.titleMedium)
                            Text(state.error, style = MaterialTheme.typography.bodyMedium, color = LocalInk.current.over)
                        }
                        Text("제목 줄에 '날짜'와 '금액'이나 '주행거리'가 있으면 읽을 수 있어요. 열 순서는 상관없어요.", style = MaterialTheme.typography.bodyLarge)
                        Card {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("함께 읽는 칸", style = MaterialTheme.typography.titleSmall)
                                Text("주유량, 단가, 구분(주유·정비·지출), 항목, 가득, 장소, 메모, 차량명", style = MaterialTheme.typography.bodyMedium)
                                Text("이 앱의 예전 버전에서 내보낸 CSV와 영어 제목(date, odometer, cost, liters)도 읽어요.", style = MaterialTheme.typography.bodySmall, color = soft)
                            }
                        }
                        PrimaryButton("파일 고르기", pick, Modifier.fillMaxWidth())
                    }
                } else {
                    item {
                        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(state.fileName, style = MaterialTheme.typography.bodyMedium, color = soft)
                            Text("${preview.rows.size}건을 읽었어요", style = MaterialTheme.typography.headlineSmall)
                            val nameless = preview.rows.count { it.car.isBlank() }
                            if (nameless > 0) Text("차 이름이 없는 ${nameless}건은 '${car.car.name}'에 넣어요", style = MaterialTheme.typography.bodyMedium)
                            val names = preview.rows.map { it.car }.filter { it.isNotBlank() }.distinct()
                            if (names.isNotEmpty()) Text("차: ${names.joinToString(", ")}. 없는 차는 새로 만들어요", style = MaterialTheme.typography.bodyMedium)
                            SecondaryButton("다른 파일 고르기", pick)
                        }
                    }
                    if (preview.skipped.isNotEmpty()) {
                        item { SectionTitle("건너뛸 줄", trailing = "${preview.skipped.size}줄") }
                        items(preview.skipped.take(20)) {
                            Text("${it.line}번째 줄: ${it.reason}", Modifier.padding(horizontal = 20.dp, vertical = 3.dp), style = MaterialTheme.typography.bodySmall, color = soft)
                        }
                        if (preview.skipped.size > 20) item { Text("그 밖에 ${preview.skipped.size - 20}줄", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall, color = soft) }
                    }
                    item { SectionTitle("미리 보기", trailing = if (preview.rows.size > 50) "앞의 50건" else "") }
                    items(preview.rows.take(50)) { row ->
                        EntryRow(row.entry, car, withYear = true) {}
                    }
                }
            }
        }
        val count = state?.preview?.rows?.size ?: 0
        if (count > 0) Centered {
            PrimaryButton("${count}건 가져오기", { saving = true; actions.confirmImport(car.car.id, go::back) { saving = false } }, Modifier.fillMaxWidth().padding(16.dp), enabled = !saving)
        }
    }
}
