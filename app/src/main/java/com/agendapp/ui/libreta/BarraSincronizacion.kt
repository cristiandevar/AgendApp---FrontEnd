package com.agendapp.ui.libreta

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.agendapp.dominio.EstadoSync
import com.agendapp.ui.theme.Margen

private val VerdeAlDia = Color(0xFF2E7D4F)
private val AmbarPendiente = Color(0xFFB7791F)

/**
 * Franja debajo de la barra superior con el estado de la sincronización (4c):
 * "Sincronizado 22:41", "2 sin enviar", "Sin conexión", ... Al tocarla se abre el detalle.
 */
@Composable
fun BarraSincronizacion(estado: EstadoSync, alTocar: () -> Unit) {
    val color = when (estado.nivel) {
        EstadoSync.Nivel.AL_DIA -> VerdeAlDia
        EstadoSync.Nivel.PENDIENTE -> AmbarPendiente
        EstadoSync.Nivel.PROBLEMA -> Margen
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClickLabel = "Ver el estado de la sincronización", onClick = alTocar)
            .padding(horizontal = 16.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (estado.sincronizando) {
            CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.5.dp, color = color)
        } else {
            Box(Modifier.size(9.dp).background(color, CircleShape))
        }
        Text(
            estado.resumen(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Detalle de la sincronización, con el botón para sincronizar en el momento. */
@Composable
fun DialogoSincronizacion(estado: EstadoSync, alSincronizar: () -> Unit, alCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Sincronización") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                estado.detalle().forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = alSincronizar, enabled = !estado.sincronizando) { Text("Sincronizar ahora") }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cerrar") } },
    )
}

/**
 * Lo que el servidor no aceptó. Queda hasta que el empleado lo cierra, para que no pase
 * desapercibido: un alta rechazada queda en rojo en la hoja; una anulación o modificación
 * rechazada vuelve a como la tiene el servidor.
 */
@Composable
fun DialogoRechazos(rechazos: List<String>, alCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("El servidor no aceptó algunos cambios") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rechazos.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                Text(
                    "Lo rechazado no cuenta en tu saldo. Si creés que es un error, consultalo con el encargado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text("Entendido") } },
    )
}
