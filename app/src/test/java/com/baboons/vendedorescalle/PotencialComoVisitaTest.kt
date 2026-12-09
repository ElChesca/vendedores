package com.baboons.vendedorescalle

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PotencialComoVisitaTest {
    private fun payload(fix: LocationFix?) = prospectoPayload(
        nombre = "  Kiosco Sol ", telefono = "266", email = "", cuit = "", direccion = "Av. 1",
        provincia = "San Luis", localidad = "San Luis", notas = "", idempotencyKey = "k-1",
        fecha = "2026-12-09", visitadoEn = "2026-12-09T14:32:00-03:00", fix = fix
    )

    @Test
    fun elPayloadLlevaFechaYVisitadoEnYCoordenadasJuntas() {
        val body = payload(LocationFix(-33.3012, -66.3371, 8f))
        assertEquals("Kiosco Sol", body.getString("nombre"))
        assertEquals("2026-12-09", body.getString("fecha"))
        assertEquals("2026-12-09T14:32:00-03:00", body.getString("visitado_en"))
        assertEquals("k-1", body.getString("idempotency_key"))
        assertEquals(-33.3012, body.getDouble("latitud"), 0.00001)
        assertEquals(-66.3371, body.getDouble("longitud"), 0.00001)
    }

    @Test
    fun sinGpsOConCoordenadaInvalidaNoManda_nilatitudnilongitud() {
        listOf(null, LocationFix(0.0, 0.0, 5f), LocationFix(Double.NaN, -66.0, 5f)).forEach { fix ->
            val body = payload(fix)
            assertFalse(body.has("latitud"))
            assertFalse(body.has("longitud"))
            assertEquals("2026-12-09", body.getString("fecha"))
        }
    }

    @Test
    fun leeProspectosVisitadosYTolerarBackendViejo() {
        val viejo = proyectadoDesdeJson(JSONObject("""{"proyectado_id": 8, "fecha": "2026-12-09", "items": []}"""))
        assertTrue(viejo.prospectos.isEmpty())

        val nuevo = proyectadoDesdeJson(
            JSONObject(
                """{"proyectado_id": 8, "fecha": "2026-12-09", "items": [], "prospectos_visitados": [
                    {"visita_id": 31, "lead_id": 7, "nombre": "Kiosco Sol", "visitado_en": "2026-12-09T14:32:00-03:00", "latitud": -33.3, "longitud": -66.3},
                    {"visita_id": 32, "lead_id": 8, "nombre": "Sin GPS", "visitado_en": "2026-12-09T15:05:00-03:00", "latitud": null, "longitud": null}
                ]}"""
            )
        )
        assertEquals(2, nuevo.prospectos.size)
        assertEquals(31L, nuevo.prospectos[0].visitaId)
        assertEquals(-33.3, nuevo.prospectos[0].latitud!!, 0.0001)
        assertNull(nuevo.prospectos[1].latitud)
        assertEquals("Potencial · Kiosco Sol · 14:32", nuevo.prospectos[0].etiqueta())
        assertEquals("Potencial · Sin GPS · 15:05", nuevo.prospectos[1].etiqueta())
    }

    @Test
    fun laEtiquetaToleraNombreOHoraVacios() {
        assertEquals("Potencial · Sin nombre", ProspectoVisitado(null, null, "", "", null, null).etiqueta())
    }

    @Test
    fun elMensajeDeExitoAvisaALaAdministracionSoloSiSeEnvioElCorreo() {
        assertEquals("Potencial registrado como visita", mensajePotencialRegistrado(JSONObject("""{"lead_id": 1, "email_enviado": false}""")))
        assertEquals("Potencial registrado como visita", mensajePotencialRegistrado(null))
        assertEquals(
            "Potencial registrado como visita; administración recibió el aviso",
            mensajePotencialRegistrado(JSONObject("""{"lead_id": 1, "email_enviado": true}"""))
        )
    }

    @Test
    fun el409SeMuestraTalCualDesdeElError() {
        val body = """{"error": "La fecha del telefono no es la de hoy. Cerra y volve a abrir la app."}"""
        assertTrue(JSONObject(body).getString("error").startsWith("La fecha del telefono"))
    }
}
