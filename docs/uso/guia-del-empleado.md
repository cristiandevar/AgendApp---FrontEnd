# Guía del empleado

AgendApp es tu **libreta de trabajo en el celular**: ahí anotás cuándo entrás y salís y los productos que
retirás. La app calcula sola cuánto ganaste y cuánto te queda por cobrar. **Funciona sin internet.**

> Las imágenes son de referencia: muestran cómo se ven las pantallas, con datos de ejemplo.

---

## 1. Ingresar

Abrí la app y escribí el usuario y la contraseña que te dio el encargado. **Mostrar** deja ver la
contraseña mientras la escribís.

<img src="img/01-login.png" width="300" alt="Pantalla de ingreso">

La primera vez necesitás internet: la app descarga tus horarios, tu tarifa, la lista de productos y lo
que ya tenías registrado. Después funciona sin conexión.

---

## 2. Tu libreta

Cada día es una **hoja**. Arriba ves la fecha, tu horario de ese día y, si estás trabajando, desde qué hora.
Debajo de la barra azul, una franja te dice si lo que registraste ya llegó al servidor (ver
[Enviar al servidor](#7-enviar-al-servidor-sincronización)).

<img src="img/02-hoja-hoy.png" width="300" alt="La hoja de hoy">

- **Deslizá hacia la izquierda** para ir a los días siguientes, y **hacia la derecha** para ver los anteriores.
- El **calendario** de arriba te lleva a cualquier fecha.
- Si no estás en la hoja de hoy, el botón **Hoy** te trae de vuelta.
- El botón de **actualizar** (la flecha circular) envía lo que tengas pendiente y trae lo nuevo: cambios de
  horario, correcciones del encargado, adelantos y pagos.

### Cómo se lee una hoja

![La hoja explicada](img/13-hoja-explicada.png)

| Renglón | Qué significa |
|---|---|
| **Saldo anterior** | Lo que tenías a favor (o en contra) al empezar el día |
| **Entrada / Salida** | Tus fichajes. En cada salida se ve lo que ganaste en ese tramo |
| **Retiro** | Un producto que retiraste: se descuenta (en rojo) |
| **Recibido** | Plata que te entregaron (un adelanto o un pago), en verde |
| **Saldo a la fecha** | Cómo termina el día: positivo es lo que te deben, negativo lo que debés |

Además:

- Un renglón **tachado** está anulado: no suma ni resta.
- Un **lápiz rojo** en el margen indica que el encargado lo cargó o lo corrigió.
- Un **puntito gris** en el margen indica que todavía no se envió al servidor.
- Un renglón **rojo y tachado**, con un **triángulo** en el margen, es algo que el servidor no aceptó: no
  suma ni resta (ver [Si el servidor no acepta algo](#si-el-servidor-no-acepta-algo)).

Tocá cualquier renglón para ver el detalle. Si tocás **Saldo a la fecha**, ves el resumen del día: horas
trabajadas, ganado, productos, recibido y saldo.

<img src="img/03-hoja-dia-anterior.png" width="300" alt="Un día anterior"> <img src="img/12-resumen-del-dia.png" width="300" alt="Resumen del día">

---

## 3. Fichar entrada o salida

En la hoja de hoy tocá el botón **+** y elegí **Fichaje**. La app ya sabe si te toca entrada o salida.

<img src="img/04-menu-agregar.png" width="300" alt="Menú del botón +">

Vas a ver la hora actual (corre en vivo) y la hora esperada según tu horario. Tocá **Aceptar**: se
registra la hora de ese momento.

<img src="img/05-fichaje-en-horario.png" width="300" alt="Fichar dentro del horario">

### Si estás fuera de horario

Si fichás **más de 15 minutos** antes o después de tu horario, o un día en que no tenés horario
asignado, tenés que escribir **el motivo** (por ejemplo, "Se cortó el colectivo"). Sin motivo no se
puede aceptar. El encargado recibe el aviso con lo que escribiste.

<img src="img/06-fichaje-fuera-de-horario.png" width="300" alt="Fichar fuera de horario">

Bueno saber:

- Se paga el **tiempo real** que trabajaste, no el del horario.
- Podés tener **varios tramos** en el día (por ejemplo, mañana y tarde): fichá entrada y salida en cada uno.
- Mientras tenés una entrada sin salida, la hoja dice "Trabajando desde…" y ese tramo suma cuando fiches la salida.
- No se puede fichar dos veces en el mismo minuto. Si la hora del celular quedó atrasada respecto de tu último fichaje, la app te pide revisarla.
- La fecha y la hora no se pueden cambiar a mano.

---

## 4. Anular un fichaje equivocado

Tenés **10 minutos** desde que fichaste para anularlo, y solo el **último** fichaje del día. Tocá el
renglón y después **Anular**; la app te pide confirmar.

<img src="img/07-detalle-fichaje.png" width="300" alt="Detalle de un fichaje con Anular">

El detalle muestra la hora exacta en que lo registraste y hasta cuándo podés anularlo, con una cuenta
regresiva. Cuando llega a cero, el botón desaparece. Pasado ese tiempo, o si el fichaje lo cargó el
encargado, solo el encargado puede corregirlo: pedíselo.

Un fichaje anulado no se borra: queda **tachado** en la hoja.

---

## 5. Retirar un producto

En la hoja de hoy tocá **+** y elegí **Retiro de producto**.

1. **Buscá el producto**: escribí parte del nombre (no importan mayúsculas ni acentos: "cafe" encuentra
   "Café"), o tocá el **ícono de código de barras** para escanearlo con la cámara.
2. **Elegí la cantidad** con **−** y **+**. Abajo ves cuántas unidades te quedan para hoy: cada producto
   tiene un máximo por día.
3. Revisá el **subtotal** y tocá **Aceptar**.

<img src="img/08-retiro-buscar.png" width="300" alt="Buscar producto"> <img src="img/09-retiro-cantidad.png" width="300" alt="Elegir cantidad">

- Se descuenta al **precio que tiene el producto en ese momento**, aunque después cambie.
- La primera vez que usás el escáner, el celular lo descarga (necesita internet esa vez). Mientras
  tanto podés buscar el producto por nombre.
- Si el código no corresponde a ningún producto, la app avisa "Producto no encontrado".

---

## 6. Modificar o anular un retiro

Durante **10 minutos** desde que lo cargaste, tocá el renglón del retiro: podés **Modificar** (cambiar
el producto o la cantidad) o **Anular**. No hace falta justificar.

<img src="img/10-detalle-retiro.png" width="300" alt="Detalle de un retiro"> <img src="img/11-retiro-modificar.png" width="300" alt="Modificar un retiro">

- Si cambiás solo la cantidad, se mantiene el precio original.
- La pantalla de modificar también muestra el tiempo que te queda; si se termina, ya no deja aceptar.
- Pasados los 10 minutos, solo el encargado puede corregirlo.

---

## 7. Enviar al servidor (sincronización)

Podés usar la app **sin conexión**: fichar, retirar y anular se guardan en el celular. Cuando hay
internet, la app **envía sola** lo que registraste y **trae** lo nuevo del servidor:

- apenas registrás algo, si hay conexión;
- cuando vuelve la conexión, si no la había;
- cada 15 minutos más o menos, aunque no toques nada;
- al abrir la app y cuando tocás **actualizar**.

Lo que cargue o corrija el encargado (un fichaje, un adelanto, un pago) te llega en la próxima de esas;
si lo querés ver ya, tocá **actualizar**.

### La franja de estado

Debajo de la barra azul siempre ves cómo está la sincronización:

<img src="img/14-estados-sincronizacion.png" width="360" alt="Estados de la franja de sincronización">

| Punto | Qué significa |
|---|---|
| Verde · "Sincronizado 16:02" | Todo lo que registraste ya está en el servidor |
| Ámbar · "2 sin enviar" o "Sincronizando…" | Hay cosas por enviar o se están enviando: no hace falta hacer nada |
| Rojo · "Sin conexión" o "Error al sincronizar" | No se pudo enviar. Queda guardado y se reintenta solo |

Tocá la franja para ver el detalle (cuántos movimientos faltan, cuándo fue la última vez y qué pasó) y,
si querés, **Sincronizar ahora**.

<img src="img/15-detalle-sincronizacion.png" width="300" alt="Detalle de la sincronización">

Lo que todavía no llegó al servidor tiene un **puntito gris** en el margen y su detalle dice "Pendiente de
sincronizar". Mientras tanto el encargado no lo ve, pero no se pierde.

> Si el reloj del celular está mal, el servidor guarda la hora correcta y tu hoja se actualiza con ella.
> El encargado recibe un aviso.

### Si el servidor no acepta algo

A veces algo que registraste sin conexión ya no se puede aceptar cuando llega al servidor. Por ejemplo,
si mientras tanto el encargado bajó el máximo diario de un producto, o cargó un fichaje tuyo posterior al
que anulaste. En ese caso aparece un aviso que queda hasta que tocás **Entendido**:

<img src="img/18-aviso-rechazos.png" width="300" alt="Aviso de cambios no aceptados">

- Si era un **fichaje o retiro nuevo**, queda en la hoja **en rojo y tachado**, con un triángulo en el
  margen. **No cuenta** en tu saldo. Tocalo para ver el motivo.
- Si era una **anulación o modificación**, el renglón vuelve a como está en el servidor (por ejemplo, la
  entrada que habías anulado vuelve a contar).

<img src="img/16-renglon-rechazado.png" width="300" alt="Renglón rechazado en rojo"> <img src="img/17-detalle-rechazado.png" width="300" alt="Detalle con el motivo del rechazo">

Si creés que es un error, consultalo con el encargado: él puede cargarlo o corregirlo.

---

## 8. Cerrar sesión

Menú **⋮ → Cerrar sesión**. Si tenés movimientos sin enviar, la app te avisa y te deja elegir:

<img src="img/19-cerrar-sesion-pendientes.png" width="300" alt="Cerrar sesión con movimientos sin enviar">

- **Enviar y salir:** los envía y cierra la sesión. Si no hay conexión o el servidor rechaza algo, te lo
  dice y no sale.
- **Salir igual:** quedan guardados en el celular y se envían cuando vuelvas a ingresar **con tu
  usuario**. Mientras tanto el encargado no los ve.
- **Cancelar:** no cierra la sesión.

---

## Preguntas frecuentes

**Me equivoqué y ya pasaron los 10 minutos.** Avisale al encargado: él lo corrige y en tu hoja aparece
con un lápiz.

**Me olvidé de fichar.** Lo carga el encargado. La app no permite fichar con otra hora que la actual.

**¿Por qué me pide motivo?** Porque fichaste más de 15 minutos antes o después de tu horario, o porque
ese día no tenías horario asignado.

**El "+" no aparece.** Solo está en la hoja de **hoy**. Tocá **Hoy** para volver.

**No me deja retirar más de un producto.** Llegaste al máximo diario de ese producto.

**¿Qué es el saldo negativo?** Que retiraste más de lo que ganaste: se descuenta de lo próximo que
cobres.

**El encargado me cargó algo y no lo veo.** Tocá **actualizar** (la flecha circular). Igual llega solo en
unos minutos si hay conexión.

**Un renglón está en rojo y tachado.** El servidor no lo aceptó: tocalo para ver el motivo. No cuenta en
tu saldo.

**La franja dice "sin conexión".** No pasa nada: lo que registres queda guardado y se envía solo cuando
vuelva internet.
