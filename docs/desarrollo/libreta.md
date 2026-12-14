# La libreta (UI)

Todo está en `ui/libreta/`. La metáfora es una **libreta de hojas rayadas**: una hoja por día, con margen
rojo y renglones de 4 columnas (hora, tipo, detalle, monto).

![La hoja explicada](../uso/img/13-hoja-explicada.png)

## Archivos

| Archivo | Qué es |
|---|---|
| `LibretaScreen.kt` | La pantalla: barra superior y franja de sincronización, `HorizontalPager` de días, botón (+) / "Hoy", calendario, cierre de sesión y el estado de qué popup está abierto |
| `LibretaViewModel.kt` | Datos del empleado (`StateFlow<DatosEmpleado?>`), estado de la sincronización (`estadoSync`, `rechazos`), `actualizar` (sincroniza todo), `enviarAntesDeSalir` y las acciones: `fichar`, `anularFichaje`, `guardarRetiro`, `anularRetiro`, `productoPorCodigo` |
| `BarraSincronizacion.kt` | Franja de estado debajo de la barra, `DialogoSincronizacion` (detalle + "Sincronizar ahora") y `DialogoRechazos` |
| `HojaLibreta.kt` | Dibuja una `Hoja`: papel, margen, encabezado y renglones (`RenglonBase` traza la línea azul) |
| `DetalleRenglon.kt` | Popup al tocar un renglón: detalle completo y acciones dentro del plazo (Anular / Modificar) |
| `PopupFichaje.kt` | Popup para fichar, con reloj en vivo. Incluye `rememberAhora()` |
| `PopupRetiro.kt` | Popup para retirar o modificar un retiro: búsqueda, escáner, cantidad, subtotal |
| `Escaner.kt` | Lector de códigos de Google Play Services e `IconoCodigo` |

## Navegación entre días

- `HorizontalPager` con `TOTAL_PAGINAS = 100_000` y la página `PAGINA_HOY = 50_000` como hoy: cada página
  es un día (`hoy + (página − 50.000)`). Deslizar a la izquierda → días siguientes; a la derecha → anteriores.
- El calendario (`DatePickerDialog`) salta a la página de la fecha elegida.
- En la hoja de hoy está el botón **(+)**; en cualquier otro día, **Hoy** vuelve con animación.

## Medidas y colores

| Elemento | Valor | Dónde |
|---|---|---|
| Alto de renglón | 44 dp | `ALTO_RENGLON` |
| Ancho del margen | 36 dp | `ANCHO_MARGEN` |
| Papel / tinta / margen / renglón | `#FBF8EF` / `#2B4C9B` / `#C0392B` / `#C9D6EA` | `ui/theme/Theme.kt` |
| Recibido | `#2E7D32` (verde) | `VerdeRecibido` |
| Anulado | gris `#9E9A90` y tachado | `GrisAnulado` |
| Rechazado por el servidor | rojo `#C0392B` y tachado | `Margen` |
| Franja de sincronización | punto verde `#2E7D4F` / ámbar `#B7791F` / rojo `#C0392B` sobre `PapelOscuro` | `BarraSincronizacion.kt` |

Marcas en el margen: **lápiz** rojo = cargado o corregido por el encargado; **punto gris** = pendiente de
sincronizar; **triángulo de alerta** rojo = rechazado por el servidor.

## Popups y sus estados

### Fichar (`PopupFichaje`)

```mermaid
stateDiagram-v2
    [*] --> Abierto: (+) → Fichaje
    Abierto --> Abierto: cada segundo se reevalúa la tolerancia
    Abierto --> PideMotivo: fuera de tolerancia o sin horario
    PideMotivo --> Guardando: Aceptar
    Abierto --> Guardando: Aceptar
    Guardando --> PideMotivo: FaltaMotivo
    Guardando --> Error: Rechazado(mensaje)
    Error --> Guardando: Aceptar
    Guardando --> [*]: Registrado → snackbar
```

- El tipo (entrada o salida) sale de `Reglas.siguienteTipo`.
- La fecha y la hora no se editan: se registra el momento de tocar **Aceptar**.
- El ViewModel repite todos los controles con los fichajes leídos de la base (`Reglas.controlarFichaje`).

### Retirar o modificar (`PopupRetiro`)

- Sin producto elegido: campo de búsqueda (lupa) con el botón del escáner y la lista filtrada
  (`Busqueda.filtrar`). La lista usa `Column` con scroll y no `LazyColumn`, que no se puede usar dentro de
  un `AlertDialog`.
- Con producto: nombre y precio, **Cambiar**, botones − y + (el + se deshabilita en el tope diario), texto
  del tope y subtotal en positivo.
- Al modificar: el mismo popup con el retiro cargado, la cuenta regresiva del plazo y **Aceptar**
  deshabilitado si vence.
- Resultado del ViewModel: `Guardado(mensaje)`, `SinCambios` (cierra sin aviso) o `Rechazado(mensaje)`.

### Detalle (`DetalleRenglon`)

- Fichaje propio: **Anular** solo si `Reglas.impedimentoParaAnular` es `null`. Si está en plazo pero no es
  el último del día, se explica por qué no se puede.
- Retiro propio: **Anular** y **Modificar** si `Reglas.impedimentoParaCambiarRetiro` es `null`.
- Siempre muestra "Registrado a las HH:MM:SS" y, si hay acciones, "hasta las … (quedan m:ss)".
- Anular pide confirmación en un segundo diálogo.
- Las acciones se recalculan **cada segundo** con `rememberAhora()`: al vencer el plazo desaparecen
  solas. Tocar "Saldo a la fecha" muestra el resumen del día.

## Sincronización

La sincronización en sí está en `data/sync/` (ver [Arquitectura](arquitectura.md#sincronización-fase-4)).
En la libreta se ve así:

- **Franja de estado** (`BarraSincronizacion`), siempre visible debajo de la barra. El texto y el color
  salen de `EstadoSync` (dominio, con tests), que el ViewModel arma combinando: sincronización en curso,
  cantidad de movimientos con operaciones en la cola, última bajada (`SessionStore.ultimaDescarga`) y
  cómo terminó el último intento (`SincronizacionRepository.ultimoError`).

  | Texto | Punto | Cuándo |
  |---|---|---|
  | Sincronizado 22:41 (o 13/12 22:41) | verde | sin pendientes y el último intento salió bien |
  | Sincronizando… | ámbar | hay una en curso (botón, inmediata o periódica) |
  | 2 sin enviar | ámbar | hay movimientos en la cola |
  | 2 sin enviar · sin conexión / Sin conexión | rojo | el último intento no tuvo red |
  | Error al sincronizar | rojo | el último intento falló por otro motivo (el detalle lo dice) |

  Tocarla abre `DialogoSincronizacion` con el detalle y **Sincronizar ahora** (igual que el botón de
  actualizar).
- **Rechazos:** lo que el servidor no aceptó llega en `SincronizacionRepository.avisos` (de cualquier
  sincronización, también las de segundo plano) y se muestra en `DialogoRechazos`, que queda abierto
  hasta tocar **Entendido**. El alta rechazada además queda en la hoja en rojo y tachada, con el motivo en
  el detalle; una anulación o modificación rechazada vuelve a como la tiene el servidor.
- **Cerrar sesión:** si hay movimientos sin enviar, el diálogo ofrece **Enviar y salir** (sincroniza y
  sale si no quedó nada; si no hay red o hubo rechazos, lo dice y no sale), **Salir igual** y
  **Cancelar**. Al salir se cancelan las tareas de WorkManager y se olvida el estado mostrado.

## Cómo agregar un tipo de evento nuevo

Ejemplo: mostrar en la hoja un tipo de movimiento nuevo.

1. **Dominio:** agregar el dato en `Modelo.kt` y en `DatosEmpleado`; un valor en `TipoRenglon` con su
   `orden` (debe coincidir con `_ORDEN_TIPO` del backend); armarlo en `ArmadoHoja.armar()` y, si mueve
   plata, sumarlo en `Calculos.dia()`.
2. **Tests** del dominio con el mismo caso que en el backend.
3. **Datos:** entidad y DAO en Room, **con migración** (ver [Cómo aportar](como-aportar.md#cambios-en-la-base-local)),
   y su mapeo `aDominio()` en `MovimientosRepository`.
4. **UI:** color del monto en `FilaEvento` (`HojaLibreta.kt`) y filas del detalle en `contenido()`
   (`DetalleRenglon.kt`).
5. Si el empleado lo puede crear: opción en el menú del (+), popup propio y acción en el ViewModel que
   relea de la base y controle con `Reglas` antes de guardar.
6. **Sincronización:** un tipo de operación nuevo en `Operaciones` (y en el backend, en `sync/subir`),
   guardado junto con el movimiento en la misma transacción, y su lectura en la bajada
   (`SincronizacionRepository.guardarMovimientos`).

## Textos

Los textos están en castellano rioplatense ("Podés", "Tocá", "Te quedan") y escritos para el empleado:
dicen qué pasó y qué puede hacer ("Ya fichaste a las 08:05. Esperá a que pase el minuto para volver a
fichar."). Los mensajes de reglas compartidas con el backend usan el mismo texto que el servidor.
