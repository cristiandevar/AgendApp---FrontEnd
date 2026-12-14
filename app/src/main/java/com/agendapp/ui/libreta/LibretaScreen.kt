package com.agendapp.ui.libreta

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.agendapp.BuildConfig
import com.agendapp.data.session.Usuario
import com.agendapp.dominio.ArmadoHoja
import com.agendapp.dominio.Reglas
import com.agendapp.dominio.Renglon
import com.agendapp.dominio.Retiro
import com.agendapp.dominio.TipoFichaje
import com.agendapp.ui.AppViewModelFactory
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/** Página del pager que corresponde a hoy; cada página es un día (anterior = -1). */
private const val PAGINA_HOY = 50_000
private const val TOTAL_PAGINAS = 100_000

/**
 * La libreta del empleado: una hoja por día. Deslizar a la izquierda → días siguientes;
 * a la derecha → días anteriores. Calendario para saltar a una fecha.
 * En la hoja de hoy, el botón (+) abre el menú para agregar eventos; en los demás días
 * se reemplaza por "Hoy". Los días que no son hoy son de solo lectura.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibretaScreen(usuario: Usuario, vm: LibretaViewModel = viewModel(factory = AppViewModelFactory)) {
    val datos by vm.datos.collectAsStateWithLifecycle()
    val descarga by vm.descarga.collectAsStateWithLifecycle()
    val estadoSync by vm.estadoSync.collectAsStateWithLifecycle()
    val rechazos by vm.rechazos.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val alcance = rememberCoroutineScope()
    val hoy = remember { LocalDate.now() }
    val pager = rememberPagerState(initialPage = PAGINA_HOY) { TOTAL_PAGINAS }

    var menuAbierto by remember { mutableStateOf(false) }
    var calendarioAbierto by rememberSaveable { mutableStateOf(false) }
    var confirmarSalida by rememberSaveable { mutableStateOf(false) }
    var pendientesAlSalir by remember { mutableStateOf(0) }
    var enviandoAlSalir by remember { mutableStateOf(false) }
    var problemaAlSalir by remember { mutableStateOf<String?>(null) }
    var detalleSyncAbierto by remember { mutableStateOf(false) }
    var renglonElegido by remember { mutableStateOf<Renglon?>(null) }
    var menuAgregar by remember { mutableStateOf(false) }
    var fichajeAbierto by rememberSaveable { mutableStateOf(false) }
    var retiroAbierto by remember { mutableStateOf(false) } // junto con retiroAModificar (no se guarda al rotar)
    var retiroAModificar by remember { mutableStateOf<Retiro?>(null) }
    val contexto = LocalContext.current

    fun avisar(mensaje: String) {
        alcance.launch { snackbar.showSnackbar(mensaje) }
    }

    fun fechaDePagina(pagina: Int): LocalDate = hoy.plusDays((pagina - PAGINA_HOY).toLong())
    fun paginaDeFecha(fecha: LocalDate): Int = PAGINA_HOY + ChronoUnit.DAYS.between(hoy, fecha).toInt()

    LaunchedEffect(usuario.id) { vm.iniciar(usuario) }
    // Que el lector de códigos quede descargado mientras haya conexión, para usarlo sin ella.
    LaunchedEffect(Unit) { Escaner.prepararModulo(contexto) }
    LaunchedEffect(descarga.mensaje) {
        descarga.mensaje?.let {
            snackbar.showSnackbar(it)
            vm.mensajeVisto()
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text("AgendApp")
                            Text(
                                usuario.nombreCompleto,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { calendarioAbierto = true }) {
                            Icon(Icons.Filled.DateRange, contentDescription = "Ir a una fecha")
                        }
                        if (descarga.descargando) {
                            CircularProgressIndicator(
                                modifier = Modifier.padding(12.dp).size(24.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            IconButton(onClick = vm::actualizar) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Actualizar datos")
                            }
                        }
                        Box {
                            IconButton(onClick = { menuAbierto = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Más opciones")
                            }
                            DropdownMenu(expanded = menuAbierto, onDismissRequest = { menuAbierto = false }) {
                                if (BuildConfig.DEBUG) {
                                    DropdownMenuItem(
                                        text = { Text("Cargar datos de ejemplo") },
                                        onClick = { menuAbierto = false; vm.cargarEjemplo() },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Borrar datos de ejemplo") },
                                        onClick = { menuAbierto = false; vm.borrarEjemplo() },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Cerrar sesión") },
                                    onClick = {
                                        menuAbierto = false
                                        alcance.launch {
                                            pendientesAlSalir = vm.pendientes()
                                            problemaAlSalir = null
                                            confirmarSalida = true
                                        }
                                    },
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
                BarraSincronizacion(estadoSync, alTocar = { detalleSyncAbierto = true })
            }
        },
        floatingActionButton = {
            // En la hoja de hoy, el botón (+); en los demás días, volver a hoy.
            val d = datos
            if (pager.currentPage == PAGINA_HOY) {
                if (d != null) {
                    Box {
                        FloatingActionButton(
                            onClick = { menuAgregar = true },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ) { Icon(Icons.Filled.Add, contentDescription = "Agregar") }
                        DropdownMenu(expanded = menuAgregar, onDismissRequest = { menuAgregar = false }) {
                            val tipo = Reglas.siguienteTipo(d.fichajes.filter { it.fecha == LocalDate.now() })
                            DropdownMenuItem(
                                text = { Text(if (tipo == TipoFichaje.ENTRADA) "Fichaje · entrada" else "Fichaje · salida") },
                                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                onClick = {
                                    menuAgregar = false
                                    fichajeAbierto = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Retiro de producto") },
                                leadingIcon = { Icon(Icons.Filled.ShoppingCart, contentDescription = null) },
                                onClick = {
                                    menuAgregar = false
                                    retiroAModificar = null
                                    retiroAbierto = true
                                },
                            )
                        }
                    }
                }
            } else {
                ExtendedFloatingActionButton(
                    onClick = { alcance.launch { pager.animateScrollToPage(PAGINA_HOY) } },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) { Text("Hoy") }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val d = datos
        if (d == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize().padding(padding),
                key = { it },
            ) { pagina ->
                val fecha = fechaDePagina(pagina)
                val hoja = remember(d, fecha) { ArmadoHoja.armar(d, fecha, hoy) }
                HojaLibreta(hoja, alTocarRenglon = { renglonElegido = it })
            }
        }
    }

    val d = datos
    if (d != null) {
        renglonElegido?.let { r ->
            DetalleRenglon(
                renglon = r,
                datos = d,
                alAnularFichaje = { f ->
                    renglonElegido = null
                    alcance.launch { snackbar.showSnackbar(vm.anularFichaje(f.id)) }
                },
                alModificarRetiro = { ret ->
                    renglonElegido = null
                    retiroAModificar = ret
                    retiroAbierto = true
                },
                alAnularRetiro = { ret ->
                    renglonElegido = null
                    alcance.launch { snackbar.showSnackbar(vm.anularRetiro(ret.id)) }
                },
                alCerrar = { renglonElegido = null },
            )
        }
        if (retiroAbierto) {
            val original = retiroAModificar
            PopupRetiro(
                datos = d,
                original = original,
                buscarPorCodigo = { codigo -> vm.productoPorCodigo(codigo) },
                alAceptar = { productoId, cantidad -> vm.guardarRetiro(productoId, cantidad, original?.id) },
                alTerminar = { mensaje ->
                    retiroAbierto = false
                    retiroAModificar = null
                    mensaje?.let { avisar(it) }
                },
                alCancelar = {
                    retiroAbierto = false
                    retiroAModificar = null
                },
            )
        }
        if (fichajeAbierto) {
            PopupFichaje(
                datos = d,
                alAceptar = { motivo -> vm.fichar(motivo) },
                alRegistrar = { mensaje ->
                    fichajeAbierto = false
                    avisar(mensaje)
                },
                alCancelar = { fichajeAbierto = false },
            )
        }
    }

    if (calendarioAbierto) {
        val estado = rememberDatePickerState(
            initialSelectedDateMillis = fechaDePagina(pager.currentPage)
                .atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { calendarioAbierto = false },
            confirmButton = {
                TextButton(onClick = {
                    calendarioAbierto = false
                    estado.selectedDateMillis?.let { ms ->
                        val elegida = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        val destino = paginaDeFecha(elegida).coerceIn(0, TOTAL_PAGINAS - 1)
                        alcance.launch { pager.scrollToPage(destino) }
                    }
                }) { Text("Ir") }
            },
            dismissButton = { TextButton(onClick = { calendarioAbierto = false }) { Text("Cancelar") } },
        ) {
            DatePicker(state = estado)
        }
    }

    if (detalleSyncAbierto) {
        DialogoSincronizacion(
            estado = estadoSync,
            alSincronizar = { detalleSyncAbierto = false; vm.actualizar() },
            alCerrar = { detalleSyncAbierto = false },
        )
    }

    if (rechazos.isNotEmpty()) {
        DialogoRechazos(rechazos, alCerrar = vm::rechazosVistos)
    }

    if (confirmarSalida) {
        AlertDialog(
            onDismissRequest = { if (!enviandoAlSalir) confirmarSalida = false },
            title = { Text("Cerrar sesión") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pendientesAlSalir == 0) {
                        Text("¿Querés cerrar la sesión?")
                    } else {
                        Text(
                            if (pendientesAlSalir == 1) "Tenés 1 movimiento que todavía no llegó al servidor."
                            else "Tenés $pendientesAlSalir movimientos que todavía no llegaron al servidor."
                        )
                        Text(
                            "Si salís igual, quedan guardados en este celular y se envían cuando vuelvas " +
                                "a ingresar con tu usuario. Mientras tanto, el encargado no los ve.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (enviandoAlSalir) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text("Enviando…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    problemaAlSalir?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                if (pendientesAlSalir == 0) {
                    TextButton(onClick = {
                        confirmarSalida = false
                        vm.cerrarSesion()
                    }) { Text("Salir") }
                } else {
                    Row {
                        TextButton(
                            enabled = !enviandoAlSalir,
                            onClick = {
                                confirmarSalida = false
                                vm.cerrarSesion()
                            },
                        ) { Text("Salir igual") }
                        TextButton(
                            enabled = !enviandoAlSalir,
                            onClick = {
                                enviandoAlSalir = true
                                problemaAlSalir = null
                                alcance.launch {
                                    val problema = vm.enviarAntesDeSalir()
                                    enviandoAlSalir = false
                                    when {
                                        problema == null -> {
                                            confirmarSalida = false
                                            vm.cerrarSesion()
                                        }
                                        // Hubo rechazos: se cierra este aviso y queda a la vista el de rechazos.
                                        vm.rechazos.value.isNotEmpty() -> confirmarSalida = false
                                        else -> {
                                            pendientesAlSalir = vm.pendientes()
                                            problemaAlSalir = problema
                                        }
                                    }
                                }
                            },
                        ) { Text("Enviar y salir") }
                    }
                }
            },
            dismissButton = {
                TextButton(enabled = !enviandoAlSalir, onClick = { confirmarSalida = false }) { Text("Cancelar") }
            },
        )
    }
}
