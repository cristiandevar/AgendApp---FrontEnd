package com.agendapp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.agendapp.data.sync.Operaciones
import java.math.BigDecimal
import java.time.OffsetDateTime

/** Los montos se guardan como texto para no perder precisión. */
class Convertidores {
    @TypeConverter
    fun desdeBigDecimal(valor: BigDecimal?): String? = valor?.toPlainString()

    @TypeConverter
    fun aBigDecimal(valor: String?): BigDecimal? = valor?.let { BigDecimal(it) }
}

@Database(
    entities = [
        ProductoEntity::class,
        ParametroEntity::class,
        FeriadoEntity::class,
        TarifaEntity::class,
        HorarioEntity::class,
        FichajeEntity::class,
        RetiroEntity::class,
        PagoEntity::class,
        OperacionEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Convertidores::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productoDao(): ProductoDao
    abstract fun parametroDao(): ParametroDao
    abstract fun feriadoDao(): FeriadoDao
    abstract fun tarifaDao(): TarifaDao
    abstract fun horarioDao(): HorarioDao
    abstract fun fichajeDao(): FichajeDao
    abstract fun retiroDao(): RetiroDao
    abstract fun pagoDao(): PagoDao
    abstract fun operacionDao(): OperacionDao

    companion object {
        /**
         * Versión 1 (Fase 2) solo tenía el catálogo, que se vuelve a descargar: se puede
         * recrear sin perder nada. Desde la versión 2 hay movimientos del empleado que
         * pueden estar sin sincronizar, así que toda migración futura tiene que ser real
         * (nunca destructiva).
         */
        fun crear(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "agendapp.db")
                .fallbackToDestructiveMigrationFrom(1)
                .addMigrations(MIGRACION_2_3)
                .build()
    }
}

/**
 * 2 → 3 (Fase 4): cola de operaciones para sincronizar y marca de rechazado por el servidor.
 * Lo que quedó pendiente en la versión 2 (sin cola) se encola acá, en el orden en que se
 * hizo, para que se envíe con la primera sincronización. Los datos de ejemplo ("demo-")
 * nunca quedan pendientes, así que no se encolan.
 */
val MIGRACION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for (tabla in listOf("fichajes", "retiros")) {
            db.execSQL("ALTER TABLE `$tabla` ADD COLUMN `rechazado` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `$tabla` ADD COLUMN `motivoRechazo` TEXT")
        }
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `operaciones` (`orden` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`idOperacion` TEXT NOT NULL, `empleadoId` INTEGER NOT NULL, `tipo` TEXT NOT NULL, " +
                "`entidadId` TEXT NOT NULL, `momento` TEXT NOT NULL, `datos` TEXT NOT NULL)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_operaciones_idOperacion` ON `operaciones` (`idOperacion`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_operaciones_entidadId` ON `operaciones` (`entidadId`)")

        val operaciones = mutableListOf<OperacionEntity>()
        db.query("SELECT * FROM fichajes WHERE pendiente = 1 AND id NOT LIKE 'demo-%'").use { c ->
            while (c.moveToNext()) {
                val f = FichajeEntity(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    empleadoId = c.getInt(c.getColumnIndexOrThrow("empleadoId")),
                    fecha = c.getString(c.getColumnIndexOrThrow("fecha")),
                    hora = c.getString(c.getColumnIndexOrThrow("hora")),
                    tipo = c.getString(c.getColumnIndexOrThrow("tipo")),
                    motivo = c.getString(c.getColumnIndexOrThrow("motivo")),
                    anulado = c.getInt(c.getColumnIndexOrThrow("anulado")) == 1,
                    anuladoEn = c.getString(c.getColumnIndexOrThrow("anuladoEn")),
                    registradoEn = c.getString(c.getColumnIndexOrThrow("registradoEn")),
                )
                operaciones += Operaciones.altaFichaje(f)
                if (f.anulado) operaciones += Operaciones.anularFichaje(f, f.anuladoEn ?: f.registradoEn)
            }
        }
        db.query("SELECT * FROM retiros WHERE pendiente = 1 AND id NOT LIKE 'demo-%'").use { c ->
            while (c.moveToNext()) {
                val r = RetiroEntity(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    empleadoId = c.getInt(c.getColumnIndexOrThrow("empleadoId")),
                    fecha = c.getString(c.getColumnIndexOrThrow("fecha")),
                    hora = c.getString(c.getColumnIndexOrThrow("hora")),
                    productoId = c.getString(c.getColumnIndexOrThrow("productoId")),
                    productoNombre = c.getString(c.getColumnIndexOrThrow("productoNombre")),
                    cantidad = c.getInt(c.getColumnIndexOrThrow("cantidad")),
                    precioCosto = BigDecimal(c.getString(c.getColumnIndexOrThrow("precioCosto"))),
                    anulado = c.getInt(c.getColumnIndexOrThrow("anulado")) == 1,
                    anuladoEn = c.getString(c.getColumnIndexOrThrow("anuladoEn")),
                    registradoEn = c.getString(c.getColumnIndexOrThrow("registradoEn")),
                )
                // Nunca llegó al servidor: el alta ya lleva el producto y la cantidad finales.
                operaciones += Operaciones.altaRetiro(r)
                if (r.anulado) operaciones += Operaciones.anularRetiro(r, r.anuladoEn ?: r.registradoEn)
            }
        }
        // Orden cronológico entre fichajes y retiros (el alta siempre antes que su anulación).
        operaciones
            .sortedBy { runCatching { OffsetDateTime.parse(it.momento).toInstant() }.getOrNull() }
            .forEach { op ->
                db.execSQL(
                    "INSERT INTO operaciones (idOperacion, empleadoId, tipo, entidadId, momento, datos) VALUES (?, ?, ?, ?, ?, ?)",
                    arrayOf<Any>(op.idOperacion, op.empleadoId, op.tipo, op.entidadId, op.momento, op.datos),
                )
            }
    }
}
