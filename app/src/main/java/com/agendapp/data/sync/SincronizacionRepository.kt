package com.agendapp.data.sync

import androidx.room.withTransaction
import com.agendapp.data.local.AppDatabase
import com.agendapp.data.local.FichajeEntity
import com.agendapp.data.local.OperacionEntity
import com.agendapp.data.local.PagoEntity
import com.agendapp.data.local.RetiroEntity
import com.agendapp.data.remote.ApiService
import com.agendapp.data.remote.BajadaResponse
import com.agendapp.data.remote.FichajeSyncDto
import com.agendapp.data.remote.OperacionDto
import com.agendapp.data.remote.PagoDto
import com.agendapp.data.remote.Resultado
import com.agendapp.data.remote.RetiroSyncDto
import com.agendapp.data.remote.SubidaRequest
import com.agendapp.data.remote.jsonApi
import com.agendapp.data.remote.llamarApi
import com.agendapp.data.repo.CatalogoRepository
import com.agendapp.data.session.SessionStore
import com.agendapp.data.session.Usuario
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.jsonObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

/** Lo que dejó una sincronización completa (subir + bajar). */
data class ResumenSync(
    val enviadas: Int,
    /** Mensajes de las operaciones que el servidor no aceptó, para mostrar al empleado. */
    val rechazos: List<String>,
    /** Hora del servidor − hora del celular (positivo = el celular atrasa). Null si no se subió nada. */
    val desfaseSegundos: Long?,
)

/**
 * Sincronización del empleado con el servidor (Fase 4).
 *
 * 1. SUBIR: manda la cola de operaciones en el orden en que se hicieron.
 *    - Aceptada → se borra de la cola; el movimiento deja de estar pendiente cuando no le
 *      quedan operaciones.
 *    - Alta rechazada → el movimiento queda "rechazado" con el motivo (visible, no cuenta) y
 *      se descartan sus operaciones siguientes.
 *    - Anulación o modificación rechazada → se avisa y se baja todo de nuevo, para volver
 *      a la versión del servidor.
 * 2. BAJAR: catálogo completo y los movimientos propios que cambiaron desde la última
 *    marca. Se adopta la versión del servidor (con la hora corregida si el reloj estaba
 *    desajustado, o lo que corrigió el encargado), salvo en los movimientos que todavía
 *    tienen operaciones en la cola: esos se pisan recién cuando el servidor las acepte.
 *
 * Una sola sincronización a la vez (la del botón, la inmediata y la periódica comparten
 * el candado). Solo se suben las operaciones del usuario logueado.
 */
class SincronizacionRepository(
    private val api: ApiService,
    private val db: AppDatabase,
    private val sesion: SessionStore,
    private val catalogo: CatalogoRepository,
) {
    private val candado = Mutex()

    private val _sincronizando = MutableStateFlow(false)
    val sincronizando: StateFlow<Boolean> = _sincronizando.asStateFlow()

    /** Rechazos de sincronizaciones hechas en segundo plano, todavía no mostrados. */
    private val _avisos = MutableStateFlow<List<String>>(emptyList())
    val avisos: StateFlow<List<String>> = _avisos.asStateFlow()

    fun avisosVistos() = _avisos.update { emptyList() }

    /** Cómo terminó el último intento: null si salió bien (o si todavía no hubo ninguno). */
    private val _ultimoError = MutableStateFlow<Resultado.Error?>(null)
    val ultimoError: StateFlow<Resultado.Error?> = _ultimoError.asStateFlow()

    /** Movimientos del empleado con operaciones que el servidor todavía no aceptó. */
    fun pendientes(empleadoId: Int): Flow<Int> = db.operacionDao().observarCantidad(empleadoId)

    suspend fun sincronizar(): Resultado<ResumenSync> = candado.withLock {
        // Sin sesión (se cerró o venció) o encargado: no hay nada que sincronizar.
        val usuario = sesion.usuario.first()
        if (usuario == null || usuario.esEncargado) return Resultado.Exito(ResumenSync(0, emptyList(), null))
        _sincronizando.value = true
        val resultado = try {
            sincronizarComo(usuario)
        } finally {
            _sincronizando.value = false
        }
        _ultimoError.value = resultado as? Resultado.Error
        resultado
    }

    private suspend fun sincronizarComo(usuario: Usuario): Resultado<ResumenSync> {
        val subida = subir(usuario)
        if (subida is Resultado.Error) return subida
        val s = (subida as Resultado.Exito).valor
        val bajada = bajar(usuario, completa = s.forzarBajadaCompleta)
        // Lo rechazado ya quedó marcado aunque la bajada falle: se avisa igual.
        if (s.rechazos.isNotEmpty()) _avisos.update { it + s.rechazos }
        if (bajada is Resultado.Error) return bajada
        return Resultado.Exito(ResumenSync(s.enviadas, s.rechazos, s.desfase))
    }

    /** Al cerrar sesión: el estado mostrado era del usuario que se va. */
    fun olvidarEstado() {
        _ultimoError.value = null
        _avisos.value = emptyList()
    }

    // ---------- Subir ----------

    private class Subida(
        val enviadas: Int,
        val rechazos: List<String>,
        val desfase: Long?,
        val forzarBajadaCompleta: Boolean,
    )

    private suspend fun subir(usuario: Usuario): Resultado<Subida> {
        val cola = db.operacionDao().deEmpleado(usuario.id)
        val rechazos = mutableListOf<String>()
        var desfase: Long? = null
        var forzarCompleta = false
        var enviadas = 0
        // Altas rechazadas en esta subida: sus operaciones siguientes se descartan sin aviso.
        val altasRechazadas = mutableSetOf<String>()

        for (lote in cola.chunked(OPERACIONES_POR_ENVIO)) {
            val pedido = SubidaRequest(
                enviadoEn = OffsetDateTime.now().toString(),
                operaciones = lote.map { it.aDto() },
            )
            val respuesta = llamarApi { api.subir(pedido) }
            if (respuesta is Resultado.Error) {
                // Lo ya aceptado quedó procesado; el resto se reintenta en la próxima.
                return if (enviadas > 0) Resultado.Exito(Subida(enviadas, rechazos, desfase, forzarCompleta)) else respuesta
            }
            val r = (respuesta as Resultado.Exito).valor
            desfase = r.desfaseRelojSegundos
            val porId = r.resultados.associateBy { it.idOperacion }
            db.withTransaction {
                val tocadas = mutableSetOf<String>()
                for (op in lote) {
                    val res = porId[op.idOperacion] ?: continue // sin respuesta: queda en la cola
                    db.operacionDao().borrar(op.idOperacion)
                    tocadas += op.entidadId
                    enviadas++
                    if (res.estado == Operaciones.ACEPTADA) continue
                    when {
                        op.entidadId in altasRechazadas || estaRechazado(op) -> Unit
                        Operaciones.esAlta(op.tipo) -> {
                            altasRechazadas += op.entidadId
                            rechazos += "${describir(op)} no se registró: ${res.motivo}"
                            marcarRechazado(op, res.motivo)
                            db.operacionDao().borrarDeEntidad(op.entidadId)
                        }
                        else -> {
                            rechazos += "${describir(op)}: no se pudo ${accion(op)}. ${res.motivo}"
                            forzarCompleta = true
                        }
                    }
                }
                for (id in tocadas) {
                    if (db.operacionDao().contarDeEntidad(id) == 0) {
                        db.fichajeDao().marcarSincronizado(id)
                        db.retiroDao().marcarSincronizado(id)
                    }
                }
            }
        }
        return Resultado.Exito(Subida(enviadas, rechazos, desfase, forzarCompleta))
    }

    private suspend fun estaRechazado(op: OperacionEntity): Boolean =
        if (Operaciones.esDeFichaje(op.tipo)) db.fichajeDao().porId(op.entidadId)?.rechazado == true
        else db.retiroDao().porId(op.entidadId)?.rechazado == true

    private suspend fun marcarRechazado(op: OperacionEntity, motivo: String) {
        if (Operaciones.esDeFichaje(op.tipo)) db.fichajeDao().marcarRechazado(op.entidadId, motivo)
        else db.retiroDao().marcarRechazado(op.entidadId, motivo)
    }

    /** "Entrada de las 08:05 del 29/11", "Retiro de 2 × Café de las 10:15 del 29/11". */
    private suspend fun describir(op: OperacionEntity): String {
        if (Operaciones.esDeFichaje(op.tipo)) {
            val f = db.fichajeDao().porId(op.entidadId) ?: return "Un fichaje"
            val tipo = if (f.tipo == "SALIDA") "Salida" else "Entrada"
            return "$tipo de las ${hhmm(f.hora)} del ${ddmm(f.fecha)}"
        }
        val r = db.retiroDao().porId(op.entidadId) ?: return "Un retiro"
        return "Retiro de ${r.cantidad} × ${r.productoNombre} de las ${hhmm(r.hora)} del ${ddmm(r.fecha)}"
    }

    private fun accion(op: OperacionEntity) = when (op.tipo) {
        Operaciones.RETIRO_MODIFICAR -> "modificar (vuelve a como lo tiene el servidor)"
        else -> "anular (vuelve a contar)"
    }

    private fun OperacionEntity.aDto() = OperacionDto(
        idOperacion = idOperacion,
        tipo = tipo,
        momento = momento,
        datos = jsonApi.parseToJsonElement(datos).jsonObject,
    )

    // ---------- Bajar ----------

    private suspend fun bajar(usuario: Usuario, completa: Boolean): Resultado<Unit> {
        val desde = if (completa) null else sesion.marcaSync()
        val respuesta = llamarApi { api.bajar(desde) }
        if (respuesta is Resultado.Error) return respuesta
        val b = (respuesta as Resultado.Exito).valor
        db.withTransaction {
            catalogo.guardar(b.productos, b.parametros, b.feriados, b.tarifas, b.horarios)
            guardarMovimientos(usuario.id, b)
        }
        sesion.guardarMarcaSync(b.marca)
        sesion.marcarDescarga(OffsetDateTime.now().toString())
        return Resultado.Exito(Unit)
    }

    /** Dentro de la transacción: así no se pisa un movimiento que se tocó mientras se bajaba. */
    private suspend fun guardarMovimientos(empleadoId: Int, b: BajadaResponse) {
        val conCambiosLocales = db.operacionDao().entidadesConPendientes().toSet()
        db.fichajeDao().guardarTodos(
            b.fichajes.filter { it.id !in conCambiosLocales }.map { it.aEntidad(empleadoId) }
        )
        db.retiroDao().guardarTodos(
            b.retiros.filter { it.id !in conCambiosLocales }.map { it.aEntidad(empleadoId) }
        )
        val periodos = b.liquidaciones.associate { it.id to (it.desde to it.hasta) }
        db.pagoDao().guardarTodos(b.pagos.map { it.aEntidad(periodos) })
    }

    private fun FichajeSyncDto.aEntidad(empleadoId: Int) = FichajeEntity(
        id = id, empleadoId = empleadoId, fecha = fecha, hora = conSegundos(hora), tipo = tipo, motivo = motivo,
        fueraDeTolerancia = fueraDeTolerancia, anulado = anulado, anuladoEn = anuladoEn, origen = origen,
        corregido = corregido, registradoEn = registradoEn, pendiente = false,
    )

    private fun RetiroSyncDto.aEntidad(empleadoId: Int) = RetiroEntity(
        id = id, empleadoId = empleadoId, fecha = fecha, hora = conSegundos(hora), productoId = producto,
        productoNombre = productoNombre, cantidad = cantidad, precioCosto = precioCosto, anulado = anulado,
        anuladoEn = anuladoEn, origen = origen, corregido = corregido, registradoEn = registradoEn, pendiente = false,
    )

    private fun PagoDto.aEntidad(periodos: Map<String, Pair<String, String>>) = PagoEntity(
        id = id, empleadoId = empleado, fecha = fecha, hora = conSegundos(hora), monto = monto, tipo = tipo,
        descripcion = descripcionPago(tipo, observacion, liquidacionOrigen?.let { periodos[it] }),
        anulado = anulado,
    )

    companion object {
        /** El servidor acepta hasta 500 por envío; se mandan de a menos para no demorar. */
        const val OPERACIONES_POR_ENVIO = 200

        private val HH_MM = DateTimeFormatter.ofPattern("HH:mm")
        private val DD_MM = DateTimeFormatter.ofPattern("dd/MM")

        private fun hhmm(hora: String) = runCatching { LocalTime.parse(hora).format(HH_MM) }.getOrDefault(hora)
        private fun ddmm(fecha: String) = runCatching { LocalDate.parse(fecha).format(DD_MM) }.getOrDefault(fecha)

        /** Las horas se guardan "HH:MM:SS" (los pagos llegan "HH:MM"). */
        fun conSegundos(hora: String) = if (hora.length == 5) "$hora:00" else hora

        /** "Liquidación del 01/11 al 15/11", "Adelanto", con la observación si la hay. */
        fun descripcionPago(tipo: String, observacion: String, periodo: Pair<String, String>?): String {
            val base = when {
                tipo == "LIQUIDACION" && periodo != null -> "Liquidación del ${ddmm(periodo.first)} al ${ddmm(periodo.second)}"
                tipo == "LIQUIDACION" -> "Pago de liquidación"
                else -> "Adelanto"
            }
            val obs = observacion.trim()
            return if (obs.isEmpty()) base else "$base · $obs"
        }
    }
}
