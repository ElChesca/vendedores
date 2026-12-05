package com.baboons.vendedorescalle.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.baboons.vendedorescalle.VentaEmpresa
import com.baboons.vendedorescalle.formatCantidadAr
import com.baboons.vendedorescalle.formatPesosAr
import com.baboons.vendedorescalle.muestraDesgloseEmpresas

/**
 * Desglose por empresa. Si hay una sola, o no hay dato, no dibuja nada:
 * la pantalla queda como antes de que el ERP mande el campo.
 */
@Composable
fun VentasPorEmpresa(
    empresas: List<VentaEmpresa>,
    usarNeto: Boolean,
    modifier: Modifier = Modifier,
    titulo: String = "Vendido por empresa",
    nota: String? = null
) {
    if (!muestraDesgloseEmpresas(empresas)) return
    val monto = { empresa: VentaEmpresa -> empresa.monto(usarNeto) }
    val total = empresas.sumOf { monto(it) }
    val pedidos = empresas.sumOf { it.pedidos }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(titulo, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        if (!nota.isNullOrBlank()) {
            Text(nota, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        empresas.forEach { empresa ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    empresa.nombre,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${formatCantidadAr(empresa.pedidos.toDouble())} ped.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(formatPesosAr(monto(empresa)), style = MaterialTheme.typography.bodyMedium)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Total",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                "${formatCantidadAr(pedidos.toDouble())} ped.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(formatPesosAr(total), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}
