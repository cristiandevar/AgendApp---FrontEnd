package com.agendapp

import com.agendapp.data.local.FichajeEntity
import com.agendapp.data.local.RetiroEntity
import com.agendapp.data.remote.BajadaResponse
import com.agendapp.data.remote.OperacionDto
import com.agendapp.data.remote.SubidaRequest
import com.agendapp.data.remote.SubidaResponse
import com.agendapp.data.remote.jsonApi
import com.agendapp.data.sync.Operaciones
import com.agendapp.data.sync.SincronizacionRepository
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

/** Pedidos y respuestas de /api/sync/ (capturadas del backend de la Fase 4a con seed_agenda). */
class SincronizacionDtosTest {

    private val fichaje = FichajeEntity(
        id = "1bb8166d-b2f5-4552-922d-bdaea976a6c9", empleadoId = 2, fecha = "2026-11-30", hora = "00:26:00",
        tipo = "ENTRADA", motivo = "Prueba app", registradoEn = "2026-11-30T00:26:50.974-03:00",
    )
    private val retiro = RetiroEntity(
        id = "7e3f621a-c667-469a-b8c0-4534a67c0387", empleadoId = 2, fecha = "2026-11-30", hora = "00:26:00",
        productoId = "0d302e7b-254e-4900-b093-6b9263e2da82", productoNombre = "Alfajor", cantidad = 1,
        precioCosto = BigDecimal("700"), registradoEn = "2026-11-30T00:26:50.974-03:00",
    )

    @Test
    fun operacionesConLosDatosQueEsperaElServidor() {
        val alta = Operaciones.altaFichaje(fichaje)
        assertEquals(Operaciones.FICHAJE_ALTA, alta.tipo)
        assertEquals(fichaje.id, alta.entidadId)
        assertEquals(fichaje.registradoEn, alta.momento) // el plazo corre desde el alta
        val datos = jsonApi.parseToJsonElement(alta.datos).jsonObject
        assertEquals(setOf("id", "fecha", "hora", "tipo", "motivo"), datos.keys)
        assertEquals("00:26:00", datos["hora"]!!.jsonPrimitive.content)

        val modificar = Operaciones.modificarRetiro(retiro.copy(cantidad = 2), "2026-11-30T00:28:00-03:00")
        val d = jsonApi.parseToJsonElement(modificar.datos).jsonObject
        assertEquals(setOf("id", "producto", "cantidad"), d.keys)
        assertEquals(2, d["cantidad"]!!.jsonPrimitive.int)

        val anular = Operaciones.anularRetiro(retiro, "2026-11-30T00:29:00-03:00")
        assertEquals(setOf("id"), jsonApi.parseToJsonElement(anular.datos).jsonObject.keys)
        assertTrue(Operaciones.esAlta(Operaciones.RETIRO_ALTA))
        assertFalse(Operaciones.esAlta(Operaciones.RETIRO_ANULAR))
        // Cada operación tiene su propio id (el servidor las reconoce si se reenvían).
        assertTrue(alta.idOperacion != Operaciones.altaFichaje(fichaje).idOperacion)
    }

    @Test
    fun pedidoDeSubida() {
        val op = Operaciones.altaRetiro(retiro)
        val pedido = SubidaRequest(
            enviadoEn = "2026-11-30T00:26:51.000-03:00",
            operaciones = listOf(
                OperacionDto(op.idOperacion, op.tipo, op.momento, jsonApi.parseToJsonElement(op.datos).jsonObject),
            ),
        )
        val json = jsonApi.parseToJsonElement(jsonApi.encodeToString(pedido)).jsonObject
        assertEquals(setOf("enviado_en", "operaciones"), json.keys)
        val enviada = json["operaciones"]!!.toString()
        assertTrue(enviada.contains("\"id_operacion\":\"${op.idOperacion}\""))
        assertTrue(enviada.contains("\"producto\":\"0d302e7b-254e-4900-b093-6b9263e2da82\""))
    }

    @Test
    fun respuestaDeSubida() {
        val json = """{"servidor_en":"2026-11-30T00:26:50.978753-03:00","desfase_reloj_segundos":0,"resultados":[{"id_operacion":"d4c7222c-9a5f-4994-a7c9-a4573c31ae38","estado":"ACEPTADA","motivo":""},{"id_operacion":"69868724-4ef7-480e-bd50-0b1cbe88eeab","estado":"RECHAZADA","motivo":"Supera el máximo diario de Alfajor (2). Ya retiró 1 hoy; puede retirar hasta 1 más."}]}"""
        val r = jsonApi.decodeFromString<SubidaResponse>(json)
        assertEquals(0L, r.desfaseRelojSegundos)
        assertEquals(Operaciones.ACEPTADA, r.resultados[0].estado)
        assertEquals(Operaciones.RECHAZADA, r.resultados[1].estado)
        assertTrue(r.resultados[1].motivo.startsWith("Supera el máximo diario"))
    }

    @Test
    fun respuestaDeBajada() {
        val json = """{"marca": "2026-11-30T00:26:51.029338-03:00", "completo": true, "productos": [{"id": "db712e81-54a1-4ccb-9da6-6c39294b644f", "nombre": "Agua mineral 500 ml", "precio_costo": 600.0, "max_diario": 2, "codigo_barra": "AGENDAPP-0001", "activo": true, "actualizado": "2026-11-30T00:26:26.555579-03:00"}], "parametros": [{"clave": "anulacion_fichaje_minutos", "descripcion": "Plazo del empleado para anular fichajes y modificar/anular retiros (minutos)", "valor": 10.0, "actualizado": "2026-11-30T00:26:26.541293-03:00"}], "feriados": [{"id": "b3a35d96-2f1a-47ed-8f4a-a702045a84a2", "fecha": "2026-12-08", "descripcion": "Inmaculada Concepción de María", "multiplicador": 2.0, "es_modificable": true, "actualizado": "2026-11-30T00:26:26.548629-03:00"}], "tarifas": [{"id": "fe74feb5-83ef-445d-9a62-4026838cf5a6", "empleado": 2, "empleado_nombre": "Ana Pérez", "monto": 2500.0, "vigente_desde": "2026-01-01", "es_modificable": false, "actualizado": "2026-11-30T00:26:26.560518-03:00"}], "horarios": [{"id": "818635de-be37-43ef-8bfe-8967c3e5a8f0", "empleado": 2, "empleado_nombre": "Ana Pérez", "fecha": "2026-11-23", "hora_inicio": "08:00:00", "hora_fin": "12:00:00", "actualizado": "2026-11-30T00:26:26.561913-03:00"}], "fichajes": [{"id": "1bb8166d-b2f5-4552-922d-bdaea976a6c9", "fecha": "2026-11-30", "hora": "00:26:00", "tipo": "ENTRADA", "motivo": "Prueba app", "fuera_de_tolerancia": true, "anulado": false, "anulado_en": null, "origen": "EMPLEADO", "corregido": false, "registrado_en": "2026-11-30T00:26:50.974000-03:00", "actualizado": "2026-11-30T00:26:50.984738-03:00"}], "retiros": [{"id": "7e3f621a-c667-469a-b8c0-4534a67c0387", "fecha": "2026-11-30", "hora": "00:26:00", "producto": "0d302e7b-254e-4900-b093-6b9263e2da82", "producto_nombre": "Alfajor", "cantidad": 1, "precio_costo": 700.0, "anulado": false, "anulado_en": null, "origen": "EMPLEADO", "corregido": false, "registrado_en": "2026-11-30T00:26:50.974000-03:00", "actualizado": "2026-11-30T00:26:51.002581-03:00"}], "pagos": [{"id": "5a804f30-f195-4d33-883d-802c029b7e80", "empleado": 2, "empleado_nombre": "Ana Pérez", "tipo": "ADELANTO", "tipo_descripcion": "Adelanto", "fecha": "2026-11-30", "hora": "00:26", "monto": 5000.0, "observacion": "Para el colectivo", "liquidacion": null, "liquidacion_origen": null, "anulado": false, "anulado_en": null, "motivo_anulacion": "", "registrado_por": 1, "creado_en": "2026-11-30T00:26:59.733032-03:00"}], "liquidaciones": []}"""
        val b = jsonApi.decodeFromString<BajadaResponse>(json)
        assertEquals("2026-11-30T00:26:51.029338-03:00", b.marca)
        assertTrue(b.completo)
        assertEquals("AGENDAPP-0001", b.productos.single().codigoBarra)
        val f = b.fichajes.single()
        assertTrue(f.fueraDeTolerancia)
        assertNull(f.anuladoEn)
        assertEquals("2026-11-30T00:26:50.974000-03:00", f.registradoEn)
        val r = b.retiros.single()
        assertEquals("Alfajor", r.productoNombre)
        assertEquals(0, BigDecimal("700").compareTo(r.precioCosto))
        val p = b.pagos.single()
        assertEquals("ADELANTO", p.tipo)
        assertEquals(0, BigDecimal("5000").compareTo(p.monto))
        assertNull(p.liquidacionOrigen)
    }

    @Test
    fun descripcionYHoraDeLosPagos() {
        assertEquals("00:26:00", SincronizacionRepository.conSegundos("00:26"))
        assertEquals("08:00:00", SincronizacionRepository.conSegundos("08:00:00"))
        assertEquals("Adelanto · Para el colectivo", SincronizacionRepository.descripcionPago("ADELANTO", "Para el colectivo", null))
        assertEquals("Adelanto", SincronizacionRepository.descripcionPago("ADELANTO", "  ", null))
        assertEquals(
            "Liquidación del 01/11 al 15/11",
            SincronizacionRepository.descripcionPago("LIQUIDACION", "", "2026-11-01" to "2026-11-15"),
        )
        assertEquals("Pago de liquidación", SincronizacionRepository.descripcionPago("LIQUIDACION", "", null))
    }
}
