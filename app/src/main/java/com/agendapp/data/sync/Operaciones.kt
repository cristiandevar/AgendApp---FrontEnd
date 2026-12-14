package com.agendapp.data.sync

import com.agendapp.data.local.FichajeEntity
import com.agendapp.data.local.OperacionEntity
import com.agendapp.data.local.RetiroEntity
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

/**
 * Arma las operaciones de la cola tal como las espera POST /api/sync/subir/
 * (ver docs/desarrollo/api.md del backend). Cada una lleva un id propio: si el envío
 * se corta y se reenvía, el servidor devuelve el mismo resultado sin aplicarla dos veces.
 */
object Operaciones {
    const val FICHAJE_ALTA = "FICHAJE_ALTA"
    const val FICHAJE_ANULAR = "FICHAJE_ANULAR"
    const val RETIRO_ALTA = "RETIRO_ALTA"
    const val RETIRO_MODIFICAR = "RETIRO_MODIFICAR"
    const val RETIRO_ANULAR = "RETIRO_ANULAR"

    const val ACEPTADA = "ACEPTADA"
    const val RECHAZADA = "RECHAZADA"

    fun esAlta(tipo: String) = tipo == FICHAJE_ALTA || tipo == RETIRO_ALTA
    fun esDeFichaje(tipo: String) = tipo.startsWith("FICHAJE_")

    private fun nueva(tipo: String, empleadoId: Int, entidadId: String, momento: String, datos: String) =
        OperacionEntity(
            idOperacion = UUID.randomUUID().toString(),
            empleadoId = empleadoId,
            tipo = tipo,
            entidadId = entidadId,
            momento = momento,
            datos = datos,
        )

    /** El momento es el de tocar Aceptar (registradoEn): desde ahí corre el plazo. */
    fun altaFichaje(f: FichajeEntity) = nueva(
        FICHAJE_ALTA, f.empleadoId, f.id, f.registradoEn,
        buildJsonObject {
            put("id", f.id)
            put("fecha", f.fecha)
            put("hora", f.hora)
            put("tipo", f.tipo)
            put("motivo", f.motivo)
        }.toString(),
    )

    fun anularFichaje(f: FichajeEntity, momento: String) = nueva(
        FICHAJE_ANULAR, f.empleadoId, f.id, momento, buildJsonObject { put("id", f.id) }.toString(),
    )

    fun altaRetiro(r: RetiroEntity) = nueva(
        RETIRO_ALTA, r.empleadoId, r.id, r.registradoEn,
        buildJsonObject {
            put("id", r.id)
            put("fecha", r.fecha)
            put("hora", r.hora)
            put("producto", r.productoId)
            put("cantidad", r.cantidad)
        }.toString(),
    )

    /** Con el producto y la cantidad nuevos (el precio lo congela el servidor). */
    fun modificarRetiro(r: RetiroEntity, momento: String) = nueva(
        RETIRO_MODIFICAR, r.empleadoId, r.id, momento,
        buildJsonObject {
            put("id", r.id)
            put("producto", r.productoId)
            put("cantidad", r.cantidad)
        }.toString(),
    )

    fun anularRetiro(r: RetiroEntity, momento: String) = nueva(
        RETIRO_ANULAR, r.empleadoId, r.id, momento, buildJsonObject { put("id", r.id) }.toString(),
    )
}
