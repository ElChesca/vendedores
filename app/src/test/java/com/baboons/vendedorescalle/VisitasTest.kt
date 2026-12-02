package com.baboons.vendedorescalle

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime

class VisitasTest {
    private val proyectadoJson = JSONObject(
        """
        {
          "proyectado_id": 108,
          "fecha": "2026-12-03",
          "zona_id": 12,
          "zona_nombre": "Zona Centro",
          "modo_proyectado": "semanal",
          "requiere_gps_visita": true,
          "radio_tolerancia_metros": 250,
          "resumen": {
            "total": 12,
            "visitados": 4,
            "pendientes": 8,
            "cumplimiento_pct": 33.3
          },
          "items": [
            {
              "id": 902,
              "cliente_id": 5488,
              "orden": 1,
              "importe_estimado": 0.0,
              "es_excepcion": false,
              "motivo_excepcion": null,
              "cliente_nombre": "ALMACEN SAN JOSE",
              "cliente_direccion": "Rivadavia 890",
              "cliente_telefono": "2664987654",
              "cliente_latitud": -33.3041,
              "cliente_longitud": -66.3352,
              "visitado": false,
              "ultima_visita": null
            },
            {
              "id": 901,
              "cliente_id": 5432,
              "orden": 0,
              "importe_estimado": 150000.0,
              "es_excepcion": false,
              "motivo_excepcion": null,
              "cliente_nombre": "KIOSCO EL SOL",
              "cliente_direccion": "Av. Illia 450",
              "cliente_telefono": "2664123456",
              "cliente_latitud": -33.30172,
              "cliente_longitud": -66.33781,
              "visitado": true,
              "ultima_visita": {
                "id": 771,
                "resultado": "con_venta",
                "observaciones": "Dejo pedido de 10 cajas",
                "latitud": -33.30175,
                "longitud": -66.33779,
                "precision_m": 12.5,
                "distancia_cliente_m": 4,
                "en_rango_gps": true,
                "visitado_en": "2026-12-03T09:14:22-03:00"
              }
            }
          ]
        }
        """.trimIndent()
    )

    @Test
    fun parseaItemsUltimaVisitaYResumenEnOrden() {
        val dia = proyectadoDesdeJson(proyectadoJson)

        assertEquals(108L, dia.proyectadoId)
        assertEquals("2026-12-03", dia.fecha)
        assertEquals("Zona Centro", dia.zonaNombre)
        assertEquals("semanal", dia.modo)
        assertTrue(dia.requiereGps)
        assertEquals(250, dia.radioMetros)
        assertEquals(12, dia.resumen.total)
        assertEquals(4, dia.resumen.visitados)
        assertEquals(8, dia.resumen.pendientes)
        assertEquals(33.3, dia.resumen.cumplimientoPct, 0.001)
        assertEquals(listOf(0, 1), dia.items.map { it.order })

        val primero = dia.items.first()
        assertEquals(5432L, primero.customerId)
        assertEquals("KIOSCO EL SOL", primero.customerName)
        assertEquals("Av. Illia 450", primero.customerAddress)
        assertEquals("2664123456", primero.customerPhone)
        assertEquals(-33.30172, primero.customerLatitude!!, 0.00001)
        assertEquals(-66.33781, primero.customerLongitude!!, 0.00001)
        assertTrue(primero.visited)
        val visita = primero.lastVisit!!
        assertEquals(771L, visita.id)
        assertEquals("con_venta", visita.resultado)
        assertEquals("Dejo pedido de 10 cajas", visita.observaciones)
        assertEquals(-33.30175, visita.latitud!!, 0.00001)
        assertEquals(-66.33779, visita.longitud!!, 0.00001)
        assertEquals(12.5, visita.precisionM!!, 0.001)
        assertEquals(4, visita.distanciaClienteM)
        assertEquals(true, visita.enRangoGps)
        assertEquals("2026-12-03T09:14:22-03:00", visita.visitadoEn)
        assertEquals("09:14", horaVisita(visita.visitadoEn))
        assertEquals("Con venta", etiquetaResultado(visita.resultado))
        assertEquals("En sitio", etiquetaGps(visita.enRangoGps))

        val segundo = dia.items[1]
        assertEquals(5488L, segundo.customerId)
        assertEquals("ALMACEN SAN JOSE", segundo.customerName)
        assertFalse(segundo.visited)
        assertNull(segundo.lastVisit)
        assertEquals("Fuera de rango", etiquetaGps(false))
        assertNull(etiquetaGps(null))
    }

    @Test
    fun sinProyectadoGuardadoAvisaQueSePuedeArmarAcaOEnElErp() {
        val dia = proyectadoDesdeJson(
            JSONObject("""{"proyectado_id": null, "fecha": "2026-12-03", "zona_nombre": null, "items": []}""")
        )
        assertNull(dia.proyectadoId)
        assertTrue(dia.items.isEmpty())
        assertTrue(dia.sinGuardar)
        assertEquals("Sin zona", dia.zonaNombre)
        assertEquals(AVISO_SIN_PROYECTADO, avisoProyectadoVacio(dia.sinGuardar))
        assertTrue(avisoProyectadoVacio(true).contains("acá"))
        assertTrue(avisoProyectadoVacio(true).contains("ERP"))
        assertFalse(avisoProyectadoVacio(true).contains("tablero web"))
    }

    @Test
    fun zonaNullNoMuestraElTextoNull() {
        val jornada = JSONObject("""{"jornada": null, "zona_id": null, "zona_nombre": null, "zona": null}""")
        assertEquals("Sin zona", zonaVisible(jornada))
        assertEquals("Sin zona", etiquetaZona(zonaVisible(jornada)))
        assertEquals("Sin zona", etiquetaZona("null"))
        assertEquals("Sin zona", etiquetaZona(""))

        val conZona = JSONObject("""{"zona": {"id": 12, "nombre": "Zona Centro"}, "zona_nombre": null}""")
        assertEquals("Zona Centro", zonaVisible(conZona))
        assertEquals("Zona Zona Centro", etiquetaZona(zonaVisible(conZona)))
    }

    @Test
    fun elBodyDeLaVisitaLlevaGpsHoraRealOrigenYConVenta() {
        val payload = VisitaPayload(
            fecha = "2026-12-03",
            proyectadoId = 108,
            clienteId = 5488,
            resultado = "con_venta",
            observaciones = "Cliente pide volver el viernes",
            latitud = -33.3041201,
            longitud = -66.3351984,
            precisionM = 14.2,
            visitadoEn = visitadoEnIso(OffsetDateTime.parse("2026-12-03T10:22:15.987-03:00")),
            idempotencyKey = "550e8400-e29b-41d4-a716-446655440000"
        )
        val body = payload.toJson()

        assertEquals("2026-12-03", body.getString("fecha"))
        assertEquals(108L, body.getLong("proyectado_id"))
        assertEquals(5488L, body.getLong("cliente_id"))
        assertEquals("con_venta", body.getString("resultado"))
        assertNotEquals("venta", body.getString("resultado"))
        assertEquals(-33.3041201, body.getDouble("latitud"), 0.0000001)
        assertEquals(-66.3351984, body.getDouble("longitud"), 0.0000001)
        assertEquals(14.2, body.getDouble("precision_m"), 0.001)
        assertEquals("2026-12-03T10:22:15-03:00", body.getString("visitado_en"))
        assertEquals("550e8400-e29b-41d4-a716-446655440000", body.getString("idempotency_key"))
        assertEquals("app_android", body.getString("origen"))
        assertFalse(RESULTADOS_VISITA.any { it.first == "venta" })
        assertTrue(RESULTADOS_VISITA.map { it.first }.containsAll(
            listOf("visitado", "con_venta", "sin_venta", "no_encontrado", "cerrado", "reprogramado")
        ))
    }

    @Test
    fun unResultadoVentaSeTraduceAConVentaYSinGpsNoMandaCoordenadasSueltas() {
        val body = VisitaPayload(
            fecha = "2026-12-03",
            proyectadoId = null,
            clienteId = 1,
            resultado = "venta",
            observaciones = "",
            latitud = -33.3,
            longitud = null,
            precisionM = 8.0,
            visitadoEn = "2026-12-03T10:22:15-03:00",
            idempotencyKey = "clave-fija"
        ).toJson()

        assertEquals("con_venta", body.getString("resultado"))
        assertFalse(body.has("proyectado_id"))
        assertFalse(body.has("latitud"))
        assertFalse(body.has("longitud"))
        assertFalse(body.has("precision_m"))
        assertEquals("app_android", body.getString("origen"))
    }

    @Test
    fun laIdempotencyKeySeReutilizaEnElReintento() {
        val guardada = visitaDePrueba(idempotencyKey = "550e8400-e29b-41d4-a716-446655440000")
        val primerIntento = guardada.toPayload().toJson()
        val reintento = guardada.toPayload().toJson()

        assertEquals(primerIntento.toString(), reintento.toString())
        assertEquals(guardada.idempotencyKey, reintento.getString("idempotency_key"))
        assertEquals(guardada.visitadoEn, reintento.getString("visitado_en"))
        assertEquals("550e8400-e29b-41d4-a716-446655440000", claveVisita(guardada.idempotencyKey) { "otra-clave" })
        assertEquals("nueva", claveVisita(null) { "nueva" })
        assertEquals("nueva", claveVisita("  ") { "nueva" })

        val respuesta = visitaRegistradaDesde(
            JSONObject(
                """
                {"id": 772, "idempotente": true, "idempotency_key": "550e8400-e29b-41d4-a716-446655440000",
                 "distancia_cliente_m": 18, "en_rango_gps": true, "visitado_en": "2026-12-03T10:22:15-03:00"}
                """.trimIndent()
            )
        )
        assertTrue(respuesta.idempotente)
        assertEquals(772L, respuesta.id)
        assertEquals(18, respuesta.distanciaClienteM)
        assertEquals(true, respuesta.enRangoGps)
        assertEquals(VisitaEnvioResultado.SINCRONIZADA, clasificarEnvioVisita(200))
        assertEquals(VisitaEnvioResultado.SINCRONIZADA, clasificarEnvioVisita(201))
        assertEquals(VisitaEnvioResultado.DEFINITIVA, clasificarEnvioVisita(400))
        assertEquals(VisitaEnvioResultado.DEFINITIVA, clasificarEnvioVisita(409))
        assertEquals(VisitaEnvioResultado.REINTENTAR, clasificarEnvioVisita(null))
        assertEquals(VisitaEnvioResultado.REINTENTAR, clasificarEnvioVisita(500))
    }

    @Test
    fun laColaLocalMarcaPendienteYNoPisaUnaVisitaYaConfirmada() {
        val items = listOf(
            PlanEntry(
                id = 1, proyectadoId = 108, customerId = 5488, order = 1,
                estimatedAmount = 0.0, exception = false, exceptionReason = ""
            ),
            PlanEntry(
                id = 2, proyectadoId = 108, customerId = 5432, order = 0,
                estimatedAmount = 10.0, exception = false, exceptionReason = "",
                visited = true,
                lastVisit = UltimaVisita(771, "con_venta", "ok", null, null, null, 4, true, "2026-12-03T09:14:22-03:00")
            )
        )
        val cola = listOf(
            visitaDePrueba(clienteId = 5488, status = VisitaSyncStatus.PENDING),
            visitaDePrueba(clienteId = 5432, status = VisitaSyncStatus.FAILED, error = "No hay jornada abierta", key = "otra")
        )
        val merged = aplicarCola(items, cola)
        assertEquals(listOf(5432L, 5488L), merged.map { it.customerId })

        val pendiente = merged.first { it.customerId == 5488L }
        assertTrue(pendiente.visited)
        assertEquals("PENDING", pendiente.syncStatus)
        assertEquals("con_venta", pendiente.lastVisit?.resultado)
        assertEquals("550e8400-e29b-41d4-a716-446655440000", pendiente.idempotencyKey)

        val fallida = merged.first { it.customerId == 5432L }
        assertTrue(fallida.visited)
        assertEquals("FAILED", fallida.syncStatus)
        assertEquals("No hay jornada abierta", fallida.syncError)
        assertEquals("con_venta", fallida.lastVisit?.resultado)
        assertEquals(4, fallida.lastVisit?.distanciaClienteM)
    }

    @Test
    fun elGpsObligatorioBloqueaConfirmarHastaTenerFixReciente() {
        assertFalse(puedeConfirmarVisita(requiereGps = true, tieneFix = false))
        assertTrue(puedeConfirmarVisita(requiereGps = true, tieneFix = true))
        assertTrue(puedeConfirmarVisita(requiereGps = false, tieneFix = false))
        assertEquals(null, flagGpsExplicito(JSONObject("{}")))
        assertEquals(false, flagGpsExplicito(JSONObject("""{"requiere_gps_visita": false}""")))
        assertEquals(true, flagGpsExplicito(JSONObject("""{"requiere_gps_visita": true}""")))

        val ahora = 1_700_000_000_000L
        assertTrue(ubicacionReciente(ahora - 60_000L, ahora))
        assertTrue(ubicacionReciente(ahora - VISIT_LAST_LOCATION_MAX_AGE_MS, ahora))
        assertFalse(ubicacionReciente(ahora - VISIT_LAST_LOCATION_MAX_AGE_MS - 1, ahora))
        assertFalse(ubicacionReciente(0L, ahora))
        assertEquals("Obteniendo ubicación...", textoGpsVisita(null, buscando = true, permiso = true, requiere = true))
        assertEquals("GPS listo (+/- 12 m)", textoGpsVisita(12.4f, buscando = false, permiso = true, requiere = true))
    }

    @Test
    fun elResumenLocalCuentaLaVisitaOptimista() {
        val server = ProyectadoResumen(2, 0, 2, 0.0)
        val items = listOf(
            PlanEntry(1, 10, 1, 0, 0.0, false, "", visited = true, syncStatus = "PENDING"),
            PlanEntry(2, 10, 2, 1, 0.0, false, "", visited = false)
        )
        val visible = resumenVisible(server, items)
        assertEquals(2, visible.total)
        assertEquals(1, visible.visitados)
        assertEquals(1, visible.pendientes)
        assertEquals(50.0, visible.cumplimientoPct, 0.001)
        assertEquals(server, resumenVisible(server, items.map { it.copy(syncStatus = null, visited = false) }))
        assertEquals(1, avisoVisitasSinEnviar(1).let { assertTrue(it.contains("1 visita")); 1 })
        assertTrue(avisoVisitasSinEnviar(3).contains("3 visitas"))
    }

    private fun visitaDePrueba(
        clienteId: Long = 5488,
        status: VisitaSyncStatus = VisitaSyncStatus.PENDING,
        error: String? = null,
        key: String = "550e8400-e29b-41d4-a716-446655440000",
        idempotencyKey: String = key
    ) = VisitaPendiente(
        idempotencyKey = idempotencyKey,
        negocioId = 38,
        fecha = "2026-12-03",
        proyectadoId = 108,
        clienteId = clienteId,
        clienteNombre = "ALMACEN SAN JOSE",
        resultado = "con_venta",
        observaciones = "Cliente pide volver el viernes",
        latitud = -33.3041201,
        longitud = -66.3351984,
        precisionM = 14.2,
        visitadoEn = "2026-12-03T10:22:15-03:00",
        syncStatus = status,
        errorMsg = error,
        reintentos = 0,
        distanciaM = null,
        enRangoGps = null,
        createdAtMs = 10,
        nextAttemptMs = 0
    )
}
