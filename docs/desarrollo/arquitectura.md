# Arquitectura de la app

## Principios

- **Offline-first.** La libreta funciona sin conexión: todo lo que se muestra sale de la base local (Room)
  y se calcula en el teléfono. La red se usa para ingresar y para **sincronizar** (Fase 4): subir lo
  registrado y bajar el catálogo y lo que cambió en el servidor.
- **La lógica no vive en la UI.** Las reglas y cuentas están en `dominio/`, en Kotlin puro (sin Android),
  replicando `calculos.py` y `reglas.py` del backend con el mismo redondeo y los mismos casos de test.
- **Sin frameworks de inyección.** Un `AppContainer` crea y comparte las dependencias.

## Capas

```mermaid
flowchart TB
    subgraph ui["ui/ (Jetpack Compose)"]
        R[AppRaiz] --> L[LoginScreen]
        R --> LB[LibretaScreen<br/>empleado]
        R --> IN[InicioScreen<br/>encargado, provisorio]
        LB --> VM[LibretaViewModel]
    end
    subgraph dominio["dominio/ (Kotlin puro)"]
        AH[ArmadoHoja] --> CA[Calculos]
        AH --> RE[Reglas]
        BU[Busqueda]
        ES[EstadoSync]
    end
    subgraph data["data/"]
        REPO["repo/<br/>AuthRepository · CatalogoRepository · MovimientosRepository"]
        SYNC["sync/<br/>SincronizacionRepository · Operaciones<br/>SincronizacionWorker (WorkManager)"]
        LOC["local/ Room<br/>AppDatabase v3"]
        REM["remote/ Retrofit<br/>ApiService + JWT"]
        SES["session/ DataStore<br/>SessionStore"]
    end
    VM --> REPO
    VM --> SYNC
    VM --> AH
    VM --> RE
    REPO --> LOC
    REPO --> REM
    REPO --> SES
    SYNC --> LOC
    SYNC --> REM
    SYNC --> SES
    REM -- HTTPS/JSON --> API[(API del BackEnd)]
```

| Carpeta | Contenido |
|---|---|
| `AgendAppApplication`, `AppContainer`, `MainActivity` | Arranque, dependencias y la única Activity |
| `data/remote/` | `ApiService` (Retrofit), DTOs con kotlinx.serialization, `BigDecimalSerializer`, `ApiError` (traduce `{"detalle": …}`), `Network` (interceptor y renovación del token) |
| `data/local/` | Room: `Entidades.kt`, `Daos.kt`, `AppDatabase.kt` (con la migración 2 → 3) |
| `data/session/` | `SessionStore`: tokens, usuario, última descarga y marca de la última bajada (DataStore) |
| `data/repo/` | Repositorios: lo único que la UI conoce de `data/` |
| `data/sync/` | `Operaciones` (arma la cola), `SincronizacionRepository` (subir y bajar), `SincronizacionWorker` y `ProgramadorSincronizacion` (WorkManager) |
| `dominio/` | `Modelo`, `Calculos`, `Reglas`, `Hoja` (armado de la hoja), `Busqueda`, `EstadoSync` (textos de la franja de sincronización) |
| `ui/` | `theme/`, `AppRaiz`, `ViewModels` (fábrica), `login/`, `libreta/`, `inicio/` |
| `util/` | `Formato.kt`: pesos (`$12.533,33`), fechas y horas |

## Flujo de datos de la libreta

```mermaid
sequenceDiagram
    participant UI as LibretaScreen
    participant VM as LibretaViewModel
    participant MR as MovimientosRepository
    participant DB as Room
    participant D as dominio
    UI->>VM: iniciar(usuario)
    VM->>MR: datosEmpleado(id): Flow
    MR->>DB: combina 8 flujos (fichajes, retiros, pagos, catálogo)
    DB-->>VM: DatosEmpleado (cada vez que algo cambia)
    UI->>D: ArmadoHoja.armar(datos, fecha, hoy)
    D-->>UI: Hoja (renglones + resumen)
    UI->>VM: fichar(motivo) / guardarRetiro(...)
    VM->>MR: lee el día de la base y controla con Reglas
    MR->>DB: guarda el movimiento + su operación en la cola (una transacción)
    DB-->>UI: el Flow emite y la hoja se redibuja sola
    VM->>VM: programador.ahora() (sincroniza si hay red)
```

- `MovimientosRepository.datosEmpleado()` combina con `combine` los flujos de Room en un único
  `DatosEmpleado` (fichajes, retiros, pagos, tarifas, feriados, horarios, productos y parámetros).
- La pantalla arma cada hoja con `ArmadoHoja.armar()`, en memoria (`remember(datos, fecha)`).
- Las acciones (fichar, retirar, anular, modificar) pasan por el ViewModel, que **vuelve a leer el día
  directo de la base** y aplica las reglas antes de guardar. Un `Mutex` evita guardar dos veces por un
  doble toque.
- Nada se refresca a mano: al guardar, Room emite y la hoja se actualiza.

## Base local (Room)

`AppDatabase` versión **3**. Esquemas exportados en `app/schemas/` (se versionan).

| Tabla | Origen | Notas |
|---|---|---|
| `productos`, `parametros`, `feriados`, `tarifas`, `horarios` | Bajada del servidor | Se reemplazan completas en cada sincronización (así se reflejan las bajas); se borran al cerrar sesión |
| `fichajes`, `retiros` | Lo que registra el empleado y lo que corrige o carga el encargado | id UUID generado en el teléfono. `pendiente` = tiene operaciones en la cola; `rechazado` + `motivoRechazo` = el servidor no aceptó el alta |
| `pagos` | Adelantos y pagos de liquidaciones | Llegan del servidor con la bajada |
| `operaciones` | Cola para subir | Una fila por acción (`FICHAJE_ALTA`, `FICHAJE_ANULAR`, `RETIRO_ALTA`, `RETIRO_MODIFICAR`, `RETIRO_ANULAR`), en orden (`orden` autoincremental), con su `idOperacion` UUID, el `momento` del celular y los `datos` en JSON |

- v1 → v2: destructiva (`fallbackToDestructiveMigrationFrom(1)`), porque la v1 solo tenía catálogo.
- v2 → v3 (`MIGRACION_2_3`): **real**. Agrega `rechazado`/`motivoRechazo`, crea `operaciones` y encola lo
  que quedó pendiente en la v2 (alta y, si estaba anulado, anulación), en orden cronológico.

**Toda migración nueva tiene que ser real**: en el teléfono puede haber movimientos sin enviar. Ver
[Cómo aportar](como-aportar.md#cambios-en-la-base-local).

## Sincronización (Fase 4)

```mermaid
sequenceDiagram
    participant C as Celular (SincronizacionRepository)
    participant S as Servidor (/api/sync/)
    C->>S: POST subir {enviado_en, operaciones en orden}
    S-->>C: resultado por operación (ACEPTADA / RECHAZADA + motivo) y desfase del reloj
    Note over C: aceptada → se borra de la cola<br/>alta rechazada → movimiento "rechazado" (rojo, no cuenta)<br/>anulación/modificación rechazada → aviso + bajada completa
    C->>S: GET bajar?desde=marca
    S-->>C: catálogo completo + movimientos propios que cambiaron + nueva marca
    Note over C: se adopta la versión del servidor,<br/>salvo en lo que todavía tiene operaciones en la cola
```

- **Una sola a la vez:** `SincronizacionRepository.sincronizar()` usa un `Mutex`; la del botón, la
  inmediata y la periódica no se pisan. Solo sube la cola del usuario logueado.
- **Idempotente:** cada operación lleva su `idOperacion`; si un envío se corta y se repite, el servidor
  devuelve el mismo resultado sin aplicarla dos veces.
- **Desfase del reloj:** el servidor corrige fecha y hora si el reloj del celular estaba mal; el celular
  adopta la versión corregida al bajar.
- **Cuándo se sincroniza** (`ProgramadorSincronizacion`, WorkManager):
  - al registrar algo (`sync-inmediata`, espera a que haya red, así que también cubre "al volver la
    conexión"; con reintentos);
  - cada 15 minutos mientras haya sesión (`sync-periodica`, el mínimo de Android);
  - al abrir la libreta;
  - con el botón de actualizar (directo, sin WorkManager).

  No hay aviso del servidor al celular: lo que carga el encargado llega en la próxima de esas.
  Al cerrar sesión se cancelan las dos tareas.
- **Lo que ve el empleado** (4c): la franja de estado (`BarraSincronizacion`, textos en
  `dominio/EstadoSync`), el aviso de rechazos (`DialogoRechazos`, que queda hasta cerrarlo) y el aviso al
  cerrar sesión. Ver [La libreta](libreta.md#sincronización).

## Sesión y red

- **Login** (`auth/login/`) devuelve tokens y usuario; se guardan en DataStore. `AppRaiz` muestra la
  libreta al empleado y el inicio provisorio al encargado.
- `AuthInterceptor` agrega `Authorization: Bearer`. `TokenAuthenticator` renueva el token ante un 401
  (una sola renovación a la vez); **sin conexión no cierra la sesión**, y solo la cierra si el refresh es
  rechazado.
- **Catálogo:** productos activos, parámetros, feriados (desde la fecha de alta hasta un año adelante),
  tarifas y horarios (la semana pasada y los próximos 60 días). El empleado lo recibe con cada
  sincronización; el inicio provisorio del encargado lo descarga con `CatalogoRepository.descargar`.
- **Cerrar sesión** borra el catálogo pero **no** los movimientos ni la cola: si hay algo sin enviar se
  ofrece "Enviar y salir"; si sale igual, se envía cuando ese mismo usuario vuelva a ingresar.
- La URL del backend sale de `BuildConfig.API_BASE_URL` (ver [Cómo aportar](como-aportar.md#entorno)).

## Lector de códigos

`ui/libreta/Escaner.kt` usa el lector de Google Play Services (`play-services-code-scanner`): abre su
propia pantalla de cámara, no pide permiso de cámara a la app y lee todos los formatos (códigos de barras
y QR). El módulo se descarga una vez; `Escaner.prepararModulo()` lo pide al abrir la libreta para que
después funcione sin conexión.
