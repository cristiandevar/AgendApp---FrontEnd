package com.agendapp.dominio

import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

/**
 * Lo que la libreta muestra del estado de la sincronización (entrega 4c), debajo de la
 * barra superior. Se arma con:
 * - [sincronizando]: hay una sincronización en curso (botón, inmediata o periódica);
 * - [pendientes]: operaciones en la cola que el servidor todavía no aceptó;
 * - [ultimaSincronizacion]: última vez que se bajaron datos del servidor;
 * - [error] / [sinConexion]: cómo terminó el último intento (null/false si salió bien).
 */
data class EstadoSync(
    val sincronizando: Boolean = false,
    val pendientes: Int = 0,
    val ultimaSincronizacion: OffsetDateTime? = null,
    val error: String? = null,
    val sinConexion: Boolean = false,
) {
    enum class Nivel { AL_DIA, PENDIENTE, PROBLEMA }

    /** Color del indicador: al día, con cosas por enviar, o sin conexión / con error. */
    val nivel: Nivel
        get() = when {
            sinConexion || error != null -> Nivel.PROBLEMA
            pendientes > 0 || sincronizando || ultimaSincronizacion == null -> Nivel.PENDIENTE
            else -> Nivel.AL_DIA
        }

    /** Texto corto de la barra: "Sincronizado 22:41", "2 sin enviar · sin conexión", ... */
    fun resumen(hoy: LocalDate = LocalDate.now()): String {
        val sinEnviar = if (pendientes > 0) "${pendientes} sin enviar" else null
        return when {
            sincronizando -> "Sincronizando…"
            sinConexion -> listOfNotNull(sinEnviar, "sin conexión").joinToString(" · ").replaceFirstChar { it.uppercase() }
            error != null -> listOfNotNull(sinEnviar, "error al sincronizar").joinToString(" · ").replaceFirstChar { it.uppercase() }
            sinEnviar != null -> sinEnviar.replaceFirstChar { it.uppercase() }
            ultimaSincronizacion != null -> "Sincronizado ${momento(ultimaSincronizacion, hoy)}"
            else -> "Sin sincronizar todavía"
        }
    }

    /** Renglones del detalle que se abre al tocar la barra. */
    fun detalle(hoy: LocalDate = LocalDate.now()): List<String> = buildList {
        add(
            when (pendientes) {
                0 -> "Todo lo que registraste ya está en el servidor."
                1 -> "1 movimiento todavía no llegó al servidor."
                else -> "$pendientes movimientos todavía no llegaron al servidor."
            }
        )
        add(
            ultimaSincronizacion?.let { "Última sincronización: ${momento(it, hoy)}." }
                ?: "Todavía no se sincronizó con el servidor."
        )
        when {
            sinConexion -> add("El último intento no tuvo conexión. Lo pendiente se envía solo cuando vuelva.")
            error != null -> add("El último intento falló: $error")
        }
        if (pendientes > 0 && !sinConexion) add("Lo pendiente se envía solo; también podés sincronizar ahora.")
    }

    companion object {
        private val HORA = DateTimeFormatter.ofPattern("HH:mm")
        private val DIA_HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm")

        /** "22:41" si fue hoy; "13/12 22:41" si fue otro día. */
        fun momento(m: OffsetDateTime, hoy: LocalDate): String =
            if (m.toLocalDate() == hoy) m.format(HORA) else m.format(DIA_HORA)
    }
}
