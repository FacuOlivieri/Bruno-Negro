# Aprendizaje del proyecto

Cambios estructurales y qué problema resolvió cada uno, para reutilizar en otros proyectos.

## Tokens JWT en cookies `HttpOnly`

**Problema:** la tienda guardaba los tokens en `localStorage`, así que cualquier script inyectado (XSS) podía robarlos.

**Solución:**
- El login devuelve el token también en una cookie `HttpOnly` + `SameSite=Strict`, que JavaScript no puede leer.
- Un filtro del API Gateway convierte la cookie en `Authorization: Bearer`, solo en las rutas que usan token: la validación JWT y Feign no cambian.
- Como el navegador manda la cookie solo, el gateway la acepta únicamente con el header `X-Requested-With` (contra CSRF). Depende de no habilitar CORS; Vite lo trae activado en desarrollo y hubo que apagarlo.
- Cerrar sesión llama a un `DELETE .../logout`, porque solo el servidor puede vencer la cookie.

**Para la próxima:** decidir esto al diseñar el login, porque no se puede resolver solo en el front. La cookie impide robar el token, pero no frena un XSS.

## Compra que resiste fallas entre servicios

**Problema:** `cart-service` llamaba a `product-service` una vez por línea en cada lectura del carrito. El Circuit Breaker solo cubría "agregar", su fallback respondía `200` con un carrito vacío, contaba los errores del usuario como fallas y reintentaba una escritura. `sale-service` no tenía protección.

**Solución:**
- Endpoint por lotes `GET /api/products/find/ids`: una sola llamada por carrito, y `cart-service` arma un mapa por id.
- Cada llamada remota vive en un componente aparte (`validator/`). Las anotaciones de Resilience4j actúan a través del proxy de Spring: un método privado, o una llamada dentro de la misma clase, no pasa por él.
- El fallback lanza `ServiceUnavailableException` (`503`) y deja pasar `401`/`403`. El circuito abierto (`CallNotPermittedException`) también responde `503`.
- En `application.yaml`: `ignore-exceptions` para los errores del usuario, `retry-exceptions` solo para fallas de red y `503`, y timeouts cortos en Feign.
- No se reintenta una escritura: el `@Retry` va en la lectura remota, no en el método `@Transactional` que guarda.

**Para la próxima:** configurar Resilience4j desde el primer `@CircuitBreaker`, porque los valores por defecto cuentan cualquier excepción como falla. Y pensar las llamadas remotas por lote antes de meterlas en un loop.

## Un producto que desaparece del carrito

**Problema:** si un producto se borraba de `product-service`, el carrito que lo tenía respondía `404` entero: el cliente no podía ver ni arreglar su carrito, y no había forma de quitar esa línea desde la tienda.

**Solución:**
- `cart-service` ya no corta: arma la línea con `available: false`, el texto "Producto no disponible" y subtotal `0`, así el total no la cuenta. La línea queda hasta que el cliente la quita (quitar solo necesita la línea del carrito, no el producto).
- `sale-service` rechaza con `409` (`UnavailableProductException`) cualquier venta, nueva o recalculada, de un carrito con una línea así, antes de guardar nada.
- La tienda muestra "Ya no está disponible", deja solo "Quitar", y desactiva "Continuar" y "Confirmar".

**Para la próxima:** cuando desaparece un dato de otro servicio, degradar lo que se muestra y bloquear solo la acción irreversible (la compra). Cortar toda la lectura deja al usuario sin forma de arreglarlo.

## Carrito para quien no tiene cuenta

**Problema:** todo el carrito se apoyaba en el id de un cliente: las reglas comparaban el nombre del token con 'client-' + id, y crear un carrito exigía un cliente.

**Solución:**
- `client-service` emite un token de invitado (subject `guest-{uuid}`, rol `ROLE_GUEST`, 7 días) en su propia cookie `bn_guest_token`. Reutiliza el filtro JWT, la cookie y el gateway; no hay un tercer emisor de tokens.
- `Cart` suma `guestId`: el dueño es `client-{idUser}` o el `guestId`. Un invitado solo crea carritos sin `idUser`, y su nombre (`guest-...`) nunca coincide con una regla de cliente.
- El gateway usa la cookie del cliente y solo si no existe, la de invitado. Cerrar sesión borra la del cliente, no la del invitado.
- Al ingresar, el front agrega una por una las líneas del carrito de invitado al del cliente. Las lee antes de iniciar sesión: después, el gateway manda el token del cliente y el carrito del invitado ya no le pertenece.

**Para la próxima:** una identidad anónima también necesita dueño, vencimiento y limpieza. Los carritos de invitado abandonados quedan en la base.

## Los datos del comprador viven en la venta

**Problema:** `sale-service` sacaba el comprador de `cart.idUser` y le pedía sus datos a `client-service` en cada lectura. Eso ataba la compra a una cuenta (un invitado no tiene id) y una caída de `client-service` tumbaba hasta el listado de ventas del admin.

**Solución:**
- `sales/create` recibe un `BuyerDTO` (nombre, apellido, email, teléfono y dirección) validado con `@Valid` y la venta lo guarda como foto, igual que ya hacía con las líneas. `idClient` puede ser `null` (invitado).
- Se borraron `IClientAPI`, `ClientValidator` y `ClientNotFoundException`: `sale-service` ya no llama a `client-service`. `SaleDTO.clientData` se arma con las columnas de la propia venta.
- Las ventas viejas tienen esas columnas en `null` (Hibernate agrega las columnas sola). El mapper no falla: `clientData` sale con campos vacíos.
- La tienda precarga el formulario con el perfil si hay sesión, y es editable: la dirección de envío puede ser otra.
- Un 400 de validación necesita su propio handler: el `@ExceptionHandler(Exception.class)` de último recurso lo habría convertido en un 500.

**Para la próxima:** cuando un dato forma parte de lo que se vendió, se copia en la venta; no se vuelve a pedir a otro servicio. Y apenas existe un `@Valid`, revisar que el `GlobalExceptionHandler` lo traduzca a 400.

## Un solo login para dos tipos de usuario

**Problema:** había dos formularios casi iguales: `/ingresar` (cliente, por email) y `/admin/ingresar` (admin, por usuario). Confundía ("te pide email") y el panel no tenía ningún enlace desde la tienda.

**Solución:**
- Un solo `/ingresar` con el campo "Email o usuario": con `@` va a `client-service` (`loginRequest`), sin `@` a `auth-service` (`/auth/login`). Una llamada, el backend de login no cambia y el error es el mismo en los dos casos.
- Descartado: probar cliente y caer a admin (dos llamadas, y por el tiempo se nota si el usuario existe) y un endpoint nuevo (acopla `auth-service` con `client-service`).
- El admin cae en `/admin` (o donde iba), que suma "Ventas". Para esa pantalla el gateway manda la cookie del admin solo a `GET /api/sales/find/**` y el front toma un 401 ahí como de la sesión del admin; así las dos sesiones conviven en el mismo navegador sin cerrarse entre sí.
- `SaleService.findAll` devuelve lista vacía en vez de 404: una tienda sin ventas no es un error.

**Para la próxima:** dos emisores de token no obligan a dos pantallas; el front puede decidir por la forma del dato. Y una ruta que cambia de dueño (cliente a admin) hay que cambiarla en tres lugares a la vez: gateway, regla de sesión del front y permiso del servicio.
