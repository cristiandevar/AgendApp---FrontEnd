package com.agendapp.dominio

import com.agendapp.dominio.Reglas.ControlFichaje
import com.agendapp.dominio.Reglas.ControlRetiro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * Movimientos rechazados por el servidor al sincronizar (entrega 4b): quedan a la vista
 * con el motivo, pero no cuentan, igual que los anulados.
 */
class RechazadoTest {

    private val dia = LocalDate.of(2026, 10, 5)
    private val zona = ZoneOffset.ofHours(-3)
    private fun h(hh: Int, mm: Int) = LocalTime.of(hh, mm)
    private fun momento(hh: Int, mm: Int) = OffsetDateTime.of(dia, h(hh, mm), zona)
    private val tarifa = listOf(Tarifa(LocalDate.of(2026, 1, 1), BigDecimal("2000")))
    private val horarios = listOf(Horario(dia, h(8, 0), h(12, 0)))
    private val cafe = ProductoDisponible("cafe", "Café", BigDecimal("800"), maxDiario = 2)

    private fun fichaje(id: String, tipo: TipoFichaje, hh: Int, mm: Int, rechazado: Boolean = false) =
        Fichaje(
            id, dia, h(hh, mm), tipo, registradoEn = momento(hh, mm), rechazado = rechazado,
            motivoRechazo = if (rechazado) "No podés fichar en una fecha futura." else null,
        )

    private fun retiro(id: String, cantidad: Int, rechazado: Boolean = false) =
        Retiro(id, dia, h(10, 0), cafe.id, cafe.nombre, cantidad, cafe.precioCosto, registradoEn = momento(10, 0), rechazado = rechazado)

    @Test
    fun vigenteEsNiAnuladoNiRechazado() {
        assertTrue(fichaje("a", TipoFichaje.ENTRADA, 8, 0).vigente)
        assertEquals(false, fichaje("a", TipoFichaje.ENTRADA, 8, 0, rechazado = true).vigente)
        assertEquals(false, fichaje("a", TipoFichaje.ENTRADA, 8, 0).copy(anulado = true).vigente)
        assertEquals(false, retiro("r", 1, rechazado = true).vigente)
    }

    @Test
    fun unaEntradaRechazadaNoAbreTurnoNiSumaHoras() {
        val fichajes = listOf(
            fichaje("e1", TipoFichaje.ENTRADA, 8, 0, rechazado = true),
            fichaje("e2", TipoFichaje.ENTRADA, 9, 0),
            fichaje("s2", TipoFichaje.SALIDA, 12, 0),
        )
        val dia = Calculos.dia(DatosEmpleado(fichajes = fichajes, tarifas = tarifa), this.dia)
        assertEquals(180, dia.minutos) // de 9 a 12: la entrada de las 8 no cuenta
        assertEquals(0, BigDecimal("6000").compareTo(dia.ganado))
    }

    @Test
    fun despuesDeUnaEntradaRechazadaTocaEntradaOtraVez() {
        val fichajes = listOf(fichaje("e1", TipoFichaje.ENTRADA, 8, 0, rechazado = true))
        assertEquals(TipoFichaje.ENTRADA, Reglas.siguienteTipo(fichajes))
        assertNull(Reglas.ultimoFichajeVigente(fichajes))
        val r = Reglas.controlarFichaje(fichajes, horarios, 15, h(8, 5), "") as ControlFichaje.Valido
        assertEquals(TipoFichaje.ENTRADA, r.tipo)
    }

    @Test
    fun unFichajeRechazadoNoSePuedeAnular() {
        val f = fichaje("e1", TipoFichaje.ENTRADA, 8, 0, rechazado = true)
        val impedimento = Reglas.impedimentoParaAnular(f, listOf(f), momento(8, 1), 10)
        assertEquals("El servidor no aceptó este fichaje: no cuenta en la hoja.", impedimento)
    }

    @Test
    fun unRetiroRechazadoNoCuentaNiOcupaElTope() {
        val rechazado = retiro("r1", 2, rechazado = true)
        val datos = DatosEmpleado(retiros = listOf(rechazado), tarifas = tarifa)
        assertEquals(0, BigDecimal.ZERO.compareTo(Calculos.dia(datos, dia).retiros))
        assertEquals(0, Reglas.yaRetirado("cafe", listOf(rechazado), dia))
        // El tope diario de 2 sigue libre.
        assertTrue(Reglas.controlarRetiro("cafe", 2, listOf(cafe), listOf(rechazado), dia, null) is ControlRetiro.Valido)
        assertEquals(
            "El servidor no aceptó este retiro: no cuenta en la hoja.",
            Reglas.impedimentoParaCambiarRetiro(rechazado, momento(10, 1), 10),
        )
    }

    @Test
    fun laHojaMuestraElRechazadoConMotivoYSinMonto() {
        val fichajes = listOf(
            fichaje("e1", TipoFichaje.ENTRADA, 8, 0),
            fichaje("s1", TipoFichaje.SALIDA, 12, 0, rechazado = true),
        )
        val hoja = ArmadoHoja.armar(DatosEmpleado(fichajes = fichajes, tarifas = tarifa, horarios = horarios), dia, dia)
        val salida = hoja.renglones.filterIsInstance<Renglon.Evento>().first { it.id == "s1" }
        assertTrue(salida.rechazado)
        assertEquals("No podés fichar en una fecha futura.", salida.motivoRechazo)
        assertNull(salida.monto)
        // Sin la salida, el turno sigue abierto desde las 8.
        assertEquals(h(8, 0), hoja.trabajandoDesde)
        assertTrue(hoja.resumen.turnoAbierto)
    }
}
