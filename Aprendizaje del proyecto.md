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
