package com.agendapp.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

class EstadoSyncTest {
    private val hoy = LocalDate.of(2026, 12, 14)
    private val zona = ZoneOffset.ofHours(-3)
    private val hoy2241 = OffsetDateTime.of(2026, 12, 14, 22, 41, 5, 0, zona)
    private val ayer = OffsetDateTime.of(2026, 12, 13, 9, 5, 0, 0, zona)

    @Test
    fun alDiaMuestraLaHoraDeLaUltima() {
        val e = EstadoSync(ultimaSincronizacion = hoy2241)
        assertEquals("Sincronizado 22:41", e.resumen(hoy))
        assertEquals(EstadoSync.Nivel.AL_DIA, e.nivel)
        assertEquals("Sincronizado 13/12 09:05", EstadoSync(ultimaSincronizacion = ayer).resumen(hoy))
    }

    @Test
    fun pendientesYSinConexion() {
        assertEquals("2 sin enviar", EstadoSync(pendientes = 2, ultimaSincronizacion = hoy2241).resumen(hoy))
        assertEquals(EstadoSync.Nivel.PENDIENTE, EstadoSync(pendientes = 2, ultimaSincronizacion = hoy2241).nivel)
        val sinRed = EstadoSync(pendientes = 2, sinConexion = true)
        assertEquals("2 sin enviar · sin conexión", sinRed.resumen(hoy))
        assertEquals(EstadoSync.Nivel.PROBLEMA, sinRed.nivel)
        assertEquals("Sin conexión", EstadoSync(sinConexion = true).resumen(hoy))
    }

    @Test
    fun errorYSincronizando() {
        assertEquals("Error al sincronizar", EstadoSync(error = "Error del servidor (500).").resumen(hoy))
        assertEquals("1 sin enviar · error al sincronizar", EstadoSync(pendientes = 1, error = "x").resumen(hoy))
        assertEquals("Sincronizando…", EstadoSync(sincronizando = true, pendientes = 3, sinConexion = true).resumen(hoy))
        assertEquals("Sin sincronizar todavía", EstadoSync().resumen(hoy))
    }

    @Test
    fun detalleExplicaLoQueFalta() {
        val d = EstadoSync(pendientes = 3, ultimaSincronizacion = ayer, sinConexion = true).detalle(hoy)
        assertEquals("3 movimientos todavía no llegaron al servidor.", d[0])
        assertEquals("Última sincronización: 13/12 09:05.", d[1])
        assertTrue(d[2].startsWith("El último intento no tuvo conexión"))
        val ok = EstadoSync(ultimaSincronizacion = hoy2241).detalle(hoy)
        assertEquals(listOf("Todo lo que registraste ya está en el servidor.", "Última sincronización: 22:41."), ok)
        assertEquals("1 movimiento todavía no llegó al servidor.", EstadoSync(pendientes = 1).detalle(hoy)[0])
    }
}
