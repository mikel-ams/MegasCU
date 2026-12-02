package com.ams.megascu.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class R15RefinementTest {
    @Test fun newestQueryMovesToFrontAndDeduplicates() {
        assertEquals(listOf("modo oscuro", "Bento"), r15RecentQueries(listOf("Bento", "Modo oscuro"), " modo  oscuro "))
    }

    @Test fun accentAndCaseAreIgnoredForHistoryDeduplication() {
        assertEquals(listOf("SIM", "Configuración"), r15RecentQueries(listOf("sim", "Configuración"), "SIM"))
        assertEquals(listOf("configuracion"), r15RecentQueries(listOf("Configuración"), "configuracion"))
    }

    @Test fun blankQueriesAreNotStored() {
        assertEquals(listOf("Bento"), r15RecentQueries(listOf("Bento", ""), "   "))
    }

    @Test fun historyIsLimitedAndSanitized() {
        assertEquals(8, r15RecentQueries((1..20).map(Int::toString), "actual").size)
        assertEquals(80, r15RecentQueries(emptyList(), "a".repeat(100)).single().length)
    }

    @Test fun alphaClampsAndRejectsInvalidValues() {
        assertEquals(0f, r15UnitAlpha(Float.NaN), 0f)
        assertEquals(0f, r15UnitAlpha(-0.5f), 0f)
        assertEquals(0.5f, r15UnitAlpha(0.5f), 0f)
        assertEquals(1f, r15UnitAlpha(1.5f), 0f)
    }
}
