package com.agendapp.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.agendapp.AgendAppApplication
import com.agendapp.data.remote.Resultado
import java.util.concurrent.TimeUnit

/** Sincroniza en segundo plano (la app puede estar cerrada). */
class SincronizacionWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val sincronizacion = (applicationContext as AgendAppApplication).container.sincronizacionRepository
        return when (sincronizacion.sincronizar()) {
            is Resultado.Exito -> Result.success()
            // Sin conexión o error del servidor: se reintenta con espera creciente.
            is Resultado.Error -> if (runAttemptCount < MAX_REINTENTOS) Result.retry() else Result.failure()
        }
    }

    private companion object {
        const val MAX_REINTENTOS = 5
    }
}

/**
 * Cuándo se sincroniza (decisión de la Fase 4):
 * - al registrar algo, si hay conexión ([ahora]);
 * - cuando vuelve la conexión: el pedido de [ahora] espera a que haya red;
 * - cada 15 minutos mientras haya sesión ([iniciarPeriodica]);
 * - a pedido, con el botón de actualizar de la libreta (eso no pasa por acá).
 */
class ProgramadorSincronizacion(context: Context) {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    private val conRed = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun ahora() {
        val pedido = OneTimeWorkRequestBuilder<SincronizacionWorker>()
            .setConstraints(conRed)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        // APPEND_OR_REPLACE: si hay una en curso, esta corre después y se lleva lo nuevo.
        workManager.enqueueUniqueWork(INMEDIATA, ExistingWorkPolicy.APPEND_OR_REPLACE, pedido)
    }

    fun iniciarPeriodica() {
        val pedido = PeriodicWorkRequestBuilder<SincronizacionWorker>(15, TimeUnit.MINUTES)
            .setConstraints(conRed)
            .build()
        workManager.enqueueUniquePeriodicWork(PERIODICA, ExistingPeriodicWorkPolicy.KEEP, pedido)
    }

    /** Al cerrar sesión. */
    fun detener() {
        workManager.cancelUniqueWork(INMEDIATA)
        workManager.cancelUniqueWork(PERIODICA)
    }

    private companion object {
        const val INMEDIATA = "sync-inmediata"
        const val PERIODICA = "sync-periodica"
    }
}
