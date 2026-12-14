package com.agendapp.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import java.math.BigDecimal

// Modelos tal cual los devuelve la API de AgendApp - BackEnd (ver README del backend).

@Serializable
data class LoginRequest(val username: String, val password: String)

@Serializable
data class LoginResponse(
    val access: String,
    val refresh: String,
    val usuario: UsuarioDto,
)

@Serializable
data class RefreshRequest(val refresh: String)

@Serializable
data class TokensDto(val access: String, val refresh: String? = null)

@Serializable
data class UsuarioDto(
    val id: Int,
    val username: String,
    @SerialName("first_name") val nombre: String = "",
    @SerialName("last_name") val apellido: String = "",
    @SerialName("nombre_completo") val nombreCompleto: String,
    val rol: String,
    @SerialName("modalidad_liquidacion") val modalidadLiquidacion: String = "DIARIA",
    @SerialName("fecha_alta") val fechaAlta: String? = null,
    @SerialName("is_active") val activo: Boolean = true,
)

@Serializable
data class ProductoDto(
    val id: String,
    val nombre: String,
    @SerialName("precio_costo") @Serializable(with = BigDecimalSerializer::class) val precioCosto: BigDecimal,
    @SerialName("max_diario") val maxDiario: Int,
    @SerialName("codigo_barra") val codigoBarra: String? = null,
    val activo: Boolean,
    val actualizado: String,
)

@Serializable
data class ParametroDto(
    val clave: String,
    val descripcion: String,
    @Serializable(with = BigDecimalSerializer::class) val valor: BigDecimal,
    val actualizado: String,
)

@Serializable
data class FeriadoDto(
    val id: String,
    val fecha: String,
    val descripcion: String,
    @Serializable(with = BigDecimalSerializer::class) val multiplicador: BigDecimal,
    val actualizado: String,
)

@Serializable
data class TarifaDto(
    val id: String,
    val empleado: Int,
    @SerialName("empleado_nombre") val empleadoNombre: String,
    @Serializable(with = BigDecimalSerializer::class) val monto: BigDecimal,
    @SerialName("vigente_desde") val vigenteDesde: String,
    val actualizado: String,
)

@Serializable
data class HorarioDto(
    val id: String,
    val empleado: Int,
    @SerialName("empleado_nombre") val empleadoNombre: String,
    val fecha: String,
    @SerialName("hora_inicio") val horaInicio: String,
    @SerialName("hora_fin") val horaFin: String,
    val actualizado: String,
)

// ---------- Sincronización (Fase 4): /api/sync/subir/ y /api/sync/bajar/ ----------

@Serializable
data class OperacionDto(
    @SerialName("id_operacion") val idOperacion: String,
    val tipo: String,
    val momento: String,
    val datos: JsonObject,
)

@Serializable
data class SubidaRequest(
    @SerialName("enviado_en") val enviadoEn: String,
    val operaciones: List<OperacionDto>,
)

@Serializable
data class ResultadoOperacionDto(
    @SerialName("id_operacion") val idOperacion: String,
    val estado: String,               // ACEPTADA | RECHAZADA
    val motivo: String = "",
)

@Serializable
data class SubidaResponse(
    @SerialName("servidor_en") val servidorEn: String,
    @SerialName("desfase_reloj_segundos") val desfaseRelojSegundos: Long = 0,
    val resultados: List<ResultadoOperacionDto>,
)

@Serializable
data class FichajeSyncDto(
    val id: String,
    val fecha: String,
    val hora: String,
    val tipo: String,
    val motivo: String = "",
    @SerialName("fuera_de_tolerancia") val fueraDeTolerancia: Boolean = false,
    val anulado: Boolean = false,
    @SerialName("anulado_en") val anuladoEn: String? = null,
    val origen: String = "EMPLEADO",
    val corregido: Boolean = false,
    @SerialName("registrado_en") val registradoEn: String,
)

@Serializable
data class RetiroSyncDto(
    val id: String,
    val fecha: String,
    val hora: String,
    val producto: String,
    @SerialName("producto_nombre") val productoNombre: String,
    val cantidad: Int,
    @SerialName("precio_costo") @Serializable(with = BigDecimalSerializer::class) val precioCosto: BigDecimal,
    val anulado: Boolean = false,
    @SerialName("anulado_en") val anuladoEn: String? = null,
    val origen: String = "EMPLEADO",
    val corregido: Boolean = false,
    @SerialName("registrado_en") val registradoEn: String,
)

@Serializable
data class PagoDto(
    val id: String,
    val empleado: Int,
    val tipo: String,                 // LIQUIDACION | ADELANTO
    val fecha: String,
    val hora: String,                 // "HH:MM"
    @Serializable(with = BigDecimalSerializer::class) val monto: BigDecimal,
    val observacion: String = "",
    @SerialName("liquidacion_origen") val liquidacionOrigen: String? = null,
    val anulado: Boolean = false,
)

@Serializable
data class LiquidacionSyncDto(
    val id: String,
    val desde: String,
    val hasta: String,
)

@Serializable
data class BajadaResponse(
    val marca: String,
    val completo: Boolean,
    val productos: List<ProductoDto>,
    val parametros: List<ParametroDto>,
    val feriados: List<FeriadoDto>,
    val tarifas: List<TarifaDto>,
    val horarios: List<HorarioDto>,
    val fichajes: List<FichajeSyncDto>,
    val retiros: List<RetiroSyncDto>,
    val pagos: List<PagoDto>,
    val liquidaciones: List<LiquidacionSyncDto> = emptyList(),
)
