# CoWorkHub

**Descripción:** Aplicación web para administrar sedes, salas, equipamientos, miembros, planes y reservas de una red de coworking. Incluye una API REST con autenticación JWT y un frontend HTML/CSS/JavaScript servido por Spring Boot.

## Integrante

- Dilan Andrés Fonseca Téllez (trabajo individual)

## Tecnologías

- Java 21, Spring Boot 4.1.x, Maven
- Spring Web MVC, Spring Data JPA, Bean Validation y Spring Security
- MySQL 8.4
- JWT, BCrypt y springdoc-openapi
- HTML5, CSS3 y JavaScript ES modules, sin frameworks

## Requisitos previos

- JDK 21 y Maven 3.9+
- MySQL 8.x instalado localmente o Docker con Docker Compose
- Node.js 18+ para ejecutar `scripts/acceptance.mjs`

## Instalación

Clona el repositorio y entra al directorio del proyecto:

```bash
git clone https://github.com/Dafcgg/coworkhub-springboot.git
cd coworkhub-springboot
```

Configura MySQL siguiendo la sección siguiente. No se requieren dependencias adicionales para el frontend: Spring Boot sirve los archivos compilados desde `frontend/`.

## Preparar MySQL

La aplicación usa por defecto la base `coworkhub`, el usuario `coworkhub`, la contraseña de desarrollo `coworkhub` y el puerto `3306`.

### MySQL instalado localmente

Crea la base y concede acceso al usuario:

```sql
CREATE DATABASE coworkhub;
CREATE USER 'coworkhub'@'%' IDENTIFIED BY 'coworkhub';
GRANT ALL PRIVILEGES ON coworkhub.* TO 'coworkhub'@'%';
```

### Docker

```bash
docker compose up -d mysql
docker compose logs -f mysql
```

Espera hasta que MySQL indique que está listo. Si el puerto 3306 ya está ocupado, selecciona otro puerto para el host y actualiza también `DB_URL`:

```bash
DB_PORT=3309 docker compose up -d mysql
export DB_URL='jdbc:mysql://localhost:3309/coworkhub?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=America/Bogota'
```

El volumen `coworkhub-datos` conserva la base al detener el contenedor. Los comandos `docker compose down -v` y `docker volume rm` borran datos.

## Variables de entorno

Las variables opcionales se configuran mediante el entorno:

| Variable | Valor predeterminado | Uso |
| --- | --- | --- |
| `SERVER_PORT` | `8080` | Puerto HTTP |
| `DB_URL` | MySQL local en `3306` | URL JDBC |
| `DB_USER` / `DB_PASSWORD` | `coworkhub` / `coworkhub` | Acceso a MySQL |
| `DDL_AUTO` | `create` | Esquema JPA; recrea las tablas al arrancar |
| `JWT_SECRET` | Clave de desarrollo incluida | Firma JWT; usa una clave propia de al menos 32 bytes fuera de desarrollo |
| `JWT_EXPIRATION_MINUTES` | `60` | Duración del JWT |
| `APP_TIMEZONE` | `America/Bogota` | Zona horaria de reglas de negocio |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5500,http://127.0.0.1:5500` | Orígenes permitidos si el frontend se sirve aparte |

`DDL_AUTO=create` elimina y vuelve a crear las tablas al iniciar; úsalo solo con una base de desarrollo descartable. En ese modo se cargan los datos de `src/main/resources/import.sql`. `migration.sql` es un archivo complementario para ejecución manual, no se ejecuta automáticamente.

## Ejecutar backend y frontend

Con MySQL preparado y las variables configuradas:

```bash
mvn spring-boot:run
```

El backend Spring Boot sirve el frontend empaquetado desde `frontend/` en el mismo origen; no hace falta levantar un servidor frontend separado:

- Aplicación: <http://localhost:8080/>
- Swagger UI: <http://localhost:8080/doc/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>
- Health: <http://localhost:8080/actuator/health>

Para empaquetar y ejecutar el JAR:

```bash
mvn clean package
java -jar target/coworkhub-0.0.1-SNAPSHOT.jar
```

La URL base de la API está centralizada en `frontend/js/config.js`. Por defecto usa el mismo origen; para servir la API por separado, define `window.COWORKHUB_API_URL` antes de cargar `app.js` o ajusta ese archivo.

## Roles y cuentas de desarrollo

| Usuario | Rol | Contraseña de desarrollo |
| --- | --- | --- |
| `admin` | `ADMIN` | `CoWorkHub123!` |
| `recepcion` | `RECEPTIONIST` | `CoWorkHub123!` |
| `ana` | `MEMBER` (miembro 1) | `CoWorkHub123!` |
| `carlos` | `MEMBER` (miembro 2) | `CoWorkHub123!` |

`ADMIN` administra catálogos y puede gestionar los demás recursos. `RECEPTIONIST` gestiona miembros y reservas. `MEMBER` consulta catálogos y disponibilidad, y gestiona únicamente sus reservas y su consumo. Estas credenciales son solo para desarrollo; no las uses en producción.

La API aplica con `@PreAuthorize` tanto los roles como la propiedad de miembros y reservas; los servicios también conservan validaciones de propiedad como defensa adicional.

## Pruebas

Las pruebas de integración requieren MySQL accesible:

```bash
mvn clean verify
```

La suite automatizada ejecuta **1.375 casos**: 1.321 minutos distintos de anticipación para verificar la regla de cancelación, 21 pruebas de límites/transiciones de reglas, nueve pruebas de seguridad JWT y manejo HTTP, 19 escenarios de aceptación, tres pruebas de reservas, una prueba de concurrencia y una de arranque. La matriz de cancelación cubre cada minuto entre 120 y 1.440 minutos antes de la reserva. Última ejecución: **1.375 aprobados, 0 fallidos, 0 errores y 0 omitidos**.

La batería ejecutable contra un servidor ya iniciado verifica 14 escenarios por iteración, incluida la concurrencia. Ejecuta tres iteraciones por defecto; `ITERATIONS` acepta valores entre 1 y 20:

```bash
BASE_URL=http://localhost:8080 node scripts/acceptance.mjs
# Por ejemplo: ITERATIONS=5 BASE_URL=http://localhost:8080 node scripts/acceptance.mjs
```

Puede configurarse `ADMIN_USERNAME` y `ADMIN_PASSWORD` para usar otras credenciales de prueba. Última ejecución contra la aplicación iniciada con Maven: **42/42 ejecuciones aprobadas en tres iteraciones**. Cada iteración crea un plan, miembro y sala únicos; la batería añade datos persistentes, por lo que reiniciar con `DDL_AUTO=create` restaura el estado inicial.

La auditoría HTTP de solo lectura hace 1.000 solicitudes verificadas a diez rutas del frontend, Swagger, salud y API; también comprueba los cuatro roles, el formato de errores y la restricción de propietario:

```bash
REQUESTS=1000 BASE_URL=http://localhost:8080 node scripts/audit-http-requests.mjs
```

La colección Postman está en `docs/CoWorkHub.postman_collection.json`. Sus solicitudes de login guardan los JWT automáticamente. El escenario 4 verifica tanto `RN-02` como `RN-03`; los escenarios 6 y 7 crean su propio plan, miembro y reserva, sin IDs manuales. Para el escenario 7, ejecuta la colección durante el horario de apertura de la sede, ya que requiere una reserva legal dentro de las siguientes dos horas. Estos fixtures se guardan en la base de pruebas; reiniciar con `DDL_AUTO=create` restablece los datos.

## Evidencias de funcionamiento

### Resultado esperado

Verificación realizada el 16 de diciembre de 2026 con Java 21 y MySQL 8.4.13:

```text
Tests run: 1375, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS

Iteración 1/3: 14/14 escenarios aprobados.
Iteración 2/3: 14/14 escenarios aprobados.
Iteración 3/3: 14/14 escenarios aprobados.
Resultado total: 42/42 ejecuciones de escenarios aprobadas.
Peticiones HTTP verificadas: 1000/1000.
Colección Postman ejecutada con Newman: 25 solicitudes, 20 aserciones, 0 fallidas.
```

La prueba `confirmedFutureBookingCanBeCompleted` confirma que una reserva futura en estado `CONFIRMED` puede pasar a `COMPLETED`, según la transición definida en la especificación. La interfaz web y Swagger están disponibles en las rutas indicadas en «Ejecutar».

## Datos de prueba adicionales

Para aplicar manualmente los registros complementarios de `migration.sql`:

```bash
mysql -h localhost -P 3306 -u coworkhub -p coworkhub < src/main/resources/migration.sql
```

El archivo usa `INSERT IGNORE` para que sus IDs puedan coexistir con el conjunto inicial de `import.sql`.
