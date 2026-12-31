package com.jeiel85.daddycarbook.domain

import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.util.InputParsing

data class Receipt(
    val kind: EntryKind, val amount: Long?, val date: String?, val volume: String = "", val price: String = "",
    val place: String = "", val category: String = "", val cancelled: Boolean = false,
)

/** 카드 승인 문자나 주유소 알림에서 금액, 날짜, 가게를 읽는다. 못 읽은 것은 비워 두고 짐작으로 채우지 않는다. */
object ReceiptParser {
    private val WON = Regex("""(?<![\d,])(\d{1,3}(?:,\d{3})+|\d+)\s*원""")
    private val NOT_PAID = Regex("""(누적|잔액|한도|잔여|포인트|적립|할인|단가|리터당)[^\d\n]{0,6}$""")
    private val PER_UNIT = Regex("""^\s*/?\s*(L|ℓ|리터|kWh)""", RegexOption.IGNORE_CASE)
    private val PRICE = Regex("""(?:단가|리터당|kWh당)\s*:?\s*(\d{1,3}(?:,\d{3})+|\d{3,4})|(\d{1,3}(?:,\d{3})+|\d{3,4})\s*원?\s*/\s*(?:L|ℓ|리터|kWh)""", RegexOption.IGNORE_CASE)
    private val VOLUME = Regex("""(?<![\d.,/])(\d{1,3}(?:\.\d{1,3})?)\s*(?:L|ℓ|리터|kWh)(?![a-zA-Z])""", RegexOption.IGNORE_CASE)
    private val FULL_DATE = Regex("""(20\d{2})\s*[.\-/년]\s*(\d{1,2})\s*[.\-/월]\s*(\d{1,2})""")
    private val SHORT_DATE = Regex("""(?<![\d./-])(\d{1,2})\s*[/.\-월]\s*(\d{1,2})일?(?=[\s(]|$)""")
    private val TIME = Regex("""\d{1,2}:\d{2}(?::\d{2})?""")
    private val STATION = listOf("주유소", "충전소", "GS칼텍스", "SK에너지", "S-OIL", "S-Oil", "에쓰오일", "오일뱅크", "알뜰주유", "SK가스", "E1", "이브이", "차지비", "채비", "에버온")
    private val GARAGE = listOf("모터스", "카센타", "카센터", "정비", "블루핸즈", "오토큐", "공임나라", "타이어", "스피드메이트", "오토오아시스", "카포스", "서비스센터")
    private val COSTS = listOf(
        "주차" to listOf("주차", "파킹", "PARKING"), "통행료" to listOf("하이패스", "도로공사", "통행료", "톨게이트"), "세차" to listOf("세차", "워시", "WASH"),
        "보험" to listOf("손해보험", "화재", "해상", "보험"), "과태료" to listOf("과태료", "범칙금"),
    )

    fun parse(text: String, today: String): Receipt {
        val body = text.replace("[Web발신]", "").replace("(광고)", "").trim()
        val amount = WON.findAll(body).firstOrNull { m ->
            !NOT_PAID.containsMatchIn(body.substring(0, m.range.first)) && !PER_UNIT.containsMatchIn(body.substring(m.range.last + 1))
        }?.let { InputParsing.parseAmount(it.groupValues[1]) }
        val price = PRICE.find(body)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.replace(",", "").orEmpty()
        val volume = VOLUME.find(body)?.groupValues?.get(1).orEmpty()
        val place = place(body)
        fun has(words: List<String>) = words.any { body.contains(it, ignoreCase = true) }
        val category = COSTS.firstOrNull { (_, words) -> words.any { place.contains(it, ignoreCase = true) } }?.first.orEmpty()
        val kind = when {
            volume.isNotEmpty() || STATION.any { place.contains(it, ignoreCase = true) } || (place.isEmpty() && has(STATION)) -> EntryKind.FUEL
            category.isNotEmpty() -> EntryKind.COST
            GARAGE.any { place.contains(it, ignoreCase = true) } -> EntryKind.SERVICE
            else -> EntryKind.COST
        }
        return Receipt(kind, amount, date(body, today), volume, price, place, category, cancelled = "취소" in body)
    }

    private fun date(body: String, today: String): String? {
        FULL_DATE.find(body)?.let { m ->
            val (y, mo, d) = m.destructured
            return Days.format(y.toInt(), mo.toInt(), d.toInt()).takeIf(DateInput::isValid)
        }
        return SHORT_DATE.findAll(body).firstNotNullOfOrNull { m ->
            val (mo, d) = m.destructured
            val year = today.take(4).toInt()
            // 연도가 없는 문자는 가장 가까운 지난날로 본다. 1월에 받은 12/30 문자는 작년이다.
            listOf(year, year - 1).map { Days.format(it, mo.toInt(), d.toInt()) }.firstOrNull { DateInput.isValid(it) && it <= today }
        }
    }

    /** 가게 이름은 대개 시각 바로 뒤나 따로 한 줄에 온다. */
    private fun place(body: String): String {
        fun clean(raw: String) = raw.replace(WON, " ").replace(Regex("""(누적|잔액|한도|승인|일시불|체크|사용|결제|취소).*"""), " ").replace(Regex("""[()\[\]:·|]"""), " ").replace(Regex("""\s+"""), " ").trim()
        val known = body.lines().firstOrNull { line -> (STATION + GARAGE).any { line.contains(it, ignoreCase = true) } }
        val afterTime = TIME.findAll(body).lastOrNull()?.let { body.substring(it.range.last + 1).trimStart() }?.lines()?.firstOrNull()?.let(::clean)
        if (!afterTime.isNullOrBlank()) return afterTime.take(40)
        if (known != null) return clean(known.replace(FULL_DATE, " ").replace(SHORT_DATE, " ").replace(TIME, " ")).take(40)
        return ""
    }
}
