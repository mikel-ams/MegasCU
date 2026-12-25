package com.ams.megascu

import com.ams.megascu.data.ussd.EtecsaUssdParser
import com.ams.megascu.data.ussd.UssdStatusResponseValidator
import org.junit.Assert.*
import org.junit.Test

class R26CorporateTest {
    private fun parse(text: String) = UssdStatusResponseValidator.parse(text, "*111#")

    @Test fun unitsAndAvailableAmounts() {
        assertNull(parse("Saldo: 2 GB")!!.balanceCup)
        assertNull(EtecsaUssdParser.parseUssdResponse("Saldo: 2 GB", "*222#").balanceCup)
        assertNull(EtecsaUssdParser.parseUssdResponse("Saldo: 2,5 GB", "*222#").balanceCup)
        assertEquals(150.0, parse("Saldo disponible: 150 CUP")!!.balanceCup!!, 0.0)
        assertEquals(2560L, parse("Datos: 2,5 GB")!!.dataMb)
        assertEquals(2048L, parse("Datos disponibles: 2 GB de 5 GB")!!.dataMb)
        assertEquals(2048L, parse("Cuota total: 5 GB; Consumido: 3 GB; Disponible: 2 GB")!!.dataMb)
        assertEquals(1024L, parse("Datos LTE: 1 GB")!!.dataLteMb)
        assertEquals(500L, parse("500 MB de bono")!!.bonusMb)
    }

    @Test fun resourceLabelsAndPartialResponses() {
        val result = parse("Minutos: 30. SMS: 50; Datos: 2 GB")!!
        assertEquals("30", result.minutesStr)
        assertEquals(50, result.sms)
        assertEquals(2048L, result.dataMb)
        assertNull(result.balanceCup)
        assertEquals("30", parse("30 minutos")!!.minutesStr)
        assertEquals(50, parse("50 SMS")!!.sms)
        assertEquals("0", parse("No dispone de minutos")!!.minutesStr)
    }

    @Test fun ambiguousOrInvalidResponsesDoNotCreateBalances() {
        listOf("", "Servicio no disponible", "Error de conexión", "Cuota total: 5 GB",
            "Consumido: 3 GB", "Seleccione opción: 5 GB", "Datos: 2 GB y 3 GB").forEach {
            assertNull(it, parse(it))
        }
        assertNull(parse("Consumido: 3 GB; Minutos: 20")!!.dataMb)
        assertEquals("20", parse("Consumido: 3 GB; Minutos: 20")!!.minutesStr)
    }
}
