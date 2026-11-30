package com.kubrobe.orbi.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiContextTest {
    @Test fun urlMustBeHttpsWithRealHost() {
        assertEquals("https://orbi-ai.me.workers.dev", AiUrl.normalize("  https://orbi-ai.me.workers.dev/ "))
        assertNull(AiUrl.normalize("http://orbi-ai.me.workers.dev"))
        assertNull(AiUrl.normalize("https://localhost"))
        assertNull(AiUrl.normalize("https://user:pw@orbi-ai.me.workers.dev"))
        assertNull(AiUrl.normalize("https://orbi-ai.me.workers.dev?x=1"))
        assertNull(AiUrl.normalize("ftp://a.b"))
        assertNull(AiUrl.normalize(""))
        assertNull(AiUrl.normalize("not a url"))
    }

    @Test fun totalsOnlyByDefault() {
        val text = AiContext.build("Nov 2026", listOf("Food" to "120 000 so'm"), "1 000 000 so'm", details = null)
        assertTrue(text.contains("- Food: 120 000 so'm"))
        assertTrue(text.contains("Budget: 1 000 000 so'm"))
        assertFalse(text.contains("Recent payments"))
    }

    @Test fun detailsAreAddedOnlyWhenAllowedAndCapped() {
        val many = (1..100).map { "note $it" to "$it so'm" }
        val text = AiContext.build("Nov", emptyList(), null, many)
        assertTrue(text.contains("Recent payments"))
        assertTrue(text.contains("note 40"))
        assertFalse(text.contains("note 41"))
        assertTrue(text.contains("nothing yet"))
    }

    @Test fun notesCannotInjectLines() {
        val text = AiContext.build("Nov", emptyList(), null, listOf("lunch\n- Salary: 9 999 999" to "5 so'm"))
        assertFalse(text.contains("\n- Salary"))
        assertTrue(text.contains("lunch - Salary: 9 999 999"))
    }

    @Test fun neverLongerThanLimit() {
        val text = AiContext.build("Nov", (1..500).map { "Cat$it" to "1" }, null, null)
        assertTrue(text.length <= AiContext.MAX_LENGTH)
    }

    @Test fun balancesAreListedByKindWithTotal() {
        val text = AiContext.build("Nov", emptyList(), null, null, listOf("Cash (UZS)" to "50 000 so'm"), "50 000 so'm")
        assertTrue(text.contains("- Cash (UZS): 50 000 so'm"))
        assertTrue(text.contains("Total balance: 50 000 so'm"))
    }

    @Test fun categoryLimitsAreListedAndCleaned() {
        val text = AiContext.build(
            "Nov", emptyList(), null, null,
            categoryLimits = listOf("Food" to "120 000 of 300 000 so'm (40%)", "Fun\n- Fake: 1" to "5 of 10 (50%)"),
        )
        assertTrue(text.contains("Category budget limits"))
        assertTrue(text.contains("- Food: 120 000 of 300 000 so'm (40%)"))
        assertFalse(text.contains("\n- Fake"))
    }

    @Test fun noLimitsMeansNoLimitSection() {
        assertFalse(AiContext.build("Nov", emptyList(), null, null).contains("Category budget limits"))
    }

    @Test fun goalsAreListedAndCapped() {
        val goals = (1..15).map { "Goal $it: 10 so'm of 100 so'm (10%)" }
        val text = AiContext.build("Nov", emptyList(), null, null, goals = goals)
        assertTrue(text.contains("Savings goals"))
        assertTrue(text.contains("- Goal 10:"))
        assertFalse(text.contains("- Goal 11:"))
    }

    @Test fun noGoalsNoGoalSection() {
        assertFalse(AiContext.build("Nov", emptyList(), null, null).contains("Savings goals"))
    }

    @Test fun goalNamesCannotInjectLines() {
        val text = AiContext.build("Nov", emptyList(), null, null, goals = listOf("Phone\n- Salary: 9 999 999: 1 of 2"))
        assertFalse(text.contains("\n- Salary"))
    }
}
