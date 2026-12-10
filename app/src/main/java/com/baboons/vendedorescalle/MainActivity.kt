package com.baboons.vendedorescalle

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.baboons.vendedorescalle.ui.components.BrandLogos

import com.baboons.vendedorescalle.ui.components.ErrorBanner
import com.baboons.vendedorescalle.ui.components.TestingEnvironmentBanner
import com.baboons.vendedorescalle.ui.screens.CustomerDetailScreen
import com.baboons.vendedorescalle.ui.screens.LoginScreen
import com.baboons.vendedorescalle.ui.screens.MapScreen
import com.baboons.vendedorescalle.ui.screens.PlanScreen
import com.baboons.vendedorescalle.ui.screens.StatsScreen
import com.baboons.vendedorescalle.ui.screens.TodayScreen
import com.baboons.vendedorescalle.ui.screens.VerifyCustomerScreen
import com.baboons.vendedorescalle.ui.theme.BondTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

private enum class SellerTab(val label: String, val icon: ImageVector) {
    TODAY("Jornada", Icons.Outlined.CalendarMonth),
    PLAN("Proyectado", Icons.Outlined.Route),
    MAP("Mapa", Icons.Outlined.Map),
    STATS("Indicadores", Icons.Outlined.Insights)
}

class MainActivity : ComponentActivity() {
    private var afterLocationPermission: (() -> Unit)? = null
    private var onForeground: (() -> Unit)? = null
    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        afterLocationPermission?.invoke()
        afterLocationPermission = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        android.util.Log.i(
            "BondVendedores",
            "env=${if (BuildConfig.IS_TESTING) "testing" else "prod"} api=${BuildConfig.BABOONS_API_BASE}"
        )
        setContent { BondTheme { SellerApp() } }
    }

    override fun onResume() {
        super.onResume()
        AppDistributionUpdates.checkIfNeeded(this)
        onForeground?.invoke()
    }

    private fun withLocationPermission(action: () -> Unit) {
        val permissions = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) permissions += Manifest.permission.ACCESS_FINE_LOCATION
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) permissions += Manifest.permission.ACCESS_COARSE_LOCATION
        if (android.os.Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permissions += Manifest.permission.POST_NOTIFICATIONS
        }
        if (permissions.isEmpty()) action() else {
            afterLocationPermission = action
            locationPermission.launch(permissions.toTypedArray())
        }
    }

    @Composable
    private fun SellerApp() {
        val context = LocalContext.current
        var session by remember { mutableStateOf(SessionStore.load(context)) }
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        var jornadaAbierta by remember { mutableStateOf(false) }
        var zona by remember { mutableStateOf("") }
        var messages by remember { mutableStateOf(listOf<DailyMessage>()) }
        var customers by remember { mutableStateOf(listOf<SellerCustomer>()) }
        var serverItems by remember { mutableStateOf(listOf<PlanEntry>()) }
        var itemsHoy by remember { mutableStateOf(listOf<PlanEntry>()) }
        var proyectadoMeta by remember { mutableStateOf(ProyectadoDia.vacio("")) }
        var planError by remember { mutableStateOf<String?>(null) }
        var avisoSinZona by remember { mutableStateOf(false) }
        var cargandoProyectado by remember { mutableStateOf(false) }
        var planStamp by remember { mutableIntStateOf(0) }
        var colaVersion by remember { mutableIntStateOf(0) }
        var gpsDesdeProyectado by remember { mutableStateOf<Boolean?>(null) }
        var gpsDesdeConfig by remember { mutableStateOf<Boolean?>(null) }
        var avisoCierre by remember { mutableStateOf<Int?>(null) }
        var summary by remember { mutableStateOf<SellerSummary?>(null) }
        var objetivos by remember { mutableStateOf<MisObjetivos?>(null) }
        var objetivosError by remember { mutableStateOf(false) }
        var selectedCustomer by remember { mutableStateOf<SellerCustomer?>(null) }
        var purchasesState by remember { mutableStateOf<CustomerPurchasesState>(CustomerPurchasesState.Loading) }
        var tab by remember { mutableStateOf(SellerTab.TODAY) }
        var notice by remember { mutableStateOf<String?>(null) }
        var prospectDialog by remember { mutableStateOf(false) }
        var prospectName by remember { mutableStateOf("") }
        var prospectPhone by remember { mutableStateOf("") }
        var prospectEmail by remember { mutableStateOf("") }
        var prospectCuit by remember { mutableStateOf("") }
        var prospectAddress by remember { mutableStateOf("") }
        var prospectProvince by remember { mutableStateOf("") }
        var prospectLocality by remember { mutableStateOf("") }
        var prospectNotes by remember { mutableStateOf("") }
        var prospectBusy by remember { mutableStateOf(false) }
        // Misma clave en cada intento del mismo alta: si falla la red y se reintenta, no se duplica.
        var prospectKey by remember { mutableStateOf(UUID.randomUUID().toString()) }
        var verifyCustomer by remember { mutableStateOf<SellerCustomer?>(null) }
        var verifyFromDetail by remember { mutableStateOf(false) }
        var ficha by remember { mutableStateOf<CustomerFicha?>(null) }
        var fichaNote by remember { mutableStateOf<String?>(null) }
        var fichaNoteIsError by remember { mutableStateOf(false) }
        var fichaLoading by remember { mutableStateOf(false) }
        var locationFix by remember { mutableStateOf<LocationFix?>(null) }
        var locating by remember { mutableStateOf(false) }
        var locationError by remember { mutableStateOf<String?>(null) }
        var verifyBusy by remember { mutableStateOf(false) }
        var verifyError by remember { mutableStateOf<String?>(null) }
        var submittedEstado by remember { mutableStateOf<String?>(null) }
        var submittedIdempotent by remember { mutableStateOf(false) }
        var pendingVerification by remember { mutableStateOf<PendingVerification?>(null) }
        // Día real del negocio. Jornada, visitas nuevas y proyectado de hoy usan esta fecha.
        // No se congela: al volver al frente o si cambia la fecha del sistema se vuelve a leer.
        // La cola offline sigue enviando cada visita con la fecha/proyectado con que se guardó.
        var today by remember { mutableStateOf(fechaHoyArgentina()) }
        val hoy = remember(today) { LocalDate.parse(today) }
        var fechaSeleccionada by remember { mutableStateOf(hoy) }
        var conteosSemana by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
        var semanaCargada by remember { mutableStateOf<LocalDate?>(null) }
        val tokensPorFecha = remember { HashMap<String, Int>() }
        val dayStart = remember(today) { hoy.atStartOfDay(ZONA_ARGENTINA).toInstant().toEpochMilli() }
        val dayEnd = remember(today) { hoy.plusDays(1).atStartOfDay(ZONA_ARGENTINA).toInstant().toEpochMilli() }
        val db = remember { OfflineLocationDb(context) }
        val outbox = remember { VerificationOutbox(context) }
        val dailyVisits = remember { DailyVisitStore(context) }
        val visitaDb = remember { VisitaOutbox(context) }
        val visitasInFlight = remember { mutableSetOf<String>() }
        val plan = remember(serverItems, colaVersion, hoy, fechaSeleccionada) {
            itemsProyectadoVisibles(fechaSeleccionada, hoy, serverItems, visitaDb.forDate(today))
        }
        val planHoy = remember(itemsHoy, colaVersion, hoy) {
            itemsProyectadoVisibles(hoy, hoy, itemsHoy, visitaDb.forDate(today))
        }
        val soloLectura = fechaSeleccionada != hoy
        val requiereGps = gpsDesdeProyectado ?: gpsDesdeConfig ?: true
        val visitasPendientes = remember(colaVersion, today) { visitaDb.pendingCount(today) }
        val verificationInFlight = remember { mutableSetOf<String>() }
        val scope = rememberCoroutineScope()
        var routePoints by remember { mutableStateOf(db.allPoints(dayStart, dayEnd)) }
        val pendingRequired = messages.any { it.required && it.accepted != true }
        val snackbarHostState = remember { SnackbarHostState() }

        fun fail(message: String?) { busy = false; error = message }
        fun sendVerification(seller: SellerSession, pending: PendingVerification) {
            val key = pending.idempotencyKey
            if (!verificationInFlight.add(key)) {
                if (verifyCustomer?.id == pending.customerId) verifyBusy = true
                return
            }
            if (verifyCustomer?.id == pending.customerId) {
                verifyBusy = true
                verifyError = null
            }
            BaboonsApi.enviarVerificacion(seller, pending.customerId, pending.toBody()) { result ->
                verificationInFlight.remove(key)
                val outcome = interpretVerification(result)
                val visible = verifyCustomer?.id == pending.customerId
                when (outcome) {
                    is VerificationSubmitResult.Accepted -> {
                        outbox.remove(pending.customerId)
                        if (visible) {
                            verifyBusy = false
                            verifyError = null
                            pendingVerification = null
                            submittedEstado = outcome.estado
                            submittedIdempotent = outcome.idempotent
                            ficha = (ficha ?: verifyCustomer?.toFicha())?.copy(
                                lastVerification = CustomerVerificationStatus(outcome.estado, null, outcome.id)
                            )
                        } else {
                            notice = if (outcome.estado.equals("pendiente", ignoreCase = true)) {
                                "Enviado, pendiente de aprobación"
                            } else {
                                "Verificación enviada (${verificationEstadoLabel(outcome.estado)})"
                            }
                        }
                    }
                    is VerificationSubmitResult.Offline -> {
                        if (visible) {
                            verifyBusy = false
                            verifyError = outcome.message
                            pendingVerification = outbox.get(pending.customerId)
                        }
                    }
                    is VerificationSubmitResult.Rejected -> {
                        if (!shouldKeepPending(outcome)) outbox.remove(pending.customerId)
                        if (visible) {
                            verifyBusy = false
                            verifyError = outcome.message
                            pendingVerification = outbox.get(pending.customerId)
                        }
                    }
                }
            }
        }
        fun flushPending(seller: SellerSession) {
            outbox.all().forEach { pending -> sendVerification(seller, pending) }
        }
        fun enviarVisita(seller: SellerSession, row: VisitaPendiente, avisarRed: Boolean) {
            val key = row.idempotencyKey
            if (key.isBlank() || !visitasInFlight.add(key)) return
            BaboonsApi.registrarVisita(seller, row.toPayload()) { response ->
                visitasInFlight.remove(key)
                if (session?.token != seller.token) return@registrarVisita
                when (clasificarEnvioVisita(response.status)) {
                    VisitaEnvioResultado.SINCRONIZADA -> {
                        val registrada = visitaRegistradaDesde(response.json)
                        visitaDb.markSynced(key, registrada.distanciaClienteM, registrada.enRangoGps)
                        registrada.id?.let { dailyVisits.remember(row.fecha, row.clienteId, it) }
                        colaVersion++
                        if (avisarRed) notice = "Visita enviada"
                    }
                    VisitaEnvioResultado.DEFINITIVA -> {
                        val message = response.error ?: "No se pudo registrar la visita"
                        visitaDb.markFailed(key, message)
                        colaVersion++
                        error = message
                    }
                    VisitaEnvioResultado.REINTENTAR -> {
                        visitaDb.bumpRetry(key)
                        if (avisarRed) {
                            notice = if (response.status == null) {
                                "Sin conexión. La visita quedó guardada y se envía cuando vuelva la señal."
                            } else {
                                "La visita quedó guardada y se reintenta al actualizar o cuando vuelva la señal."
                            }
                        }
                    }
                }
            }
        }
        fun flushVisitas(seller: SellerSession) {
            visitaDb.pending().forEach { row -> enviarVisita(seller, row, avisarRed = false) }
        }
        fun confirmarVisita(seller: SellerSession, entry: PlanEntry, result: String, notes: String, fix: LocationFix?, key: String) {
            val payloadFix = fix?.takeIf { isValidMapCoordinate(it.latitude, it.longitude) }
            if (!puedeConfirmarVisita(requiereGps, payloadFix != null)) {
                error = "Ubicación GPS requerida para registrar la visita."
                return
            }
            val row = VisitaPendiente(
                idempotencyKey = claveVisita(key),
                negocioId = seller.businessId,
                fecha = today,
                proyectadoId = entry.proyectadoId.takeIf { it > 0 } ?: proyectadoMeta.proyectadoId,
                clienteId = entry.customerId,
                clienteNombre = entry.nombreVisible(customers),
                resultado = resultadoParaErp(result),
                observaciones = notes.trim().take(2000),
                latitud = payloadFix?.latitude,
                longitud = payloadFix?.longitude,
                precisionM = payloadFix?.accuracyMeters?.toDouble()?.takeIf { it.isFinite() && it >= 0.0 },
                visitadoEn = visitadoEnIso(),
                syncStatus = VisitaSyncStatus.PENDING,
                errorMsg = null,
                reintentos = 0,
                distanciaM = null,
                enRangoGps = null,
                createdAtMs = System.currentTimeMillis(),
                nextAttemptMs = 0L
            )
            if (runCatching { visitaDb.enqueue(row) }.isFailure) {
                error = "No se pudo guardar la visita en el teléfono."
                return
            }
            colaVersion++
            notice = "Visita guardada"
            enviarVisita(seller, row, avisarRed = true)
        }
        fun reintentarVisita(entry: PlanEntry) {
            val seller = session ?: return
            val key = entry.idempotencyKey ?: visitaDb.latest(today, entry.customerId)?.idempotencyKey ?: return
            visitaDb.markPending(key)
            val row = visitaDb.get(key) ?: return
            colaVersion++
            enviarVisita(seller, row, avisarRed = true)
        }
        fun openVerify(customer: SellerCustomer, fromDetail: Boolean) {
            val pending = outbox.get(customer.id)
            verifyFromDetail = fromDetail
            pendingVerification = pending
            locationFix = pending?.toFix()?.takeIf { isValidMapCoordinate(it.latitude, it.longitude) }
            ficha = null
            fichaNote = null
            fichaNoteIsError = false
            fichaLoading = false
            locating = false
            locationError = null
            verifyBusy = false
            verifyError = null
            submittedEstado = null
            submittedIdempotent = false
            verifyCustomer = customer
        }
        fun closeVerify() {
            verifyCustomer = null
            verifyFromDetail = false
            verifyBusy = false
            locating = false
        }
        fun loadFicha(customer: SellerCustomer) {
            val current = session ?: return
            fichaLoading = true
            val requestedId = customer.id
            BaboonsApi.fichaCliente(current, requestedId) { result ->
                if (verifyCustomer?.id != requestedId) return@fichaCliente
                fichaLoading = false
                val resolved = resolveCustomerFicha(result.status, result.error, result.json, customer)
                ficha = resolved.ficha
                fichaNote = resolved.note
                fichaNoteIsError = resolved.noteIsError
            }
        }
        fun submitVerification(draft: VerificationDraft) {
            val customer = verifyCustomer ?: return
            val current = session ?: return
            val fix = locationFix?.takeIf { isValidMapCoordinate(it.latitude, it.longitude) }
            val fieldErrors = verificationFieldErrors(draft.phone, draft.email, draft.dni)
            val payloadError = verificationPayloadError(draft, fix)
            if (fieldErrors.isNotEmpty() || payloadError != null) {
                verifyError = (fieldErrors + listOfNotNull(payloadError)).joinToString(" ")
                return
            }
            val pending = PendingVerification(
                customerId = customer.id,
                idempotencyKey = pendingVerification?.idempotencyKey ?: UUID.randomUUID().toString(),
                latitude = fix?.latitude,
                longitude = fix?.longitude,
                accuracyMeters = fix?.accuracyMeters?.toDouble(),
                phone = draft.phone.trim(),
                email = draft.email.trim(),
                address = draft.address.trim(),
                dni = normalizeDni(draft.dni),
                city = draft.city.trim(),
                postalCode = draft.postalCode.trim(),
                notes = draft.notes.trim(),
                visitId = dailyVisits.get(today, customer.id),
                savedAtMs = System.currentTimeMillis()
            )
            outbox.save(pending)
            pendingVerification = pending
            submittedEstado = null
            submittedIdempotent = false
            sendVerification(current, pending)
        }
        fun retryVerification() {
            val current = session ?: return
            val pending = pendingVerification ?: verifyCustomer?.let { outbox.get(it.id) } ?: return
            pendingVerification = pending
            locationFix = pending.toFix()?.takeIf { isValidMapCoordinate(it.latitude, it.longitude) } ?: locationFix
            sendVerification(current, pending)
        }
        fun fixLocation() {
            if (verifyCustomer == null) return
            if (!hasLocationPermission(context)) {
                locationError = "Para fijar la ubicación tenés que habilitar el permiso de ubicación."
                return
            }
            locating = true
            locationError = null
            scope.launch {
                val fix = withTimeoutOrNull(12_000) { fusedHighAccuracyFix(context) }
                locating = false
                if (verifyCustomer == null) return@launch
                if (fix == null) {
                    locationError = "No se pudo obtener el GPS. Intentá de nuevo en un lugar con mejor señal."
                } else {
                    locationFix = fix
                    locationError = null
                }
            }
        }
        fun openCustomer(customer: SellerCustomer) {
            val current = session ?: return
            selectedCustomer = customer
            purchasesState = CustomerPurchasesState.Loading
            val requestedId = customer.id
            BaboonsApi.pedidosCliente(current, requestedId) { result ->
                if (selectedCustomer?.id != requestedId) return@pedidosCliente
                purchasesState = customerPurchasesState(result.status, result.error, result.json)
            }
        }
        fun loadObjetivos(s: SellerSession) {
            val (desde, hasta) = rangoMesCalendarioArgentina()
            val url = urlMisObjetivosSinToken(
                BuildConfig.BABOONS_API_BASE,
                s.businessId,
                desde,
                hasta,
                s.sellerId,
                s.token
            )
            BaboonsApi.misObjetivos(s) { result ->
                val carga = interpretarRespuestaObjetivos(result.status, result.error, result.json)
                val linea = sinToken(
                    lineaLogMisObjetivos(url, result.status, carga.error, carga.recibidos, carga.parseados),
                    s.token
                )
                if (carga.avisoError) android.util.Log.w("BondVendedores", linea)
                else android.util.Log.i("BondVendedores", linea)
                if (session?.businessId != s.businessId || session?.token != s.token) return@misObjetivos
                if (carga.avisoError) {
                    objetivosError = true
                    return@misObjetivos
                }
                objetivosError = false
                val parsed = carga.datos ?: return@misObjetivos
                MisObjetivosCache.put(s.businessId, parsed)
                objetivos = parsed
            }
        }
        fun loadDay(s: SellerSession) {
            flushPending(s)
            flushVisitas(s)
            loadObjetivos(s)
            busy = true
            BaboonsApi.getProyectadoConfig(s) { config ->
                if (session?.token != s.token) return@getProyectadoConfig
                if (config.error == null && config.json != null) gpsDesdeConfig = flagGpsExplicito(config.json)
            }
            BaboonsApi.jornada(s, today) { result ->
                busy = false
                if (result.error != null) { error = result.error; return@jornada }
                // Una recarga que anduvo bien saca el aviso rojo de un error anterior (ya no corresponde).
                error = null
                val data = result.json ?: JSONObject()
                val j = data.optJSONObject("jornada") ?: data
                val state = j.optString("estado").lowercase()
                jornadaAbierta = j.optBoolean("abierta") || j.optBoolean("iniciada") || state in setOf("abierta", "iniciada", "activa")
                zona = zonaVisible(data)
                BaboonsApi.mensajes(s, today) { mr ->
                    if (mr.error == null) messages = extractArray(mr.json, mr.array, "mensajes").toObjectList().map { DailyMessage.fromJson(it) }
                    BaboonsApi.clientesProyectables(s, today) { cr ->
                        if (cr.error == null) customers = extractArray(cr.json, cr.array, "clientes").toObjectList().map { SellerCustomer.fromJson(it) }
                    }
                    BaboonsApi.tablero(s, today) { sr -> if (sr.error == null) summary = SellerSummary.fromJson(sr.json ?: JSONObject()) }
                }
            }
        }
        fun aplicarProyectado(iso: String, pr: ApiResult, actualizarLista: Boolean) {
            val conteo = conteoChipProyectado(pr.status, pr.error, pr.json)
            if (conteo != null) conteosSemana = conteosSemana + (iso to conteo)
            val muestraLista = actualizarLista && fechaSeleccionada.toString() == iso
            val esHoy = iso == today
            if (!muestraLista && !esHoy) return
            if (esRespuestaSinZona(pr.status, pr.error)) {
                if (muestraLista) {
                    cargandoProyectado = false
                    planError = null
                    avisoSinZona = true
                    serverItems = emptyList()
                    proyectadoMeta = ProyectadoDia.vacio(iso)
                    planStamp++
                }
                if (esHoy) {
                    itemsHoy = emptyList()
                    gpsDesdeProyectado = null
                }
                return
            }
            if (pr.error != null) {
                if (muestraLista) {
                    cargandoProyectado = false
                    avisoSinZona = false
                    planError = pr.error
                    if (pr.status == 400 || pr.status == 404 || pr.status == 409) {
                        serverItems = emptyList()
                        proyectadoMeta = ProyectadoDia.vacio(iso)
                        planStamp++
                    }
                }
                if (esHoy && (pr.status == 400 || pr.status == 404 || pr.status == 409)) {
                    itemsHoy = emptyList()
                    gpsDesdeProyectado = null
                }
                if (esHoy) colaVersion++
                return
            }
            val json = pr.json ?: JSONObject()
            val dia = proyectadoDesdeJson(json)
            if (esHoy) {
                itemsHoy = dia.items
                gpsDesdeProyectado = flagGpsExplicito(json)
                colaVersion++
            }
            if (muestraLista) {
                cargandoProyectado = false
                planError = null
                avisoSinZona = false
                proyectadoMeta = dia.copy(fecha = dia.fecha.ifBlank { iso })
                serverItems = dia.items
                planStamp++
            }
        }
        fun pedirProyectado(s: SellerSession, iso: String, actualizaLista: Boolean) {
            val token = (tokensPorFecha[iso] ?: 0) + 1
            tokensPorFecha[iso] = token
            if (actualizaLista && fechaSeleccionada.toString() == iso) {
                if (proyectadoMeta.fecha != iso) {
                    serverItems = emptyList()
                    proyectadoMeta = ProyectadoDia.vacio(iso)
                    planStamp++
                }
                planError = null
                avisoSinZona = false
                cargandoProyectado = true
            }
            BaboonsApi.getProyectado(s, iso) { pr ->
                if (tokensPorFecha[iso] != token || session?.token != s.token) return@getProyectado
                aplicarProyectado(iso, pr, actualizaLista && fechaSeleccionada.toString() == iso)
            }
        }
        fun cargarDia(s: SellerSession, fecha: LocalDate) {
            pedirProyectado(s, fecha.toString(), actualizaLista = true)
        }
        fun cargarSemana(s: SellerSession, fecha: LocalDate) {
            val seleccionada = fecha.toString()
            diasDeSemana(fecha).forEach { dia ->
                val iso = dia.toString()
                pedirProyectado(s, iso, actualizaLista = iso == seleccionada)
            }
        }
        fun cerrarJornadaAhora() {
            val seller = session ?: return
            BaboonsApi.cerrarJornada(seller, today) { result ->
                if (result.error != null) error = result.error else {
                    jornadaAbierta = false
                    LocationTrackingService.stop(context)
                    notice = "Jornada cerrada"
                    loadDay(seller)
                    cargarDia(seller, fechaSeleccionada)
                }
            }
        }
        fun alCambiarDiaNegocio(fechaReal: String) {
            val nuevoHoy = LocalDate.parse(fechaReal)
            today = fechaReal
            fechaSeleccionada = nuevoHoy
            jornadaAbierta = false
            LocationTrackingService.stop(context)
            conteosSemana = emptyMap()
            tokensPorFecha.clear()
            itemsHoy = emptyList()
            serverItems = emptyList()
            proyectadoMeta = ProyectadoDia.vacio(fechaReal)
            planError = null
            avisoSinZona = false
            cargandoProyectado = false
            planStamp++
            colaVersion++
            messages = emptyList()
            summary = null
            avisoCierre = null
            val inicio = nuevoHoy.atStartOfDay(ZONA_ARGENTINA).toInstant().toEpochMilli()
            val fin = nuevoHoy.plusDays(1).atStartOfDay(ZONA_ARGENTINA).toInstant().toEpochMilli()
            routePoints = db.allPoints(inicio, fin)
            val current = session
            if (current != null) {
                // Aunque fechaSeleccionada ya fuera este día, hay que pedir jornada/proyectado del hoy real.
                semanaCargada = lunesDe(nuevoHoy)
                loadDay(current)
                cargarSemana(current, nuevoHoy)
            } else {
                semanaCargada = null
            }
        }
        fun sincronizarFechaHoy(): Boolean {
            val fechaReal = fechaHoyArgentina()
            if (!diaDeNegocioDesactualizado(today, fechaReal)) return false
            alCambiarDiaNegocio(fechaReal)
            return true
        }
        LaunchedEffect(notice) { notice?.let { snackbarHostState.showSnackbar(it); notice = null } }
        SideEffect {
            onForeground = {
                sincronizarFechaHoy()
                val current = session
                if (current != null) {
                    flushPending(current)
                    flushVisitas(current)
                }
            }
        }
        DisposableEffect(Unit) {
            val manager = context.getSystemService(ConnectivityManager::class.java)
            val handler = Handler(Looper.getMainLooper())
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    handler.post { onForeground?.invoke() }
                }
            }
            val request = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
            if (manager != null) runCatching { manager.registerNetworkCallback(request, callback) }
            val dateReceiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    handler.post { onForeground?.invoke() }
                }
            }
            val dateFilter = IntentFilter().apply {
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_CHANGED) // valor: android.intent.action.TIME_SET
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            ContextCompat.registerReceiver(
                context,
                dateReceiver,
                dateFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            onDispose {
                onForeground = null
                if (manager != null) runCatching { manager.unregisterNetworkCallback(callback) }
                runCatching { context.unregisterReceiver(dateReceiver) }
            }
        }
        LaunchedEffect(session?.businessId, session?.token) {
            val actual = session
            if (actual == null) {
                objetivos = null
                objetivosError = false
                semanaCargada = null
                cargandoProyectado = false
                avisoSinZona = false
                return@LaunchedEffect
            }
            objetivosError = false
            objetivos = MisObjetivosCache.get(actual.businessId)
            loadDay(actual)
        }
        LaunchedEffect(session?.token, fechaSeleccionada) {
            val actual = session ?: return@LaunchedEffect
            val lunes = lunesDe(fechaSeleccionada)
            if (semanaCargada != lunes) {
                semanaCargada = lunes
                cargarSemana(actual, fechaSeleccionada)
            } else {
                cargarDia(actual, fechaSeleccionada)
            }
        }
        LaunchedEffect(verifyCustomer?.id) {
            val customer = verifyCustomer ?: return@LaunchedEffect
            val current = session ?: return@LaunchedEffect
            loadFicha(customer)
            val pending = pendingVerification
            if (pending != null && pending.customerId == customer.id) sendVerification(current, pending)
        }
        LaunchedEffect(tab, jornadaAbierta, today) {
            if (tab == SellerTab.MAP && jornadaAbierta) while (true) { routePoints = db.allPoints(dayStart, dayEnd); delay(15_000) }
        }

        if (session == null) {
            LoginScreen(email, { email = it }, password, { password = it }, busy, error) {
                busy = true; error = null
                BaboonsApi.login(email.trim(), password) { result ->
                    val token = result.json?.optString("token").orEmpty()
                    session = if (result.error == null && token.isNotBlank()) SessionStore.save(context, token) else null
                    if (session == null) {
                        fail(result.error ?: "La cuenta no tiene un vendedor asociado.")
                    } else {
                        error = null
                        // onResume no se vuelve a disparar: el login ocurre con la Activity ya resumida.
                        AppDistributionUpdates.checkIfNeeded(context)
                    }
                }
            }
            return
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column(Modifier.fillMaxWidth()) {
                    TestingEnvironmentBanner()
                    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            BrandLogos(Modifier.weight(1f), height = 28.dp)
                            TextButton(onClick = {
                                LocationTrackingService.stop(context)
                                SessionStore.clear(context)
                                verifyCustomer = null
                                selectedCustomer = null
                                objetivos = null
                                objetivosError = false
                                session = null
                            }) { Text("Salir") }
                        }
                        Text(session!!.sellerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                        Text(session!!.businessName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            textoVersionApp(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal, lineHeight = 13.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 1.dp)
                        )
                    }
                }
            },
            bottomBar = {
                NavigationBar {
                    SellerTab.entries.forEach { item ->
                        NavigationBarItem(
                            selected = tab == item,
                            onClick = {
                                selectedCustomer = null
                                verifyCustomer = null
                                verifyFromDetail = false
                                tab = item
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
                    }
                }
            },
            floatingActionButton = {
                // En Proyectado tapa Guardar, + Excepción y actualizar.
                if (jornadaAbierta && muestraFabNuevoPotencial(tab == SellerTab.PLAN) &&
                    selectedCustomer == null && verifyCustomer == null
                ) {
                    FloatingActionButton(onClick = { prospectDialog = true }, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                        Icon(Icons.Outlined.Add, contentDescription = "Nuevo potencial")
                    }
                }
            }
        ) { inset ->
            Column(Modifier.fillMaxSize().padding(inset)) {
                if (busy || cargandoProyectado) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { ErrorBanner(it, Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) }
                val verifying = verifyCustomer
                val customer = selectedCustomer
                if (verifying != null) {
                    VerifyCustomerScreen(
                        customer = verifying,
                        ficha = ficha,
                        fichaNote = fichaNote,
                        fichaNoteIsError = fichaNoteIsError,
                        fichaLoading = fichaLoading,
                        locationFix = locationFix,
                        locating = locating,
                        locationError = locationError,
                        visitId = dailyVisits.get(today, verifying.id),
                        pending = pendingVerification,
                        busy = verifyBusy,
                        error = verifyError,
                        submittedEstado = submittedEstado,
                        submittedIdempotent = submittedIdempotent,
                        onBack = { if (verifyFromDetail) closeVerify() else { closeVerify(); selectedCustomer = null } },
                        onFixLocation = { fixLocation() },
                        onLocationError = { locationError = it },
                        onSubmit = { submitVerification(it) },
                        onRetry = { retryVerification() }
                    )
                } else if (customer != null) {
                    CustomerDetailScreen(
                        customer = customer,
                        purchasesState = purchasesState,
                        onBack = { selectedCustomer = null },
                        onRetry = { openCustomer(customer) },
                        onVerify = { openVerify(customer, fromDetail = true) }
                    )
                } else when (tab) {
                    SellerTab.TODAY -> TodayScreen(session!!, today, zona, jornadaAbierta, messages, pendingRequired, busy, visitasPendientes, objetivos,
                        objetivosError = objetivosError,
                        onRetryObjetivos = { loadObjetivos(session!!) },
                        onStart = { withLocationPermission {
                            val hasLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (!hasLocation) {
                                error = "Para comenzar la jornada tenes que habilitar el permiso de ubicacion."
                            } else {
                                busy = true
                                BaboonsApi.iniciarJornada(session!!, today) { result ->
                                    busy = false
                                    if (result.error != null) error = result.error else {
                                        jornadaAbierta = true
                                        runCatching { LocationTrackingService.start(context) }
                                            .onFailure { error = "No se pudo iniciar el seguimiento: ${it.message.orEmpty()}" }
                                        loadDay(session!!)
                                        cargarDia(session!!, fechaSeleccionada)
                                    }
                                }
                            }
                        } },
                        onRespond = { message, accepted, response ->
                            BaboonsApi.responderMensaje(session!!, message.id, accepted, response) { result ->
                                if (result.error != null) error = result.error else {
                                    messages = messages.map { if (it.id == message.id) it.copy(accepted = accepted) else it }
                                    notice = "Respuesta enviada"
                                }
                            }
                        }, onRefresh = { loadDay(session!!); cargarDia(session!!, fechaSeleccionada) }, onClose = {
                            val pendientes = visitaDb.pendingCount(today)
                            if (pendientes > 0) avisoCierre = pendientes else cerrarJornadaAhora()
                        })
                    SellerTab.MAP -> MapScreen(
                        routePoints,
                        planHoy.map { it.comoCliente(customers) },
                        onCustomer = ::openCustomer,
                        onVerify = { openVerify(it, fromDetail = false) }
                    )
                    SellerTab.PLAN -> PlanScreen(
                        customers = customers,
                        plan = plan,
                        proyectado = proyectadoMeta,
                        planError = planError,
                        planStamp = planStamp,
                        requiereGps = requiereGps,
                        open = jornadaAbierta,
                        pending = pendingRequired,
                        busy = busy,
                        fechaSeleccionada = fechaSeleccionada,
                        hoy = hoy,
                        conteosSemana = conteosSemana,
                        soloLectura = soloLectura,
                        avisoSinZona = avisoSinZona,
                        cargando = cargandoProyectado,
                        onElegirFecha = { fechaSeleccionada = it },
                        onVisit = { entry, result, notes, fix, key ->
                            val seller = session ?: return@PlanScreen
                            confirmarVisita(seller, entry, result, notes, fix, key)
                        },
                        onRetryVisit = { reintentarVisita(it) },
                        onSave = { amounts ->
                        val items = JSONArray()
                        amounts.forEach { (customerId, amount) -> items.put(JSONObject().put("cliente_id", customerId).put("importe_estimado", amount)) }
                        BaboonsApi.saveProyectado(session!!, today, items) { result ->
                            if (result.error != null) error = result.error else {
                                notice = "Proyectado guardado"
                                loadDay(session!!)
                                cargarDia(session!!, hoy)
                            }
                        }
                    }, onRefresh = { loadDay(session!!); cargarSemana(session!!, fechaSeleccionada) }, onAddException = { customerId, reason ->
                        BaboonsApi.agregarExcepcion(session!!, today, customerId, reason) { result ->
                            if (result.error != null) error = result.error else {
                                notice = "Excepcion agregada al proyectado"
                                loadDay(session!!)
                                cargarDia(session!!, hoy)
                            }
                        }
                    }, onSearchCustomers = { query, callback ->
                        BaboonsApi.buscarClientes(session!!, query) { result ->
                            val list = extractArray(result.json, result.array, "clientes").toObjectList().map { SellerCustomer.fromJson(it) }
                            callback(list)
                        }
                    }, onOpenCustomer = ::openCustomer, onVerify = { openVerify(it, fromDetail = false) },
                        onRequestLocation = { ready -> withLocationPermission { ready() } },
                        onMessage = { notice = it })
                    SellerTab.STATS -> StatsScreen(
                        summary,
                        objetivos,
                        objetivosError = objetivosError,
                        onRetryObjetivos = { loadObjetivos(session!!) },
                        onRange = { from, until ->
                        loadObjetivos(session!!)
                        BaboonsApi.tablero(session!!, from, until) { result ->
                            if (result.error != null) error = result.error else {
                                error = null
                                summary = SellerSummary.fromJson(result.json ?: JSONObject())
                            }
                        }
                    })
                }
            }
        }
        avisoCierre?.let { cantidad ->
            AlertDialog(
                onDismissRequest = { avisoCierre = null },
                title = { Text("Visitas sin enviar") },
                text = { Text(avisoVisitasSinEnviar(cantidad)) },
                confirmButton = { TextButton(onClick = { avisoCierre = null }) { Text("Volver") } },
                dismissButton = {
                    TextButton(onClick = {
                        avisoCierre = null
                        cerrarJornadaAhora()
                    }) { Text("Cerrar igual") }
                }
            )
        }
        if (prospectDialog) AlertDialog(
            onDismissRequest = { if (!prospectBusy) prospectDialog = false },
            title = { Text("Nuevo potencial") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(prospectName, { prospectName = it }, label = { Text("Nombre del comercio *") }, singleLine = true, shape = MaterialTheme.shapes.small)
                    OutlinedTextField(prospectPhone, { prospectPhone = it }, label = { Text("Telefono") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), shape = MaterialTheme.shapes.small)
                    OutlinedTextField(prospectEmail, { prospectEmail = it }, label = { Text("Correo") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), shape = MaterialTheme.shapes.small)
                    OutlinedTextField(prospectCuit, { prospectCuit = it }, label = { Text("CUIT") }, singleLine = true, shape = MaterialTheme.shapes.small)
                    OutlinedTextField(prospectAddress, { prospectAddress = it }, label = { Text("Direccion") }, singleLine = true, shape = MaterialTheme.shapes.small)
                    OutlinedTextField(prospectProvince, { prospectProvince = it }, label = { Text("Provincia") }, singleLine = true, shape = MaterialTheme.shapes.small)
                    OutlinedTextField(prospectLocality, { prospectLocality = it }, label = { Text("Localidad") }, singleLine = true, shape = MaterialTheme.shapes.small)
                    OutlinedTextField(prospectNotes, { prospectNotes = it }, label = { Text("Notas") }, shape = MaterialTheme.shapes.small)
                }
            },
            confirmButton = { Button(onClick = {
                if (prospectBusy) return@Button
                if (prospectName.isBlank()) { error = "Completa el nombre del comercio"; return@Button }
                val seller = session ?: return@Button
                prospectBusy = true
                val fecha = today
                val visitadoEn = visitadoEnIso()
                val nombre = prospectName; val telefono = prospectPhone; val correo = prospectEmail; val cuit = prospectCuit
                val direccion = prospectAddress; val provincia = prospectProvince; val localidad = prospectLocality; val notas = prospectNotes
                val clave = prospectKey
                scope.launch {
                    // GPS de la visita: si no hay permiso o falla, se registra igual sin coordenadas.
                    val fix = captureVisitFix(context)
                    val payload = prospectoPayload(
                        nombre, telefono, correo, cuit, direccion, provincia, localidad, notas,
                        clave, fecha, visitadoEn, fix
                    )
                    BaboonsApi.crearProspecto(seller, payload) { result ->
                        prospectBusy = false
                        if (result.error != null) error = result.error else {
                            notice = mensajePotencialRegistrado(result.json)
                            prospectDialog = false; prospectName = ""; prospectPhone = ""; prospectEmail = ""; prospectCuit = ""
                            prospectAddress = ""; prospectProvince = ""; prospectLocality = ""; prospectNotes = ""
                            prospectKey = UUID.randomUUID().toString()
                            if (session?.token == seller.token) {
                                loadDay(seller)
                                cargarDia(seller, hoy)
                            }
                        }
                    }
                }
            }, enabled = !prospectBusy, shape = MaterialTheme.shapes.medium) { Text(if (prospectBusy) "Registrando…" else "Registrar") } },
            dismissButton = { TextButton(onClick = { prospectDialog = false }, enabled = !prospectBusy) { Text("Cancelar") } }
        )
    }
}
