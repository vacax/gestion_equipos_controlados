# Plan de migración: Grails 3.3.8 → Vaadin 25 (Spring Boot, Java LTS, Gradle Groovy, Docker)

> Fecha: 2026-12-12 · Rama de trabajo propuesta: `migracion-vaadin`
> Modelo de trabajo: **la codificación la hace Sonnet** (subagentes con tareas acotadas); **Opus valida cada entrega** contra los criterios de aceptación de cada fase antes de pasar a la siguiente.

---

## Estado (2026-12-12)

| Fase | Estado | Validación de Opus |
|---|---|---|
| 0 Preparación | ✅ | Especificación en `docs/especificacion.md`; tag `grails-3.3.8-final` |
| 1–3 Estructura, BD, seguridad | ✅ | `clean check` propio; esquema, secretos y Docker revisados |
| 4 Servicios | ✅ | 99,5 % de cobertura en `service`; concurrencia revisada |
| 6 Reportes | ✅ | PDFs revisados como imagen |
| 5 Vistas | ✅ | Capturas revisadas; devueltas 3 correcciones (acciones cortadas, 404 en blanco, encabezado móvil) |
| 7 E2E Playwright | ✅ | 18 escenarios; `scripts/e2e.sh` corrido por Opus en verde |
| 8 Despliegue | ⏳ | Pendiente de definir el servidor |

Totales: 204 pruebas unitarias y de integración (`./gradlew clean check`) + 18 E2E (`scripts/e2e.sh`).

## 1. Análisis del sistema actual

### 1.1 Stack actual
| Pieza | Versión actual | Estado |
|---|---|---|
| Grails | 3.3.8 (GORM 6.1.10, Hibernate 5.1.5) | Fin de vida desde hace años |
| Gradle wrapper | 3.5 | No corre en JDK modernos (hay `hs_err_pid*.log` en el repo: caídas de la JVM) |
| Java | 8 | Fin de soporte público |
| Seguridad | spring-security-core plugin 3.2.3 | Sin CSRF, cambios de estado por GET |
| Vistas | GSP + jQuery 2.2 + Bootstrap 4 + DataTables + SweetAlert2 + Select2 (CDN) | ~2.600 líneas de GSP/JS |
| Reportes | JasperReports 6.8.1 + iText 2.1.7 | 3 `.jrxml` + `.jasper` compilados |
| BD | MySQL (connector 5.1.34), `dbCreate: update` | Esquema generado por GORM, sin migraciones |
| Pruebas | 20 specs Spock | **Todas son plantillas vacías** (`true == false`): cobertura real = 0 |
| Despliegue | WAR (`gestion_equipos_controlados-<env>.war`) | Sin Docker |

### 1.2 Modelo de dominio (8 entidades + 3 de seguridad)
- **CategoriaEquipo**: `categoria` (único), `habilitado`, auditoría.
- **Equipo**: `nombre` (único), `cantidadTotal`, `cantidadDisponible`, `categoriaEquipo`, `serial` (bool: ¿requiere serial?), `habilitado`.
- **EquipoSerial**: unidad física: `equipo`, `serial`, `estadoEquipo`, `generado`, `prestado`, `habilitado`.
- **EstadoEquipo** (catálogo): BUENO=1000, DAÑADO=1001, PERDIDO=1002.
- **EstadoPrestamo** (catálogo): DEVUELTO=1000, PRESTADO=1001.
- **Movimiento**: `cantidad`, `equipo`, `tipoMovimiento` (ENTRADA/SALIDA), `comentario`.
- **Prestamo**: `nombreEstudiante`, `matriculaEstudiante`, `fechaSolicitud`, `fechaEntrega` (vencimiento), `observacion` (≤1000), `estadoPrestamo`, `prestamoRenovado` (no se usa), `listaPrestamoDetalle`.
- **PrestamoDetalle**: `prestamo`, `equipoSerial`, `cantidadPrestado`, `usuarioEntrega`, `usuarioRecibo`, `entregado`, `nota`, `fechaRecibo`.
- **User / Role / UserRole** (Spring Security). Roles: `ROLE_ADMIN`, `ROLE_GESTIONAR_EQUIPO`, `ROLE_GESTIONAR_CATEGORIA_EQUIPO`, `ROLE_GESTIONAR_MOVIMIENTO`, `ROLE_GESTIONAR_USUARIO`, `ROLE_GESTIONAR_PRESTAMO`.
- Todas las entidades de negocio llevan `creadoPor`, `modificadoPor`, `dateCreated`, `lastUpdated`, `habilitado` (borrado lógico).

### 1.3 Procesos de negocio (lo que hay que preservar)
| # | Proceso | Dónde vive hoy | Reglas |
|---|---|---|---|
| P1 | **Entrada de inventario** | `MovimientoService.guardarEntrada` | Crea N `EquipoSerial` (serial dado o generado `GECP-<4 letras>-<id>`), suma a total y disponible, registra Movimiento ENTRADA |
| P2 | **Salida de inventario** | `MovimientoService.guardarSalida` | Deshabilita un serial, resta 1 a total y disponible, Movimiento SALIDA |
| P3 | **Crear préstamo** | `PrestamoService.save` + `prestamo/crear.gsp` (474 líneas de JS) | Datos del estudiante + lista de equipos; equipos con serial se buscan por serial; sin serial se toman N unidades libres; resta disponible, marca `prestado` |
| P4 | **Recibir todo** | `PrestamoService.recibirTodo` | Marca todos los detalles entregados, devuelve disponibilidad, préstamo → DEVUELTO |
| P5 | **Recibir parcial** | `PrestamoService.recibirParcial` | Un detalle; si todos entregados → DEVUELTO |
| P6 | **Anomalía (dañado/perdido)** | `PrestamoService.recibirParcialProblema` | Estado del serial DAÑADO/PERDIDO, nota, Movimiento SALIDA automático |
| P7 | **Consultas** | Prestamo (métodos estáticos), HomePage | Préstamos activos, vencidos (top 5 en dashboard), por vencer (campana del menú), historial, préstamos pendientes por equipo |
| P8 | **Reportes PDF** | `ReportesService` + Jasper | Comprobante de préstamo, comprobante de recepción, listado de activos / vencidos |
| P9 | **Usuarios y roles** | `UsuarioService` | CRUD, asignación de roles, contraseña cifrada (bcrypt del plugin) |
| P10 | **Catálogos** | Categoría / Equipo | CRUD con validación AJAX de nombre único |

### 1.4 Defectos y riesgos encontrados (decidir: **corregir** vs **replicar**)
Recomendación: corregirlos todos en la migración, cada uno con su prueba unitaria que lo demuestre. Marcados ⚠️ los que afectan datos.

| # | Defecto | Ubicación | Impacto |
|---|---|---|---|
| D1 ⚠️ | Anomalía resta `cantidadDisponible` dos veces (ya se restó al prestar) | `PrestamoService.recibirParcialProblema` | Inventario disponible queda por debajo del real |
| D2 ⚠️ | Préstamo sin serial elige unidades con `findByEquipoAndPrestado(false)` sin filtrar `habilitado` ni estado BUENO | `PrestamoService.save` | Se pueden prestar unidades dadas de baja, dañadas o perdidas |
| D3 ⚠️ | Entrada con serial y cantidad > 1 crea N unidades con **el mismo serial**; `serial` no es único | `MovimientoService.guardarEntrada` | Seriales duplicados |
| D4 ⚠️ | Salida no valida que el serial no esté prestado | `guardarSalida` | Se puede dar de baja algo en manos de un estudiante |
| D5 ⚠️ | Sin control de concurrencia sobre `cantidadDisponible` | Servicios | Dos préstamos simultáneos pueden sobre-asignar |
| D6 | Unidad dañada/perdida no se marca `habilitado=false` | `recibirParcialProblema` | Sigue apareciendo en listas de salida |
| D7 | `failsOnError` (errata) en `EquipoService.update` | — | Errores de validación silenciosos |
| D8 | `prestamosVenciendo()` usa `fechaEntrega >= hoy-7` (incluye todo lo futuro y lo ya devuelto≠DEVUELTO) | `Prestamo` | Campana de "por vencer" incorrecta |
| D9 | Enlace a acción inexistente `verRenovado`; `prestamoRenovado` nunca se asigna | vistas `prestamo/*` | Funcionalidad muerta → **eliminar** |
| D10 🔒 | `EquipoSerialController` es `permitAll`: expone JSON de equipos sin autenticar | — | Fuga de datos |
| D11 🔒 | `/dbconsole/**` `permitAll`; credenciales `gec/12345678` en `application.yml`; admin/admin sembrado | conf | Seguridad |
| D12 🔒 | Acciones que modifican estado vía GET (recibir, anomalía), sin CSRF | vistas | CSRF |
| D13 | Excepciones tragadas con `println` en controladores (p. ej. `recibirParcial` no responde nada si falla) | Controladores | Errores invisibles |
| D14 | `order by rand()` (MySQL-específico) en dashboard | HomePage | Portabilidad |
| D15 | 17 archivos i18n de scaffold sin uso (la UI está en español fijo) | `i18n/` | Ruido |

---

## 2. Stack objetivo

| Pieza | Elección | Nota |
|---|---|---|
| Java | **25 LTS** (toolchain Gradle) | Vaadin 25 exige ≥ 21 |
| UI | **Vaadin 25.3.10** (Flow, Java puro, tema Lumo) | 25.4 sigue en RC al 2026-12-12 |
| Backend | **Spring Boot 4.1.3** (la que usa Vaadin 25.3.10) | Spring Security 7, Hibernate 7 / Spring Data JPA |
| Build | **Gradle 9.9.4, DSL Groovy** (`build.gradle`, `settings.gradle`) + plugin `com.vaadin` | Wrapper nuevo |
| BD | MySQL 8.4 LTS (contenedor) + **Flyway** | `ddl-auto=validate`; adiós a `dbCreate: update` |
| Reportes | OpenPDF (generados en Java) | Ver §3.5 |
| Pruebas unitarias | JUnit 5 + AssertJ + Mockito | Lógica de negocio sin Spring |
| Pruebas de integración | Spring Boot Test + **Testcontainers (MySQL)** | Repositorios, transacciones, Flyway, seguridad |
| E2E | **Playwright for Java 1.65** (`com.microsoft.playwright`) como source set `e2eTest` en Gradle | Mismo lenguaje y toolchain; nada de Node aparte |
| Contenedor | Dockerfile multi-etapa (`eclipse-temurin:25-jdk` → `25-jre`), jar ejecutable | `docker compose` con app + MySQL |

### 2.1 Arquitectura
```
src/main/java/edu/pucmm/eict/gec/
├── domain/          entidades JPA + enums (TipoMovimiento, códigos de estado)
├── repository/      Spring Data JPA
├── service/         lógica de negocio transaccional (aquí viven P1–P9)
├── service/dto/     comandos y resultados (CrearPrestamoCmd, LineaPrestamo…)
├── report/          generación PDF (Jasper) desacoplada de la UI
├── security/        SecurityConfig (VaadinSecurityConfigurer), UserDetailsService, AuditorAware
└── ui/              vistas Vaadin (solo presentación; NO lógica de negocio)
    ├── layout/MainLayout (AppLayout + SideNav filtrado por rol)
    ├── dashboard/  categoria/  equipo/  movimiento/  prestamo/  usuario/  login/
```
Regla dura (la valido en cada revisión): **las vistas solo llaman servicios**; ningún repositorio ni consulta en la UI (hoy los GSP hacen `Equipo.list()`, `User.list()`, etc.).

---

## 3. Instalación nueva (decisión del 2026-12-12)

La instalación de producción se perdió por un ataque de ransomware y no hay respaldo. **No hay datos que migrar**: se trata como implementación nueva. Consecuencias:

1. **Esquema diseñado desde cero** con Flyway (V1 = esquema nuevo), `ddl-auto=validate`. Ya no hay que copiar los nombres de GORM.
2. **Simplificaciones del modelo** (eliminan de raíz D1, D5 y D8):
   - `EstadoEquipo` y `EstadoPrestamo` pasan de tablas-catálogo con códigos a **enums** guardados como texto.
   - Roles fijos como enum `Rol`, guardados en `usuario_rol` (colección de elementos). Tabla `usuario` (no `user`, que es palabra reservada).
   - **No hay contadores guardados**: total y disponible de cada equipo se **calculan** con consultas sobre `equipo_serial` (total = unidades habilitadas; disponible = habilitadas, en estado BUENO y no prestadas). Así no pueden quedar desfasados.
   - `PrestamoDetalle` es siempre una unidad física (se elimina `cantidadPrestado`); se elimina `prestamoRenovado`.
   - `Movimiento` guarda además la unidad (`equipo_serial`) en las salidas, para trazabilidad.
   - Auditoría (`creado_por`, `modificado_por`, `fecha_creacion`, `fecha_modificacion`) con Spring Data, guardando el *username*.
   - Fechas como `LocalDate`/`LocalDateTime` con un `Clock` inyectable (zona `America/Santo_Domingo`).
   - Concurrencia: `@Version` en `EquipoSerial`; dos préstamos sobre la misma unidad → uno falla con mensaje claro.
3. **Registro manual de préstamos existentes**: lo prestado antes del ataque se registra a mano. El formulario de préstamo permite indicar la **fecha de solicitud** (por defecto hoy, nunca futura) y una **fecha límite de devolución** que puede estar en el pasado si ya venció (debe ser ≥ fecha de solicitud). El inventario también se carga desde cero con entradas.
4. **Usuario administrador inicial**: se crea al arrancar solo si no existe ningún usuario, con `GEC_ADMIN_USERNAME` / `GEC_ADMIN_PASSWORD` del entorno.
5. **Reportes con OpenPDF** generados en Java, en lugar de JasperReports 7: el formato JRXML cambió en la versión 7 y los `.jrxml` de 6.8 no se cargan directamente. Para una implementación nueva es más simple y fácil de probar generar los tres PDF en código (con el logo de la PUCMM). Se conservan su contenido y su estructura.

## 4. Fases

Cada fase: **Sonnet implementa** → **Opus valida** (compila, corre todas las pruebas, revisa el diff contra criterios, prueba manual cuando aplique). No se avanza con una fase en rojo.

### Fase 0 — Preparación (Opus)
- Rama `migracion-vaadin`; el código Grails queda en `master` hasta el corte.
- Confirmar versiones exactas (Vaadin 25.3.x, Spring Boot, Jasper 7, Gradle 9).
- Escribir la **especificación de comportamiento** de P1–P10 (entradas, salidas, efectos sobre contadores) como base de las pruebas. Esta especificación es el contrato que Sonnet implementa.

**Criterio de salida**: especificación de comportamiento escrita (`docs/especificacion.md`) y decisiones de la §7 tomadas.

### Fase 1 — Esqueleto (Sonnet)
- `settings.gradle`, `build.gradle` (Groovy DSL): plugins `java`, `org.springframework.boot`, `io.spring.dependency-management`, `com.vaadin`; toolchain Java 25; source sets `test` y `e2eTest`.
- Dependencias: Vaadin BOM, Spring Boot starters (web, data-jpa, security, validation, actuator), Flyway + `flyway-mysql`, MySQL connector, Testcontainers, JUnit 5, AssertJ, Mockito, Playwright.
- `Dockerfile` multi-etapa (build de producción de Vaadin dentro de la imagen) y `compose.yaml` (app + MySQL 8.4, volumen, healthcheck). Configuración por variables de entorno; **ningún secreto en el repo**.
- Vista "hola" protegida + `/actuator/health`.

**Validación Opus**: `./gradlew build` verde; `docker compose up` levanta y responde health; imagen final sin JDK ni código fuente; `.gitignore` limpio (y borrar `hs_err_pid*.log`).

### Fase 2 — Dominio y persistencia (Sonnet)
- Entidades, enums, repositorios, auditoría, Flyway V1 (esquema nuevo).
- `@Version` en `Equipo` y `EquipoSerial` (bloqueo optimista) para D5.

**Pruebas**: integración con Testcontainers: Flyway aplica sobre BD vacía y `validate` pasa; auditoría llena creado/modificado; consultas de vencidos/activos/por equipo devuelven lo esperado con fechas controladas (inyectar `Clock`, nunca `new Date()`).

**Validación Opus**: revisar el esquema (claves, índices únicos, FKs) y arrancar la app en Docker sin errores.

### Fase 3 — Seguridad (Sonnet)
- `SecurityConfig` con `VaadinSecurityConfigurer`, `LoginView`, `UserDetailsService` sobre tablas `user`/`role`/`user_role`, `@RolesAllowed` por vista, menú filtrado por rol, logout.
- Contraseñas con BCrypt. Admin inicial desde variables de entorno. Cerrar D10–D12.

**Pruebas**: unitarias del `UserDetailsService` (habilitado, bloqueado, expirado, roles); integración: el admin inicial se crea una sola vez y autentica; acceso denegado a vistas sin el rol.

### Fase 4 — Servicios de negocio (Sonnet) — **núcleo de las pruebas unitarias**
Reescribir P1–P9 en servicios Java con comandos tipados (no mapas JSON) y excepciones de negocio explícitas (`StockInsuficienteException`, `SerialNoDisponibleException`, …). Corregir D1–D8, D13.

Pruebas unitarias mínimas (JUnit 5 + Mockito, sin Spring), una clase por servicio:

| Servicio | Casos obligatorios |
|---|---|
| `MovimientoService` | entrada con serial (cantidad 1); entrada con serial y cantidad>1 → rechazo (D3); entrada sin serial genera N seriales únicos; contadores suben; salida resta 1 y deshabilita; salida de serial prestado → rechazo (D4); salida de serial ya deshabilitado → rechazo |
| `PrestamoService.crear` | solo seriales; solo no-serial; mixto; cantidad > disponible → rechazo; ignora unidades deshabilitadas/dañadas/perdidas (D2); serial ya prestado → rechazo; serial duplicado en la misma solicitud → rechazo; fecha de entrega en el pasado → rechazo; contadores y `prestado` correctos |
| `PrestamoService.recibir*` | recibir todo; recibir parcial (sigue PRESTADO); último parcial → DEVUELTO; anomalía DAÑADO y PERDIDO: disponible **no** cambia (D1), total −1, serial deshabilitado (D6), Movimiento SALIDA con comentario; recibir algo ya entregado → rechazo (idempotencia) |
| `ConsultaPrestamoService` | vencidos (con `Clock` fijo), por vencer en 7 días (D8), activos, pendientes por equipo |
| `UsuarioService` | crear con roles; editar sin cambiar contraseña la conserva; editar con contraseña la recodifica; username duplicado → rechazo; quitar/añadir roles |
| `Categoria/EquipoService` | nombre único (sin distinguir mayúsculas si así se decide); deshabilitar; editar propaga validación (D7) |

Más una prueba de integración (Testcontainers) de **concurrencia**: dos préstamos simultáneos sobre la última unidad → uno gana, el otro recibe error controlado (D5).

**Validación Opus**: revisar que cada defecto D1–D8 tenga una prueba que falle con la lógica vieja; cobertura de líneas de `service/` ≥ 90 % (JaCoCo, regla en `check`); leer cada servicio contra la especificación de Fase 0.

### Fase 5 — Vistas Vaadin (Sonnet, por bloques)
| Vista GSP actual | Vista Vaadin | Componentes |
|---|---|---|
| `layouts/main` | `MainLayout` | `AppLayout`, `SideNav`, campana de por vencer |
| `homePage/index` | `DashboardView` | tarjetas de resumen + `Grid` de vencidos |
| `categoriaEquipo/*` (3) | `CategoriaView` | `Grid` + `Dialog`/`FormLayout` + `Binder` |
| `equipo/*` (3) + `prestamo/equipoPrestado` | `EquipoView`, `EquipoPrestamosView` | ídem |
| `movimiento/*` (3) | `MovimientoView` (+ diálogos entrada/salida) | `ComboBox` con filtro (reemplaza Select2) |
| `prestamo/crear` | `NuevoPrestamoView` | formulario estudiante + `Grid` editable de líneas; búsqueda por serial; `DatePicker` |
| `prestamo/index`, `historial`, `recibir` | `PrestamosView`, `HistorialView`, `RecibirPrestamoView` | `ConfirmDialog` para anomalía (reemplaza SweetAlert) |
| `usuario/*` (3) | `UsuarioView` | `CheckboxGroup` de roles, `PasswordField` |

Orden: layout + catálogos → usuarios → movimientos → préstamos. Las validaciones AJAX de "nombre disponible" pasan a validadores del `Binder` que llaman al servicio.
UI en español, formato de fecha `dd/MM/yyyy`, zona horaria configurable (`America/Santo_Domingo`).
Toda vista recibe un `data-testid`/`id` estable en los controles clave para Playwright.

**Validación Opus**: recorrido manual de cada vista contra la GSP original (capturas lado a lado); ninguna vista accede a repositorios; acciones con mensajes de error visibles (`Notification`), nunca fallos silenciosos.

### Fase 6 — Reportes (Sonnet)
- Tres PDF con OpenPDF, en `report/`: comprobante de préstamo, comprobante de recepción (con estado de cada unidad y notas) y listado de préstamos activos/vencidos. Llevan el logo de la PUCMM.
- Datos desde DTOs de los servicios, no desde entidades.
- Descarga desde Vaadin con `DownloadHandler`/`Anchor`.

**Pruebas**: unitarias que generan cada PDF con datos fijos y verifican con PDFBox que contiene estudiante, matrícula, seriales y títulos ("Préstamos Vencidos"/"Préstamos Activos").

### Fase 7 — End-to-end con Playwright (Sonnet escribe, Opus ejecuta y valida)
- `e2eTest` levanta el stack con Docker Compose (o Testcontainers `ComposeContainer`) sobre una BD con datos sembrados conocidos; Chromium headless; trazas y video solo en fallos.
- Helper para Vaadin: esperar a que el cliente esté inactivo (`window.Vaadin.Flow.clients` → `isActive()` falso) tras cada acción, en vez de `sleep`.
- Escenarios (procesos más importantes):

| E2E | Flujo | Verifica |
|---|---|---|
| E1 | Login admin → dashboard; usuario sin rol → acceso denegado; logout | Seguridad |
| E2 | Crear categoría → crear equipo con serial y sin serial → nombre duplicado rechazado | Catálogos |
| E3 | Entrada sin serial (5 uds) y con serial → salida de una unidad | Inventario y contadores en pantalla |
| E4 | **Nuevo préstamo** mixto (1 por serial + 2 sin serial) → aparece en activos → disponibilidad bajó | Proceso central |
| E5 | **Recepción**: parcial de una línea, anomalía "dañado" en otra, recibir resto → préstamo DEVUELTO, disponibilidad e historial correctos | Proceso central |
| E6 | Intentar prestar más de lo disponible → mensaje de error, nada se guarda | Reglas |
| E7 | Descargar comprobante PDF y listado de vencidos | Reportes |
| E8 | Crear usuario con rol solo `GESTIONAR_PRESTAMO` → entra y solo ve Préstamos | Roles |

**Validación Opus**: correr la suite 3 veces seguidas sin fallos intermitentes; revisar que las aserciones verifiquen datos, no solo que "la página cargó".

### Fase 8 — Despliegue (Opus coordina; pendiente del destino)
1. Por ahora: `docker compose up` local con MySQL para pruebas de aceptación.
2. Cuando se defina el servidor: variables de entorno y secretos, dominio y TLS (p. ej. detrás de Traefik), respaldo diario de MySQL fuera del servidor (lección del ransomware), smoke test (E1, E4, E5).

## 5. Protocolo Sonnet ↔ Opus
- Cada tarea a Sonnet lleva: objetivo, archivos a tocar, especificación aplicable (Fase 0), criterios de aceptación y pruebas que deben quedar en verde. Tareas pequeñas (un servicio, un bloque de vistas), no "haz la fase".
- Sonnet entrega con `./gradlew check` verde. Opus entonces:
  1. corre `./gradlew clean check` (y `e2eTest` desde Fase 7) por su cuenta;
  2. revisa el diff completo: reglas de arquitectura, correcciones D1–D15, secretos, manejo de errores;
  3. verifica manualmente en el navegador lo que tenga UI;
  4. aprueba o devuelve con observaciones concretas. Solo con aprobación se hace commit.
- Las pruebas se escriben **junto con** el código (en Fase 4, primero las pruebas a partir de la especificación).
- Gate de calidad en `check`: compilación sin warnings relevantes, pruebas, JaCoCo ≥ 90 % en `service/`, ≥ 70 % global.

## 6. Lo que se elimina
Todo el código Grails (queda en el tag `grails-3.3.8-final`): GSP, assets jQuery/Bootstrap/DataTables/pickadate/morris/raphael/chartist (~200 archivos), `grailsw`, `grails-app/`, specs Spock vacías, i18n sin uso, reportes Jasper, `hs_err_pid*.log`, acción `verRenovado` y campo `prestamoRenovado` (si se aprueba).

## 7. Decisiones tomadas (2026-12-12)
1. **Base de datos**: no hay datos previos (ransomware, sin respaldo). Instalación nueva; los préstamos vigentes se registran a mano.
2. **Defectos D1–D15**: se corrigen todos en la implementación nueva.
3. **Apariencia**: tema estándar de Vaadin (Lumo) con el logo de la PUCMM.
4. **Repositorio**: rama `migracion-vaadin`; luego se fusiona con `master`. El código Grails queda en el tag `grails-3.3.8-final`.
5. **Despliegue**: por ahora solo `docker compose` (app + MySQL) para pruebas; el destino final se define después.
