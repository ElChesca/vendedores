package com.baboons.vendedorescalle

import org.json.JSONObject
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID

const val ORIGEN_APP_ANDROID = "app_android"
const val VisitGpsTimeoutMs = 10_000L
const val VISIT_LAST_LOCATION_MAX_AGE_MS = 120_000L
const val AVISO_SIN_PROYECTADO =
    "No tenés clientes proyectados para hoy. Podés armarlo acá o desde el ERP."

const val AVISO_SIN_ZONA_ASIGNADA =
    "Todavía no hay una zona asignada para este día. Cuando administración te asigne una, el recorrido va a aparecer acá."

const val AVISO_PROYECTADO_OTRO_DIA = "No hay clientes proyectados para este día."

private val zonaNegocio: ZoneId = ZoneId.of("America/Argentina/Buenos_Aires")
private val horaFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

val RESULTADOS_VISITA = listOf(
    "visitado" to "Visitado",
    "con_venta" to "Con venta",
    "sin_venta" to "Sin venta",
    "no_encontrado" to "No encontrado",
    "cerrado" to "Cerrado",
    "reprogramado" to "Reprogramado"
)

enum class PlanModo { RECORRIDO, ARMAR }

enum class FiltroRecorrido(val etiqueta: String) { TODOS("Todos"), PENDIENTES("Pendientes"), VISITADOS("Visitados") }

enum class VisitaSyncStatus {
    PENDING, SYNCED, FAILED;

    companion object {
        fun from(raw: String?): VisitaSyncStatus = entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class VisitaEnvioResultado { SINCRONIZADA, DEFINITIVA, REINTENTAR }

data class ProyectadoResumen(
    val total: Int,
    val visitados: Int,
    val pendientes: Int,
    val cumplimientoPct: Double
)

data class ProyectadoDia(
    val proyectadoId: Long?,
    val fecha: String,
    val zonaId: Long?,
    val zonaNombre: String,
    val modo: String,
    val requiereGps: Boolean,
    val radioMetros: Int,
    val resumen: ProyectadoResumen,
    val items: List<PlanEntry>,
    val prospectos: List<ProspectoVisitado> = emptyList()
) {
    val sinGuardar: Boolean get() = proyectadoId == null && items.isEmpty()

    companion object {
        fun vacio(fecha: String) = ProyectadoDia(
            proyectadoId = null,
            fecha = fecha,
            zonaId = null,
            zonaNombre = "Sin zona",
            modo = "diario",
            requiereGps = true,
            radioMetros = 250,
            resumen = ProyectadoResumen(0, 0, 0, 0.0),
            items = emptyList()
        )
    }
}

data class VisitaPayload(
    val fecha: String,
    val proyectadoId: Long?,
    val clienteId: Long,
    val resultado: String,
    val observaciones: String,
    val latitud: Double?,
    val longitud: Double?,
    val precisionM: Double?,
    val visitadoEn: String,
    val idempotencyKey: String,
    val origen: String = ORIGEN_APP_ANDROID
) {
    fun toJson(): JSONObject {
        val body = JSONObject()
            .put("fecha", fecha)
            .put("cliente_id", clienteId)
            .put("resultado", resultadoParaErp(resultado))
            .put("observaciones", observaciones.trim().take(2000))
            .put("visitado_en", visitadoEn)
            .put("idempotency_key", idempotencyKey)
            .put("origen", origen.ifBlank { ORIGEN_APP_ANDROID })
        if (proyectadoId != null && proyectadoId > 0) body.put("proyectado_id", proyectadoId)
        val lat = latitud?.takeIf { it.isFinite() }
        val lng = longitud?.takeIf { it.isFinite() }
        if (lat != null && lng != null && coordenadasValidas(lat, lng)) {
            body.put("latitud", lat).put("longitud", lng)
            precisionM?.takeIf { it.isFinite() && it >= 0.0 }?.let { body.put("precision_m", it) }
        }
        return body
    }
}

data class VisitaPendiente(
    val idempotencyKey: String,
    val negocioId: Long,
    val fecha: String,
    val proyectadoId: Long?,
    val clienteId: Long,
    val clienteNombre: String,
    val resultado: String,
    val observaciones: String,
    val latitud: Double?,
    val longitud: Double?,
    val precisionM: Double?,
    val visitadoEn: String,
    val syncStatus: VisitaSyncStatus,
    val errorMsg: String?,
    val reintentos: Int,
    val distanciaM: Int?,
    val enRangoGps: Boolean?,
    val createdAtMs: Long,
    val nextAttemptMs: Long
) {
    fun toPayload() = VisitaPayload(
        fecha = fecha,
        proyectadoId = proyectadoId,
        clienteId = clienteId,
        resultado = resultado,
        observaciones = observaciones,
        latitud = latitud,
        longitud = longitud,
        precisionM = precisionM,
        visitadoEn = visitadoEn,
        idempotencyKey = idempotencyKey
    )

    fun toUltimaVisita() = UltimaVisita(
        id = null,
        resultado = resultadoParaErp(resultado),
        observaciones = observaciones,
        latitud = latitud,
        longitud = longitud,
        precisionM = precisionM,
        distanciaClienteM = distanciaM,
        enRangoGps = enRangoGps,
        visitadoEn = visitadoEn
    )
}

data class VisitaRegistrada(
    val id: Long?,
    val idempotente: Boolean,
    val distanciaClienteM: Int?,
    val enRangoGps: Boolean?,
    val visitadoEn: String?
)

fun visitadoEnIso(momento: OffsetDateTime = OffsetDateTime.now(zonaNegocio)): String =
    momento.truncatedTo(ChronoUnit.SECONDS).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

fun resultadoParaErp(raw: String): String = when (val value = raw.trim()) {
    "", "venta" -> if (value == "venta") "con_venta" else "visitado"
    else -> value
}

fun etiquetaResultado(resultado: String): String =
    RESULTADOS_VISITA.firstOrNull { it.first == resultado }?.second
        ?: resultado.replace('_', ' ').replaceFirstChar { char ->
            if (char.isLowerCase()) char.titlecase(java.util.Locale.forLanguageTag("es-AR")) else char.toString()
        }

fun etiquetaGps(enRango: Boolean?): String? = when (enRango) {
    true -> "En sitio"
    false -> "Fuera de rango"
    null -> null
}

fun horaVisita(iso: String): String {
    val value = iso.trim()
    if (value.isEmpty()) return ""
    val offset = runCatching { OffsetDateTime.parse(value) }.getOrNull()
    if (offset != null) return offset.atZoneSameInstant(zonaNegocio).format(horaFormatter)
    return ""
}

/** La clave se genera una sola vez. Un reintento reutiliza la que ya se persistió. */
fun claveVisita(existente: String?, nueva: () -> String = { UUID.randomUUID().toString() }): String =
    existente?.trim()?.takeIf { it.isNotEmpty() } ?: nueva()

fun puedeConfirmarVisita(requiereGps: Boolean, tieneFix: Boolean): Boolean = !requiereGps || tieneFix

fun ubicacionReciente(timeMs: Long, nowMs: Long, maxAgeMs: Long = VISIT_LAST_LOCATION_MAX_AGE_MS): Boolean {
    if (timeMs <= 0L) return false
    val age = nowMs - timeMs
    return age in 0..maxAgeMs
}

fun textoGpsVisita(accuracyMeters: Float?, buscando: Boolean, permiso: Boolean, requiere: Boolean): String = when {
    !permiso -> "Sin permiso de ubicación"
    buscando -> "Obteniendo ubicación..."
    accuracyMeters != null && accuracyMeters.isFinite() && accuracyMeters > 0f ->
        "GPS listo (+/- ${accuracyMeters.toInt()} m)"
    accuracyMeters != null -> "GPS listo"
    requiere -> "Sin señal GPS"
    else -> "Sin señal GPS. Podés confirmar igual."
}

fun clasificarEnvioVisita(status: Int?): VisitaEnvioResultado = when (status) {
    200, 201 -> VisitaEnvioResultado.SINCRONIZADA
    400, 409, 401, 403, 404, 422 -> VisitaEnvioResultado.DEFINITIVA
    else -> VisitaEnvioResultado.REINTENTAR
}

fun proximoIntentoMs(ahora: Long, reintentosTrasFallo: Int): Long {
    val exp = (reintentosTrasFallo - 1).coerceAtLeast(0).coerceAtMost(8)
    val delay = 15_000L shl exp
    return ahora + minOf(delay, 600_000L)
}

fun avisoVisitasSinEnviar(cantidad: Int): String = when {
    cantidad <= 1 -> "Hay 1 visita que todavía no se envió. Si cerrás la jornada, el ERP la va a rechazar."
    else -> "Hay $cantidad visitas que todavía no se enviaron. Si cerrás la jornada, el ERP las va a rechazar."
}

fun avisoProyectadoVacio(sinGuardar: Boolean, soloLectura: Boolean = false): String = when {
    soloLectura -> AVISO_PROYECTADO_OTRO_DIA
    sinGuardar -> AVISO_SIN_PROYECTADO
    else -> "El proyectado de hoy no tiene clientes. Podés agregar una excepción o armarlo de nuevo."
}

private val fechaCortaProyectado: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")

private val nombresDiaProyectado = listOf(
    "lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"
)

private val etiquetasDiaCorto = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")

/** Lo que se puede hacer en Proyectado. Objetivos y jornada siguen en la pestaña Jornada. */
data class ControlesProyectado(
    val muestraArmar: Boolean,
    val muestraGuardar: Boolean,
    val muestraExcepcion: Boolean,
    val permiteRegistrarVisita: Boolean
)

fun controlesProyectado(esHoy: Boolean) = ControlesProyectado(
    muestraArmar = esHoy,
    muestraGuardar = esHoy,
    muestraExcepcion = esHoy,
    permiteRegistrarVisita = esHoy
)

/** El '+' de nuevo potencial tapa Guardar en Proyectado. En el resto de las pestañas sigue. */
fun muestraFabNuevoPotencial(enProyectado: Boolean): Boolean = !enProyectado

fun lunesDe(fecha: LocalDate): LocalDate =
    fecha.minusDays((fecha.dayOfWeek.value - 1).toLong())

fun diasDeSemana(fecha: LocalDate): List<LocalDate> {
    val lunes = lunesDe(fecha)
    return (0..6).map { lunes.plusDays(it.toLong()) }
}

fun moverSemana(fecha: LocalDate, deltaSemanas: Int): LocalDate = fecha.plusWeeks(deltaSemanas.toLong())

fun etiquetaDiaCorto(fecha: LocalDate): String = etiquetasDiaCorto[fecha.dayOfWeek.value - 1]

/** «Mié 09/12». La cantidad de clientes va en el globito, no en este texto. */
fun etiquetaChipDia(fecha: LocalDate): String =
    "${etiquetaDiaCorto(fecha)} ${fecha.format(fechaCortaProyectado)}"

enum class EstiloBadgeDia { AZUL, GRIS, OCULTO }

/** Con clientes, globito azul. En cero, gris. Si todavía no llegó el GET, no se muestra. */
fun estiloBadgeDia(total: Int?): EstiloBadgeDia = when {
    total == null -> EstiloBadgeDia.OCULTO
    total <= 0 -> EstiloBadgeDia.GRIS
    else -> EstiloBadgeDia.AZUL
}

fun tituloProyectado(fecha: LocalDate, hoy: LocalDate): String {
    if (fecha == hoy) return "Proyectado del dia"
    val nombre = nombresDiaProyectado[fecha.dayOfWeek.value - 1]
    return "Proyectado del $nombre ${fecha.format(fechaCortaProyectado)}"
}

fun esRespuestaSinZona(status: Int?, error: String?): Boolean {
    if (status != 409) return false
    return error.orEmpty().contains("No hay zona asignada", ignoreCase = true)
}

fun totalClientesProyectado(json: JSONObject): Int {
    val resumen = json.optJSONObject("resumen")
    if (resumen != null && resumen.has("total") && !resumen.isNull("total")) {
        return resumenDesdeJson(resumen).total
    }
    return extractArray(json, null, "items").length()
}

/** `null` si el GET falló y no hay un total para mostrar. 409 sin zona cuenta como 0. */
fun conteoChipProyectado(status: Int?, error: String?, json: JSONObject?): Int? = when {
    esRespuestaSinZona(status, error) -> 0
    error != null || json == null -> null
    else -> totalClientesProyectado(json)
}

/** La cola local de visitas es del día real. Un día que se está mirando no la mezcla. */
fun itemsProyectadoVisibles(
    fecha: LocalDate,
    hoy: LocalDate,
    items: List<PlanEntry>,
    colaDelHoy: List<VisitaPendiente>
): List<PlanEntry> =
    if (fecha == hoy) aplicarCola(items, colaDelHoy) else items.sortedBy { it.order }

/**
 * `optString` sobre un JSON null devuelve el texto "null". Acá eso no se muestra.
 */
fun zonaVisible(json: JSONObject): String {
    val nested = json.optJSONObject("zona")?.let { obj -> textoZona(obj, "nombre") }
    val field = textoZona(json, "zona_nombre")
    return nested ?: field ?: "Sin zona"
}

fun etiquetaZona(nombreOSentinela: String): String {
    val clean = nombreOSentinela.trim()
    if (clean.isBlank() || clean.equals("null", ignoreCase = true) || clean == "Sin zona") return "Sin zona"
    return "Zona $clean"
}

fun flagGpsExplicito(json: JSONObject): Boolean? {
    if (!json.has("requiere_gps_visita") || json.isNull("requiere_gps_visita")) return null
    return json.optBoolean("requiere_gps_visita")
}

fun proyectadoDesdeJson(json: JSONObject): ProyectadoDia {
    val planId = json.longNullable("proyectado_id")
    val items = extractArray(json, null, "items").toObjectList()
        .map { PlanEntry.fromJson(it, planId ?: 0L) }
        .sortedBy { it.order }
    val resumenJson = json.optJSONObject("resumen")
    val resumen = if (resumenJson != null) resumenDesdeJson(resumenJson) else resumenDeItems(items)
    val gpsExplicito = flagGpsExplicito(json)
    return ProyectadoDia(
        proyectadoId = planId,
        fecha = json.optString("fecha"),
        zonaId = json.longNullable("zona_id"),
        zonaNombre = zonaVisible(json),
        modo = json.optString("modo_proyectado").ifBlank { "diario" },
        requiereGps = gpsExplicito ?: true,
        radioMetros = json.intPositive("radio_tolerancia_metros", 250),
        resumen = resumen,
        items = items,
        prospectos = prospectosVisitadosDesdeJson(json)
    )
}

/** Potencial registrado como visita del día. Solo se muestra; no tiene venta ni resultado. */
data class ProspectoVisitado(
    val visitaId: Long?,
    val leadId: Long?,
    val nombre: String,
    val visitadoEn: String,
    val latitud: Double?,
    val longitud: Double?
) {
    /** "Potencial · Nombre · 14:32". Si no hay hora, se omite. */
    fun etiqueta(): String = listOf("Potencial", nombre.ifBlank { "Sin nombre" }, horaVisita(visitadoEn))
        .filter { it.isNotBlank() }
        .joinToString(" · ")
}

/** Un backend viejo no manda prospectos_visitados: se toma como lista vacía. */
fun prospectosVisitadosDesdeJson(json: JSONObject): List<ProspectoVisitado> {
    val array = json.optJSONArray("prospectos_visitados") ?: return emptyList()
    return buildList {
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val latitud = item.doubleNullable("latitud")
            val longitud = item.doubleNullable("longitud")
            val coordenadasValidas = latitud != null && longitud != null && isValidMapCoordinate(latitud, longitud)
            add(
                ProspectoVisitado(
                    visitaId = item.longNullable("visita_id"),
                    leadId = item.longNullable("lead_id"),
                    nombre = item.textNullable("nombre").orEmpty(),
                    visitadoEn = item.textNullable("visitado_en").orEmpty(),
                    latitud = if (coordenadasValidas) latitud else null,
                    longitud = if (coordenadasValidas) longitud else null
                )
            )
        }
    }
}

/**
 * Cuerpo de POST /prospectos. Latitud y longitud van juntas o no van.
 * fecha es el día de negocio de la app y visitado_en el momento en que se tocó Registrar.
 */
fun prospectoPayload(
    nombre: String,
    telefono: String,
    email: String,
    cuit: String,
    direccion: String,
    provincia: String,
    localidad: String,
    notas: String,
    idempotencyKey: String,
    fecha: String,
    visitadoEn: String,
    fix: LocationFix?
): JSONObject {
    val body = JSONObject()
        .put("nombre", nombre.trim()).put("telefono", telefono.trim())
        .put("email", email.trim()).put("cuit", cuit.trim())
        .put("direccion", direccion.trim()).put("provincia", provincia.trim())
        .put("localidad", localidad.trim()).put("notas", notas.trim())
        .put("idempotency_key", idempotencyKey)
        .put("fecha", fecha)
        .put("visitado_en", visitadoEn)
    if (fix != null && isValidMapCoordinate(fix.latitude, fix.longitude)) {
        body.put("latitud", fix.latitude).put("longitud", fix.longitude)
    }
    return body
}

fun mensajePotencialRegistrado(json: JSONObject?): String {
    val base = "Potencial registrado como visita"
    return if (json?.optBoolean("email_enviado") == true) "$base; administración recibió el aviso" else base
}

fun resumenDesdeJson(json: JSONObject): ProyectadoResumen = ProyectadoResumen(
    total = json.intPositive("total", 0),
    visitados = json.intPositive("visitados", 0),
    pendientes = json.intPositive("pendientes", 0),
    cumplimientoPct = json.doubleOrZero("cumplimiento_pct")
)

fun resumenDeItems(items: List<PlanEntry>): ProyectadoResumen {
    val total = items.size
    val visitados = items.count { it.visited }
    val pendientes = (total - visitados).coerceAtLeast(0)
    val pct = if (total == 0) 0.0 else visitados * 100.0 / total
    return ProyectadoResumen(total, visitados, pendientes, pct)
}

fun resumenVisible(server: ProyectadoResumen, items: List<PlanEntry>): ProyectadoResumen {
    val localPending = items.any { it.syncStatus == "PENDING" }
    if (localPending || server.total != items.size) return resumenDeItems(items)
    return server
}

fun filtrarRecorrido(items: List<PlanEntry>, filtro: FiltroRecorrido): List<PlanEntry> =
    items.sortedBy { it.order }.filter { item ->
        when (filtro) {
            FiltroRecorrido.TODOS -> true
            FiltroRecorrido.PENDIENTES -> !item.visited
            FiltroRecorrido.VISITADOS -> item.visited
        }
    }

fun aplicarCola(items: List<PlanEntry>, cola: List<VisitaPendiente>): List<PlanEntry> {
    if (cola.isEmpty()) return items.sortedBy { it.order }
    val latest = cola.groupBy { it.clienteId }.mapValues { (_, rows) -> rows.maxBy { it.createdAtMs } }
    return items.map { item ->
        val local = latest[item.customerId] ?: return@map item
        when (local.syncStatus) {
            VisitaSyncStatus.PENDING -> if (item.visited && item.lastVisit != null) {
                item.copy(syncStatus = null, syncError = null, idempotencyKey = null)
            } else {
                item.copy(
                    visited = true,
                    lastVisit = local.toUltimaVisita(),
                    syncStatus = "PENDING",
                    syncError = null,
                    idempotencyKey = local.idempotencyKey
                )
            }
            VisitaSyncStatus.FAILED -> item.copy(
                syncStatus = "FAILED",
                syncError = local.errorMsg?.takeIf { it.isNotBlank() } ?: "No se pudo registrar la visita",
                idempotencyKey = local.idempotencyKey
            )
            VisitaSyncStatus.SYNCED -> if (item.visited && item.lastVisit != null) {
                item
            } else {
                item.copy(
                    visited = true,
                    lastVisit = local.toUltimaVisita(),
                    syncStatus = null,
                    syncError = null
                )
            }
        }
    }.sortedBy { it.order }
}

fun visitaRegistradaDesde(json: JSONObject?): VisitaRegistrada {
    if (json == null) return VisitaRegistrada(null, false, null, null, null)
    return VisitaRegistrada(
        id = json.longNullable("id"),
        idempotente = json.optBoolean("idempotente") || json.optBoolean("idempotent"),
        distanciaClienteM = json.intNullable("distancia_cliente_m"),
        enRangoGps = json.boolNullable("en_rango_gps"),
        visitadoEn = json.textNullable("visitado_en")
    )
}

fun PlanEntry.nombreVisible(catalogo: List<SellerCustomer> = emptyList()): String =
    customerName.ifBlank { catalogo.firstOrNull { it.id == customerId }?.name.orEmpty() }
        .ifBlank { "Cliente $customerId" }

fun PlanEntry.direccionVisible(catalogo: List<SellerCustomer> = emptyList()): String =
    customerAddress.ifBlank { catalogo.firstOrNull { it.id == customerId }?.address.orEmpty() }

fun PlanEntry.telefonoVisible(catalogo: List<SellerCustomer> = emptyList()): String =
    customerPhone.ifBlank { catalogo.firstOrNull { it.id == customerId }?.phone.orEmpty() }

fun PlanEntry.latitudVisible(catalogo: List<SellerCustomer> = emptyList()): Double? =
    customerLatitude ?: catalogo.firstOrNull { it.id == customerId }?.latitude

fun PlanEntry.longitudVisible(catalogo: List<SellerCustomer> = emptyList()): Double? =
    customerLongitude ?: catalogo.firstOrNull { it.id == customerId }?.longitude

fun PlanEntry.comoCliente(catalogo: List<SellerCustomer> = emptyList()): SellerCustomer {
    val known = catalogo.firstOrNull { it.id == customerId }
    return SellerCustomer(
        id = customerId,
        name = nombreVisible(catalogo),
        address = direccionVisible(catalogo),
        phone = telefonoVisible(catalogo),
        latitude = latitudVisible(catalogo),
        longitude = longitudVisible(catalogo),
        email = known?.email.orEmpty(),
        dni = known?.dni.orEmpty(),
        city = known?.city.orEmpty(),
        postalCode = known?.postalCode.orEmpty(),
        documentType = known?.documentType.orEmpty()
    )
}

fun dialUrl(phone: String): String? {
    val cleaned = phone.filter { it.isDigit() || it == '+' }
    if (cleaned.count { it.isDigit() } < 6) return null
    return "tel:$cleaned"
}

fun whatsAppUrl(phone: String): String? {
    val digits = phone.filter { it.isDigit() }
    if (digits.length < 8) return null
    val normalized = when {
        digits.startsWith("54") -> digits
        digits.startsWith("0") -> "54${digits.drop(1)}"
        else -> "54$digits"
    }
    return "https://wa.me/$normalized"
}

fun mapsUrl(latitude: Double, longitude: Double): String =
    "https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude"

private fun coordenadasValidas(latitude: Double, longitude: Double): Boolean {
    if (!latitude.isFinite() || !longitude.isFinite()) return false
    if (kotlin.math.abs(latitude) < 0.0001 && kotlin.math.abs(longitude) < 0.0001) return false
    return latitude in -90.0..90.0 && longitude in -180.0..180.0
}

private fun textoZona(json: JSONObject, key: String): String? {
    if (!json.has(key) || json.isNull(key)) return null
    return json.optString(key).trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
}

private fun JSONObject.longNullable(key: String): Long? {
    if (!has(key) || isNull(key)) return null
    val value = when (val raw = opt(key)) {
        null -> null
        is Number -> raw.toLong()
        is String -> raw.toLongOrNull()
        else -> null
    }
    return value?.takeIf { it > 0 }
}

private fun JSONObject.intNullable(key: String): Int? {
    if (!has(key) || isNull(key)) return null
    return when (val raw = opt(key)) {
        null -> null
        is Number -> raw.toInt()
        is String -> raw.toIntOrNull() ?: raw.toDoubleOrNull()?.toInt()
        else -> null
    }
}

private fun JSONObject.intPositive(key: String, default: Int): Int {
    val value = intNullable(key) ?: return default
    return if (value > 0 || (default == 0 && value == 0)) value else default
}

private fun JSONObject.doubleOrZero(key: String): Double {
    if (!has(key) || isNull(key)) return 0.0
    return when (val raw = opt(key)) {
        null -> 0.0
        is Number -> raw.toDouble()
        is String -> raw.toDoubleOrNull() ?: 0.0
        else -> 0.0
    }
}

private fun JSONObject.doubleNullable(key: String): Double? {
    if (!has(key) || isNull(key)) return null
    return when (val raw = opt(key)) {
        is Number -> raw.toDouble()
        is String -> raw.toDoubleOrNull()
        else -> null
    }?.takeIf { it.isFinite() }
}

private fun JSONObject.boolNullable(key: String): Boolean? {
    if (!has(key) || isNull(key)) return null
    return optBoolean(key)
}

private fun JSONObject.textNullable(key: String): String? {
    if (!has(key) || isNull(key)) return null
    return optString(key).trim().takeIf { it.isNotEmpty() }
}
