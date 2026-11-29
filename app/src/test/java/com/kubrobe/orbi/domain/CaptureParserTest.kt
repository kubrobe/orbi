package com.kubrobe.orbi.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptureParserTest {

    // --- Verification codes must always be rejected (formats seen on real phones, codes changed) ---

    @Test fun rejectsHumoPaymentCode() = assertNull(
        CaptureParser.parse("HUMO", "DIQQAT! kodni hech kimga bermang! Uni faqat firibgarlar so'raydi. humo tizimida to'lovni tasdiqlash uchun kod: 111111", "Messages")
    )

    @Test fun rejectsAddCardCode() = assertNull(
        CaptureParser.parse("HUMO", "DIQQAT! kodni hech kimga bermang! Uni faqat firibgarlar so'raydi. ATTO tizimiga 0000 kartani qo'shish uchun kod: 222222", "Messages")
    )

    @Test fun rejectsTransferConfirmationEvenWithAmount() = assertNull(
        CaptureParser.parse("UzumBank", "<#> Uzum bank Confirm the transfer of 45387.00 UZS. Do not share the code with anyone: 33333. ONLY scammers will ask for it. abcDEF", "Messages")
    )

    @Test fun rejectsRussianCode() = assertNull(
        CaptureParser.parse("Bank", "Код подтверждения 4321. Никому не сообщайте.", "Messages")
    )

    // --- Payments ---

    @Test fun readsSignedExpenseWithMerchantTitle() {
        val p = CaptureParser.parse("Aliyev B.", "O'tkazma: -62 682 so'm", "Payme")!!
        assertEquals(62_682L, p.amountMinor)
        assertEquals(CurrencyCode.UZS, p.currency)
        assertEquals(CaptureDirection.EXPENSE, p.direction)
        assertEquals("Aliyev B.", p.merchant)
    }

    @Test fun readsIncomingTransfer() {
        val p = CaptureParser.parse("Payme", "Sizga 55 000 so‘m o‘tkazildi", "Payme")!!
        assertEquals(55_000L, p.amountMinor)
        assertEquals(CaptureDirection.INCOME, p.direction)
        assertNull(p.merchant)
    }

    @Test fun skipsBalanceAndTakesThePayment() {
        val p = CaptureParser.parse("Karta *1234", "Покупка 25 000,00 сум. Баланс: 1 200 000 сум", "Bank")!!
        assertEquals(25_000L, p.amountMinor)
        assertEquals(CaptureDirection.EXPENSE, p.direction)
    }

    @Test fun readsRussianTopUp() {
        val p = CaptureParser.parse(null, "Пополнение карты на 100 000,00 сум", "Bank")!!
        assertEquals(100_000L, p.amountMinor)
        assertEquals(CaptureDirection.INCOME, p.direction)
    }

    @Test fun readsDollarsBeforeNumber() {
        val p = CaptureParser.parse("Netflix", "Payment of $12.50 completed", "Bank")!!
        assertEquals(1_250L, p.amountMinor)
        assertEquals(CurrencyCode.USD, p.currency)
        assertEquals(CaptureDirection.EXPENSE, p.direction)
    }

    @Test fun readsKoreanWon() {
        val p = CaptureParser.parse("GS25", "₩12,000 결제", "Toss")!!
        assertEquals(12_000L, p.amountMinor)
        assertEquals(CurrencyCode.KRW, p.currency)
        assertEquals(CaptureDirection.EXPENSE, p.direction)
    }

    @Test fun attoTopUpCountsAsSpending() {
        val p = CaptureParser.parse("ATTO", "Kartangiz 50 000 so'mga to'ldirildi", "ATTO")!!
        assertEquals(50_000L, p.amountMinor)
        assertEquals(CaptureDirection.EXPENSE, p.direction)
    }

    @Test fun cashbackIsIncome() {
        val p = CaptureParser.parse("payme plus", "Keshbek: 1 500 so'm", "Payme")!!
        assertEquals(CaptureDirection.INCOME, p.direction)
    }

    @Test fun ambiguousTransferIsUnknown() {
        val p = CaptureParser.parse("O'tkazma", "10 110 so'm", "Payme")!!
        assertEquals(CaptureDirection.UNKNOWN, p.direction)
    }

    @Test fun noAmountMeansNoPayment() =
        assertNull(CaptureParser.parse("Payme", "Yangi aksiya! Do'stingizni taklif qiling", "Payme"))

    @Test fun amountTextFormats() {
        assertEquals(45_387L, AmountText.parse("45387.00", CurrencyCode.UZS))
        assertEquals(10_000L, AmountText.parse("10.000", CurrencyCode.UZS))
        assertEquals(1_234_567_89L, AmountText.parse("1,234,567.89", CurrencyCode.USD))
        assertEquals(1_250L, AmountText.parse("12,5", CurrencyCode.USD))
        assertNull(AmountText.parse("abc", CurrencyCode.UZS))
        assertNull(AmountText.parse("0.00", CurrencyCode.UZS))
    }

    @Test fun merchantKeyIsStable() =
        assertEquals("korzinka go yangishahar", CaptureParser.merchantKey("Korzinka - GO  Yangishahar"))
}
