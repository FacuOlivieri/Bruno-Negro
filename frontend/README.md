# Tienda Bruno Negro (React + Vite)

Tienda de **demostración**: no toma pedidos reales. El panel `/admin` pide ingreso de administrador (usuario `admin` de `auth-service`), y las contraseñas de los clientes se guardan con BCrypt. El cliente usa su token en `/mi-cuenta` para ver y editar su perfil; el resto de los pedidos (catálogo, carrito, compra) sigue sin mandarlo porque son rutas públicas. No publicarla antes de revisar los pendientes de seguridad del [README de la raíz](../README.md#estado-y-roadmap).

## Correrla

1. Desde la raíz del repo, levantá el backend: `docker compose up --build -d`.
2. En esta carpeta:

```bash
npm install
SEED_ADMIN_PASSWORD=... npm run seed      # carga los productos de ejemplo (ingresa como admin; SEED_ADMIN_USER por defecto "admin")
npm run dev       # http://localhost:5173
```

El navegador llama a `/gw/...` y Vite lo reenvía al API Gateway en `http://localhost:8085`. Para otro puerto (PowerShell): `$env:GATEWAY_URL = 'http://localhost:8081'; npm run dev`.

## Otros comandos

| Comando | Qué hace |
|---|---|
| `npm test` | Pruebas de precios, filtros, validaciones y llamadas a la API |
| `npm run build` | Genera `dist/` |
| `SEED_ADMIN_PASSWORD=... npm run seed -- 200` | Suma productos genéricos para probar la paginación (solo local) |

## Cómo está armada

| Carpeta | Contenido |
|---|---|
| `src/api/` | Un archivo por servicio; `http.js` normaliza los errores |
| `src/lib/` | Lógica sin React: precios, catálogo, validaciones |
| `src/state/` | Datos compartidos: sesión, catálogo, carrito (React Context) |
| `src/components/` | Cabecera, menú de categorías, piezas reutilizables |
| `src/pages/` | Una pantalla por archivo |

Orden sugerido para leer el código: `main.jsx` → `App.jsx` → `pages/Catalog.jsx` → `state/catalog.jsx` → `api/products.js`.

## Reglas que dependen del backend

- Un producto cuyo nombre incluye `(por metro)` pide la cantidad en metros.
- El precio del catálogo repite el cálculo de `PricesHelper`; si cambia allá, cambia `src/lib/price.js`.
- Un carrito con `idCart: 0` es una falla del circuit breaker.
