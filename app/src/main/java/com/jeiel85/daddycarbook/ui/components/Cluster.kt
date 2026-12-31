package com.jeiel85.daddycarbook.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.daddycarbook.data.Car
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.data.Fuel
import com.jeiel85.daddycarbook.domain.CareStatus
import com.jeiel85.daddycarbook.domain.Level
import com.jeiel85.daddycarbook.domain.Money
import com.jeiel85.daddycarbook.ui.theme.LocalInk
import com.jeiel85.daddycarbook.ui.theme.Sans

private val PLATE_INK = Color(0xFF14171A)

/** 차 이름을 번호판 모양으로 적는다. 전기차는 실제처럼 하늘색 바탕이다. */
@Composable
fun Plate(car: Car, modifier: Modifier = Modifier, large: Boolean = false) {
    val text = car.plate.ifBlank { car.name }
    val shape = RoundedCornerShape(if (large) 7.dp else 5.dp)
    Row(
        modifier.height(IntrinsicSize.Min).clip(shape).background(if (car.fuel == Fuel.EV) Color(0xFFA9D3EC) else Color(0xFFFCFCFA)).border(if (large) 2.dp else 1.5.dp, PLATE_INK, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (car.plate.isNotBlank()) Box(Modifier.width(if (large) 14.dp else 9.dp).fillMaxHeight().background(Color(0xFF1C4A9C)))
        Text(
            text, Modifier.padding(horizontal = if (large) 14.dp else 9.dp, vertical = if (large) 5.dp else 3.dp), color = PLATE_INK, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = if (large) 24.sp else 16.sp, letterSpacing = if (car.plate.isNotBlank()) 1.sp else 0.sp,
        )
    }
}

/** 주행거리계. 앞의 0은 흐리게 둔다. */
@Composable
fun Drum(km: Int?, modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    val digits = km?.toString().orEmpty().padStart(6, ' ')
    Row(
        modifier.clip(RoundedCornerShape(8.dp)).background(ink.drum).border(1.dp, ink.line, RoundedCornerShape(8.dp)).padding(5.dp)
            .clearAndSetSemantics { contentDescription = if (km == null) "주행거리를 아직 적지 않았어요" else "주행거리 ${Money.grouped(km.toLong())}킬로미터" },
        horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        digits.forEach { d ->
            Box(
                Modifier.clip(RoundedCornerShape(3.dp)).background(Brush.verticalGradient(listOf(Color(0xFF0B0D0F), Color(0xFF343A41), Color(0xFF0B0D0F)))).padding(horizontal = 6.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (d == ' ') "0" else "$d", color = ink.drumInk.copy(alpha = if (d == ' ') 0.28f else 1f), fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 27.sp, style = MaterialTheme.typography.headlineMedium)
            }
        }
        Text("km", Modifier.padding(start = 3.dp, end = 5.dp), color = ink.drumInk.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun CareStatus.color(): Color = LocalInk.current.run { when (level) { Level.OVERDUE -> over; Level.SOON -> soon; Level.OK -> fuel; Level.UNKNOWN -> soft } }

/** 교체 주기를 쓴 만큼 차오르는 막대. */
@Composable
fun UsedBar(status: CareStatus, modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    Box(modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(ink.fill)) {
        if (status.used > 0f) Box(Modifier.fillMaxWidth(status.used).fillMaxHeight().background(status.color()))
    }
}

@Composable
fun KindMark(kind: EntryKind, modifier: Modifier = Modifier) = Box(
    modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(kind.color().copy(alpha = 0.13f)), contentAlignment = Alignment.Center,
) { Icon(kind.icon, null, Modifier.size(22.dp), tint = kind.color()) }

/** 숫자 몇 개를 나란히. 글자가 커서 한 줄에 안 들어가면 자르지 않고 다음 줄로 넘긴다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Figures(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    FlowRow(modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }

/** 이름표 아래 큰 숫자. */
@Composable
fun Figure(label: String, value: String, detail: String = "") = Column(Modifier.padding(end = 8.dp)) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
    Text(value, style = MaterialTheme.typography.titleLarge)
    if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
}
