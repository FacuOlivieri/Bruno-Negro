# Bruno Negro: e-commerce con microservicios (Spring Cloud + React)

E-commerce de artículos eléctricos armado como **microservicios independientes** con Spring Boot y Spring Cloud, con una tienda web en React. Cubre clientes, catálogo de productos, carrito de compras y ventas. Cada servicio tiene su propia base de datos, se descubre por nombre a través de Eureka y se expone por un API Gateway.

> Proyecto de portafolio en desarrollo. Es una **demostración**: no toma pedidos reales. Ya existe un servicio de login con JWT (`auth-service`), pero **todavía no protege** los endpoints de los demás servicios. La sección [Estado y roadmap](#estado-y-roadmap) detalla qué está terminado y qué falta.

## Stack

| Área | Tecnología |
|---|---|
| Lenguaje / framework | Java 25, Spring Boot 4.1.1 |
| Microservicios | Spring Cloud 2025.1.3 |
| Entrada única | Spring Cloud Gateway (WebFlux) |
| Service discovery | Netflix Eureka (server + clients) |
| Comunicación entre servicios | OpenFeign + Spring Cloud LoadBalancer |
| Resiliencia | Resilience4j (Circuit Breaker y Retry) |
| Seguridad | Spring Security, JWT (`java-jwt`, HMAC256) y BCrypt en `auth-service` |
| Persistencia | Spring Data JPA / Hibernate, MySQL (una base por servicio) |
| Frontend | React 19, React Router, Vite; Dockerfile con Caddy |
| Entorno | Docker Compose, Maven Wrapper, Lombok, Actuator |

## Arquitectura

```mermaid
flowchart TB
    WEB[Tienda React] -->|/gw| GW[api-gateway]
    GW --> SVC
    EU[eureka-server] -. descubrimiento .- GW
    EU -. registro .- SVC
    EU -. registro .- AU[auth-service]
    GW --> AU
    AU --- DB5[(Auth)]

    subgraph SVC[Microservicios: las flechas son llamadas Feign]
        SA[sale-service] --> CA[cart-service]
        CA --> PR[product-service]
        CA --> CL[client-service]
        SA --> CL
    end

    SA --- DB4[(Ventas)]
    CA --- DB3[(Carritos)]
    PR --- DB2[(Productos)]
    CL --- DB1[(Clientes)]
```

Los servicios no conocen host ni puerto de los demás: se llaman por nombre (`@FeignClient(name = "client-service")`) y Eureka + LoadBalancer resuelven la instancia. El gateway genera las rutas a partir de lo registrado en Eureka.

| Servicio | Puerto | Responsabilidad | Base de datos | Llama a |
|---|---|---|---|---|
| `api-gateway` | 80 (8085 en Docker) | Punto de entrada único | — | los cuatro servicios |
| `eureka-server` | 8761 | Registro y descubrimiento de servicios | — | — |
| `auth-service` | 9100 | Login y emisión de tokens JWT; usuarios, roles y permisos | `BN_auth` | — |
| `client-service` | 8000 | Alta, consulta y login de clientes | `BN_clientes` | — |
| `product-service` | 9001 | Productos (con 3 descuentos encadenados) y categorías | `BN_productos` | — |
| `cart-service` | 7000 | Carrito por cliente; calcula precios y totales | `BN_carritos` | client, product |
| `sale-service` | 10000 | Registra ventas a partir de un carrito | `BN_ventas` en Docker, `BN_sales` en local | cart, client |

## Flujos principales

Las llamadas desde la tienda entran por el gateway.

### Agregar un producto al carrito

```mermaid
sequenceDiagram
    actor U as Cliente
    participant GW as api-gateway
    participant CA as cart-service
    participant PR as product-service

    U->>GW: PUT /cart-service/api/carts/add/{idCart}
    GW->>CA: PUT /api/carts/add/{idCart}
    CA->>PR: ¿existe el producto?
    PR-->>CA: producto
    CA->>CA: guarda o suma la cantidad
    loop por cada línea del carrito
        CA->>PR: precio y nombre actuales
        PR-->>CA: producto
    end
    CA-->>GW: carrito con subtotales y total
    GW-->>U: 200
    Note over CA,PR: Si algo falla, el fallback responde 200 con idCart 0
```

### Registrar una venta

```mermaid
sequenceDiagram
    actor U as Cliente
    participant GW as api-gateway
    participant SA as sale-service
    participant CA as cart-service
    participant CL as client-service

    U->>GW: POST /sale-service/api/sales/create?idCarrito=1
    GW->>SA: POST /api/sales/create?idCarrito=1
    rect rgba(128, 128, 128, 0.12)
        Note over SA: Transacción
        SA->>CA: carrito con precios recalculados
        CA-->>SA: líneas y total
        SA->>SA: guarda la foto del carrito
        SA->>CL: datos del cliente
        CL-->>SA: nombre, teléfono y dirección
    end
    Note over SA: Commit
    SA->>CA: vaciar carrito
    Note over SA,CA: Si el vaciado falla, la venta se conserva
    SA-->>GW: venta registrada
    GW-->>U: 201
```

## Modelo de datos

Cada bloque vive en la base de su servicio. Las líneas punteadas son referencias por id entre servicios, **sin claves foráneas**.

```mermaid
erDiagram
    CLIENT {
        long idClient PK
        string email
        string password
    }
    CATEGORY ||--o{ PRODUCT : agrupa
    CATEGORY {
        int idCategory PK
        string name UK
    }
    PRODUCT {
        int idProduct PK
        string code
        string productName
        double unitPrice
        int id_category FK
    }
    CART ||--o{ PRODUCT_DETAIL : contiene
    CART {
        long idCart PK
        long idUser
    }
    PRODUCT_DETAIL {
        long idProductDetail PK
        long id_product
        int productQuantity
        long cart_id FK
    }
    SALE ||--o{ SALE_DETAIL : congela
    SALE {
        long idSale PK
        date saleDate
        long idCart
        long idClient
        double totalPrice
    }
    SALE_DETAIL {
        long idSaleDetail PK
        long idProduct
        string productName
        double unitPrice
        int productQuantity
        double subtotal
        long sale_id FK
    }
    CLIENT ||..o{ CART : "idUser"
    CLIENT ||..o{ SALE : "idClient"
    PRODUCT ||..o{ PRODUCT_DETAIL : "id_product"
    PRODUCT ||..o{ SALE_DETAIL : "idProduct"
```

El diagrama muestra los campos principales; clientes y productos tienen además datos de contacto, descripción, imagen, marca y descuentos.

## Decisiones de diseño

**Una base de datos por servicio.** Ningún servicio lee tablas de otro; todo pasa por su API. Por eso el carrito guarda solo `idUser` e `idProduct` y consulta nombre y precio al momento de mostrarlo.

**La venta guarda una "foto" del carrito.** `SaleDetail` copia nombre, precio unitario y subtotal de cada línea. Si después cambia el precio en `product-service`, las ventas ya hechas no se modifican.

**El carrito se vacía después del commit de la venta.** Venta y carrito viven en bases distintas, así que no hay una transacción que cubra las dos. `SaleService` registra el vaciado con `TransactionSynchronization.afterCommit()`:
- Si el commit de la venta falla, el carrito no se toca y el cliente no pierde nada.
- Si `cart-service` falla después del commit, la venta ya está guardada; se loguea el error y no se revierte.

**Validación de existencia entre servicios.** Crear un carrito valida contra `client-service` que el cliente exista, y cada producto del carrito se consulta en `product-service`.

**Manejo de errores por servicio.** Cada uno tiene un `@RestControllerAdvice` que traduce las excepciones de dominio a respuestas JSON con su status. El formato todavía no es igual en todos.

**Precios con descuentos encadenados.** `PricesHelper` aplica los tres descuentos del producto uno sobre el resultado del anterior y redondea a 2 decimales (`HALF_UP`).

**Resiliencia.** `cart-service` protege sus llamadas a otros servicios con Circuit Breaker y Retry de Resilience4j. Limitación conocida: si falla agregar un producto, el fallback responde `200` con un carrito vacío (`idCart: 0`). El frontend lo trata como error; corregirlo en el backend está en el roadmap.

**Seguridad: `auth-service` emite tokens, los demás servicios los verificarán.** `POST /auth/login` valida usuario y contraseña (BCrypt) y devuelve un JWT firmado con HMAC256 que dura 30 minutos. El token lleva en el claim `authorities` el rol (`ROLE_ADMIN`) y los permisos (`READ`, `CREATE`, `UPDATE`, `DELETE`). La cadena de filtros es stateless: `JwtTokenValidator` lee el header `Authorization: Bearer` antes de `BasicAuthenticationFilter` y responde 401 si el token es inválido o está vencido. Los usuarios de `auth-service` (`UserSec`) son independientes de los clientes de la tienda (`Client`). Estado actual: solo `auth-service` tiene la cadena de filtros; proteger `client`, `product`, `cart` y `sale` (con la misma clave y el mismo emisor) está en el roadmap.

## Cómo correrlo

### Con Docker (recomendado)

Requisitos: Docker Desktop y, para la tienda, Node.js 24.

1. Crear un archivo `.env` en la raíz (está ignorado por Git):

```
DB_PASSWORD=elegi_una_clave
PRIVATE_SEC_KEY=<clave de firma de los tokens: openssl rand -base64 32>
USER_SEC=BRUNO-NEGRO-AUTH
ADMIN_PASSWORD=<contraseña del usuario admin>
```

`PRIVATE_SEC_KEY` y `USER_SEC` son obligatorias: sin ellas `docker compose` no arranca. `ADMIN_PASSWORD` solo se usa la primera vez, para crear el usuario `admin` con la base de `auth-service` vacía; si no se define, no se crea ningún usuario.

2. Levantar el backend:

```bash
docker compose up --build -d
```

3. Esperar a que los servicios aparezcan en el panel de Eureka, <http://localhost:8761>. La API queda en <http://localhost:8085>; en los primeros segundos puede responder `503`.

4. Levantar la tienda:

```bash
cd frontend
npm install
npm run seed      # carga productos de ejemplo
npm run dev       # http://localhost:5173
```

Más detalles en [`frontend/README.md`](frontend/README.md).

### Sin Docker

Requisitos: **JDK 25** y **MySQL** en `localhost:3306`. Las bases se crean solas (`createDatabaseIfNotExist=true`) y las tablas con `ddl-auto: update`. Por defecto se conecta como `root` sin contraseña; para cambiarlo, definir `DB_USER` y `DB_PASSWORD`.

Cada servicio va en su propia terminal, parado en su carpeta. Eureka tiene que arrancar primero:

```bash
cd eureka-server   && ./mvnw spring-boot:run   # 1. siempre primero
cd client-service  && ./mvnw spring-boot:run   # 2. el resto, en cualquier orden
cd product-service && ./mvnw spring-boot:run
cd cart-service    && ./mvnw spring-boot:run
cd sale-service    && ./mvnw spring-boot:run
cd auth-service    && ./mvnw spring-boot:run   # requiere PRIVATE_SEC_KEY, USER_SEC y, la primera vez, ADMIN_PASSWORD
cd api-gateway     && ./mvnw spring-boot:run   # usa el puerto 80
```

Para `auth-service` las tres variables tienen que estar en el entorno del proceso (variables del sistema o la Run Configuration del IDE): Spring no lee el `.env` de la raíz.

En Windows usar `mvnw.cmd`. Para que la tienda use este gateway, definir `GATEWAY_URL=http://localhost:80`.

### Tests

```bash
# Backend: tests unitarios de product-service
cd product-service && ./mvnw test -Dtest="ProductServiceTest,CategoryServiceTest"

# Frontend: precios, filtros, validaciones y llamadas a la API
cd frontend && npm test
```

## API

A través del gateway, cada ruta lleva adelante el nombre del servicio:

```
http://localhost:8085/<nombre-del-servicio>/api/...
```

Por ejemplo: `http://localhost:8085/product-service/api/products/find/all`.

### auth-service: `/auth`

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/auth/login` | Recibe `{"username","password"}` y devuelve `{"username","msg","token"}`. 401 si las credenciales son incorrectas o la cuenta está deshabilitada o bloqueada |

```bash
curl -X POST http://localhost:8085/auth-service/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"<ADMIN_PASSWORD>"}'
```

El token se manda en las rutas protegidas con `Authorization: Bearer <token>`. Hoy el único servicio con la cadena de filtros es `auth-service`, y no tiene rutas protegidas todavía.

### client-service: `/api/clients`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/clients/find/all` | Lista de clientes |
| GET | `/api/clients/find/{id}` | Cliente por id |
| GET | `/api/clients/find/{id}/for-sale` | Datos del cliente que usa sale-service |
| GET | `/api/clients/find/email?email=` | Cliente por email |
| POST | `/api/clients/create` | Crear cliente |
| POST | `/api/clients/loginRequest` | Login (`email` + `password`), responde `true` o `false` |
| PUT | `/api/clients/update/{id}` | Actualizar |
| DELETE | `/api/clients/delete/{id}` | Eliminar |

### product-service: `/api/products` y `/api/categories`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/products/find/all` | Lista de productos |
| GET | `/api/products/find/{id}` | Producto por id |
| GET | `/api/products/find/code?code=` | Producto por código |
| GET | `/api/products/find/filter?brand=&category=` | Filtro por marca y categoría |
| GET | `/api/products/find/category?category=` | Productos por categoría |
| GET | `/api/products/find/summary/all` | Listado resumido |
| GET | `/api/products/find/summary/{id}` | Resumen de un producto |
| POST | `/api/products/create` | Crear producto |
| PUT | `/api/products/update/{id}` | Actualizar |
| DELETE | `/api/products/delete/{id}` | Eliminar |
| GET | `/api/categories/find/all` | Lista de categorías |
| GET | `/api/categories/find/{id}` | Categoría por id |
| POST | `/api/categories/create` | Crear categoría |
| PUT | `/api/categories/update/{id}` | Actualizar |
| DELETE | `/api/categories/delete/{id}` | Eliminar (falla si tiene productos) |

### cart-service: `/api/carts`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/carts/find/all` | Todos los carritos, con precios recalculados |
| GET | `/api/carts/find/{id}` | Carrito por id |
| GET | `/api/carts/find/user?idUser=` | Carrito de un cliente |
| POST | `/api/carts/create` | Crear carrito (valida que el cliente exista) |
| PUT | `/api/carts/add/{idCart}` | Agregar producto o sumar cantidad |
| DELETE | `/api/carts/delete/{idCart}/product/{idProduct}` | Quitar un producto |
| DELETE | `/api/carts/clear/{idCart}` | Vaciar el carrito (queda vivo) |
| DELETE | `/api/carts/delete/{id}` | Eliminar el carrito |

### sale-service: `/api/sales`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/sales/find/all` | Todas las ventas |
| GET | `/api/sales/find/{id}` | Venta por id |
| POST | `/api/sales/create?idCarrito=` | Registrar venta desde un carrito (falla si está vacío) |
| PUT | `/api/sales/update/{idSale}` | Recalcular la venta desde un carrito |
| DELETE | `/api/sales/delete/{idSale}` | Eliminar |

### Ejemplo: de la compra a la venta

Para Bash (en Windows, Git Bash), con la base vacía: los ids empiezan en 1.

```bash
API=http://localhost:8085
JSON="Content-Type: application/json"

# 1. Cliente
curl -X POST $API/client-service/api/clients/create -H "$JSON" \
  -d '{"firstName":"Ana","surname":"Perez","email":"ana@mail.com","password":"1234","cellPhone":"111","address":"Calle 1"}'

# 2. Categoría y producto (hay que mandar los tres descuentos, aunque sean 0)
curl -X POST $API/product-service/api/categories/create -H "$JSON" -d '{"name":"Termicas"}'
curl -X POST $API/product-service/api/products/create -H "$JSON" \
  -d '{"code":"TER-001","productName":"Llave termica","description":"Bipolar","unitPrice":10000,"idCategory":1,"imageUrl":"","brand":"Sica","firstDescount":10,"secondDescount":0,"thirdDescount":0}'

# 3. Carrito del cliente y producto dentro
curl -X POST $API/cart-service/api/carts/create -H "$JSON" -d '{"idUser":1}'
curl -X PUT  $API/cart-service/api/carts/add/1 -H "$JSON" -d '{"idProduct":1,"quantity":2}'

# 4. Venta: congela el carrito y lo vacía
curl -X POST "$API/sale-service/api/sales/create?idCarrito=1"
```

## Estado y roadmap

**Hecho**
- [x] Eureka, descubrimiento y Feign entre los cuatro servicios
- [x] API Gateway como punto de entrada único
- [x] Docker Compose para MySQL, Eureka, el gateway y los cuatro servicios
- [x] CRUD de clientes, productos, categorías, carritos y ventas
- [x] Manejo global de excepciones en cada servicio
- [x] Venta con foto del carrito y vaciado post-commit
- [x] Circuit Breaker y Retry en `cart-service` (primera versión)
- [x] Tests unitarios de `product-service`
- [x] Tienda en React: catálogo, producto, registro e ingreso, carrito y confirmación
- [x] `auth-service`: login con JWT y BCrypt, usuarios, roles y permisos, y cadena de filtros stateless

**Pendiente**
- [ ] Probar la tienda de punta a punta contra el backend real
- [ ] Sumar el frontend a `docker-compose` y desplegar en un servidor
- [ ] Proteger `client`, `product`, `cart` y `sale` con el JWT (filtro, reglas por ruta y `@PreAuthorize`) y reenviar el token en las llamadas Feign entre servicios
- [ ] Conectar la tienda con el login: guardar el token y definir cómo se autentican los clientes (hoy sus contraseñas siguen en texto plano en `client-service`)
- [ ] Endpoints para crear usuarios, roles y permisos en `auth-service`
- [ ] Terminar el Circuit Breaker (configuración en `application.yaml`, fallbacks que respondan 503 en vez de datos vacíos) y aplicarlo en `sale-service`
- [ ] Integrar `config-server` (el módulo existe, pero los servicios todavía no lo usan)
- [ ] Unificar el formato de error y el nombre de la base de ventas
- [ ] Bean Validation (`@Valid`) en los request DTO
- [ ] Tests de `cart-service` y `sale-service`
- [ ] Rutas REST (`GET /carts`, `POST /carts`) en lugar de `/find/all` y `/create`
- [ ] `BigDecimal` para importes en lugar de `double`
- [ ] Documentación OpenAPI/Swagger
- [ ] Panel de administración en el frontend

## Estructura del repo

```
Bruno-Negro/
├── api-gateway/        Punto de entrada único
├── eureka-server/      Registro de servicios
├── auth-service/       Login, tokens JWT, usuarios, roles y permisos
├── client-service/     Clientes y login
├── product-service/    Productos y categorías
├── cart-service/       Carritos y cálculo de precios
├── sale-service/       Ventas
├── config-server/      Servidor de configuración (sin integrar)
├── config-data/        Archivos que serviría config-server
├── frontend/           Tienda web (React + Vite)
└── docker-compose.yml
```

Cada servicio de negocio sigue la misma estructura por capas: `controller` → `service` → `repository`, con `dto`, `mapper`, `model` y `exception`.
