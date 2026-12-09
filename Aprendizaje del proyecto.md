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
