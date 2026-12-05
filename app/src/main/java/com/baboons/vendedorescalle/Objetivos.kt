package com.baboons.vendedorescalle

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/** Zona del ERP. El mes de los objetivos se calcula acá, no con la zona del teléfono. */
val ZONA_ARGENTINA: ZoneId = ZoneId.of("America/Argentina/Buenos_Aires")

data class ObjetivoMes(
    val id: Long,
    val esLegacy: Boolean,
    val titulo: String,
    val tipoObjetivo: String,
    val tipoNombre: String,
    val fechaDesde: String,
    val fechaHasta: String,
    val metaValor: Double,
    val valorActual: Double,
    val unidadMedida: String,
    val pesoPct: Double,
    val fuenteEfectiva: String,
    val cumplimientoPct: Double,
    val ritmoEsperadoPct: Double,
    val desvioRitmoPct: Double,
    val faltante: Double,
    val diasHabilesRestantes: Int,
    val metaDiariaRestante: Double,
    val semaforo: String?,
    val aviso: String?,
    val porEmpresa: List<VentaEmpresa> = emptyList()
) {
    fun tituloVisible(): String =
        titulo.ifBlank { tipoNombre.ifBlank { tipoObjetivo.ifBlank { "Objetivo" } } }

    companion object {
        fun fromJson(json: JSONObject) = ObjetivoMes(
            id = json.enteroLargo("id") ?: 0L,
            esLegacy = json.flag("es_legacy"),
            titulo = json.texto("titulo"),
            tipoObjetivo = json.texto("tipo_objetivo"),
            tipoNombre = json.texto("tipo_nombre"),
            fechaDesde = json.texto("fecha_desde"),
            fechaHasta = json.texto("fecha_hasta"),
            metaValor = json.numero("meta_valor") ?: 0.0,
            valorActual = json.numero("valor_actual") ?: 0.0,
            unidadMedida = json.texto("unidad_medida"),
            pesoPct = json.numero("peso_pct") ?: 0.0,
            fuenteEfectiva = json.texto("fuente_efectiva"),
            cumplimientoPct = json.numero("cumplimiento_pct") ?: 0.0,
            ritmoEsperadoPct = json.numero("ritmo_esperado_pct") ?: 0.0,
            desvioRitmoPct = json.numero("desvio_ritmo_pct") ?: 0.0,
            faltante = json.numero("faltante") ?: 0.0,
            diasHabilesRestantes = json.entero("dias_habiles_restantes") ?: 0,
            metaDiariaRestante = json.numero("meta_diaria_restante") ?: 0.0,
            semaforo = json.textoONull("semaforo").aSemaforo(),
            aviso = json.textoONull("aviso"),
            porEmpresa = parseVentasPorEmpresa(json, "por_empresa")
        )
    }
}

data class MisObjetivos(
    val desde: String,
    val hasta: String,
    val hoy: String,
    val vendedorId: Long,
    val vendedorNombre: String,
    val cantidadObjetivos: Int,
    val sumaPesosPct: Double,
    val scoreGlobal: Double?,
    val semaforoGlobal: String?,
    val objetivos: List<ObjetivoMes>,
    val ventasPorEmpresa: List<VentaEmpresa> = emptyList()
) {
    fun textoDe(objetivo: ObjetivoMes): String = objetivoAvanceTexto(
        cumplimientoPct = objetivo.cumplimientoPct,
        faltante = objetivo.faltante,
        metaDiariaRestante = objetivo.metaDiariaRestante,
        diasHabilesRestantes = objetivo.diasHabilesRestantes,
        unidadMedida = objetivo.unidadMedida,
        hoy = hoy,
        hasta = hasta
    )

    companion object {
        fun fromJson(json: JSONObject): MisObjetivos {
            val objetivos = json.listaObjetivos()
            val cantidad = when {
                !json.has("cantidad_objetivos") || json.isNull("cantidad_objetivos") -> objetivos.size
                else -> json.entero("cantidad_objetivos") ?: objetivos.size
            }
            return MisObjetivos(
                desde = json.texto("desde"),
                hasta = json.texto("hasta"),
                hoy = json.texto("hoy"),
                vendedorId = json.enteroLargo("vendedor_id") ?: 0L,
                vendedorNombre = json.texto("vendedor_nombre"),
                cantidadObjetivos = cantidad,
                sumaPesosPct = json.numero("suma_pesos_pct") ?: 0.0,
                scoreGlobal = json.numero("score_global"),
                semaforoGlobal = json.textoONull("semaforo_global").aSemaforo(),
                objetivos = objetivos,
                ventasPorEmpresa = parseVentasPorEmpresa(json)
            )
        }
    }
}

/** El widget solo existe si hay al menos un objetivo. Una lista vacía no es un error. */
fun muestraObjetivos(datos: MisObjetivos?): Boolean = datos != null && datos.objetivos.isNotEmpty()

/** Aviso fijo de la tarjeta. El detalle (status, excepción) va a Logcat, no a la pantalla. */
const val MENSAJE_ERROR_OBJETIVOS = "No se pudieron cargar los objetivos"

/**
 * Qué hacer con la respuesta de mis-objetivos.
 * Un 200 con `objetivos` vacío no es error: la tarjeta no se muestra.
 * Error HTTP, de red o de parseo sí: hay que mostrar el aviso y dejar reintentar.
 */
data class CargaMisObjetivos(
    val datos: MisObjetivos?,
    val avisoError: Boolean,
    val recibidos: Int,
    val parseados: Int,
    val error: String?
)

enum class TarjetaObjetivos { DATOS, AVISO, OCULTA }

/** Con datos se muestra la tarjeta de avance. Sin datos, el aviso solo si la carga falló. */
fun tarjetaObjetivos(datos: MisObjetivos?, avisoError: Boolean): TarjetaObjetivos = when {
    muestraObjetivos(datos) -> TarjetaObjetivos.DATOS
    avisoError -> TarjetaObjetivos.AVISO
    else -> TarjetaObjetivos.OCULTA
}

fun interpretarRespuestaObjetivos(
    status: Int?,
    error: String?,
    cuerpo: JSONObject?,
    parsear: (JSONObject) -> MisObjetivos = { MisObjetivos.fromJson(it) }
): CargaMisObjetivos {
    if (status == null || status !in 200..299 || !error.isNullOrBlank()) {
        return CargaMisObjetivos(
            datos = null,
            avisoError = true,
            recibidos = 0,
            parseados = 0,
            error = error?.takeIf { it.isNotBlank() } ?: "Error HTTP ${status ?: "-"}"
        )
    }
    if (cuerpo == null) {
        return CargaMisObjetivos(null, true, 0, 0, "Respuesta vacía")
    }
    val recibidos = cuerpo.optJSONArray("objetivos")?.length() ?: 0
    val parsed = try {
        parsear(cuerpo)
    } catch (falla: Exception) {
        return CargaMisObjetivos(
            datos = null,
            avisoError = true,
            recibidos = recibidos,
            parseados = 0,
            error = falla.message?.takeIf { it.isNotBlank() } ?: "No se pudo parsear la respuesta"
        )
    }
    return CargaMisObjetivos(
        datos = parsed,
        avisoError = false,
        recibidos = recibidos,
        parseados = parsed.objetivos.size,
        error = null
    )
}

fun rutaMisObjetivos(negocioId: Long, desde: String, hasta: String, vendedorId: Long): String {
    val qDesde = URLEncoder.encode(desde, StandardCharsets.UTF_8.name())
    val qHasta = URLEncoder.encode(hasta, StandardCharsets.UTF_8.name())
    return "negocios/$negocioId/vendedores-calle/mis-objetivos?desde=$qDesde&hasta=$qHasta&vendedor_id=$vendedorId"
}

/** URL del GET, sin el JWT. El token viaja en el header y no tiene que aparecer en Logcat. */
fun urlMisObjetivosSinToken(
    base: String,
    negocioId: Long,
    desde: String,
    hasta: String,
    vendedorId: Long,
    token: String?
): String {
    val url = base.trimEnd('/') + "/" + rutaMisObjetivos(negocioId, desde, hasta, vendedorId).trimStart('/')
    return sinToken(url, token)
}

/** Saca el JWT de un texto de log. `replace` de String es literal, no regex. */
fun sinToken(texto: String, token: String?): String {
    if (token.isNullOrBlank()) return texto
    return texto.replace(token, "")
}

fun lineaLogMisObjetivos(url: String, status: Int?, error: String?, recibidos: Int, parseados: Int): String {
    val statusTxt = status?.toString() ?: "-"
    val errorTxt = error?.takeIf { it.isNotBlank() } ?: "-"
    return "mis-objetivos url=$url status=$statusTxt error=$errorTxt recibidos=$recibidos parseados=$parseados"
}

/**
 * Primer y último día del mes calendario en curso en Buenos Aires.
 * Hay que mandarlos siempre: sin ellos el ERP responde el período de hoy a hoy.
 */
fun rangoMesCalendarioArgentina(hoy: LocalDate = LocalDate.now(ZONA_ARGENTINA)): Pair<String, String> {
    val inicio = hoy.withDayOfMonth(1)
    val fin = hoy.withDayOfMonth(hoy.lengthOfMonth())
    return inicio.toString() to fin.toString()
}

/** Cache de proceso, una entrada por negocio. Se vacía al salir o al cambiar de negocio. */
object MisObjetivosCache {
    private val lock = Any()
    private val porNegocio = HashMap<Long, MisObjetivos>()

    fun get(negocioId: Long): MisObjetivos? = synchronized(lock) { porNegocio[negocioId] }

    fun put(negocioId: Long, datos: MisObjetivos) {
        synchronized(lock) { porNegocio[negocioId] = datos }
    }

    fun clear() {
        synchronized(lock) { porNegocio.clear() }
    }

    /** Deja solo el negocio activo. Cambiar de negocio tira el resto. */
    fun onSession(negocioId: Long?) {
        synchronized(lock) {
            if (negocioId == null) {
                porNegocio.clear()
                return
            }
            val propio = porNegocio[negocioId]
            porNegocio.clear()
            if (propio != null) porNegocio[negocioId] = propio
        }
    }
}

fun objetivoMuestraPeso(pesoPct: Double): Boolean = pesoPct.isFinite() && pesoPct > 0.0

/** La barra no pasa de 100. El texto del porcentaje usa el valor real. */
fun objetivoProgreso(cumplimientoPct: Double): Float {
    if (!cumplimientoPct.isFinite() || cumplimientoPct <= 0.0) return 0f
    return (cumplimientoPct / 100.0).coerceAtMost(1.0).toFloat()
}

fun objetivoValorLabel(valor: Double, unidad: String): String {
    val seguro = if (valor.isFinite()) valor else 0.0
    val u = unidad.trim()
    if (u.equals("ARS", ignoreCase = true)) return formatPesosAr(seguro)
    val cantidad = formatCantidadAr(seguro)
    if (u.isEmpty()) return cantidad
    return "$cantidad $u"
}

fun objetivoValoresTexto(actual: Double, meta: Double, unidad: String): String =
    "${objetivoValorLabel(actual, unidad)} / ${objetivoValorLabel(meta, unidad)}"

/**
 * Textos de avance con los números que ya calculó el ERP.
 * Mes cerrado: no arma la meta diaria, así no divide por cero.
 */
fun objetivoAvanceTexto(
    cumplimientoPct: Double,
    faltante: Double,
    metaDiariaRestante: Double,
    diasHabilesRestantes: Int,
    unidadMedida: String,
    hoy: String,
    hasta: String
): String {
    if (cumplimientoPct.isFinite() && cumplimientoPct >= 100.0) return "Meta cumplida"
    val faltanteTxt = objetivoValorLabel(faltante, unidadMedida)
    if (mesCerrado(hoy, hasta, diasHabilesRestantes)) return "Faltó $faltanteTxt"
    val diarioTxt = objetivoValorLabel(metaDiariaRestante, unidadMedida)
    val diasTxt = if (diasHabilesRestantes == 1) "1 día hábil" else "$diasHabilesRestantes días hábiles"
    return "Falta $faltanteTxt · $diarioTxt/día en $diasTxt"
}

fun mesCerrado(hoy: String, hasta: String, diasHabilesRestantes: Int): Boolean {
    if (diasHabilesRestantes <= 0) return true
    val hoyFecha = runCatching { LocalDate.parse(hoy.trim()) }.getOrNull() ?: return false
    val hastaFecha = runCatching { LocalDate.parse(hasta.trim()) }.getOrNull() ?: return false
    return hoyFecha.isAfter(hastaFecha)
}

fun fuenteObjetivoLabel(fuente: String): String = when (fuente.trim().lowercase()) {
    "odoo" -> "Ventas de Odoo"
    "pedidos_erp" -> "Pedidos del ERP"
    "erp" -> "Ventas del ERP"
    "auto" -> "Automática"
    "" -> ""
    else -> fuente.trim()
}

fun formatPesosAr(valor: Double): String {
    if (!valor.isFinite()) return "$ 0"
    val cents = BigDecimal.valueOf(abs(valor))
        .movePointRight(2)
        .setScale(0, RoundingMode.HALF_UP)
        .longValueExact()
    val entero = cents / 100
    val frac = (cents % 100).toInt()
    val cuerpo = if (frac == 0) {
        agruparEntero(entero.toString())
    } else {
        "${agruparEntero(entero.toString())},${frac.toString().padStart(2, '0')}"
    }
    return if (valor < 0) "-$ $cuerpo" else "$ $cuerpo"
}

fun formatCantidadAr(valor: Double): String {
    if (!valor.isFinite()) return "0"
    val scaled = BigDecimal.valueOf(abs(valor)).setScale(2, RoundingMode.HALF_UP).toPlainString()
    val entero = scaled.substringBefore('.')
    val frac = scaled.substringAfter('.', "").trimEnd('0')
    val cuerpo = if (frac.isEmpty()) agruparEntero(entero) else "${agruparEntero(entero)},$frac"
    return if (valor < 0) "-$cuerpo" else cuerpo
}

private fun agruparEntero(digitos: String): String {
    val limpio = digitos.trimStart('0').ifEmpty { "0" }
    return limpio.reversed().chunked(3).joinToString(".").reversed()
}

private fun String?.aSemaforo(): String? {
    val normalized = this?.trim()?.lowercase() ?: return null
    return normalized.takeIf { it == "verde" || it == "amarillo" || it == "rojo" }
}

private fun JSONObject.listaObjetivos(): List<ObjetivoMes> {
    val array = optJSONArray("objetivos") ?: return emptyList()
    return array.toObjetivos()
}

private fun JSONArray.toObjetivos(): List<ObjetivoMes> = buildList {
    for (index in 0 until length()) {
        optJSONObject(index)?.let { add(ObjetivoMes.fromJson(it)) }
    }
}

private fun JSONObject.texto(key: String): String {
    if (!has(key) || isNull(key)) return ""
    return optString(key).trim()
}

private fun JSONObject.textoONull(key: String): String? {
    if (!has(key) || isNull(key)) return null
    return optString(key).trim().ifBlank { null }
}

private fun JSONObject.numero(key: String): Double? {
    if (!has(key) || isNull(key)) return null
    val parsed = when (val value = opt(key)) {
        null -> null
        is Number -> value.toDouble()
        is String -> value.trim().toDoubleOrNull()
        else -> null
    }
    return parsed?.takeIf { it.isFinite() }
}

private fun JSONObject.entero(key: String): Int? = numero(key)?.toInt()

private fun JSONObject.enteroLargo(key: String): Long? {
    if (!has(key) || isNull(key)) return null
    return when (val value = opt(key)) {
        null -> null
        is Number -> value.toLong()
        is String -> value.trim().toLongOrNull()
        else -> null
    }
}

private fun JSONObject.flag(key: String): Boolean {
    if (!has(key) || isNull(key)) return false
    return when (val value = opt(key)) {
        null -> false
        is Boolean -> value
        is Number -> value.toDouble() != 0.0
        is String -> value.equals("true", ignoreCase = true) || value == "1"
        else -> false
    }
}
