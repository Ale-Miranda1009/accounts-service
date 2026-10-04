# BankConnect · accounts-service

API REST para gestionar clientes, cuentas bancarias y movimientos de dinero
(ingresos, retiros y transferencias). Java 17 + Spring Boot + PostgreSQL.

**Demo en vivo:** https://accounts-service-kxsg.onrender.com
· Swagger: https://accounts-service-kxsg.onrender.com/swagger-ui.html

> Está en el plan gratuito de Render: si lleva un rato sin visitas, la primera
> carga tarda unos 50 segundos mientras el servidor arranca.

Lo hice para aprender a montar un backend completo. Casi todo lo que hay aquí
salió de preguntarme qué pasaría si esto manejara dinero real.

## Arrancarlo

Hace falta JDK 17 y PostgreSQL 17 en `localhost:5432`.

```sql
CREATE USER bankconnect WITH PASSWORD 'secret';
CREATE DATABASE accountsdb OWNER bankconnect;
```

```bash
mvn spring-boot:run
```

Flyway crea las tablas solo en el primer arranque, no hay que ejecutar nada a mano.

- Interfaz web: http://localhost:8081
- Swagger: http://localhost:8081/swagger-ui.html

Las credenciales se leen de `DB_URL`, `DB_USER` y `DB_PASSWORD`, con valores por
defecto para desarrollo. En el repo no hay contraseñas reales.

## Estructura

```
Controller  ->  Service  ->  Repository  ->  PostgreSQL
   HTTP        negocio      acceso a datos
```

Cada capa habla solo con la de abajo. Las entidades no salen nunca al exterior:
la API recibe y devuelve DTOs, así el modelo interno no se filtra y puedo
renombrar una columna sin romperle el JSON a nadie.

Tres tablas: `customers` 1-N `accounts` 1-N `transactions`. El esquema lo lleva
Flyway entero, e Hibernate arranca en `validate` para que no toque nada.

## Endpoints

```
POST   /customers                       crear cliente
GET    /customers                       listar
GET    /customers/{id}                  consultar
GET    /customers/{id}/accounts         sus cuentas

POST   /accounts                        abrir cuenta
GET    /accounts                        listar
GET    /accounts/{id}                   consultar
PATCH  /accounts/{id}/status            inactivar, eliminar o recuperar

POST   /accounts/{id}/deposits          ingresar
POST   /accounts/{id}/withdrawals       retirar
POST   /accounts/{id}/transfers         transferir
GET    /accounts/{id}/transactions      movimientos
```

En `api.http` están todas listas para lanzar desde IntelliJ.

## Por qué no hay DELETE

Un banco no borra una cuenta con historial. Si desapareciera la fila, los
movimientos que la mencionan apuntarían al vacío, y de hecho la base de datos ni
lo permitiría: `transactions` tiene una clave foránea contra `accounts`.

Así que las cuentas cambian de estado en vez de borrarse:

- `ACTIVE` — opera normal
- `INACTIVE` — sigue en el listado pero no admite movimientos
- `DELETED` — sale del listado, solo aparece en el filtro "Eliminadas"

En los tres casos la fila y sus movimientos se quedan en la base de datos.

Para eliminar una cuenta su saldo tiene que ser cero, si no el dinero quedaría
atrapado en una cuenta que ya nadie ve. Inactivar sí permite dejar saldo, porque
es reversible.

## Decisiones

**Dinero con `BigDecimal` y `NUMERIC(19,2)`.** En Java `0.1 + 0.2` da
`0.30000000000000004`. Con un saldo bancario eso no se puede.

**`@Transactional` en las operaciones de dinero.** Una transferencia hace tres
cosas: restar, sumar y registrar. O se hacen las tres o no se hace ninguna. Sin
esto, un fallo a mitad hace desaparecer dinero.

**Bloqueo pesimista al mover saldo.** Si llegan dos retiros a la vez sobre la
misma cuenta, los dos leerían el mismo saldo y uno pisaría al otro. Y las cuentas
se bloquean siempre empezando por el id más bajo, porque si no dos transferencias
cruzadas se quedan esperándose la una a la otra y no termina ninguna.

**Inyección por constructor, sin `@Autowired` en campos.** Las dependencias
quedan a la vista, se pueden declarar `final`, y en los tests puedo crear la
clase con un `new` sin levantar Spring. Por eso los 32 tests tardan segundos.

**Validación en dos sitios.** Las anotaciones dan errores claros a quien llama a
la API, y los `CHECK` de la base de datos son la última barrera por si algún día
alguien escribe datos sin pasar por la aplicación.

**Flyway y no `ddl-auto: update`.** El esquema queda versionado y reproducible.
`update` hace cambios impredecibles y no se usa en producción.

## Errores

Un solo `@RestControllerAdvice` traduce cada excepción al código que le toca, y
todas las respuestas de error tienen la misma forma. Ningún controlador tiene un
`try/catch`.

```
400  datos mal enviados (devuelve el detalle campo por campo)
404  no existe
409  email o número de cuenta repetido
422  saldo insuficiente, transferir a la misma cuenta, cuenta no activa
500  algo se rompió por dentro
```

La diferencia entre 400 y 422 es la que más se confunde: el 400 es que la
petición está mal escrita, el 422 es que está bien escrita pero el banco la
rechaza por una regla de negocio.

Los errores inesperados se registran enteros en el log, pero al usuario le llega
un mensaje genérico. Enseñar el fallo real de la base de datos sería regalar la
estructura interna.

## Frontend

En `src/main/resources/static` hay una interfaz en HTML, CSS y JavaScript, sin
librerías. Spring Boot la sirve sola. Consume los mismos endpoints que cualquier
otro cliente de la API.

Tiene el listado de cuentas con filtros por estado, los formularios de
movimientos, alta de clientes y cuentas, el extracto y modo claro y oscuro.

## Tests

```bash
mvn test
```

32 tests. Los de servicio usan Mockito y no tocan la base de datos: prueban las
reglas de negocio aisladas. Los de controlador usan MockMvc y comprueban los
códigos HTTP y el JSON que sale.

## Pendiente

- Login con Spring Security y JWT
- Paginación en los listados
- Un `docker-compose.yml` para no instalar PostgreSQL a mano
- Tests de integración con Testcontainers
- CI en GitHub Actions
