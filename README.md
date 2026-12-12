# Gestión de Equipos Controlados

Aplicación web de la PUCMM para controlar el inventario de equipos y sus préstamos a estudiantes.
Reescrita en **Vaadin 25** (Java 25, Spring Boot 4.1, MySQL 8.4, Flyway, Gradle 9.9 con DSL Groovy).

> La versión anterior (Grails 3.3.8) se conserva en el tag `grails-3.3.8-final`.

Documentación: [`PLAN_MIGRACION.md`](PLAN_MIGRACION.md) (plan por fases) y
[`docs/especificacion.md`](docs/especificacion.md) (contrato funcional y técnico).

## Requisitos

- JDK 25 (Gradle usa una *toolchain* de Java 25).
- Docker (para MySQL en desarrollo, las pruebas de integración con Testcontainers y el despliegue con Compose).
- No hace falta instalar Gradle ni Node: se usa `./gradlew` y el plugin de Vaadin descarga Node por su cuenta.

## Desarrollo

1. Levante solo la base de datos (la app corre desde Gradle):

   ```bash
   cp .env.example .env          # y ajuste los valores
   docker compose up -d db
   ```

   El servicio `db` no publica puertos; para usarlo desde el equipo local, publique el 3306 con un
   `compose.override.yaml` o apunte `GEC_DB_URL` a cualquier MySQL 8.4.

2. Exporte las variables y arranque la aplicación:

   ```bash
   export GEC_DB_URL='jdbc:mysql://localhost:3306/gec?useSSL=false&allowPublicKeyRetrieval=true'
   export GEC_DB_USERNAME=gec GEC_DB_PASSWORD=...        # los de su .env
   export GEC_ADMIN_USERNAME=admin GEC_ADMIN_PASSWORD=... # solo se usan si no hay usuarios
   ./gradlew bootRun
   ```

   Abra <http://localhost:8080>. Flyway crea el esquema al arrancar.

## Pruebas

```bash
./gradlew clean check      # pruebas unitarias y de integración (Testcontainers levanta mysql:8.4) + informe JaCoCo
scripts/e2e.sh             # pruebas Playwright (fase 7), aparte de `check`: levanta y destruye su propio stack Docker
```

El informe de cobertura queda en `build/reports/jacoco/test/html/index.html`.

### Pruebas end-to-end

Las pruebas E2E (Playwright para Java + Chromium headless, `src/e2eTest/java`) recorren los procesos de negocio contra la
aplicación real: seguridad (E1), catálogos (E2), inventario (E3), nuevo préstamo (E4), recepción (E5), reglas (E6),
reportes PDF (E7) y roles (E8). **No forman parte de `check`**.

```bash
scripts/e2e.sh                          # todo: levanta el stack, corre las pruebas y lo destruye
scripts/e2e.sh --tests '*E5*'           # argumentos extra para gradle (una sola clase)
GEC_E2E_NO_BUILD=1 scripts/e2e.sh       # reutiliza la imagen ya construida
```

El script usa el proyecto de Compose `gec-e2e` y el puerto `18080` (no choca con un stack de desarrollo en el 8080),
genera credenciales aleatorias solo en el entorno del proceso (no toca `.env`), espera `docker compose up --wait`, ejecuta
`./gradlew e2eTest -Dgec.baseUrl=http://localhost:18080`, guarda el log de la app en `build/e2e-artifacts/app.log` y,
pase lo que pase (trap), hace `docker compose -p gec-e2e down -v`. Devuelve el código de salida de las pruebas.

Contra una app ya levantada (p. ej. el stack de desarrollo):

```bash
GEC_ADMIN_USERNAME=admin GEC_ADMIN_PASSWORD='<clave>' ./gradlew e2eTest -Dgec.baseUrl=http://localhost:8080
```

- La contraseña del administrador **solo** se lee de `GEC_ADMIN_PASSWORD` (propiedad `gec.adminPassword`); no hay valor
  por defecto. El usuario por defecto es `admin` (`GEC_ADMIN_USERNAME`).
- Cada prueba crea sus propios datos con nombres únicos (sufijo aleatorio), así que pueden correr en cualquier orden,
  repetidas sobre la misma BD y en paralelo. Solo se depende del administrador inicial.
- Se ejecuta una clase por hilo, con un máximo de 3 (`src/e2eTest/resources/junit-platform.properties`); dentro de cada
  clase las pruebas son secuenciales.
- Si una prueba falla se guardan en `build/e2e-artifacts/<Clase>/<prueba>/` la traza de Playwright (`traza.zip`, se abre
  con `npx playwright show-trace traza.zip` o en https://trace.playwright.dev), una captura por pestaña y `error.txt`.
  Si pasa, no se guarda nada.
- Chromium: Playwright lo descarga la primera vez en `~/.cache/ms-playwright`. En el host de desarrollo (Ubuntu) lanza
  sin instalar nada (el aviso de bibliotecas faltantes `libevent`/`libavif`/`libmanette` solo afecta a WebKit/Firefox). Si
  en otra máquina faltaran bibliotecas del sistema y no hubiera `sudo`, ejecute la tarea dentro del contenedor oficial
  `mcr.microsoft.com/playwright/java:v1.65.2-noble` con `--network host` montando el repositorio y un JDK 25 (la etiqueta
  existe; esta alternativa no hizo falta aquí y no se ha ejercitado).

## Ejecución con Docker

```bash
cp .env.example .env     # defina contraseñas reales
docker compose up -d --build
curl -s localhost:8080/actuator/health     # {"status":"UP"}
docker compose down                         # añada -v para borrar también la base de datos
```

La imagen se construye en dos etapas (JDK 25 + build de producción de Vaadin → JRE 25 con usuario sin privilegios).
Al primer arranque, si no hay usuarios, se crea el administrador con `GEC_ADMIN_USERNAME` / `GEC_ADMIN_PASSWORD`.

## Variables de entorno

| Variable | Obligatoria | Descripción |
|---|---|---|
| `GEC_DB_URL` | no (solo desarrollo) | URL JDBC. Por defecto `jdbc:mysql://localhost:3306/gec?...`. Compose la arma sola. |
| `GEC_DB_USERNAME` | no | Usuario de la BD (por defecto `gec`). |
| `GEC_DB_PASSWORD` | **sí** | Contraseña de la BD. |
| `GEC_DB_ROOT_PASSWORD` | sí (Compose) | Contraseña de root del contenedor MySQL. |
| `GEC_DB_NAME` | no (Compose) | Nombre de la BD (por defecto `gec`). |
| `GEC_ADMIN_USERNAME` | no | Usuario del administrador inicial (por defecto `admin`). |
| `GEC_ADMIN_PASSWORD` | **sí** si no hay usuarios | Contraseña del administrador inicial; si falta y no hay usuarios, el arranque falla. |
| `GEC_PORT` | no (Compose) | Puerto publicado (por defecto `8080`). |
| `JAVA_OPTS` | no | Opciones de la JVM en el contenedor. |

El archivo `.env` está en `.gitignore`; solo `.env.example` se versiona.
