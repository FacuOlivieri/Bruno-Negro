# Bruno Negro: e-commerce con microservicios (Spring Cloud + React)

[![CI](https://github.com/FacuOlivieri/Bruno-Negro/actions/workflows/ci.yml/badge.svg)](https://github.com/FacuOlivieri/Bruno-Negro/actions/workflows/ci.yml)

E-commerce de artículos eléctricos armado como **microservicios independientes** con Spring Boot y Spring Cloud, con una tienda web en React. Cubre clientes, catálogo de productos, carrito de compras y ventas. Cada servicio tiene su propia base de datos, se descubre por nombre a través de Eureka y se expone por un API Gateway.

> Proyecto de portafolio en desarrollo. Es una **demostración**: no toma pedidos reales. Los endpoints de escritura están protegidos con JWT: un servicio de login (`auth-service`) emite los tokens y `client`, `product`, `cart` y `sale` los verifican. El cliente usa el suyo en "Mi cuenta", en el carrito y en la compra, y quien no tiene cuenta usa un token de invitado para armar el carrito y comprar: cada uno accede solo a lo propio. La sección [Estado y roadmap](#estado-y-roadmap) detalla qué está terminado y qué falta.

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
| Frontend | React 19, React Router, Vite; en Docker se sirve con Caddy |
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
    end

    SA --- DB4[(Ventas)]
    CA --- DB3[(Carritos)]
    PR --- DB2[(Productos)]
    CL --- DB1[(Clientes)]
```

Los servicios no conocen host ni puerto de los demás: se llaman por nombre (`@FeignClient(name = "client-service")`) y Eureka + LoadBalancer resuelven la instancia. El gateway genera las rutas a partir de lo registrado en Eureka, salvo `config-server`, que queda fuera.

| Servicio | Puerto | Responsabilidad | Base de datos | Llama a |
|---|---|---|---|---|
| `frontend` | 3000 en Docker (5173 con `npm run dev`) | Tienda web; reenvía `/gw` al gateway | — | api-gateway |
| `api-gateway` | 80 (8085 en Docker) | Punto de entrada único | — | los cuatro servicios |
| `eureka-server` | 8761 | Registro y descubrimiento de servicios (pide usuario y contraseña) | — | — |
| `config-server` | 8888 | Sirve la configuración de `config-data/` desde GitHub; por ahora solo la usa `client-service` (pide usuario y contraseña) | — | GitHub |
| `auth-service` | 9100 | Login y emisión de tokens JWT; usuarios, roles y permisos | `BN_auth` | — |
| `client-service` | 8000 | Alta, consulta y login de clientes; token de invitado | `BN_clientes` | — |
| `product-service` | 9001 | Productos (con 3 descuentos encadenados) y categorías | `BN_productos` | — |
| `cart-service` | 7000 | Carrito por cliente o invitado; calcula precios y totales | `BN_carritos` | client, product |
| `sale-service` | 10000 | Registra ventas a partir de un carrito | `BN_ventas` en Docker, `BN_sales` en local | cart |

## Flujos principales

Las llamadas desde la tienda entran por el gateway.

### Carrito de invitado

Sin cuenta también se arma un carrito. La primera vez, la tienda pide un token de invitado y crea el carrito; el id del carrito queda en `localStorage` (`bn.carrito`) y el token, en la cookie `bn_guest_token`.

```mermaid
sequenceDiagram
    actor U as Invitado
    participant GW as api-gateway
    participant CL as client-service
    participant CA as cart-service

    U->>GW: POST /client-service/api/clients/guest
    GW->>CL: POST /api/clients/guest
    CL-->>U: 204 + cookie bn_guest_token (guest-{uuid}, 7 días)
    U->>GW: POST /cart-service/api/carts/create con {} (la cookie pasa a Authorization)
    GW->>CA: POST /api/carts/create
    Note over CA: Sin idUser es de invitado: guestId = nombre del token. Con idUser, 403
    CA-->>U: 201 con idCart
```

Al iniciar sesión o registrarse, la tienda pasa las líneas del carrito de invitado al carrito del cliente (las agrega una por una) y olvida el id guardado solo si pasaron todas. Las lee antes de ingresar: después el gateway manda el token del cliente, que no es dueño del carrito de invitado.

### Agregar un producto al carrito

```mermaid
sequenceDiagram
    actor U as Cliente o invitado
    participant GW as api-gateway
    participant CA as cart-service
    participant PR as product-service

    U->>GW: PUT /cart-service/api/carts/add/{idCart} (con su token o el de invitado)
    GW->>CA: PUT /api/carts/add/{idCart}
    CA->>CA: ¿el carrito es de quien llama? (si no, 401 o 403)
    CA->>PR: ¿existe el producto?
    PR-->>CA: producto
    CA->>CA: guarda o suma la cantidad
    CA->>PR: GET /find/ids?ids=... (todas las líneas en una llamada)
    PR-->>CA: precio y nombre actuales de cada producto
    CA-->>GW: carrito con subtotales y total
    GW-->>U: 200
    Note over CA,PR: Si product-service no responde (tras los reintentos o con el circuito abierto), 503
```

### Registrar una venta

Compra un cliente o un invitado. El cuerpo lleva los datos de contacto (nombre, apellido, email, teléfono y dirección); la tienda precarga el formulario con el perfil si hay sesión. `sale-service` no consulta a `client-service`: guarda esos datos en la venta.

```mermaid
sequenceDiagram
    actor U as Cliente o invitado
    participant GW as api-gateway
    participant SA as sale-service
    participant CA as cart-service

    U->>GW: POST /sale-service/api/sales/create?idCarrito=1 + datos de contacto (con su token)
    GW->>SA: POST /api/sales/create?idCarrito=1
    Note over SA: 400 si algún dato falta o el email no es válido, antes de guardar nada
    rect rgba(128, 128, 128, 0.12)
        Note over SA: Transacción
        SA->>CA: carrito con precios recalculados (token reenviado)
        Note over CA: 403 si el carrito es de otro
        CA-->>SA: líneas y total
        Note over SA: 409 si alguna línea ya no está disponible
        SA->>SA: guarda la foto del carrito y del comprador
    end
    Note over SA: Commit
    SA->>CA: vaciar carrito (con el mismo token)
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
        long idUser "null si es de invitado"
        string guestId "null si es de un cliente"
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
        long idClient "null si compró un invitado"
        double totalPrice
        string firstName
        string surname
        string email
        string cellPhone
        string address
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

**Una base de datos por servicio.** Ningún servicio lee tablas de otro; todo pasa por su API. Por eso el carrito guarda solo `idUser` (o `guestId`, si es de un invitado) e `idProduct` y consulta nombre y precio al momento de mostrarlo.

**La venta guarda una "foto" del carrito y del comprador.** `SaleDetail` copia nombre, precio unitario y subtotal de cada línea. Si después cambia el precio en `product-service`, las ventas ya hechas no se modifican. Lo mismo con el contacto: nombre, apellido, email, teléfono y dirección se guardan en la `Sale` (todos con `@NotBlank` y `@Size`, el email también con `@Email`, validados con `@Valid`). Por eso `sale-service` no depende de `client-service`: si cae, igual se vende. `idClient` es `null` cuando compra un invitado. **Las ventas anteriores a este cambio no tienen datos de contacto**: salen con esos campos vacíos.

**El carrito se vacía después del commit de la venta.** Venta y carrito viven en bases distintas, así que no hay una transacción que cubra las dos. `SaleService` registra el vaciado con `TransactionSynchronization.afterCommit()`:
- Si el commit de la venta falla, el carrito no se toca y el cliente no pierde nada.
- Si `cart-service` falla después del commit, la venta ya está guardada; se loguea el error y no se revierte.

**Validación de existencia entre servicios.** Crear un carrito de cliente valida contra `client-service` que el cliente exista, y los productos del carrito se consultan en `product-service` con una sola llamada por lotes (`find/ids`).

**Manejo de errores por servicio.** Cada uno tiene un `@RestControllerAdvice` que traduce las excepciones de dominio a respuestas JSON con su status. El formato todavía no es igual en todos.

**Precios con descuentos encadenados.** `PricesHelper` aplica los tres descuentos del producto uno sobre el resultado del anterior y redondea a 2 decimales (`HALF_UP`).

**Resiliencia.** `cart-service` y `sale-service` protegen sus llamadas Feign con Circuit Breaker y Retry de Resilience4j. Cada llamada remota vive en un componente aparte (`validator/`), porque las anotaciones solo actúan a través del proxy de Spring. Si el otro servicio no responde, la respuesta es `503`, nunca datos vacíos; un `401` o `403` pasa tal cual. Solo se reintentan fallas de red y `503`, nunca un `4xx` ni una escritura. Los errores del usuario (producto, carrito o cliente inexistente, cantidad inválida) no abren el circuito. Feign corta a los 2 s para conectar y a los 3 s para leer.

**Seguridad: JWT, BCrypt y `@PreAuthorize`.** Dos servicios emiten tokens y cuatro los verifican con la misma clave (`PRIVATE_SEC_KEY`) y el mismo emisor (`USER_SEC`):

- `auth-service`: `POST /auth/login` valida usuario y contraseña (BCrypt) y devuelve un JWT firmado con HMAC256 que dura 2 horas. Es el login de los administradores; el token lleva el rol (`ROLE_ADMIN`) y los permisos (`READ`, `CREATE`, `UPDATE`, `DELETE`) en el claim `authorities`.
- `client-service`: `POST /api/clients/loginRequest` valida el email y la contraseña del cliente (guardada con BCrypt) y devuelve `{ client, token }`. Ese token tiene el rol `ROLE_USER`, el subject `client-{id}` y también dura 2 horas. Las contraseñas guardadas antes en texto plano se pasan a BCrypt solas en el primer ingreso.
- `client-service`, `product-service`, `cart-service` y `sale-service` verifican el token con `JwtTokenValidator`, un filtro stateless que va antes de `BasicAuthenticationFilter` y responde 401 si el token es inválido o está vencido. El filtro solo identifica a quien llama: la cadena deja pasar todo y **cada regla de acceso está en un `@PreAuthorize` en el método del controller**. `ControllerSecurityTest` (en `client`, `product` y `sale`) falla si algún método queda sin anotación.
- `cart-service` y `sale-service` reenvían el header `Authorization` en sus llamadas Feign (`FeignAuthInterceptor`).
- **La tienda no guarda tokens.** Los dos logins, además de devolver el JWT en el body (para curl, `npm run seed` y otros clientes), lo dejan en una cookie `HttpOnly`, `SameSite=Strict`, `Secure`, que dura lo mismo que el token: `bn_admin_token` y `bn_client_token`. Quien no tiene cuenta recibe de `client-service` (`POST /api/clients/guest`) un token de invitado (`guest-{uuid}`, rol `ROLE_GUEST`, 7 días) en `bn_guest_token`. Un filtro de `api-gateway` (`CookieAuthFilter`) la convierte en `Authorization: Bearer` solo donde hace falta: la del admin en las escrituras de `product-service` y en la lectura de ventas (`GET /api/sales/find/**`, solo ella: nunca entra al flujo de compra); la del cliente en `find/{id}`, `update/{id}`, `cart-service` y `sale-service` (en estos dos, si no hay cookie de cliente, la de invitado). Si el pedido ya trae `Authorization`, gana ese header.
- **CSRF.** El gateway usa la cookie solo si el pedido trae el header `X-Requested-With`: otro origen no puede agregarlo sin un preflight CORS, y no hay CORS configurado. Quien agregue CORS tiene que revisar esta protección. Como el navegador no puede borrar una cookie `HttpOnly`, cada sesión se cierra con su `DELETE .../logout`, que la vence (el token sigue siendo válido hasta que expira).

Quién puede qué (la columna *Acceso* de la sección [API](#api) lo detalla): registrarse, ingresar y leer el catálogo no piden token. El carrito, la compra y los datos de un cliente son solo del dueño o de un `ADMIN`: `cart-service` compara el subject del token con el dueño del carrito (`client-{id}` o el `guestId` del invitado; un invitado solo crea carritos sin `idUser`, y su nombre `guest-{uuid}` nunca coincide con una regla de cliente), y `sale-service` se apoya en esa regla porque lee y vacía el carrito con el token de quien compra (acepta a cualquier autenticado, invitados incluidos). Cualquiera puede pedir un token de invitado, así que cualquiera puede crear carritos y ventas de prueba: el gateway frena el abuso por IP (ver "Límite de pedidos"), pero no hay limpieza de carritos abandonados. Crear, editar y borrar productos y categorías, ver, editar y borrar ventas, listar clientes, carritos o ventas, y borrar clientes, son solo `ADMIN`.

**Límite de pedidos en el gateway.** `RateLimitFilter` cuenta los pedidos `POST` por IP en una ventana fija y responde `429` con `Retry-After` y `{"message": ...}` al pasarse. Por defecto: ingreso (`/auth-service/auth/login` y `/client-service/api/clients/loginRequest`, comparten cuota) 10 por minuto; registro (`clients/create`) 5 por hora; token de invitado (`clients/guest`) 10 por minuto; compra (`sales/create`) 10 por minuto. Se ajusta en `rate-limit.*` de `api-gateway/src/main/resources/application.yaml`. Los contadores viven en la memoria de una sola instancia del gateway: con varias habría que pasarlos a Redis. La IP es la última entrada de `X-Forwarded-For`, que pone Caddy; por eso el puerto del gateway se publica solo en `127.0.0.1` (si estuviera abierto, cualquiera falsificaría el header). Es un freno por IP: no limita por usuario ni bloquea cuentas, y quien cambia de IP lo esquiva.

**Secretos que se validan al arrancar.** `auth-service` y `client-service` (los dos que firman tokens) no arrancan si `PRIVATE_SEC_KEY` tiene menos de 32 caracteres, y `auth-service` tampoco si `ADMIN_PASSWORD` tiene menos de 12 y va a crear el admin (base vacía): el error dice por qué. Una contraseña corta que ya no se usa (el admin existe) no impide arrancar. `docker compose` tampoco arranca sin `DB_PASSWORD`.

**Eureka y config-server con HTTP Basic.** El gateway y los servicios reenvían tokens de usuarios y administradores a lo que figure en Eureka: sin autenticación, cualquiera podía registrar una instancia falsa y recibirlos. Hoy los dos servidores piden usuario y contraseña en todas sus rutas (incluido el panel de Eureka), las contraseñas salen de variables de entorno sin valor por defecto y en Docker los puertos 8761 y 8888 se publican solo en `127.0.0.1`. El gateway no genera ruta hacia `config-server` (`include-expression`). La contraseña de Eureka viaja dentro de la URL `defaultZone`, así que solo admite letras, números y `. _ ~ -`: con otros caracteres `eureka-server` no arranca.

**Un solo formulario de ingreso.** La tienda tiene un único `/ingresar` con el campo "Email o usuario": si tiene `@` llama a `client-service` (`loginRequest`) y si no a `auth-service` (`/auth/login`), y en los dos casos el error es el mismo ("Email, usuario o contraseña incorrectos."). El administrador entra con su usuario y cae en `/admin` (productos, categorías y ventas); mientras tenga sesión, la cabecera de la tienda suma un enlace "Administración". Los dos emisores de token no cambian, solo la pantalla.

Los usuarios de `auth-service` (`UserSec`) son independientes de los clientes de la tienda (`Client`). Un token vencido o alterado en el header `Authorization` devuelve 401 incluso en las rutas públicas, porque el filtro lo rechaza antes; por eso el gateway no convierte la cookie en esas rutas.

## Cómo correrlo

### Con Docker (recomendado)

Requisitos: Docker Desktop y, para cargar productos de ejemplo o desarrollar la tienda, Node.js 24.

1. Copiar `.env.example` a `.env` en la raíz (está ignorado por Git) y completarlo:

```
DB_PASSWORD=<openssl rand -hex 32>
PRIVATE_SEC_KEY=<clave de firma de los tokens, mínimo 32 caracteres: openssl rand -hex 32>
USER_SEC=BRUNO-NEGRO-AUTH
ADMIN_PASSWORD=<contraseña del usuario admin, mínimo 12 caracteres: openssl rand -hex 16>
EUREKA_PASSWORD=<openssl rand -hex 32>
CONFIG_SERVER_PASSWORD=<openssl rand -hex 32, otra distinta>
```

`DB_PASSWORD`, `PRIVATE_SEC_KEY`, `USER_SEC`, `EUREKA_PASSWORD` y `CONFIG_SERVER_PASSWORD` son obligatorias: sin ellas `docker compose` no arranca. Los usuarios de Eureka y de `config-server` son `eureka` y `config`; se cambian con `EUREKA_USER` y `CONFIG_SERVER_USER` (opcionales). `EUREKA_USER` y `EUREKA_PASSWORD` van dentro de una URL: usar solo letras, números y `. _ ~ -`. `ADMIN_PASSWORD` solo se usa la primera vez, para crear el usuario administrador (`admin`, o el que se defina en `ADMIN_USER`) con la base de `auth-service` vacía; si no se define, no se crea ningún usuario. Cambiarla después no tiene efecto. El panel de administración y `npm run seed` ingresan con ese usuario.

Las cookies de sesión llevan `Secure`. Chrome, Edge y Firefox las aceptan en `http://localhost`; para usar la tienda por HTTP plano en otro nombre o IP (o con Safari en local), agregar `COOKIE_SECURE=false`. Así el token viaja sin cifrar: con HTTPS no definirla.

2. Levantar todo (backend y tienda). `--build` es necesario para no reusar imágenes viejas:

```bash
docker compose up --build -d
```

3. Esperar a que los servicios aparezcan en el panel de Eureka, <http://localhost:8761> (pide el usuario `eureka` y `EUREKA_PASSWORD`). La tienda queda en <http://localhost:3000> y la API en <http://localhost:8085>; en los primeros segundos puede responder `503`.

4. Cargar productos de ejemplo y, solo si se va a modificar la tienda, levantarla con recarga en caliente:

```bash
cd frontend
npm install
SEED_ADMIN_PASSWORD=<ADMIN_PASSWORD> npm run seed
npm run dev       # http://localhost:5173
```

Más detalles en [`frontend/README.md`](frontend/README.md).

### Instalación anterior: pasar los importes a `DECIMAL`

Solo para una base creada cuando los precios eran `double`; una instalación nueva ya nace bien. `ddl-auto: update` no cambia el tipo de una columna existente, así que se hace una vez con [`scripts/migrar-importes-decimal.sql`](scripts/migrar-importes-decimal.sql). Desde la raíz del proyecto, con el contenedor `mysql` levantado:

```bash
docker compose build
docker compose stop product-service cart-service sale-service

# Todo encadenado con &&: si un paso falla, no sigue (no migra sin respaldo ni levanta a medio migrar)
# 1. Respaldo, fuera del repo (tiene datos de compradores)
docker compose exec -T mysql sh -c 'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --single-transaction --databases BN_productos BN_ventas --result-file=/tmp/antes-decimal.sql' &&
docker compose cp mysql:/tmp/antes-decimal.sql ../antes-decimal.sql &&
# 2. Migración
docker compose cp scripts/migrar-importes-decimal.sql mysql:/tmp/migrar.sql &&
docker compose exec -T mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" < /tmp/migrar.sql' &&
docker compose up -d
```

Los valores se conservan redondeados a 2 decimales (`0.30000000000000004` queda en `0.30`). Para volver atrás, restaurar el respaldo (ver "Restaurar" en [Publicar en un servidor](#publicar-en-un-servidor)).

### Instalación anterior: clave de compra en los carritos

Cada carrito lleva una clave que cambia con su contenido, y una venta no puede repetirla: así una compra no se registra dos veces. Los carritos anteriores no la tienen y quedan sin esa protección hasta que cambien. Para dársela, una vez:

```bash
docker compose up -d --build cart-service
# Esperar a que arranque: Hibernate crea la columna. Si el script dice "Unknown column", repetirlo en unos segundos
docker compose cp scripts/clave-de-compra-carritos.sql mysql:/tmp/clave.sql &&
docker compose exec -T mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" < /tmp/clave.sql' &&
docker compose up -d --build sale-service frontend
```

### Sin Docker

Requisitos: **JDK 25** y **MySQL** en `localhost:3306`. Las bases se crean solas (`createDatabaseIfNotExist=true`) y las tablas con `ddl-auto: update`. Por defecto se conecta como `root` sin contraseña; para cambiarlo, definir `DB_USER` y `DB_PASSWORD`.

Cada servicio va en su propia terminal, parado en su carpeta. Primero Eureka y después `config-server`: `client-service` no arranca si no lo encuentra en `localhost:8888`.

```bash
cd eureka-server   && ./mvnw spring-boot:run   # 1. siempre primero
cd config-server   && ./mvnw spring-boot:run   # 2. antes que client-service
cd client-service  && ./mvnw spring-boot:run   # 3. el resto, en cualquier orden
cd product-service && ./mvnw spring-boot:run
cd cart-service    && ./mvnw spring-boot:run
cd sale-service    && ./mvnw spring-boot:run
cd auth-service    && ./mvnw spring-boot:run   # requiere PRIVATE_SEC_KEY, USER_SEC y, la primera vez, ADMIN_PASSWORD
cd api-gateway     && ./mvnw spring-boot:run   # usa el puerto 80
```

Todos los procesos, incluido `eureka-server`, necesitan `EUREKA_PASSWORD` con el mismo valor; sin ella los clientes arrancan pero no logran registrarse. `config-server` y `client-service` necesitan además `CONFIG_SERVER_PASSWORD`. Sin Docker, 8761 y 8888 escuchan en todas las interfaces: solo los protege la contraseña.

Para `auth-service` las variables (`PRIVATE_SEC_KEY`, `USER_SEC` y `ADMIN_PASSWORD`) tienen que estar en el entorno del proceso (variables del sistema o la Run Configuration del IDE): Spring no lee el `.env` de la raíz.

`client-service`, `product-service`, `cart-service` y `sale-service` también necesitan `PRIVATE_SEC_KEY` y `USER_SEC` en su entorno, con los mismos valores. `COOKIE_SECURE` (opcional, `true` por defecto) la leen `auth-service` y `client-service`.

En Windows usar `mvnw.cmd`. La tienda se levanta con `npm run dev` en `frontend/`; para que use este gateway, definir `GATEWAY_URL=http://localhost:80`.

`config-server` lee `config-data/` de la rama `main` **en GitHub**, no de la copia local: necesita internet, y un cambio ahí recién se aplica después de hacer push y reiniciar el servicio. Para las claves que están en los dos lados, `config-data/client-service.yaml` pisa al `application.yaml` de `client-service`, salvo `eureka.client.service-url.defaultZone`: está en un documento aparte para que gane el local.

### Tests

```bash
# Backend: tests unitarios de product-service
cd product-service && ./mvnw test -Dtest="ProductServiceTest,CategoryServiceTest"

# Frontend: precios, filtros, validaciones y llamadas a la API
cd frontend && npm test
```

## Integración continua

GitHub Actions (`.github/workflows/ci.yml`) corre en cada pull request, en cada push a `main` y a mano (*Run workflow*). Un push nuevo a la misma rama cancela la corrida anterior.

- **Backend:** `./mvnw test` en cada uno de los ocho módulos, con Java 25 y un MySQL 8 descartable. `auth-service` todavía no tiene tests: ahí solo verifica que compile.
- **Frontend:** `npm ci`, `npm test` y `npm run build` con Node 24, la versión de su Dockerfile.

Las claves que aparecen en el workflow son de relleno para los tests, no secretos. `config-server` no se levanta: para `client-service` un servidor mínimo en el puerto 8888 responde una configuración vacía, así que la CI no prueba lo que sirve `config-data/`.

## Publicar en un servidor

Pensado para una **demo pública**, no para vender: no hay cobro, y los carritos de invitado abandonados no se limpian. Con Docker, un VPS y un dominio propio.

1. **Servidor.** Linux con Docker y el plugin de Compose. Se recomiendan 8 GB de RAM; con 4 GB queda justo y no se probó. Son 8 JVM, MySQL y Caddy, y el tope de heap de cada JVM (`-Xmx320m` en `JAVA_TOOL_OPTIONS` de `docker-compose.yml`, sin probar con carga) no es todo lo que ocupa: suman el metaspace, las pilas de hilos, los buffers directos y MySQL. Después del primer arranque mirar `docker stats` y `docker compose ps`: un servicio que se reinicia en bucle suele tener un secreto débil (ver `docker compose logs <servicio>`).
2. **DNS.** Un registro `A` de `tudominio.com` hacia la IP del servidor, antes de levantar nada: Caddy pide el certificado al arrancar.
3. **Firewall.** Abrir solo 22 (SSH), 80 y 443 (esta última en TCP y UDP: el UDP es HTTP/3). El gateway (`8085`), Eureka (`8761`) y `config-server` (`8888`) escuchan en `127.0.0.1`; el resto de los servicios no publican puertos. No abrir el `8085`: el límite de pedidos confía en que todo el tráfico pasa por Caddy.
4. **Internet.** `config-server` lee `config-data/` de la rama `main` en GitHub: el servidor necesita salida a internet y esos archivos tienen que estar publicados, o `client-service` no arranca.
5. **`.env`.** Copiar `.env.example` y generar cada valor (`openssl rand -hex 32`). Además de las obligatorias, para el servidor:

   ```
   SITE_ADDRESS=tudominio.com
   HTTP_PORT=80
   HTTPS_PORT=443
   ```

   Sin `HTTP_PORT=80` y `HTTPS_PORT=443`, Caddy no recibe el desafío del certificado ni el tráfico HTTPS (por defecto son `3000` y `3443`, para correr en local). `COOKIE_SECURE` no se toca: con HTTPS las cookies tienen que ser `Secure`.
6. **Levantar.**

   ```bash
   docker compose up -d --build
   ```

   Todos los servicios reinician solos (`unless-stopped`), así que el arranque desordenado de `eureka-server` y `config-server` se resuelve con reintentos. Tarda unos minutos; en ese rato el gateway puede responder `503`. Ver `docker compose ps` y `docker compose logs -f <servicio>`. Cuando el certificado está listo, `https://tudominio.com` abre la tienda.
7. **Catálogo.** Con Node.js 24 en el servidor (o desde otra máquina contra el `8085`, por un túnel SSH), sembrar los productos de ejemplo por el gateway local:

   ```bash
   cd frontend
   read -rs SEED_ADMIN_PASSWORD; export SEED_ADMIN_PASSWORD   # pegar la ADMIN_PASSWORD: no queda en el historial ni en `ps`
   GATEWAY_URL=http://127.0.0.1:8085 npm run seed
   unset SEED_ADMIN_PASSWORD
   ```

   El seed solo usa Node.js, no hace falta `npm install`. Si se definió `ADMIN_USER`, agregar `SEED_ADMIN_USER=<ADMIN_USER>`. Las fotos de ejemplo salen de la propia tienda (`frontend/public/productos`).
8. **Respaldos.** Las ventas y los clientes están en MySQL, y las fotos que sube el admin en el volumen `product-images`. Guardar este script **fuera del repo** (por ejemplo `~/respaldos/backup.sh`, con `chmod +x`). Vuelca solo las cinco bases `BN_*` y las fotos, y borra lo que tenga más de 14 días:

   ```bash
   #!/usr/bin/env bash
   set -euo pipefail

   cd ~/Bruno-Negro                 # la carpeta del proyecto (donde está docker-compose.yml): ajustar
   destino=~/respaldos              # fuera del repo
   fecha=$(date +%F)
   mkdir -p "$destino"

   # Se escribe a un .tmp y se renombra al final: si algo falla no queda un respaldo a medias con nombre válido
   docker compose exec -T mysql sh -c 'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --single-transaction --databases BN_auth BN_carritos BN_clientes BN_productos BN_ventas' \
     | gzip > "$destino/bases-$fecha.sql.gz.tmp"
   mv "$destino/bases-$fecha.sql.gz.tmp" "$destino/bases-$fecha.sql.gz"

   # El nombre del volumen lleva el prefijo del proyecto de Compose (`docker volume ls` lo muestra)
   docker run --rm -v bruno-negro_product-images:/datos -v "$destino":/destino alpine \
     tar czf "/destino/fotos-$fecha.tgz.tmp" -C /datos .
   mv "$destino/fotos-$fecha.tgz.tmp" "$destino/fotos-$fecha.tgz"

   find "$destino" -type f \( -name 'bases-*' -o -name 'fotos-*' \) -mtime +14 -delete
   ```

   Y en `crontab -e` (todos los días a las 3:30; el usuario tiene que poder usar Docker; no usar `%` sin escapar en una línea de cron):

   ```
   30 3 * * * /bin/bash /home/usuario/respaldos/backup.sh >> /home/usuario/respaldos/backup.log 2>&1
   ```

   Un respaldo que vive solo en el servidor se pierde con el servidor: copiarlos a otro lado (`scp`, `rclone`, otro disco).

   **Restaurar.** Con el mismo `DB_PASSWORD` en el `.env` (la contraseña de `root` vive en el volumen de MySQL, no en el respaldo):

   ```bash
   docker compose stop                    # que ningún servicio escriba mientras se restaura
   docker compose up -d mysql             # esperar a que `docker compose ps` lo muestre healthy
   gunzip -c ~/respaldos/bases-AAAA-MM-DD.sql.gz | docker compose exec -T mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD"'
   docker run --rm -v bruno-negro_product-images:/datos -v ~/respaldos:/origen alpine tar xzf /origen/fotos-AAAA-MM-DD.tgz -C /datos
   docker compose up -d
   ```

   El volcado trae `CREATE DATABASE` y `DROP TABLE` por cada tabla: crea las bases que falten (servidor nuevo) y pisa las tablas de las que existen. No se usa `--all-databases` a propósito: restaurarlo pisaría también el esquema `mysql` y con él las credenciales de `root`. Probar una restauración en una máquina de prueba antes de necesitarla.
9. **Actualizar.**

   1. Hacer un respaldo antes (`~/respaldos/backup.sh`).
   2. `git pull`
   3. `docker compose build`
   4. `docker compose up -d`

   Si la base es anterior a los importes en `DECIMAL`, correr antes de levantar [la migración](#instalación-anterior-pasar-los-importes-a-decimal).

   Las bases y el certificado viven en volúmenes y sobreviven. No usar `docker compose down -v`: borra la base, las fotos y el certificado. Para volver atrás: `git checkout <commit anterior>`, `docker compose build` y `docker compose up -d`. Ojo: con `ddl-auto: update` Hibernate agrega tablas y columnas pero no las deshace, así que un cambio de esquema no se revierte volviendo al código viejo; si hace falta, restaurar las bases desde el respaldo de antes de actualizar.
10. **Qué mirar.** `docker stats` (memoria de cada JVM: un servicio que se reinicia en bucle suele tener un secreto débil o estar sin memoria), `docker compose logs --tail 100 <servicio>` y el panel de Eureka por túnel SSH (`ssh -L 8761:127.0.0.1:8761 usuario@servidor`).

**Después de desplegar:** abrir `https://tudominio.com`, comprobar en las herramientas del navegador que las tres cookies (`bn_admin_token`, `bn_client_token`, `bn_guest_token`) salen `Secure` y `HttpOnly`, que la consola no muestra violaciones de la Content-Security-Policy ni en la tienda ni en `/admin`, y recorrer una compra de invitado hasta verla en `/admin/ventas`. `curl -I https://tudominio.com` muestra las cabeceras de seguridad de Caddy (`Content-Security-Policy`, `X-Content-Type-Options`, `Strict-Transport-Security`, etc.). Un escaneo de puertos desde afuera tiene que ver solo el 22, el 80 y el 443.

**Límite de pedidos.** El gateway limita por IP el login, el registro, el token de invitado (y la creación de su carrito) y la compra. Las IPv6 cuentan por su prefijo `/64`. Los contadores están en memoria: se reinician cuando se reinicia el gateway. En Docker Desktop o en hosts con IPv6 puede pasar que el gateway vea la dirección de Caddy en vez de la del visitante, y entonces todos comparten una sola cuota. En la primera pasada de humo después de desplegar, revisar `docker compose logs api-gateway`: al superar un límite sale una línea `WARN` con el grupo y la IP (con el último número enmascarado si es IPv4) que se está usando como clave; tiene que ser la del visitante, no la de Caddy.

`Strict-Transport-Security` está en una semana (`max-age=604800`) mientras sea demo: un valor largo no se puede deshacer si después hay que volver a HTTP. Subirlo en `frontend/Caddyfile` cuando el sitio esté estable.

## API

A través del gateway, cada ruta lleva adelante el nombre del servicio:

```
http://localhost:8085/<nombre-del-servicio>/api/...
```

Por ejemplo: `http://localhost:8085/product-service/api/products/find/all`.

### auth-service: `/auth`

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/auth/login` | Recibe `{"username","password"}` y devuelve `{"username","msg","token"}` y deja el token en la cookie `bn_admin_token`. 401 si las credenciales son incorrectas o la cuenta está deshabilitada o bloqueada |
| DELETE | `/auth/logout` | Vence la cookie `bn_admin_token`. Responde 204 |

```bash
curl -X POST http://localhost:8085/auth-service/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"<ADMIN_PASSWORD>"}'
```

El token se manda en las rutas protegidas con `Authorization: Bearer <token>` (la tienda usa la cookie, ver [Seguridad](#decisiones-de-diseño)). En las tablas de abajo, **Acceso** indica quién puede llamar a cada ruta: *público* (sin token), *token* (cualquier token válido), *ADMIN* (token de administrador) o *dueño* (el cliente de esa cuenta o de ese carrito).

### client-service: `/api/clients`

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/clients/find/all` | ADMIN | Lista de clientes |
| GET | `/api/clients/find/{id}` | ADMIN o dueño | Cliente por id |
| GET | `/api/clients/find/{id}/for-sale` | ADMIN o dueño | Datos del cliente que usa cart-service para validar que existe |
| GET | `/api/clients/find/email?email=` | ADMIN | Cliente por email |
| POST | `/api/clients/create` | público | Crear cliente |
| POST | `/api/clients/guest` | público | Token de invitado en la cookie `bn_guest_token`, 7 días (204). Sirve para armar un carrito sin cuenta |
| POST | `/api/clients/loginRequest` | público | Login (`email` + `password`): responde `{ client, token }` y deja el token en la cookie `bn_client_token`, o 401 si no coinciden |
| DELETE | `/api/clients/logout` | público | Vence la cookie `bn_client_token` (204) |
| PUT | `/api/clients/update/{id}` | ADMIN o dueño | Actualizar |
| DELETE | `/api/clients/delete/{id}` | ADMIN | Eliminar |

### product-service: `/api/products` y `/api/categories`

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/products/find/all` | público | Lista de productos |
| GET | `/api/products/find/{id}` | público | Producto por id |
| GET | `/api/products/find/ids?ids=1,2,3` | público | Varios productos en una llamada (la usa `cart-service`); los ids inexistentes no vuelven |
| GET | `/api/products/find/code?code=` | público | Producto por código |
| GET | `/api/products/find/filter?brand=&category=` | público | Filtro por marca y categoría |
| GET | `/api/products/find/category?category=` | público | Productos por categoría |
| GET | `/api/products/find/summary/all` | público | Listado resumido |
| GET | `/api/products/find/summary/{id}` | público | Resumen de un producto |
| POST | `/api/products/create` | ADMIN | Crear producto |
| PUT | `/api/products/update/{id}` | ADMIN | Actualizar |
| DELETE | `/api/products/delete/{id}` | ADMIN | Eliminar |
| GET | `/api/categories/find/all` | público | Lista de categorías |
| GET | `/api/categories/find/{id}` | público | Categoría por id |
| POST | `/api/categories/create` | ADMIN | Crear categoría |
| PUT | `/api/categories/update/{id}` | ADMIN | Actualizar |
| DELETE | `/api/categories/delete/{id}` | ADMIN | Eliminar (falla si tiene productos) |
| POST | `/api/products/images` | ADMIN | Subir una foto (PNG, JPG, GIF o WEBP, hasta 5 MB); devuelve el nombre del archivo |
| GET | `/api/products/images/{name}` | público | Ver una foto subida |

### cart-service: `/api/carts`

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/carts/find/all` | ADMIN | Todos los carritos, con precios recalculados |
| GET | `/api/carts/find/{id}` | ADMIN o dueño | Carrito por id |
| GET | `/api/carts/find/user?idUser=` | ADMIN o cliente dueño (no invitados) | Carrito de un cliente (si un producto ya no existe, su línea vuelve con `available: false`, sin precio, y se quita con `delete/{idCart}/product/{idProduct}`) |
| POST | `/api/carts/create` | ADMIN, cliente (su `idUser`) o invitado (sin `idUser`) | Crear carrito (con `idUser` valida que el cliente exista; sin `idUser` es de invitado) |
| PUT | `/api/carts/add/{idCart}` | ADMIN o dueño | Agregar producto o sumar cantidad |
| DELETE | `/api/carts/delete/{idCart}/product/{idProduct}` | ADMIN o dueño | Quitar un producto |
| DELETE | `/api/carts/clear/{idCart}` | ADMIN o dueño | Vaciar el carrito (queda vivo) |
| DELETE | `/api/carts/delete/{id}` | ADMIN o dueño | Eliminar el carrito |

### sale-service: `/api/sales`

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/sales/find/all` | ADMIN | Todas las ventas, con `clientData` (los datos que dejó el comprador; vacío en las ventas viejas). Sin ventas devuelve `[]` |
| GET | `/api/sales/find/{id}` | ADMIN | Venta por id |
| POST | `/api/sales/create?idCarrito=` | token (cliente, invitado o ADMIN; el carrito tiene que ser suyo) | Registrar venta desde un carrito. Cuerpo: `{ firstName, surname, email, cellPhone, address }`, todos obligatorios (`400` con el motivo si falta alguno o el email no es válido; `400` si el carrito está vacío; `409` si tiene productos que ya no están disponibles o si el mismo pedido llegó dos veces a la vez). Repetir la compra del mismo contenido devuelve la venta ya registrada |
| PUT | `/api/sales/update/{idSale}` | ADMIN | Recalcular la venta desde un carrito (conserva los datos del comprador) |
| DELETE | `/api/sales/delete/{idSale}` | ADMIN | Eliminar |

### Ejemplo: de la compra a la venta

Para Bash (en Windows, Git Bash), con la base vacía: los ids empiezan en 1.

```bash
API=http://localhost:8085
JSON="Content-Type: application/json"

# 0. Ingresar como administrador (crear categorías y productos exige ADMIN)
TOKEN=$(curl -s -X POST $API/auth-service/auth/login -H "$JSON" \
  -d '{"username":"admin","password":"<ADMIN_PASSWORD>"}' | sed 's/.*"token":"\([^"]*\)".*/\1/')
AUTH="Authorization: Bearer $TOKEN"

# 1. Cliente (el registro es público)
curl -X POST $API/client-service/api/clients/create -H "$JSON" \
  -d '{"firstName":"Ana","surname":"Perez","email":"ana@mail.com","password":"12345678","cellPhone":"111","address":"Calle 1"}'

# 2. Categoría y producto (hay que mandar los tres descuentos, aunque sean 0)
curl -X POST $API/product-service/api/categories/create -H "$JSON" -H "$AUTH" -d '{"name":"Termicas"}'
curl -X POST $API/product-service/api/products/create -H "$JSON" -H "$AUTH" \
  -d '{"code":"TER-001","productName":"Llave termica","description":"Bipolar","unitPrice":10000,"idCategory":1,"imageUrl":"","brand":"Sica","firstDescount":10,"secondDescount":0,"thirdDescount":0}'

# 3. Ingresar como el cliente (su carrito y su compra exigen su token)
CLIENT_TOKEN=$(curl -s -X POST $API/client-service/api/clients/loginRequest -H "$JSON" \
  -d '{"email":"ana@mail.com","password":"12345678"}' | sed 's/.*"token":"\([^"]*\)".*/\1/')
MINE="Authorization: Bearer $CLIENT_TOKEN"

# 4. Carrito del cliente y producto dentro
curl -X POST $API/cart-service/api/carts/create -H "$JSON" -H "$MINE" -d '{"idUser":1}'
curl -X PUT  $API/cart-service/api/carts/add/1 -H "$JSON" -H "$MINE" -d '{"idProduct":1,"quantity":2}'

# 5. Venta: congela el carrito y lo vacía
curl -X POST "$API/sale-service/api/sales/create?idCarrito=1" -H "$JSON" -H "$MINE" \
  -d '{"firstName":"Ana","surname":"Perez","email":"ana@mail.com","cellPhone":"111","address":"Calle 1"}'
```

## Documentación de la API (Swagger)

Una sola pantalla en el gateway lista las operaciones de los cinco servicios, qué hace cada una y qué responde. **Viene apagada.**

**Encenderla (con Docker):**

```bash
SWAGGER_ENABLED=true docker compose up -d --build
```

En PowerShell: `$env:SWAGGER_ENABLED="true"; docker compose up -d --build`. Sin Docker, definir `SWAGGER_ENABLED=true` en el gateway y en cada servicio antes de arrancarlos.

Solo el valor exacto `true` la enciende; cualquier otro (o ninguno) la deja apagada.

**Dirección con Docker:** <http://127.0.0.1:8085/swagger-ui.html> (ese puerto solo se abre en esta máquina). Sin Docker el gateway usa el puerto 80 y escucha en todas las interfaces: encendida, la ve cualquiera de la red. El servicio se elige en el menú de arriba a la derecha.

**Probar una operación con candado:**

1. Ingresar con *Ingresar como administrador* (menú *Ingreso del administrador*) o con *Ingresar a la cuenta* (menú *Clientes*).
2. Copiar el `token` de la respuesta.
3. Tocar **Authorize**, pegar solo el token (sin escribir `Bearer`) y confirmar. Si al cambiar de servicio aparece sin autorizar, volver a pegarlo.

*Try it out* usa datos reales: crear, cambiar o borrar desde ahí modifica la base.

> **En un servidor público tiene que quedar apagada.** Caddy reenvía `/gw/*` al gateway, así que si está encendida la documentación se puede ver desde internet. Para apagarla: quitar la variable (o poner `SWAGGER_ENABLED=false`) y volver a correr `docker compose up -d`.

## Estado y roadmap

**Hecho**
- [x] Eureka, descubrimiento y Feign entre los cuatro servicios
- [x] API Gateway como punto de entrada único
- [x] Docker Compose para MySQL, Eureka, `config-server`, el gateway, los cinco servicios y la tienda
- [x] CRUD de clientes, productos, categorías, carritos y ventas
- [x] Manejo global de excepciones en cada servicio
- [x] Venta con foto del carrito y vaciado post-commit
- [x] Carrito y compra sin cuenta: token de invitado en cookie propia, contacto del comprador guardado en la venta y `sale-service` sin llamadas a `client-service`
- [x] Circuit Breaker y Retry en `cart-service` y `sale-service`: configurados en `application.yaml`, `503` si el otro servicio cae y una sola llamada a `product-service` por carrito
- [x] Tests unitarios de `product-service`
- [x] Tienda en React: catálogo, producto, registro e ingreso, carrito y confirmación
- [x] `auth-service`: login con JWT y BCrypt, usuarios, roles y permisos, y cadena de filtros stateless
- [x] `client-service`, `product-service` y `sale-service` protegidos con JWT y `@PreAuthorize` (con un test que exige la anotación en cada método), y token reenviado en las llamadas Feign
- [x] `cart-service` protegido con JWT: carrito, compra y `for-sale` solo para el dueño o un `ADMIN`
- [x] Contraseñas de clientes con BCrypt; el login del cliente devuelve un token y el cliente puede editar solo su cuenta
- [x] Panel de administración (productos, categorías y fotos) con ingreso de administrador
- [x] Eureka y `config-server` con HTTP Basic, puertos solo locales en Docker y `config-server` fuera del gateway
- [x] Pantalla "Mi cuenta": el cliente ve y edita su perfil, con su token (`find/{id}` y `update/{id}`); un token vencido o de otra cuenta cierra la sesión con aviso
- [x] La tienda no guarda tokens: viajan en cookies `HttpOnly` que el gateway convierte en `Authorization`, con protección CSRF y logout
- [x] Preparada para una demo pública: HTTPS automático con Caddy, cabeceras de seguridad, puerto del gateway solo en loopback, límite de pedidos por IP en el gateway y secretos validados al arrancar (guía en [Publicar en un servidor](#publicar-en-un-servidor))

**Pendiente**
- [ ] Probar la tienda de punta a punta contra el backend real
- [ ] Desplegar en un servidor, con HTTPS (la guía está; falta hacerlo y recorrer la tienda en el navegador)
- [ ] Seguridad: límite por usuario o bloqueo de cuentas (hoy el límite es solo por IP), limpieza de carritos de invitado abandonados, renovar el token sin volver a ingresar
- [ ] Endpoints para crear usuarios, roles y permisos en `auth-service`
- [ ] Terminar de integrar `config-server`: hoy solo lo usa `client-service`
- [ ] Unificar el formato de error y el nombre de la base de ventas
- [ ] Bean Validation (`@Valid`) en los request DTO
- [ ] Tests de `cart-service` y `sale-service`
- [ ] Rutas REST (`GET /carts`, `POST /carts`) en lugar de `/find/all` y `/create`
- [ ] `BigDecimal` para importes en lugar de `double`
- [x] Documentación OpenAPI/Swagger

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
├── config-server/      Servidor de configuración (integrado solo en client-service)
├── config-data/        Archivos que sirve config-server
├── frontend/           Tienda web (React + Vite)
├── scripts/            Migraciones de base que se corren a mano
└── docker-compose.yml
```

Cada servicio de negocio sigue la misma estructura por capas: `controller` → `service` → `repository`, con `dto`, `mapper`, `model` y `exception`.
