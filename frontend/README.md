# Tienda Bruno Negro (React + Vite)

Tienda de **demostración**: no toma pedidos reales. El ingreso es uno solo (`/ingresar`): con un email entra un cliente y con un usuario (sin `@`) entra el administrador (usuario `admin` de `auth-service`) y cae en el panel `/admin`. Las contraseñas de los clientes se guardan con BCrypt. La tienda no guarda tokens: el login los deja en cookies `HttpOnly` y el API Gateway los usa solo en las escrituras del panel, en la lectura de ventas (solo la cookie del admin), en `/mi-cuenta`, en el carrito y en la compra (que solo aceptan al dueño); el catálogo es público. En `localStorage` quedan los datos del cliente, sin token, el id del carrito de invitado (`bn.carrito`), y una marca de que el admin ingresó. No publicarla antes de revisar los pendientes de seguridad del [README de la raíz](../README.md#estado-y-roadmap).

## Correrla

1. Desde la raíz del repo, levantá todo: `docker compose up --build -d` (las variables del `.env` están en el [README de la raíz](../README.md#cómo-correrlo)). La tienda compilada queda en <http://localhost:3000>, servida por Caddy.
2. Para desarrollar, en esta carpeta:

```bash
npm install
SEED_ADMIN_PASSWORD=... npm run seed      # carga los productos de ejemplo (ingresa como admin; SEED_ADMIN_USER por defecto "admin")
npm run dev       # http://localhost:5173
```

El navegador llama a `/gw/...` y Vite lo reenvía al API Gateway en `http://localhost:8085`. Para otro puerto (PowerShell): `$env:GATEWAY_URL = 'http://localhost:8081'; npm run dev`.

Las cookies de sesión llevan `Secure`: funcionan en `http://localhost` con Chrome, Edge y Firefox. Para entrar por HTTP desde otro nombre o IP (o con Safari), el backend necesita `COOKIE_SECURE=false`.

## Otros comandos

| Comando | Qué hace |
|---|---|
| `npm test` | Pruebas de precios, filtros, validaciones y llamadas a la API |
| `npm run build` | Genera `dist/` |
| `SEED_ADMIN_PASSWORD=... npm run seed -- 200` | Suma productos genéricos para probar la paginación (solo local) |

## Cómo está armada

| Carpeta | Contenido |
|---|---|
| `src/api/` | Un archivo por servicio; `http.js` normaliza los errores, agrega el header `X-Requested-With` que exige el gateway y vence las cookies al cerrar sesión |
| `src/lib/` | Lógica sin React: precios, catálogo, validaciones |
| `src/state/` | Datos compartidos: sesión, catálogo, carrito (React Context) |
| `src/components/` | Cabecera, menú de categorías, piezas reutilizables |
| `src/pages/` | Una pantalla por archivo |

Orden sugerido para leer el código: `main.jsx` → `App.jsx` → `pages/Home.jsx` (inicio, `/`) → `pages/Catalog.jsx` (catálogo, `/productos`) → `state/catalog.jsx` → `api/products.js`.

## Cómo cambiar las fotos

Las fotos de la portada están en `public/inicio/` y se describen en `src/lib/home.js` (ruta, texto alternativo, título, texto, botón y crédito de cada diapositiva).

1. Copiá la foto nueva sobre `hero-1.jpg`, `hero-2.jpg` o `hero-3.jpg`. Medida recomendada: **1400×900 px**, JPG de hasta **300 KB**.
2. En `src/lib/home.js` actualizá `alt` (qué se ve) y `credit` (el pie de la tienda muestra esos nombres y dice que son de Pexels: si la foto es tuya, ajustá `src/components/Footer.jsx`).
3. Actualizá `public/inicio/CREDITOS.md`.

La foto se recorta según la pantalla (en escritorio queda entre 3:2 y 16:9; en el celular, 2:1): dejá lo importante cerca del centro. Para sumar o quitar diapositivas, agregá o borrá elementos de `SLIDES`.

## Reglas que dependen del backend

- Rutas del admin (piden sesión de administrador; sin ella van a `/ingresar` y vuelven): `/admin` (productos), `/admin/categorias` y `/admin/ventas` (listado de ventas con el contacto del comprador y sus líneas). `/admin/ingresar` redirige a `/ingresar`.
- `GET /sale-service/api/sales/find/*` pertenece a la sesión del **admin**: un 401 o 403 ahí cierra su sesión y no la del cliente (el resto de `sale-service` sigue siendo del cliente). Ver `src/api/http.js`.
- `LocalDate` llega como `yyyy-MM-dd`: `src/lib/date.js` lo parte a mano, porque `new Date('2026-01-05')` es UTC y en Argentina muestra el día anterior.
- Un producto cuyo nombre incluye `(por metro)` pide la cantidad en metros.
- El precio del catálogo repite el cálculo de `PricesHelper`; si cambia allá, cambia `src/lib/price.js`.
- Un carrito con `idCart: 0` es una falla del circuit breaker.
- El carrito es del cliente en sesión o, si no hay, del invitado: `POST /client-service/api/clients/guest` deja la cookie `bn_guest_token` y el id del carrito va en `localStorage` (`bn.carrito`). Al ingresar, las líneas pasan al carrito del cliente.
- `Checkout` pide nombre, apellido, email, teléfono y dirección (precargados con el perfil si hay sesión) y los manda a `sales/create`, con los mismos límites de largo que `BuyerDTO`.
