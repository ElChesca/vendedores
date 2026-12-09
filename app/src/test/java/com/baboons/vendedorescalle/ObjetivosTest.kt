package com.baboons.vendedorescalle

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ObjetivosTest {
    @After
    fun limpiaCache() {
        MisObjetivosCache.clear()
    }

    @Test
    fun listaVaciaNoSeMuestraYNoFalla() {
        val datos = MisObjetivos.fromJson(
            JSONObject(
                """
                {
                  "desde": "2026-12-01",
                  "hasta": "2026-12-31",
                  "hoy": "2026-12-01",
                  "vendedor_id": 7,
                  "vendedor_nombre": "Ana",
                  "cantidad_objetivos": 0,
                  "suma_pesos_pct": 0,
                  "score_global": null,
                  "semaforo_global": null,
                  "objetivos": [],
                  "fuente_default": "odoo",
                  "extra": true
                }
                """.trimIndent()
            )
        )

        assertTrue(datos.objetivos.isEmpty())
        assertFalse(muestraObjetivos(datos))
        assertFalse(muestraObjetivos(null))
        assertNull(datos.scoreGlobal)
        assertNull(datos.semaforoGlobal)
        assertNull(datos.clientesNuevos)
        assertNull(datos.ultimaActualizacion)
        assertTrue(lineasNovedadSync(datos.clientesNuevos, datos.ultimaActualizacion).isEmpty())
        assertEquals(TarjetaObjetivos.OCULTA, tarjetaObjetivos(datos, avisoError = false))
        assertFalse(muestraTarjetaObjetivos(datos, avisoError = false))
        assertEquals(0, datos.cantidadObjetivos)
        assertEquals("Ana", datos.vendedorNombre)

        val sinClave = MisObjetivos.fromJson(JSONObject())
        assertTrue(sinClave.objetivos.isEmpty())
        assertFalse(muestraObjetivos(sinClave))
        assertNull(sinClave.scoreGlobal)
    }

    @Test
    fun pesoCeroSeOcultaYElRestoSeMuestra() {
        val datos = MisObjetivos.fromJson(envoltorio(
            """
            {
              "id": 3,
              "titulo": "Producto foco",
              "tipo_objetivo": "CANTIDAD_PRODUCTO",
              "unidad_medida": "unidades",
              "peso_pct": 0,
              "meta_valor": 40,
              "valor_actual": 10,
              "cumplimiento_pct": 25,
              "faltante": 30,
              "dias_habiles_restantes": 4,
              "meta_diaria_restante": 7.5,
              "semaforo": "rojo"
            }
            """,
            hoy = "2026-12-10",
            hasta = "2026-12-31"
        ))
        val objetivo = datos.objetivos.single()

        assertEquals(0.0, objetivo.pesoPct, 0.001)
        assertFalse(objetivoMuestraPeso(objetivo.pesoPct))
        assertFalse(objetivoMuestraPeso(0.0))
        assertFalse(objetivoMuestraPeso(-5.0))
        assertTrue(objetivoMuestraPeso(15.0))
        assertEquals("10 unidades / 40 unidades", objetivoValoresTexto(objetivo.valorActual, objetivo.metaValor, objetivo.unidadMedida))
        assertEquals(
            "Falta 30 unidades · 7,5 unidades/día en 4 días hábiles",
            datos.textoDe(objetivo)
        )
    }

    @Test
    fun sobrecumplimientoMuestraElPorcentajeRealYLaBarraEnCien() {
        val datos = MisObjetivos.fromJson(envoltorio(
            """
            {
              "id": 9,
              "titulo": "Facturación",
              "tipo_objetivo": "IMPORTE_TOTAL",
              "unidad_medida": "ARS",
              "peso_pct": 50,
              "meta_valor": 10000000,
              "valor_actual": 13540000,
              "cumplimiento_pct": "135.4",
              "faltante": 0,
              "dias_habiles_restantes": 6,
              "meta_diaria_restante": 0,
              "semaforo": "VERDE",
              "campo_extra": {"no": "usar"}
            }
            """,
            score = "135.4",
            semaforo = "verde"
        ))
        val objetivo = datos.objetivos.single()

        assertEquals(135.4, objetivo.cumplimientoPct, 0.001)
        assertEquals(135.4, datos.scoreGlobal!!, 0.001)
        assertEquals("verde", objetivo.semaforo)
        assertEquals("135,4%", objetivo.cumplimientoPct.percentLabel())
        assertEquals(1f, objetivoProgreso(objetivo.cumplimientoPct))
        assertEquals(0.4f, objetivoProgreso(40.0))
        assertTrue(objetivoMuestraPeso(objetivo.pesoPct))
        assertEquals("Meta cumplida", datos.textoDe(objetivo))
        assertEquals("$ 13.540.000 / $ 10.000.000", objetivoValoresTexto(objetivo.valorActual, objetivo.metaValor, objetivo.unidadMedida))
    }

    @Test
    fun mesCerradoNoArmaLaMetaDiaria() {
        val porFecha = MisObjetivos.fromJson(envoltorio(
            """
            {
              "titulo": "Cobertura",
              "unidad_medida": "clientes",
              "cumplimiento_pct": 40,
              "faltante": 12,
              "dias_habiles_restantes": 5,
              "meta_diaria_restante": 0,
              "semaforo": "rojo"
            }
            """,
            hoy = "2026-12-31",
            hasta = "2026-11-30"
        ))
        assertEquals("Faltó 12 clientes", porFecha.textoDe(porFecha.objetivos.single()))
        assertFalse(porFecha.textoDe(porFecha.objetivos.single()).contains("/día"))

        val sinDias = MisObjetivos.fromJson(envoltorio(
            """
            {
              "titulo": "Bultos",
              "unidad_medida": "bultos",
              "cumplimiento_pct": 80,
              "faltante": 4,
              "dias_habiles_restantes": 0,
              "meta_diaria_restante": 999,
              "semaforo": "amarillo"
            }
            """,
            hoy = "2026-12-10",
            hasta = "2026-12-31"
        ))
        assertTrue(mesCerrado("2026-12-10", "2026-12-31", 0))
        assertEquals("Faltó 4 bultos", sinDias.textoDe(sinDias.objetivos.single()))
        assertFalse(sinDias.textoDe(sinDias.objetivos.single()).contains("999"))
        assertFalse(sinDias.textoDe(sinDias.objetivos.single()).contains("/día"))

        val cubierto = MisObjetivos.fromJson(envoltorio(
            """
            {"cumplimiento_pct": 100, "faltante": 0, "dias_habiles_restantes": 0, "unidad_medida": "ARS"}
            """,
            hoy = "2027-01-02",
            hasta = "2026-12-31"
        ))
        assertEquals("Meta cumplida", cubierto.textoDe(cubierto.objetivos.single()))
    }

    @Test
    fun legacyYTextoAbiertoUsanLosNumerosDelErp() {
        val datos = MisObjetivos.fromJson(envoltorio(
            """
            {
              "id": 15,
              "es_legacy": true,
              "titulo": "Objetivo de Venta Mensual",
              "tipo_objetivo": "IMPORTE_TOTAL",
              "tipo_nombre": "Importe total",
              "unidad_medida": "ARS",
              "peso_pct": 100,
              "meta_valor": 12450000,
              "valor_actual": 1000000,
              "cumplimiento_pct": 8,
              "faltante": 999,
              "dias_habiles_restantes": 10,
              "meta_diaria_restante": 50,
              "semaforo": "rojo",
              "aviso": null,
              "config_json": {"ignorado": true},
              "fuente_datos": "auto",
              "fuente_efectiva": "odoo"
            }
            """,
            hoy = "2026-12-01",
            hasta = "2026-12-31",
            score = "8",
            semaforo = "rojo"
        ))
        val objetivo = datos.objetivos.single()

        assertTrue(objetivo.esLegacy)
        assertEquals(15L, objetivo.id)
        assertEquals("Objetivo de Venta Mensual", objetivo.tituloVisible())
        assertEquals("odoo", objetivo.fuenteEfectiva)
        assertNull(objetivo.aviso)
        assertEquals("$ 12.450.000", formatPesosAr(12_450_000.0))
        assertEquals("$ 1.000.000 / $ 12.450.000", objetivoValoresTexto(objetivo.valorActual, objetivo.metaValor, objetivo.unidadMedida))
        assertEquals("Falta $ 999 · $ 50/día en 10 días hábiles", datos.textoDe(objetivo))
        assertFalse(datos.textoDe(objetivo).contains("11.450.000"))
    }

    @Test
    fun nullsYCamposExtraNoRompenElParseo() {
        val datos = MisObjetivos.fromJson(
            JSONObject(
                """
                {
                  "desde": null,
                  "hasta": null,
                  "hoy": null,
                  "vendedor_id": null,
                  "vendedor_nombre": null,
                  "cantidad_objetivos": null,
                  "suma_pesos_pct": null,
                  "score_global": null,
                  "semaforo_global": "azul",
                  "objetivos": [
                    {
                      "id": null,
                      "es_legacy": null,
                      "titulo": null,
                      "tipo_objetivo": null,
                      "tipo_nombre": "  ",
                      "fecha_desde": null,
                      "fecha_hasta": null,
                      "meta_valor": null,
                      "valor_actual": null,
                      "unidad_medida": null,
                      "peso_pct": null,
                      "fuente_efectiva": null,
                      "cumplimiento_pct": null,
                      "ritmo_esperado_pct": null,
                      "desvio_ritmo_pct": null,
                      "faltante": null,
                      "dias_habiles_restantes": null,
                      "meta_diaria_restante": null,
                      "semaforo": null,
                      "aviso": null,
                      "sorpresa": "hola"
                    },
                    "no-es-objeto",
                    null
                  ],
                  "umbrales": {"verde": 90}
                }
                """.trimIndent()
            )
        )
        val objetivo = datos.objetivos.single()

        assertEquals(1, datos.cantidadObjetivos)
        assertEquals(0L, datos.vendedorId)
        assertEquals("", datos.vendedorNombre)
        assertNull(datos.scoreGlobal)
        assertNull(datos.semaforoGlobal)
        assertEquals(0.0, datos.sumaPesosPct, 0.001)
        assertFalse(objetivo.esLegacy)
        assertEquals(0L, objetivo.id)
        assertEquals("Objetivo", objetivo.tituloVisible())
        assertEquals(0.0, objetivo.metaValor, 0.001)
        assertEquals(0.0, objetivo.valorActual, 0.001)
        assertEquals(0.0, objetivo.pesoPct, 0.001)
        assertFalse(objetivoMuestraPeso(objetivo.pesoPct))
        assertNull(objetivo.semaforo)
        assertNull(objetivo.aviso)
        assertEquals(0, objetivo.diasHabilesRestantes)
        assertEquals("Faltó 0", datos.textoDe(objetivo))
        assertEquals("1 día hábil", diaHabilTexto(1))
    }

    @Test
    fun rangoDelMesYCachePorNegocio() {
        assertEquals("America/Argentina/Buenos_Aires", ZONA_ARGENTINA.id)
        assertEquals("America/Argentina/San_Luis", ZONA_SAN_LUIS.id)
        assertEquals("2026-12-09", fechaHoyArgentina(LocalDate.of(2026, 12, 9)))
        assertTrue(diaDeNegocioDesactualizado("2026-12-07", "2026-12-09"))
        assertFalse(diaDeNegocioDesactualizado("2026-12-09", "2026-12-09"))
        assertEquals("2026-12-01" to "2026-12-31", rangoMesCalendarioArgentina(LocalDate.of(2026, 12, 1)))
        assertEquals("2026-02-01" to "2026-02-28", rangoMesCalendarioArgentina(LocalDate.of(2026, 2, 15)))
        assertEquals("2028-02-01" to "2028-02-29", rangoMesCalendarioArgentina(LocalDate.of(2028, 2, 10)))
        assertEquals(
            "negocios/4/vendedores-calle/mis-objetivos?desde=2026-12-01&hasta=2026-12-31&vendedor_id=142",
            rutaMisObjetivos(4, "2026-12-01", "2026-12-31", 142)
        )

        val uno = MisObjetivos.fromJson(JSONObject("""{"vendedor_id":1,"objetivos":[]}"""))
        val dos = uno.copy(vendedorId = 2)
        MisObjetivosCache.put(10, uno)
        MisObjetivosCache.put(20, dos)
        assertEquals(2L, MisObjetivosCache.get(20)!!.vendedorId)
        MisObjetivosCache.onSession(10)
        assertEquals(1L, MisObjetivosCache.get(10)!!.vendedorId)
        assertNull(MisObjetivosCache.get(20))
        MisObjetivosCache.clear()
        assertNull(MisObjetivosCache.get(10))
        MisObjetivosCache.onSession(null)
        MisObjetivosCache.put(10, uno)
        MisObjetivosCache.onSession(null)
        assertNull(MisObjetivosCache.get(10))
    }

    @Test
    fun errorDeCargaMuestraAvisoYEl200VacioNo() {
        val token = "eyJhbGciOiJIUzI1NiJ9.secreto.vendedor"
        val url = urlMisObjetivosSinToken(
            "https://distri.baboons.com.ar/api/",
            negocioId = 24,
            desde = "2026-12-01",
            hasta = "2026-12-31",
            vendedorId = 142,
            token = token
        )
        assertEquals(
            "https://distri.baboons.com.ar/api/negocios/24/vendedores-calle/mis-objetivos?desde=2026-12-01&hasta=2026-12-31&vendedor_id=142",
            url
        )
        assertFalse(url.contains(token))

        val vacio = interpretarRespuestaObjetivos(200, null, JSONObject("""{"objetivos":[]}"""))
        assertFalse(vacio.avisoError)
        assertEquals(0, vacio.recibidos)
        assertEquals(0, vacio.parseados)
        assertEquals(TarjetaObjetivos.OCULTA, tarjetaObjetivos(vacio.datos, vacio.avisoError))
        assertEquals(MENSAJE_ERROR_OBJETIVOS, "No se pudieron cargar los objetivos")

        val http = interpretarRespuestaObjetivos(500, "Error HTTP 500", null)
        assertTrue(http.avisoError)
        assertNull(http.datos)
        assertEquals(0, http.parseados)
        assertEquals(TarjetaObjetivos.AVISO, tarjetaObjetivos(http.datos, http.avisoError))
        val lineaHttp = sinToken(
            lineaLogMisObjetivos(url, 500, "Error HTTP 500 token=$token", http.recibidos, http.parseados),
            token
        )
        assertTrue(lineaHttp.contains("status=500"))
        assertTrue(lineaHttp.contains("error=Error HTTP 500 token="))
        assertTrue(lineaHttp.contains("recibidos=0"))
        assertTrue(lineaHttp.contains("parseados=0"))
        assertTrue(lineaHttp.contains("vendedor_id=142"))
        assertFalse(lineaHttp.contains(token))

        val red = interpretarRespuestaObjetivos(null, "No se pudo conectar con Baboons", null)
        assertTrue(red.avisoError)
        assertEquals("No se pudo conectar con Baboons", red.error)
        assertEquals(TarjetaObjetivos.AVISO, tarjetaObjetivos(red.datos, red.avisoError))

        val cuerpoVacio = interpretarRespuestaObjetivos(200, null, null)
        assertTrue(cuerpoVacio.avisoError)
        assertEquals("Respuesta vacía", cuerpoVacio.error)

        val ok = interpretarRespuestaObjetivos(
            200,
            null,
            JSONObject("""{"objetivos":[{"id":1,"titulo":"A"},{"id":2,"titulo":"B"},{"id":3,"titulo":"C"}]}""")
        )
        assertFalse(ok.avisoError)
        assertEquals(3, ok.recibidos)
        assertEquals(3, ok.parseados)
        assertEquals(TarjetaObjetivos.DATOS, tarjetaObjetivos(ok.datos, avisoError = true))

        val parseo = interpretarRespuestaObjetivos(
            200,
            null,
            JSONObject("""{"objetivos":[{"id":1},{"id":2},{"id":3}]}""")
        ) { throw IllegalStateException("json roto") }
        assertTrue(parseo.avisoError)
        assertNull(parseo.datos)
        assertEquals(3, parseo.recibidos)
        assertEquals(0, parseo.parseados)
        assertEquals("json roto", parseo.error)
        assertEquals(TarjetaObjetivos.AVISO, tarjetaObjetivos(parseo.datos, parseo.avisoError))
    }

    @Test
    fun clientesNuevosYUltimaSyncSeMuestranSoloSiElErpLosManda() {
        val sinCampos = MisObjetivos.fromJson(JSONObject("""{"objetivos":[{"id":1,"titulo":"A"}]}"""))
        assertNull(sinCampos.clientesNuevos)
        assertNull(sinCampos.ultimaActualizacion)
        assertTrue(lineasNovedadSync(sinCampos.clientesNuevos, sinCampos.ultimaActualizacion).isEmpty())
        assertTrue(muestraTarjetaObjetivos(sinCampos, avisoError = false))

        val datos = MisObjetivos.fromJson(
            JSONObject(
                """
                {
                  "objetivos": [],
                  "clientes_nuevos": {
                    "periodo": "2026-12",
                    "desde": "2026-12-01",
                    "hasta": "2026-12-31",
                    "cantidad": 3,
                    "en_ultima_sync": 1,
                    "definicion": "created_at_mes"
                  },
                  "ultima_actualizacion": {
                    "pedidos": "2026-12-05T15:12:53Z",
                    "clientes": "2026-12-05T15:33:00.882Z",
                    "fuente_pedidos": "odoo_ventas_sync",
                    "fuente_clientes": "odoo_clientes_sync"
                  }
                }
                """.trimIndent()
            )
        )
        assertEquals("2026-12", datos.clientesNuevos!!.periodo)
        assertEquals(3, datos.clientesNuevos!!.cantidad)
        assertEquals(1, datos.clientesNuevos!!.enUltimaSync)
        assertEquals(
            listOf(
                "Clientes nuevos este mes: 3",
                "1 entró en la última actualización",
                "Última actualización pedidos: 05/12 12:12",
                "Última actualización clientes: 05/12 12:33"
            ),
            lineasNovedadSync(datos.clientesNuevos, datos.ultimaActualizacion)
        )
        assertEquals(TarjetaObjetivos.OCULTA, tarjetaObjetivos(datos, avisoError = false))
        assertTrue(muestraTarjetaObjetivos(datos, avisoError = false))
        assertEquals("05/12 15:12", formatSyncArgentina("2026-12-05T15:12:53-03:00"))
        assertEquals("05/12 23:30", formatSyncArgentina("2026-12-06T02:30:00Z"))
        assertNull(formatSyncArgentina("sin-fecha"))
        assertNull(formatSyncArgentina(null))

        val soloClientes = MisObjetivos.fromJson(
            JSONObject(
                """
                {
                  "objetivos": [],
                  "clientes_nuevos": {"cantidad": 0, "en_ultima_sync": null},
                  "ultima_actualizacion": {"pedidos": null, "clientes": "2026-12-05T12:33:00-03:00"}
                }
                """.trimIndent()
            )
        )
        assertEquals(0, soloClientes.clientesNuevos!!.cantidad)
        assertNull(soloClientes.clientesNuevos!!.enUltimaSync)
        assertEquals(
            listOf(
                "Clientes nuevos este mes: 0",
                "Última actualización clientes: 05/12 12:33"
            ),
            lineasNovedadSync(soloClientes.clientesNuevos, soloClientes.ultimaActualizacion)
        )
        assertEquals("2 entraron en la última actualización", textoEntraronUltimaSync(2))

        val basura = MisObjetivos.fromJson(JSONObject("""{"clientes_nuevos":"no","ultima_actualizacion":{"pedidos":"","clientes":null},"objetivos":[]}"""))
        assertNull(basura.clientesNuevos)
        assertNull(basura.ultimaActualizacion)
        assertTrue(lineasNovedadSync(basura.clientesNuevos, basura.ultimaActualizacion).isEmpty())
        assertFalse(muestraTarjetaObjetivos(basura, avisoError = false))
    }

    @Test
    fun sinEmpresaOUnaSolaSeVeComoHoyYDosEmpresasSeDesglosan() {
        val sinCampo = MisObjetivos.fromJson(envoltorio("""{"id":1,"titulo":"A","valor_actual":10,"meta_valor":20}"""))
        assertTrue(sinCampo.ventasPorEmpresa.isEmpty())
        assertTrue(sinCampo.objetivos.single().porEmpresa.isEmpty())
        assertFalse(muestraDesgloseEmpresas(sinCampo.ventasPorEmpresa))

        val una = parseVentasPorEmpresa(
            JSONObject(
                """{"ventas_por_empresa":[{"company_id":1,"company_nombre":"NEUMAR SRL","pedidos":10,"importe":100,"neto":80}]}"""
            )
        )
        assertFalse(muestraDesgloseEmpresas(una))
        val sinNombre = parseVentasPorEmpresa(
            JSONObject(
                """{"ventas_por_empresa":[{"company_nombre":"Sin empresa","pedidos":4,"importe":50,"neto":40},{"company_nombre":"NEUMAR SRL","pedidos":2,"importe":20,"neto":15}]}"""
            )
        )
        assertFalse(muestraDesgloseEmpresas(sinNombre))

        val datos = MisObjetivos.fromJson(
            JSONObject(
                """
                {
                  "desde": "2026-12-01",
                  "hasta": "2026-12-31",
                  "hoy": "2026-12-10",
                  "vendedor_id": 7,
                  "ventas_por_empresa": [
                    {"company_id": 1, "company_nombre": "NEUMAR SRL", "pedidos": 1252, "importe": 517789173.09, "neto": 400000000},
                    {"company_id": 2, "company_nombre": "FEVE S.R.L.", "pedidos": 154, "importe": 110469832.75, "neto": 90000000}
                  ],
                  "objetivos": [{
                    "id": 9,
                    "titulo": "Facturacion",
                    "tipo_objetivo": "IMPORTE_TOTAL",
                    "valor_actual": 628259005.84,
                    "meta_valor": 1000000000,
                    "unidad_medida": "ARS",
                    "cumplimiento_pct": 62.8,
                    "por_empresa": [
                      {"company_id": 1, "company_nombre": "NEUMAR SRL", "pedidos": 1252, "importe": 517789173.09, "neto": 400000000},
                      {"company_id": 2, "company_nombre": "FEVE S.R.L.", "pedidos": 154, "importe": 110469832.75, "neto": 90000000}
                    ]
                  }]
                }
                """.trimIndent()
            )
        )
        assertTrue(muestraDesgloseEmpresas(datos.ventasPorEmpresa))
        assertEquals(2, datos.ventasPorEmpresa.size)
        assertEquals("NEUMAR SRL", datos.ventasPorEmpresa[0].nombre)
        assertEquals(1252, datos.ventasPorEmpresa[0].pedidos)
        assertEquals(517789173.09, datos.ventasPorEmpresa[0].importe, 0.001)
        assertEquals(628259005.84, datos.ventasPorEmpresa.sumOf { it.importe }, 0.02)
        assertTrue(mismoDesgloseEmpresas(datos.ventasPorEmpresa, datos.objetivos.single().porEmpresa))
        assertEquals(62.8, datos.objetivos.single().cumplimientoPct, 0.001)

        val otroPeriodo = parseVentasPorEmpresa(
            JSONObject(
                """{"por_empresa":[{"company_nombre":"NEUMAR SRL","pedidos":1,"importe":10,"neto":8},{"company_nombre":"FEVE S.R.L.","pedidos":1,"importe":5,"neto":4}]}"""
            ),
            "por_empresa"
        )
        assertTrue(muestraDesgloseEmpresas(otroPeriodo))
        assertFalse(mismoDesgloseEmpresas(datos.ventasPorEmpresa, otroPeriodo))
    }

    private fun diaHabilTexto(dias: Int): String =
        objetivoAvanceTexto(10.0, 1.0, 1.0, dias, "unidades", "2026-12-01", "2026-12-31")
            .substringAfter("en ")

    private fun envoltorio(
        objetivo: String,
        hoy: String = "2026-12-10",
        hasta: String = "2026-12-31",
        score: String? = null,
        semaforo: String? = null
    ): JSONObject {
        val scoreJson = score?.let { """"$it"""" } ?: "null"
        val semaforoJson = semaforo?.let { """"$it"""" } ?: "null"
        return JSONObject(
            """
            {
              "desde": "2026-12-01",
              "hasta": "$hasta",
              "hoy": "$hoy",
              "vendedor_id": 7,
              "vendedor_nombre": "Ana",
              "cantidad_objetivos": 1,
              "suma_pesos_pct": 100,
              "score_global": $scoreJson,
              "semaforo_global": $semaforoJson,
              "objetivos": [$objetivo]
            }
            """.trimIndent()
        )
    }
}
