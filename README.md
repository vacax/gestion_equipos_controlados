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
./gradlew e2eTest          # pruebas Playwright (fase 7), aparte de `check`; usa -Dgec.baseUrl=http://localhost:8080
```

El informe de cobertura queda en `build/reports/jacoco/test/html/index.html`.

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
