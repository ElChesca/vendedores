package com.baboons.vendedorescalle

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SemanaProyectadoTest {
    private val hoy = LocalDate.of(2026, 12, 2)

    @Test
    fun laSemanaArrancaElLunesYLasFlechasMuevenSieteDias() {
        assertEquals(LocalDate.of(2026, 11, 30), lunesDe(hoy))
        assertEquals(LocalDate.of(2026, 12, 7), lunesDe(LocalDate.of(2026, 12, 7)))
        assertEquals(LocalDate.of(2026, 12, 7), lunesDe(LocalDate.of(2026, 12, 13)))

        val dias = diasDeSemana(hoy)
        assertEquals(7, dias.size)
        assertEquals(LocalDate.of(2026, 11, 30), dias.first())
        assertEquals(LocalDate.of(2026, 12, 6), dias.last())
        assertEquals(
            listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"),
            dias.map { etiquetaDiaCorto(it) }
        )
        assertEquals(dias.map { it.plusWeeks(1) }, diasDeSemana(moverSemana(hoy, 1)))
        assertEquals(LocalDate.of(2026, 12, 9), moverSemana(hoy, 1))
        assertEquals(hoy, moverSemana(moverSemana(hoy, 1), -1))
    }

    @Test
    fun elChipMuestraLaFechaYElGlobitoNoSeConfundeConElDia() {
        assertEquals("Mié 02/12", etiquetaChipDia(LocalDate.of(2026, 12, 2)))
        assertEquals("Mié 09/12", etiquetaChipDia(LocalDate.of(2026, 12, 9)))
        assertEquals("Lun 07/12", etiquetaChipDia(LocalDate.of(2026, 12, 7)))
        assertEquals("Dom 06/12", etiquetaChipDia(LocalDate.of(2026, 12, 6)))
        assertFalse(etiquetaChipDia(LocalDate.of(2026, 12, 9)).endsWith(" 5"))
        assertEquals(EstiloBadgeDia.AZUL, estiloBadgeDia(5))
        assertEquals(EstiloBadgeDia.AZUL, estiloBadgeDia(12))
        assertEquals(EstiloBadgeDia.GRIS, estiloBadgeDia(0))
        assertEquals(EstiloBadgeDia.OCULTO, estiloBadgeDia(null))
    }

    @Test
    fun elTituloDiceDelDiaSiEsHoyYLaFechaSiEsOtro() {
        assertEquals("Proyectado del dia", tituloProyectado(hoy, hoy))
        assertEquals("Proyectado del lunes 07/12", tituloProyectado(LocalDate.of(2026, 12, 7), hoy))
        assertEquals("Proyectado del miércoles 02/12", tituloProyectado(hoy, LocalDate.of(2026, 12, 7)))
        assertEquals("Proyectado del domingo 06/12", tituloProyectado(LocalDate.of(2026, 12, 6), hoy))
        assertEquals("Proyectado del sábado 05/12", tituloProyectado(LocalDate.of(2026, 12, 5), hoy))
    }

    @Test
    fun otroDiaNoMuestraJornadaNiObjetivosNiDejaEditar() {
        val deHoy = controlesProyectado(esHoy = true)
        assertTrue(deHoy.muestraArmar)
        assertTrue(deHoy.muestraGuardar)
        assertTrue(deHoy.muestraExcepcion)
        assertTrue(deHoy.permiteRegistrarVisita)

        val otro = controlesProyectado(esHoy = false)
        assertFalse(otro.muestraArmar)
        assertFalse(otro.muestraGuardar)
        assertFalse(otro.muestraExcepcion)
        assertFalse(otro.permiteRegistrarVisita)

        assertEquals(AVISO_PROYECTADO_OTRO_DIA, avisoProyectadoVacio(sinGuardar = true, soloLectura = true))
        assertFalse(avisoProyectadoVacio(sinGuardar = true, soloLectura = true).contains("armar", ignoreCase = true))
        assertFalse(avisoProyectadoVacio(sinGuardar = true, soloLectura = true).contains("jornada", ignoreCase = true))
        assertEquals(AVISO_SIN_PROYECTADO, avisoProyectadoVacio(sinGuardar = true))
    }

    @Test
    fun elFabDePotencialNoTapaGuardarYSigueEnLasOtrasPestanas() {
        assertFalse(muestraFabNuevoPotencial(enProyectado = true))
        assertTrue(muestraFabNuevoPotencial(enProyectado = false))
    }

    @Test
    fun un409SinZonaNoEsErrorYCuentaCero() {
        assertTrue(esRespuestaSinZona(409, "No hay zona asignada para esta fecha"))
        assertTrue(esRespuestaSinZona(409, "No hay zona asignada"))
        assertFalse(esRespuestaSinZona(409, "No hay jornada abierta"))
        assertFalse(esRespuestaSinZona(404, "No hay zona asignada para esta fecha"))
        assertFalse(esRespuestaSinZona(null, "No hay zona asignada"))

        assertEquals(0, conteoChipProyectado(409, "No hay zona asignada para esta fecha", null))
        assertNull(conteoChipProyectado(500, "Error HTTP 500", null))
        assertNull(conteoChipProyectado(409, "No hay jornada abierta", null))
        assertTrue(AVISO_SIN_ZONA_ASIGNADA.contains("zona asignada"))
        assertFalse(AVISO_SIN_ZONA_ASIGNADA.contains("Error"))
    }

    @Test
    fun elChipUsaElTotalDelResumenOLaCantidadDeItems() {
        val conResumen = JSONObject("""{"resumen":{"total":12,"visitados":4,"pendientes":8,"cumplimiento_pct":33.3},"items":[{},{}]}""")
        assertEquals(12, conteoChipProyectado(200, null, conResumen))

        val sinResumen = JSONObject("""{"items":[{"cliente_id":1},{"cliente_id":2},{"cliente_id":3}]}""")
        assertEquals(3, conteoChipProyectado(200, null, sinResumen))

        val vacio = JSONObject("""{"resumen":{"total":0,"visitados":0,"pendientes":0,"cumplimiento_pct":0},"items":[]}""")
        assertEquals(0, conteoChipProyectado(200, null, vacio))
    }

    @Test
    fun laColaDeVisitasSoloSeMezclaEnElDiaReal() {
        val items = listOf(
            PlanEntry(1, 10, 20, 1, 0.0, false, ""),
            PlanEntry(2, 10, 10, 0, 0.0, false, "")
        )
        val cola = listOf(
            VisitaPendiente(
                idempotencyKey = "clave",
                negocioId = 1,
                fecha = "2026-12-02",
                proyectadoId = 10,
                clienteId = 20,
                clienteNombre = "Kiosco",
                resultado = "visitado",
                observaciones = "",
                latitud = null,
                longitud = null,
                precisionM = null,
                visitadoEn = "2026-12-02T10:00:00-03:00",
                syncStatus = VisitaSyncStatus.PENDING,
                errorMsg = null,
                reintentos = 0,
                distanciaM = null,
                enRangoGps = null,
                createdAtMs = 1,
                nextAttemptMs = 0
            )
        )

        val deHoy = itemsProyectadoVisibles(hoy, hoy, items, cola)
        assertEquals(listOf(10L, 20L), deHoy.map { it.customerId })
        assertTrue(deHoy.first { it.customerId == 20L }.visited)
        assertEquals("PENDING", deHoy.first { it.customerId == 20L }.syncStatus)

        val otroDia = itemsProyectadoVisibles(LocalDate.of(2026, 12, 7), hoy, items, cola)
        assertEquals(listOf(10L, 20L), otroDia.map { it.customerId })
        assertFalse(otroDia.any { it.visited })
        assertTrue(otroDia.all { it.syncStatus == null })

        val ayer = itemsProyectadoVisibles(LocalDate.of(2026, 12, 1), hoy, items, cola)
        assertFalse(ayer.any { it.visited })
    }
}
