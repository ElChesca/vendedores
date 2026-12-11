package com.baboons.vendedorescalle.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.baboons.vendedorescalle.AVISO_SIN_ZONA_ASIGNADA
import com.baboons.vendedorescalle.FiltroRecorrido
import com.baboons.vendedorescalle.LocationFix
import com.baboons.vendedorescalle.PlanEntry
import com.baboons.vendedorescalle.PlanModo
import com.baboons.vendedorescalle.ProspectoVisitado
import com.baboons.vendedorescalle.ProyectadoDia
import com.baboons.vendedorescalle.RESULTADOS_VISITA
import com.baboons.vendedorescalle.SellerCustomer
import com.baboons.vendedorescalle.avisoProyectadoVacio
import com.baboons.vendedorescalle.controlesProyectado
import com.baboons.vendedorescalle.diasDeSemana
import com.baboons.vendedorescalle.EstiloBadgeDia
import com.baboons.vendedorescalle.estiloBadgeDia
import com.baboons.vendedorescalle.etiquetaChipDia
import com.baboons.vendedorescalle.moverSemana
import com.baboons.vendedorescalle.tituloProyectado
import com.baboons.vendedorescalle.captureVisitFix
import com.baboons.vendedorescalle.comoCliente
import com.baboons.vendedorescalle.dialUrl
import com.baboons.vendedorescalle.direccionVisible
import com.baboons.vendedorescalle.etiquetaGps
import com.baboons.vendedorescalle.etiquetaResultado
import com.baboons.vendedorescalle.filtrarRecorrido
import com.baboons.vendedorescalle.hasLocationPermission
import com.baboons.vendedorescalle.horaVisita
import com.baboons.vendedorescalle.isValidMapCoordinate
import com.baboons.vendedorescalle.latitudVisible
import com.baboons.vendedorescalle.longitudVisible
import com.baboons.vendedorescalle.mapsUrl
import com.baboons.vendedorescalle.nombreVisible
import com.baboons.vendedorescalle.percentLabel
import com.baboons.vendedorescalle.puedeConfirmarVisita
import com.baboons.vendedorescalle.resumenVisible
import com.baboons.vendedorescalle.telefonoVisible
import com.baboons.vendedorescalle.textoGpsVisita
import com.baboons.vendedorescalle.ui.components.EmptyState
import com.baboons.vendedorescalle.ui.components.ErrorBanner
import com.baboons.vendedorescalle.ui.components.StatusPill
import com.baboons.vendedorescalle.ui.theme.LogicaAccent
import com.baboons.vendedorescalle.ui.theme.SemaforoRojo
import com.baboons.vendedorescalle.ui.theme.SemaforoVerde
import com.baboons.vendedorescalle.whatsAppUrl
import java.time.LocalDate
import java.util.UUID

@Composable
fun PlanScreen(
    customers: List<SellerCustomer>,
    plan: List<PlanEntry>,
    proyectado: ProyectadoDia,
    planError: String?,
    planStamp: Int,
    requiereGps: Boolean,
    open: Boolean,
    pending: Boolean,
    busy: Boolean,
    fechaSeleccionada: LocalDate,
    hoy: LocalDate,
    conteosSemana: Map<String, Int>,
    soloLectura: Boolean,
    avisoSinZona: Boolean,
    cargando: Boolean,
    onElegirFecha: (LocalDate) -> Unit,
    onVisit: (PlanEntry, String, String, LocationFix?, String) -> Unit,
    onRetryVisit: (PlanEntry) -> Unit,
    onSave: (Map<Long, Double>) -> Unit,
    onRefresh: () -> Unit,
    onAddException: (Long, String) -> Unit,
    onSearchCustomers: (String, (List<SellerCustomer>) -> Unit) -> Unit,
    onOpenCustomer: (SellerCustomer) -> Unit,
    onVerify: (SellerCustomer) -> Unit,
    onRequestLocation: (onReady: () -> Unit) -> Unit = { it() },
    onMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val selected = remember { mutableStateMapOf<Long, Double>() }
    var modo by remember { mutableStateOf(PlanModo.RECORRIDO) }
    var modoElegido by remember { mutableStateOf(false) }
    var filtro by remember { mutableStateOf(FiltroRecorrido.TODOS) }
    var visitTarget by remember { mutableStateOf<PlanEntry?>(null) }
    var visitResult by remember { mutableStateOf("visitado") }
    var visitNotes by remember { mutableStateOf("") }
    var visitKey by remember { mutableStateOf("") }
    var gpsFix by remember { mutableStateOf<LocationFix?>(null) }
    var buscandoGps by remember { mutableStateOf(false) }
    var gpsToken by remember { mutableIntStateOf(0) }
    var exceptionDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf(listOf<SellerCustomer>()) }
    var chosenCustomer by remember { mutableStateOf<SellerCustomer?>(null) }
    var exceptionReason by remember { mutableStateOf("") }
    val resumen = resumenVisible(proyectado.resumen, plan)
    val recorrido = filtrarRecorrido(plan, filtro)
    val controles = controlesProyectado(esHoy = !soloLectura)
    val modoVisible = if (controles.muestraArmar) modo else PlanModo.RECORRIDO

    LaunchedEffect(plan.isEmpty(), planError, soloLectura) {
        if (!controles.muestraArmar) {
            modo = PlanModo.RECORRIDO
            return@LaunchedEffect
        }
        if (!modoElegido) {
            modo = if (plan.isEmpty() && planError == null && !avisoSinZona) PlanModo.ARMAR else PlanModo.RECORRIDO
        }
    }
    LaunchedEffect(planStamp) {
        selected.clear()
        plan.forEach { selected[it.customerId] = it.estimatedAmount }
    }
    LaunchedEffect(visitTarget?.customerId, gpsToken) {
        val target = visitTarget ?: return@LaunchedEffect
        gpsFix = null
        if (!hasLocationPermission(context)) {
            buscandoGps = false
            return@LaunchedEffect
        }
        buscandoGps = true
        val fix = captureVisitFix(context)
        if (visitTarget?.customerId != target.customerId) return@LaunchedEffect
        gpsFix = fix
        buscandoGps = false
    }

    fun abrir(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            onMessage("No hay una app para abrir ese enlace.")
        }
    }

    fun abrirVisita(entry: PlanEntry) {
        visitKey = UUID.randomUUID().toString()
        visitResult = "visitado"
        visitNotes = ""
        gpsFix = null
        visitTarget = entry
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        SelectorSemana(
            fecha = fechaSeleccionada,
            conteos = conteosSemana,
            onElegir = onElegirFecha,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            tituloProyectado(fechaSeleccionada, hoy),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            when {
                soloLectura -> "Recorrido de solo lectura"
                modoVisible == PlanModo.RECORRIDO -> "Recorrido del proyectado guardado, en orden"
                else -> "Elegí los clientes de tu zona y el importe estimado"
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )
        if (!planError.isNullOrBlank() && !avisoSinZona) {
            ErrorBanner(planError, Modifier.padding(bottom = 8.dp))
        }
        if (controles.muestraArmar) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                FilterChip(
                    selected = modo == PlanModo.RECORRIDO,
                    onClick = { modoElegido = true; modo = PlanModo.RECORRIDO },
                    label = { Text("Recorrido") }
                )
                FilterChip(
                    selected = modo == PlanModo.ARMAR,
                    onClick = { modoElegido = true; modo = PlanModo.ARMAR },
                    label = { Text("Armar") }
                )
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (modoVisible == PlanModo.RECORRIDO) {
                if (plan.isNotEmpty()) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "${resumen.visitados} / ${resumen.total} visitados",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                LinearProgressIndicator(
                                    progress = { (resumen.cumplimientoPct / 100.0).toFloat().coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(8.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Text(
                                    "${resumen.cumplimientoPct.percentLabel()} de cumplimiento",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (proyectado.prospectos.isNotEmpty()) {
                                    Text(
                                        "Potenciales: ${proyectado.prospectos.size}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FiltroRecorrido.entries.forEach { option ->
                                val count = when (option) {
                                    FiltroRecorrido.TODOS -> plan.size
                                    FiltroRecorrido.PENDIENTES -> plan.count { !it.visited }
                                    FiltroRecorrido.VISITADOS -> plan.count { it.visited }
                                }
                                FilterChip(
                                    selected = filtro == option,
                                    onClick = { filtro = option },
                                    label = { Text("${option.etiqueta} ($count)") }
                                )
                            }
                        }
                    }
                }
                when {
                    avisoSinZona && plan.isEmpty() -> item {
                        EmptyState("Sin zona asignada", AVISO_SIN_ZONA_ASIGNADA, Icons.Outlined.Route)
                    }
                    cargando && plan.isEmpty() && planError.isNullOrBlank() -> item {
                        EmptyState("Cargando recorrido", "Estamos trayendo los clientes de este día.", Icons.Outlined.Route)
                    }
                    !planError.isNullOrBlank() && plan.isEmpty() -> item {
                        EmptyState("No se pudo cargar el proyectado", planError, Icons.Outlined.Route)
                    }
                    plan.isEmpty() -> item {
                        Column {
                            EmptyState(
                                if (soloLectura) "Sin proyectado para este día" else "Sin proyectado para hoy",
                                avisoProyectadoVacio(proyectado.sinGuardar, soloLectura),
                                Icons.Outlined.Route
                            )
                            if (controles.muestraArmar) {
                                OutlinedButton(
                                    onClick = { modoElegido = true; modo = PlanModo.ARMAR },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = MaterialTheme.shapes.medium
                                ) { Text("Armar proyectado") }
                            }
                        }
                    }
                    recorrido.isEmpty() -> item {
                        EmptyState("Nada en este filtro", "Probá con Todos para ver el recorrido completo.", Icons.Outlined.Group)
                    }
                    else -> items(recorrido, key = { it.customerId }) { entry ->
                        RecorridoCard(
                            entry = entry,
                            customers = customers,
                            permiteRegistrar = controles.permiteRegistrarVisita,
                            registrarHabilitado = open && !pending,
                            onOpen = { abrir(it) },
                            onOpenCustomer = onOpenCustomer,
                            onVerify = onVerify,
                            onVisit = { abrirVisita(entry) },
                            onRetry = { onRetryVisit(entry) }
                        )
                    }
                }
                if (proyectado.prospectos.isNotEmpty() && filtro != FiltroRecorrido.PENDIENTES) {
                    items(proyectado.prospectos.size) { index ->
                        PotencialCard(proyectado.prospectos[index])
                    }
                }
            } else {
                when {
                    !open -> item { EmptyState("Comenza la jornada", "Para armar el proyectado y registrar visitas tenes que iniciar la jornada.", Icons.Outlined.Schedule) }
                    pending -> item { EmptyState("Mensajes pendientes", "Primero lee y acepta los mensajes obligatorios en Jornada.", Icons.Outlined.Lock) }
                    customers.isEmpty() -> item { EmptyState("Sin clientes para hoy", "No hay clientes asignados. Podes agregar una excepcion o actualizar la lista.", Icons.Outlined.Group) }
                    else -> items(customers, key = { it.id }) { customer ->
                        val amount = selected[customer.id]
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(amount != null, { checked -> if (checked) selected[customer.id] = 0.0 else selected.remove(customer.id) })
                                Column(Modifier.weight(1f)) {
                                    Text(customer.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                                    if (customer.address.isNotBlank()) {
                                        Text(customer.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(onClick = { onOpenCustomer(customer) }) { Text("Ver ficha") }
                                        TextButton(onClick = { onVerify(customer) }) { Text("Verificar datos") }
                                    }
                                }
                                if (amount != null) {
                                    OutlinedTextField(
                                        amount.takeIf { it > 0 }?.toString().orEmpty(),
                                        { raw -> selected[customer.id] = raw.toDoubleOrNull() ?: 0.0 },
                                        Modifier.width(110.dp),
                                        label = { Text("Estimado") },
                                        singleLine = true,
                                        shape = MaterialTheme.shapes.small,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (controles.muestraExcepcion) {
                OutlinedButton(
                    onClick = {
                        exceptionDialog = true; searchQuery = ""; searchResults = emptyList(); chosenCustomer = null; exceptionReason = ""
                    },
                    enabled = open && !pending,
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) { Text("+ Excepcion", maxLines = 1, softWrap = false) }
            }
            OutlinedButton(
                onClick = onRefresh,
                modifier = Modifier.size(52.dp),
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(0.dp)
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Actualizar", modifier = Modifier.size(22.dp))
            }
            if (controles.muestraGuardar) {
                Button(
                    onClick = { onSave(selected.toMap()) },
                    enabled = open && !pending && selected.isNotEmpty() && !busy,
                    modifier = Modifier.height(52.dp),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = "Guardar", modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(selected.size.toString(), maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    if (exceptionDialog) {
        AlertDialog(
            onDismissRequest = { exceptionDialog = false },
            title = { Text("Cliente fuera de zona") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (chosenCustomer == null) {
                        OutlinedTextField(searchQuery, { searchQuery = it }, label = { Text("Buscar nombre o direccion") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small)
                        Button(
                            onClick = { if (searchQuery.trim().length >= 2) onSearchCustomers(searchQuery.trim()) { searchResults = it } },
                            enabled = searchQuery.trim().length >= 2,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = MaterialTheme.shapes.medium
                        ) { Text("Buscar") }
                        if (searchResults.isEmpty() && searchQuery.length >= 2) {
                            Text("Sin coincidencias", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        searchResults.forEach { c ->
                            Card(modifier = Modifier.fillMaxWidth().clickable { chosenCustomer = c }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(Modifier.padding(10.dp)) {
                                    Text(c.name, fontWeight = FontWeight.Bold)
                                    if (c.address.isNotBlank()) {
                                        Text(c.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    } else {
                        Text("Seleccionado: ${chosenCustomer!!.name}", fontWeight = FontWeight.Bold)
                        if (chosenCustomer!!.address.isNotBlank()) {
                            Text(chosenCustomer!!.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedTextField(exceptionReason, { exceptionReason = it }, label = { Text("Motivo de la excepcion *") }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small)
                        TextButton(onClick = { chosenCustomer = null }) { Text("Cambiar cliente") }
                    }
                }
            },
            confirmButton = {
                if (chosenCustomer != null) {
                    Button(
                        onClick = {
                            if (exceptionReason.isNotBlank()) {
                                onAddException(chosenCustomer!!.id, exceptionReason.trim())
                                exceptionDialog = false
                            }
                        },
                        enabled = exceptionReason.isNotBlank()
                    ) { Text("Agregar") }
                }
            },
            dismissButton = { TextButton(onClick = { exceptionDialog = false }) { Text("Cancelar") } }
        )
    }

    visitTarget?.let { entry ->
        val permiso = hasLocationPermission(context)
        val gpsTexto = textoGpsVisita(gpsFix?.accuracyMeters, buscandoGps, permiso, requiereGps)
        val puede = visitKey.isNotBlank() && puedeConfirmarVisita(requiereGps, gpsFix != null) && (!requiereGps || !buscandoGps)
        AlertDialog(
            onDismissRequest = { visitTarget = null },
            title = { Text("Registrar visita") },
            text = {
                Column(
                    Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(entry.nombreVisible(customers), fontWeight = FontWeight.SemiBold)
                    Text(
                        gpsTexto,
                        color = if (gpsFix != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (!permiso) {
                        TextButton(onClick = { onRequestLocation { gpsToken++ } }) { Text("Habilitar ubicación") }
                    } else if (gpsFix == null && !buscandoGps) {
                        TextButton(onClick = { gpsToken++ }) { Text("Reintentar GPS") }
                    }
                    RESULTADOS_VISITA.forEach { (value, label) ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { visitResult = value }) {
                            RadioButton(selected = visitResult == value, onClick = { visitResult = value })
                            Text(label)
                        }
                    }
                    OutlinedTextField(
                        visitNotes,
                        { if (it.length <= 2000) visitNotes = it },
                        label = { Text("Observaciones (opcional)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val key = visitKey.ifBlank { UUID.randomUUID().toString().also { visitKey = it } }
                        onVisit(entry, visitResult, visitNotes.trim(), gpsFix, key)
                        visitTarget = null
                    },
                    enabled = puede
                ) { Text("Confirmar visita") }
            },
            dismissButton = { TextButton(onClick = { visitTarget = null }) { Text("Cancelar") } }
        )
    }
}

/** Potencial registrado como visita del día: solo lectura, sin botones de venta. */
@Composable
private fun PotencialCard(prospecto: ProspectoVisitado) {
    Card(
        border = BorderStroke(1.5.dp, SemaforoVerde),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Text(
            prospecto.etiqueta(),
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun RecorridoCard(
    entry: PlanEntry,
    customers: List<SellerCustomer>,
    permiteRegistrar: Boolean,
    registrarHabilitado: Boolean,
    onOpen: (String) -> Unit,
    onOpenCustomer: (SellerCustomer) -> Unit,
    onVerify: (SellerCustomer) -> Unit,
    onVisit: () -> Unit,
    onRetry: () -> Unit
) {
    val cliente = entry.comoCliente(customers)
    val phone = entry.telefonoVisible(customers)
    val latitude = entry.latitudVisible(customers)
    val longitude = entry.longitudVisible(customers)
    val border = when {
        entry.syncStatus == "FAILED" -> SemaforoRojo
        entry.visited -> SemaforoVerde
        else -> LogicaAccent
    }
    val estado = when {
        entry.visited -> "Visitado"
        entry.exception -> "Excepción"
        else -> "Pendiente"
    }
    val meta = listOf(entry.direccionVisible(customers), phone).filter { it.isNotBlank() }.joinToString(" · ")
    val detalle = buildList {
        if (entry.syncStatus == "PENDING") add("Por enviar")
        if (entry.visited) {
            entry.lastVisit?.visitadoEn?.let { horaVisita(it) }?.takeIf { it.isNotBlank() }?.let { add(it) }
            entry.lastVisit?.resultado?.takeIf { it.isNotBlank() }?.let { add(etiquetaResultado(it)) }
            if (entry.syncStatus != "PENDING") etiquetaGps(entry.lastVisit?.enRangoGps)?.let { add(it) }
            entry.lastVisit?.observaciones?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
    }.joinToString(" · ")
    val llamar = dialUrl(phone)
    val whatsApp = whatsAppUrl(phone)
    val maps = if (latitude != null && longitude != null && isValidMapCoordinate(latitude, longitude)) {
        mapsUrl(latitude, longitude)
    } else {
        null
    }
    var menuAbierto by remember { mutableStateOf(false) }
    Card(
        border = BorderStroke(1.5.dp, border),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${entry.order + 1}. ${entry.nombreVisible(customers)}",
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                StatusPill(estado, active = entry.visited)
            }
            if (meta.isNotBlank()) {
                Text(
                    meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (detalle.isNotBlank()) {
                Text(
                    detalle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (entry.syncStatus == "FAILED" && !entry.syncError.isNullOrBlank()) {
                Text(
                    entry.syncError.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (llamar != null) {
                    AccionIcono(Icons.Outlined.Phone, "Llamar") { onOpen(llamar) }
                }
                if (whatsApp != null) {
                    AccionIcono(Icons.AutoMirrored.Outlined.Chat, "WhatsApp", Color(0xFF128C7E)) { onOpen(whatsApp) }
                }
                AccionIcono(Icons.AutoMirrored.Outlined.Article, "Ver ficha") { onOpenCustomer(cliente) }
                Box {
                    AccionIcono(Icons.Outlined.MoreVert, "Más acciones") { menuAbierto = true }
                    DropdownMenu(expanded = menuAbierto, onDismissRequest = { menuAbierto = false }) {
                        DropdownMenuItem(
                            text = { Text("Verificar datos") },
                            onClick = {
                                menuAbierto = false
                                onVerify(cliente)
                            }
                        )
                        if (maps != null) {
                            DropdownMenuItem(
                                text = { Text("Maps") },
                                onClick = {
                                    menuAbierto = false
                                    onOpen(maps)
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (permiteRegistrar && !entry.visited && entry.syncStatus != "FAILED") {
                    AccionPrincipal(
                        "Registrar visita",
                        enabled = registrarHabilitado && entry.syncStatus != "PENDING",
                        onClick = onVisit
                    )
                }
                if (permiteRegistrar && entry.syncStatus == "FAILED") {
                    AccionPrincipal("Reintentar", enabled = registrarHabilitado, onClick = onRetry)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccionIcono(
    icon: ImageVector,
    descripcion: String,
    tint: Color = Color.Unspecified,
    onClick: () -> Unit
) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
            Icon(icon, contentDescription = descripcion, modifier = Modifier.size(18.dp), tint = tint)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccionPrincipal(texto: String, enabled: Boolean, onClick: () -> Unit) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.height(32.dp),
            shape = MaterialTheme.shapes.small,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
        ) {
            Text(texto, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun SelectorSemana(
    fecha: LocalDate,
    conteos: Map<String, Int>,
    onElegir: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val dias = diasDeSemana(fecha)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onElegir(moverSemana(fecha, -1)) }, modifier = Modifier.size(40.dp)) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Semana anterior")
        }
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            dias.forEach { dia ->
                val total = conteos[dia.toString()]
                FilterChip(
                    selected = dia == fecha,
                    onClick = { onElegir(dia) },
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                etiquetaChipDia(dia),
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelMedium
                            )
                            when (estiloBadgeDia(total)) {
                                EstiloBadgeDia.AZUL -> GlobitoClientes(total ?: 0, azul = true)
                                EstiloBadgeDia.GRIS -> GlobitoClientes(total ?: 0, azul = false)
                                EstiloBadgeDia.OCULTO -> Unit
                            }
                        }
                    }
                )
            }
        }
        IconButton(onClick = { onElegir(moverSemana(fecha, 1)) }, modifier = Modifier.size(40.dp)) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Semana siguiente")
        }
    }
}

@Composable
private fun GlobitoClientes(cantidad: Int, azul: Boolean) {
    val fondo = if (azul) LogicaAccent else Color(0xFF8A9096)
    Box(
        modifier = Modifier
            .height(18.dp)
            .widthIn(min = 18.dp)
            .background(fondo, CircleShape)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            cantidad.toString(),
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}
