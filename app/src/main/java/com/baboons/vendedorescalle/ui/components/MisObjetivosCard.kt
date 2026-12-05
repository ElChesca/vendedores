package com.baboons.vendedorescalle.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.baboons.vendedorescalle.MENSAJE_ERROR_OBJETIVOS
import com.baboons.vendedorescalle.MisObjetivos
import com.baboons.vendedorescalle.ObjetivoMes
import com.baboons.vendedorescalle.lineasNovedadSync
import com.baboons.vendedorescalle.formatMonthLabel
import com.baboons.vendedorescalle.fuenteObjetivoLabel
import com.baboons.vendedorescalle.mismoDesgloseEmpresas
import com.baboons.vendedorescalle.muestraDesgloseEmpresas
import com.baboons.vendedorescalle.muestraObjetivos
import com.baboons.vendedorescalle.objetivoMuestraPeso
import com.baboons.vendedorescalle.objetivoProgreso
import com.baboons.vendedorescalle.objetivoValoresTexto
import com.baboons.vendedorescalle.percentLabel
import com.baboons.vendedorescalle.ui.theme.semaforoColor

@Composable
fun MisObjetivosDelMes(
    mes: MisObjetivos?,
    expanded: Boolean = false,
    avisoError: Boolean = false,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (avisoError && !muestraObjetivos(mes)) {
        MisObjetivosNoCargados(onRetry, modifier)
        return
    }
    val novedades = lineasNovedadSync(mes?.clientesNuevos, mes?.ultimaActualizacion)
    if (!muestraObjetivos(mes) || mes == null) {
        if (novedades.isNotEmpty()) NovedadesSyncCard(novedades, modifier)
        return
    }
    val stripe = semaforoColor(mes.semaforoGlobal)
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            if (stripe != null) {
                Box(Modifier.width(6.dp).fillMaxHeight().background(stripe))
            }
            Column(
                Modifier.weight(1f).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Mis objetivos del mes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        val periodo = mes.desde.take(7)
                        if (periodo.length == 7) {
                            Text(
                                formatMonthLabel(periodo),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    ScoreBadge(mes.scoreGlobal, mes.semaforoGlobal)
                }
                if (muestraDesgloseEmpresas(mes.ventasPorEmpresa)) {
                    VentasPorEmpresa(
                        empresas = mes.ventasPorEmpresa,
                        usarNeto = false,
                        nota = "Los objetivos se calculan sobre esta suma."
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                mes.objetivos.forEachIndexed { index, objetivo ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    ObjetivoFila(mes, objetivo, expanded)
                }
                if (novedades.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NovedadesSyncLineas(novedades)
                }
            }
        }
    }
}

@Composable
private fun NovedadesSyncCard(lineas: List<String>, modifier: Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            NovedadesSyncLineas(lineas)
        }
    }
}

@Composable
private fun NovedadesSyncLineas(lineas: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        lineas.forEachIndexed { index, linea ->
            val principal = index == 0 && linea.startsWith("Clientes nuevos")
            Text(
                linea,
                style = if (principal) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                color = if (principal) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MisObjetivosNoCargados(onRetry: (() -> Unit)?, modifier: Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                "Mis objetivos del mes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                MENSAJE_ERROR_OBJETIVOS,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (onRetry != null) {
                TextButton(onClick = onRetry, modifier = Modifier.align(Alignment.End)) {
                    Text("Reintentar")
                }
            }
        }
    }
}

@Composable
private fun ScoreBadge(score: Double?, semaforo: String?) {
    val fondo = semaforoColor(semaforo) ?: MaterialTheme.colorScheme.surfaceVariant
    val textoColor = when (semaforo) {
        "amarillo" -> Color(0xFF1A1408)
        "verde", "rojo" -> Color.White
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(horizontalAlignment = Alignment.End) {
        Text(
            "Score",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(shape = MaterialTheme.shapes.small, color = fondo) {
            Text(
                score?.percentLabel() ?: "Sin score",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelLarge,
                color = textoColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ObjetivoFila(mes: MisObjetivos, objetivo: ObjetivoMes, expanded: Boolean) {
    val color = semaforoColor(objetivo.semaforo) ?: MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                objetivo.tituloVisible(),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (objetivoMuestraPeso(objetivo.pesoPct)) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        "Peso ${objetivo.pesoPct.percentLabel()}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
        if (expanded) {
            val tipo = objetivo.tipoNombre
            if (tipo.isNotBlank() && !tipo.equals(objetivo.tituloVisible(), ignoreCase = true)) {
                Text(tipo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LinearProgressIndicator(
                progress = { objetivoProgreso(objetivo.cumplimientoPct) },
                modifier = Modifier.weight(1f).height(8.dp),
                color = color,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )
            Spacer(Modifier.width(8.dp))
            Text(
                objetivo.cumplimientoPct.percentLabel(),
                style = MaterialTheme.typography.labelLarge,
                color = color,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            objetivoValoresTexto(objetivo.valorActual, objetivo.metaValor, objetivo.unidadMedida),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            mes.textoDe(objetivo),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (
            muestraDesgloseEmpresas(objetivo.porEmpresa) &&
            !mismoDesgloseEmpresas(objetivo.porEmpresa, mes.ventasPorEmpresa)
        ) {
            VentasPorEmpresa(
                empresas = objetivo.porEmpresa,
                usarNeto = false,
                titulo = "Por empresa",
                nota = "Este objetivo suma todas las empresas."
            )
        }
        if (expanded) {
            Text(
                "Ritmo esperado ${objetivo.ritmoEsperadoPct.percentLabel()} · Desvío ${objetivo.desvioRitmoPct.percentLabel()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val fuente = fuenteObjetivoLabel(objetivo.fuenteEfectiva)
            if (fuente.isNotBlank()) {
                Text(fuente, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val aviso = objetivo.aviso
        if (!aviso.isNullOrBlank()) {
            Text(aviso, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
