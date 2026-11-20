# Bruno Negro — E-commerce con microservicios (Spring Cloud)

Backend de un e-commerce armado como **microservicios independientes** con Spring Boot y Spring Cloud. Cubre clientes, catálogo de productos, carrito de compras y ventas. Cada servicio tiene su propia base de datos y se descubre por nombre a través de Eureka.

> Proyecto de portafolio en desarrollo. La sección [Estado y roadmap](#estado-y-roadmap) detalla qué está terminado y qué falta.

## Stack

| Área | Tecnología |
|---|---|
| Lenguaje / framework | Java 25, Spring Boot 4.1.1 |
| Microservicios | Spring Cloud 2025.1.3 |
| Service discovery | Netflix Eureka (server + clients) |
| Comunicación entre servicios | OpenFeign + Spring Cloud LoadBalancer |
| Resiliencia | Resilience4j (Circuit Breaker y Retry) |
| Persistencia | Spring Data JPA / Hibernate, MySQL (una base por servicio) |
| Otros | Lombok, Actuator, Maven Wrapper |

## Arquitectura

```mermaid
flowchart LR
    subgraph Discovery
        EU[eureka-server :8761]
    end

    CL[client-service :8000] --- DB1[(BN_clientes)]
    PR[product-service :9001] --- DB2[(BN_productos)]
    CA[cart-service :7000] --- DB3[(BN_carritos)]
    SA[sale-service :10000] --- DB4[(BN_sales)]

    CA -- Feign --> CL
    CA -- Feign --> PR
    SA -- Feign --> CA
    SA -- Feign --> CL

    CL -. registra .-> EU
    PR -. registra .-> EU
    CA -. registra .-> EU
    SA -. registra .-> EU
```

Los servicios no conocen host ni puerto de los demás: se llaman por nombre (`@FeignClient(name = "client-service")`) y Eureka + LoadBalancer resuelven la instancia.

| Servicio | Puerto | Responsabilidad | Base de datos | Llama a |
|---|---|---|---|---|
| `eureka-server` | 8761 | Registro y descubrimiento de servicios | — | — |
| `client-service` | 8000 | Alta, consulta y login de clientes | `BN_clientes` | — |
| `product-service` | 9001 | Productos (con 3 descuentos encadenados) y categorías | `BN_productos` | — |
| `cart-service` | 7000 | Carrito por cliente; calcula precios y totales | `BN_carritos` | client, product |
| `sale-service` | 10000 | Registra ventas a partir de un carrito | `BN_sales` | cart, client |

## Decisiones de diseño

**Una base de datos por servicio.** Ningún servicio lee tablas de otro; todo pasa por su API. Por eso el carrito guarda solo `idUser` e `idProduct` y consulta nombre y precio al momento de mostrarlo.

**La venta guarda una "foto" del carrito.** `SaleDetail` copia nombre, precio unitario y subtotal de cada línea. Si después cambia el precio en `product-service`, las ventas ya hechas no se modifican.

**El carrito se vacía después del commit de la venta.** Venta y carrito viven en bases distintas, así que no hay una transacción que cubra las dos. `SaleService` registra el vaciado con `TransactionSynchronization.afterCommit()`:
- Si el commit de la venta falla, el carrito no se toca y el cliente no pierde nada.
- Si `cart-service` falla después del commit, la venta ya está guardada; se loguea el error y no se revierte.

**Validación de existencia entre servicios.** Crear un carrito valida contra `client-service` que el cliente exista. Agregar un producto lo valida contra `product-service`. Los 404 de Feign se traducen a excepciones de dominio (`ClientNotFoundException`, `ProductNotFoundException`).

**Manejo global de errores.** Cada servicio tiene un `@RestControllerAdvice` que traduce las excepciones de dominio a respuestas JSON con el status correcto (404, 400, etc.). Una caída de un servicio remoto se responde como 502/503, nunca como 4xx.

**Precios con descuentos encadenados.** `PricesHelper` aplica los tres descuentos del producto uno sobre el resultado del anterior y redondea a 2 decimales (`HALF_UP`).

**Resiliencia.** Las llamadas Feign de `cart-service` están protegidas con Circuit Breaker y Retry de Resilience4j. Hay un rediseño pendiente para separar la resiliencia de la lógica de negocio (ver roadmap).

## Cómo correrlo

### Requisitos

- **JDK 25** (los `pom.xml` fijan `java.version` en 25)
- **MySQL** en `localhost:3306`
- Nada más: cada servicio trae su Maven Wrapper (`mvnw` / `mvnw.cmd`)

### Base de datos

Las bases se crean solas (`createDatabaseIfNotExist=true`) y las tablas con `ddl-auto: update`. Por defecto se conecta como `root` sin contraseña. Para cambiarlo:

```bash
export DB_USER=mi_usuario
export DB_PASSWORD=mi_clave
```

### Orden de arranque

Eureka tiene que estar arriba primero. Después, cada servicio en su propia terminal, parado en su carpeta:

```bash
cd eureka-server   && ./mvnw spring-boot:run   # 1. siempre primero
cd client-service  && ./mvnw spring-boot:run   # 2. el resto, en cualquier orden
cd product-service && ./mvnw spring-boot:run
cd cart-service    && ./mvnw spring-boot:run
cd sale-service    && ./mvnw spring-boot:run
```

En Windows usar `mvnw.cmd`. Panel de Eureka: <http://localhost:8761>.

### Tests

```bash
cd product-service && ./mvnw test
```

## API

Hoy cada servicio se consume directo por su puerto. Cuando esté el API Gateway, todo pasará por un único punto de entrada.

### client-service — `/clients`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/clients/find/all` | Lista de clientes |
| GET | `/clients/find/{id}` | Cliente por id |
| GET | `/clients/find/{id}/for-sale` | Datos del cliente que usa sale-service |
| GET | `/clients/find/email?email=` | Cliente por email |
| POST | `/clients/create` | Crear cliente |
| POST | `/clients/loginRequest` | Login (`email` + `password`) |
| PUT | `/clients/update/{id}` | Actualizar |
| DELETE | `/clients/delete/{id}` | Eliminar |

### product-service — `/products` y `/categories`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/products/find/all` | Lista de productos |
| GET | `/products/find/{id}` | Producto por id |
| GET | `/products/find/code` | Producto por código |
| GET | `/products/find/filter` | Filtro de productos |
| GET | `/products/find/category` | Productos por categoría |
| GET | `/products/find/summary/all` | Listado resumido |
| GET | `/products/find/summary/{id}` | Resumen de un producto |
| POST | `/products/create` | Crear producto |
| PUT | `/products/update/{id}` | Actualizar |
| DELETE | `/products/delete/{id}` | Eliminar |
| GET | `/categories/find/all` | Lista de categorías |
| GET | `/categories/find/{id}` | Categoría por id |
| POST | `/categories/create` | Crear categoría |
| PUT | `/categories/update/{id}` | Actualizar |
| DELETE | `/categories/delete/{id}` | Eliminar (falla si tiene productos) |

### cart-service — `/carts`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/carts/find/all` | Todos los carritos, con precios recalculados |
| GET | `/carts/find/{id}` | Carrito por id |
| GET | `/carts/find/user?idUser=` | Carrito de un cliente |
| POST | `/carts/create` | Crear carrito (valida que el cliente exista) |
| PUT | `/carts/add/{idCart}` | Agregar producto o sumar cantidad |
| DELETE | `/carts/delete/{idCart}/product/{idProduct}` | Quitar un producto |
| DELETE | `/carts/clear/{idCart}` | Vaciar el carrito (queda vivo) |
| DELETE | `/carts/delete/{id}` | Eliminar el carrito |

### sale-service — `/sales`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/sales/find/all` | Todas las ventas |
| GET | `/sales/find/{id}` | Venta por id |
| POST | `/sales/create?idCarrito=` | Registrar venta desde un carrito (falla si está vacío) |
| PUT | `/sales/update/{idSale}` | Recalcular la venta desde un carrito |
| DELETE | `/sales/delete/{idSale}` | Eliminar |

### Ejemplo: de la compra a la venta

```bash
# 1. Cliente
curl -X POST localhost:8000/clients/create -H "Content-Type: application/json" \
  -d '{"firstName":"Ana","surname":"Perez","email":"ana@mail.com","password":"1234","cellPhone":"111","address":"Calle 1"}'

# 2. Categoría y producto (hay que mandar los tres descuentos, aunque sean 0)
curl -X POST localhost:9001/categories/create -H "Content-Type: application/json" \
  -d '{"name":"Remeras"}'
curl -X POST localhost:9001/products/create -H "Content-Type: application/json" \
  -d '{"code":"R-001","productName":"Remera negra","description":"Algodon","unitPrice":10000,"idCategory":1,"imageUrl":"","brand":"BN","firstDescount":10,"secondDescount":0,"thirdDescount":0}'

# 3. Carrito del cliente y producto dentro
curl -X POST localhost:7000/carts/create -H "Content-Type: application/json" -d '{"idUser":1}'
curl -X PUT  localhost:7000/carts/add/1 -H "Content-Type: application/json" -d '{"idProduct":1,"quantity":2}'

# 4. Venta: congela el carrito y lo vacía
curl -X POST "localhost:10000/sales/create?idCarrito=1"
```

## Estado y roadmap

**Hecho**
- [x] Eureka, descubrimiento y Feign entre los cuatro servicios
- [x] CRUD completo de clientes, productos, categorías, carritos y ventas
- [x] Manejo global de excepciones con formato único
- [x] Venta con foto del carrito y vaciado post-commit
- [x] Circuit Breaker y Retry en `cart-service` (primera versión)
- [x] Tests unitarios de `product-service`

**Pendiente**
- [ ] **API Gateway** como módulo propio (hoy solo hay una dependencia agregada en `sale-service`)
- [ ] Terminar el Circuit Breaker (configuración en `application.yaml`, fallbacks que respondan 503 en vez de datos vacíos) y aplicarlo en `sale-service`
- [ ] Unificar el formato de error entre servicios
- [ ] Seguridad: contraseñas con BCrypt y JWT validado en el gateway (hoy las contraseñas están en texto plano)
- [ ] Docker y `docker-compose` para levantar todo con un comando
- [ ] Tests de `cart-service` y `sale-service`
- [ ] Bean Validation (`@Valid`) en los request DTO
- [ ] Rutas REST (`GET /carts`, `POST /carts`) en lugar de `/find/all` y `/create`
- [ ] `BigDecimal` para importes en lugar de `double`
- [ ] Documentación OpenAPI/Swagger
- [ ] Frontend (diseño en [`FRONTEND.md`](FRONTEND.md))

## Estructura del repo

```
Bruno-Negro/
├── eureka-server/     Registro de servicios
├── client-service/    Clientes y login
├── product-service/   Productos y categorías
├── cart-service/      Carritos y cálculo de precios
├── sale-service/      Ventas
├── FRONTEND.md        Diseño del frontend (pendiente)
└── README.md
```

Cada servicio sigue la misma estructura por capas: `controller` → `service` → `repository`, con `dto`, `mapper`, `model` y `exception`.
