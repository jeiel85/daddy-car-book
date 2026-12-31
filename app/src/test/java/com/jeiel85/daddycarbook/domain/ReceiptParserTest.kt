package com.jeiel85.daddycarbook.domain

import com.jeiel85.daddycarbook.data.EntryKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptParserTest {
    private fun read(text: String, today: String = "2026-12-31") = ReceiptParser.parse(text, today)

    @Test
    fun cardApprovalInOneBlock() {
        val r = read("[Web발신]\n신한카드(1234)승인 홍*동 65,000원(일시불)12/28 18:32 한마음주유소 누적1,234,567원")
        assertEquals(EntryKind.FUEL, r.kind)
        assertEquals(65_000L, r.amount)
        assertEquals("2026-12-28", r.date)
        assertEquals("한마음주유소", r.place)
    }

    @Test
    fun cardApprovalOnSeparateLines() {
        val r = read("[Web발신]\nKB국민카드1234승인\n홍*동님\n50,000원 일시불\n01/02 09:10\n(주)대성에너지GS칼텍스\n누적 320,000원", "2027-01-05")
        assertEquals(50_000L to "2027-01-02", r.amount to r.date)
        assertEquals(EntryKind.FUEL, r.kind)
        assertEquals("주 대성에너지GS칼텍스", r.place)
    }

    @Test
    fun lastYearsMessageReadInJanuary() = assertEquals("2026-12-30", read("승인 10,000원 12/30 10:00 주유소", "2027-01-03").date)

    @Test
    fun stationReceiptWithVolumeAndUnitPrice() {
        val r = read("행복주유소\n2026-12-20 14:20\n휘발유 30.303L\n단가 1,650원\n결제금액 50,000원")
        assertEquals(listOf("30.303", "1650", 50_000L, "2026-12-20"), listOf(r.volume, r.price, r.amount, r.date))
        val slash = read("충전 21.5kWh 347.2 347원/kWh 7,460원")
        assertEquals("21.5" to 7_460L, slash.volume to slash.amount)
    }

    @Test
    fun runningTotalsAndBalancesAreNotTheAmount() = assertEquals(12_000L, read("잔액 900,000원 누적:1,000,000원 승인 12,000원").amount)

    @Test
    fun otherKinds() {
        assertEquals(EntryKind.COST to "주차", read("승인 3,000원 12/01 10:00 시청공영주차장").run { kind to category })
        assertEquals(EntryKind.COST to "통행료", read("승인 4,800원 12/01 10:00 한국도로공사").run { kind to category })
        assertEquals(EntryKind.SERVICE, read("승인 95,000원 12/01 10:00 블루핸즈 강서점").kind)
    }

    @Test
    fun cancelledAndUnrelated() {
        assertTrue(read("신한카드 취소 65,000원 12/28 18:32 한마음주유소").cancelled)
        val nothing = read("내일 저녁 7시에 만나요")
        assertNull(nothing.amount)
        assertNull(nothing.date)
    }
}
