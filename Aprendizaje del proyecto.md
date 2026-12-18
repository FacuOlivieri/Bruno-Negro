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

## Del local al servidor

**Problema:** el proyecto andaba en `localhost`, pero en internet un login sin límite se puede adivinar a fuerza bruta, el gateway publicado en todas las interfaces se salta a Caddy y los secretos de ejemplo sirven de contraseña real.

**Solución:**
- El puerto del gateway queda en `127.0.0.1`. El límite de pedidos (`RateLimitFilter`) cuenta por IP y la saca de `X-Forwarded-For`, que solo es confiable si todo el tráfico pasa por Caddy; con el puerto abierto, cualquiera falsificaría el header.
- El límite vive en el borde (gateway), en memoria y con ventana fija: sin Redis ni dependencias nuevas. El filtro corre antes del `RewritePath` del discovery locator para ver la ruta pública (`/auth-service/auth/login`), no la que recibe el servicio. Lo que no cubre: límite por usuario (con muchas IP se esquiva), bloqueo de cuentas y más de una instancia del gateway.
- Los secretos débiles fallan al arrancar con un mensaje que dice por qué (`PRIVATE_SEC_KEY` de 32 o más en los dos servicios que firman, `ADMIN_PASSWORD` de 12 o más al crear el admin, `DB_PASSWORD` obligatoria en Compose). Una contraseña corta que ya no se usa no impide arrancar.
- Caddy saca el certificado de HTTPS solo si recibe `SITE_ADDRESS`, y lo guarda en un volumen (si se pierde, Let's Encrypt limita cuántos se pueden pedir). Los puertos 80 y 443 salen de variables, así el local sigue en 3000.
- Cabeceras de seguridad en Caddy: CSP con `default-src 'self'` (la tienda no carga nada de afuera), `nosniff`, `frame-ancestors 'none'` y HSTS de una semana: uno largo no se puede deshacer.

**Para la próxima:** pensar cada puerto y cada variable como si estuvieran en internet desde el primer día, y que lo débil falle fuerte al arrancar. Un límite por IP solo sirve si se sabe de dónde sale la IP.

## Página de inicio separada del catálogo

**Problema:** la tienda abría directo en la lista de productos: no había portada que dijera qué se vende, y con la base vacía se veía casi en blanco.

**Solución:**
- `/` es el inicio y el catálogo pasa a `/productos`. Los enlaces viejos (`/?q=…`, `/?categoria=…`) redirigen con la misma consulta.
- El carrusel usa `scroll-snap` y botones, sin librería. La portada no depende de la API; el resto se arma solo con los datos del catálogo.
- Las fotos y sus textos viven en un único módulo (`src/lib/home.js`) para cambiarlas sin tocar componentes.

**Para la próxima:** definir la ruta del inicio desde el principio; moverla después obliga a revisar cada enlace a `/`.

## Cambios masivos de precios y foto completa en la venta

**Problema:** actualizar una marca o categoría era producto por producto, y la venta solo guardaba el precio final: no se podía saber de qué lista y descuentos salía.

**Solución:**
- `PUT /api/products/bulk/prices` y `/bulk/discounts` cambian todo en una transacción. En descuentos, vacío no se toca y 0 lo quita.
- La venta congela precio de lista y los 3 descuentos. Son columnas que admiten `null`: las ventas viejas no los tienen.
- MySQL compara texto sin distinguir mayúsculas y el panel sí las distingue: la marca se vuelve a filtrar en Java.

**Para la próxima:** guardar en la venta desde el principio todo lo que explica el precio; lo que no se congeló no se puede reconstruir.

## Importes en BigDecimal

**Problema:** los precios eran `double`, y el factor del descuento se calculaba en `float`: 1.000.000 con 10% de descuento daba 899.999,98.

**Solución:**
- Importes en `BigDecimal` y columnas `DECIMAL(15,2)`. El redondeo sigue donde estaba (HALF_UP al final del precio unitario, del subtotal y del total) y el porcentaje se convierte con `Float.toString`, sin pasar por binario.
- `ddl-auto: update` no cambia tipos: las bases existentes se migran con `scripts/migrar-importes-decimal.sql`.
- Al dejar de ser primitivo, un campo obligatorio pasa a aceptar `null`: se conserva el 400 con `@JsonSetter(nulls = Nulls.FAIL)`.
- Pendiente: `frontend/src/lib/price.js` todavía imita al `float` viejo y la vista previa de precios puede diferir en centavos.

**Para la próxima:** la plata va en `BigDecimal` desde la primera entidad; cambiar el tipo después obliga a migrar la base.

## Documentación de la API con Swagger

**Problema:** para saber qué operaciones había y qué respondían había que leer el código.

**Solución:**
- `springdoc-openapi` en cada servicio y una sola pantalla en el gateway, apagada salvo `SWAGGER_ENABLED=true`.
- Cada servicio declara como servidor `/<servicio>`: así *Try it out* pasa por el gateway sin habilitar CORS.
- `override-with-generic-response: false`: si no, cada `@ExceptionHandler` agrega sus códigos a todos los endpoints.
- Apagar springdoc no alcanzaba para el 404: el handler genérico de carritos y ventas lo volvía 500, y el webjar de la pantalla se seguía sirviendo en `/webjars`.

**Para la próxima:** probar también el estado apagado, no solo el encendido.

## Integración continua

**Problema:** los tests solo corrían a mano en la máquina de desarrollo, así que nada impedía mergear código roto.

**Solución:**
- Un workflow de GitHub Actions con un job por módulo Java (`matrix`) y otro para el frontend, con MySQL 8 como `service`.
- Los secretos que exige el arranque se reemplazan por valores de relleno en el workflow.
- `client-service` importa `configserver:` como obligatorio, y `SPRING_CLOUD_CONFIG_ENABLED=false` no alcanza (el import queda sin quien lo resuelva). El workflow levanta un servidor de mentira que responde una configuración vacía, sin tocar la configuración de producción.
- `mvnw` commiteado desde Windows queda sin permiso de ejecución: el workflow hace `chmod +x`. Los finales de línea ya los fija `.gitattributes` (`eol=lf`).

**Para la próxima:** armar la CI con el primer test, y probarla en un contenedor Linux sobre una copia limpia: en Windows no se ven los problemas de permisos.

## Una compra, una sola venta

**Problema:** la venta y el carrito viven en bases distintas. Si fallaba el vaciado, o si se confirmaba desde dos pestañas, el mismo carrito generaba dos ventas.

**Solución:**
- El carrito lleva una `purchaseKey` (UUID) que se renueva cada vez que cambia su contenido. La venta la guarda con restricción única.
- Si la clave ya tiene venta, `sale-service` devuelve esa y reintenta vaciar el carrito. Si dos pedidos llegan a la vez, la base rechaza el segundo y sale un `409`.
- La clave la genera el servidor: si la generara el navegador, cada pestaña tendría la suya.

**Para la próxima:** buscar antes de guardar no evita duplicados; lo que los evita es una restricción única en la base.
