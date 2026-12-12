# Especificación funcional — Gestión de Equipos Controlados (versión Vaadin)

Contrato de comportamiento para la implementación. Toda regla marcada **[R-xx]** debe tener al menos una prueba que la verifique (unitaria o de integración). Los textos de error son orientativos; el sentido sí es obligatorio.

## 0. Convenciones técnicas

- Paquete raíz: `edu.pucmm.eict.gec`. Subpaquetes: `domain`, `repository`, `service`, `service.dto`, `report`, `security`, `config`, `ui` (+ `ui.layout`, `ui.<modulo>`).
- Java 25, Spring Boot 4.1.3, Vaadin 25.3.10, Gradle 9.9.4 con DSL **Groovy**.
- Base de datos: MySQL 8.4; esquema con Flyway (`src/main/resources/db/migration`); `spring.jpa.hibernate.ddl-auto=validate`.
- Tablas y columnas en `snake_case`, en español. PK `id BIGINT AUTO_INCREMENT`. `utf8mb4`.
- Fechas: `LocalDate` para fechas de negocio y `LocalDateTime` para marcas de tiempo. Todo "ahora/hoy" sale de un bean `java.time.Clock` (zona `America/Santo_Domingo`). Prohibido `new Date()`, `LocalDate.now()` sin reloj y similares.
- Errores de negocio: `ReglaNegocioException` (runtime) con mensaje en español para mostrar al usuario. Nunca tragarse excepciones ni usar `printStackTrace`/`System.out`: usar SLF4J.
- La UI solo llama servicios. Ningún `Repository` se inyecta en clases de `ui`.
- Interfaz en español; formato de fecha `dd/MM/yyyy`.

## 1. Modelo

Toda entidad de negocio tiene auditoría: `creadoPor` y `modificadoPor` (username, `VARCHAR(100)`), `fechaCreacion` y `fechaModificacion` (`DATETIME`), más `version` (`@Version`) donde se indique.

| Entidad (tabla) | Campos |
|---|---|
| `CategoriaEquipo` (`categoria_equipo`) | `nombre` VARCHAR(100), único sin distinguir mayúsculas; `habilitado` bool |
| `Equipo` (`equipo`) | `nombre` VARCHAR(150), único sin distinguir mayúsculas; `categoria` (FK); `requiereSerial` bool (true = cada unidad tiene serial del fabricante; false = seriales generados por el sistema); `habilitado` bool |
| `EquipoSerial` (`equipo_serial`) | `equipo` (FK); `serial` VARCHAR(100), **único global**; `generado` bool; `estado` enum `EstadoEquipo {BUENO, DANADO, PERDIDO}`; `prestado` bool; `habilitado` bool (false = dado de baja); `version` |
| `Movimiento` (`movimiento`) | `tipo` enum `TipoMovimiento {ENTRADA, SALIDA}`; `equipo` (FK); `equipoSerial` (FK, nullable: obligatorio en SALIDA); `cantidad` int > 0; `comentario` VARCHAR(500) nullable; `fecha` DATETIME |
| `Prestamo` (`prestamo`) | `nombreEstudiante` VARCHAR(150); `matriculaEstudiante` VARCHAR(20); `fechaSolicitud` DATE; `fechaLimite` DATE (fecha en que debe devolver); `observacion` VARCHAR(1000) nullable; `estado` enum `EstadoPrestamo {PRESTADO, DEVUELTO}`; `detalles` (1:N); `version` |
| `PrestamoDetalle` (`prestamo_detalle`) | `prestamo` (FK); `equipoSerial` (FK); `entregadoPor` (username); `devuelto` bool; `recibidoPor` (username, nullable); `fechaDevolucion` DATETIME nullable; `resultado` enum `ResultadoDevolucion {BUENO, DANADO, PERDIDO}` nullable; `nota` VARCHAR(500) nullable |
| `Usuario` (`usuario`) | `username` VARCHAR(50), único; `nombre` VARCHAR(150); `email` VARCHAR(150) nullable; `password` (hash BCrypt); `habilitado` bool; `roles` `Set<Rol>` en `usuario_rol(usuario_id, rol)` |

`Rol` enum: `ADMIN`, `GESTIONAR_EQUIPO`, `GESTIONAR_CATEGORIA_EQUIPO`, `GESTIONAR_MOVIMIENTO`, `GESTIONAR_USUARIO`, `GESTIONAR_PRESTAMO`. Spring Security los ve como `ROLE_<nombre>`. **ADMIN tiene acceso a todo.**

### Cantidades derivadas (no se guardan)
- **Total** de un equipo = unidades con `habilitado = true`.
- **Disponible** = unidades con `habilitado = true`, `estado = BUENO` y `prestado = false`.
- **Prestado** = unidades con `prestado = true`.

Se obtienen con consultas agregadas en el repositorio (una sola consulta para el listado de equipos; nada de N+1).

## 2. Catálogos

- **[R-01]** Crear o editar una categoría con nombre vacío o duplicado (sin distinguir mayúsculas ni espacios extremos) → error.
- **[R-02]** Crear o editar un equipo con nombre vacío o duplicado, o sin categoría → error. Solo se puede elegir una categoría habilitada.
- **[R-03]** Deshabilitar una categoría o un equipo no borra nada; deja de ofrecerse en selectores de alta, entradas y préstamos.
- **[R-04]** `requiereSerial` no se puede cambiar si el equipo ya tiene unidades.

## 3. Inventario (Movimientos)

**Entrada** `registrarEntrada(equipoId, cantidad, seriales[], comentario)`:
- **[R-10]** El equipo debe existir y estar habilitado; cantidad ≥ 1 y ≤ 500.
- **[R-11]** Si `requiereSerial`: se debe dar exactamente `cantidad` seriales, no vacíos, sin repetir entre sí y sin existir ya en el sistema (también entre unidades dadas de baja). Si no se cumple → error y no se guarda nada.
- **[R-12]** Si no `requiereSerial`: se generan `cantidad` seriales únicos con el formato `GEC-<idEquipo>-<n>`, donde `n` sigue el mayor ya usado para ese equipo (rellenado a 4 dígitos, p. ej. `GEC-12-0007`). `generado = true`.
- **[R-13]** Las unidades nuevas quedan con `estado = BUENO`, `prestado = false` y `habilitado = true`. Se registra **un** Movimiento ENTRADA con la cantidad y el comentario.

**Salida (baja)** `registrarSalida(equipoSerialId, comentario)`:
- **[R-14]** La unidad debe existir, estar habilitada y **no prestada** → si no, error.
- **[R-15]** La unidad queda con `habilitado = false` y se registra un Movimiento SALIDA (cantidad 1, con la unidad y el comentario). El comentario es obligatorio (motivo de la baja).
- **[R-16]** *(mejora 2026-12-12)* Cada unidad guarda el movimiento de **entrada** que la registró (`equipo_serial.movimiento_entrada_id`, FK, nullable solo para las unidades anteriores a la migración V2). Así la constancia de entrada lista exactamente sus seriales.
- **[R-17]** *(mejora 2026-12-12)* Todo movimiento tiene su **constancia en PDF** (ver R-63 y R-64). Al registrar una entrada o una salida se abre la constancia en una pestaña nueva, y cada fila del historial de movimientos permite reimprimirla. La constancia de una SALIDA automática por daño o pérdida (R-32) también se puede imprimir desde ahí.

**Consultas**: listado de movimientos (más recientes primero) con equipo, serial (si aplica), tipo, cantidad, comentario, usuario y fecha; listado de unidades por equipo con su estado.

## 4. Préstamos

**Crear** `crearPrestamo(CrearPrestamoCmd)` con estudiante (nombre, matrícula), `fechaSolicitud`, `fechaLimite`, observación y líneas. Cada línea es **por serial** (`serial`) o **por cantidad** (`equipoId`, `cantidad`):
- **[R-20]** Nombre y matrícula son obligatorios; hay que indicar al menos una línea.
- **[R-21]** `fechaSolicitud` ≤ hoy (puede ser pasada: registro manual de préstamos anteriores). Por defecto, hoy.
- **[R-22]** `fechaLimite` ≥ `fechaSolicitud`. Puede ser anterior a hoy; ese préstamo nace vencido (registro manual).
- **[R-23]** Línea por serial: el serial debe existir y corresponder a una unidad disponible (habilitada, BUENO, no prestada). El mismo serial no puede aparecer dos veces en la solicitud.
- **[R-24a]** *(mejora 2026-12-12)* **Equipos con serial (`requiereSerial = true`) solo se prestan por serial**: hay que indicar la unidad exacta que se entrega. Una línea por cantidad de un equipo con serial se rechaza ("El equipo X requiere indicar el serial de cada unidad"). Las líneas por cantidad son solo para equipos sin serial.
- **[R-24]** Línea por cantidad (solo equipos sin serial): el equipo debe estar habilitado y tener suficientes unidades disponibles, **descontando** las unidades del mismo equipo ya tomadas por otras líneas de la misma solicitud. El sistema elige las unidades disponibles (las de menor id primero). Nunca elige unidades deshabilitadas, dañadas, perdidas o prestadas (corrige D2).
- **[R-25]** Resultado: un `Prestamo` con `estado = PRESTADO` y un `PrestamoDetalle` por unidad (`entregadoPor` = usuario actual). Cada unidad queda `prestado = true`. Todo en una transacción: si algo falla, no queda nada guardado.
- **[R-26]** Concurrencia: si dos préstamos intentan tomar la misma unidad, uno se completa y el otro falla con un `ReglaNegocioException` del tipo "El equipo X ya no está disponible, intente de nuevo" (por `@Version` / bloqueo optimista). Nunca puede quedar una unidad en dos préstamos activos.

**Recibir**:
- **[R-30]** `recibirDetalle(detalleId, ResultadoDevolucion, nota)`: el detalle no debe estar devuelto (si lo está → error; la operación no es idempotente silenciosa). Queda `devuelto = true`, con `recibidoPor`, `fechaDevolucion` y `resultado`. La unidad queda `prestado = false`.
- **[R-31]** Resultado `BUENO`: la unidad vuelve a estar disponible.
- **[R-32]** Resultado `DANADO` o `PERDIDO`: la unidad queda con `estado` = ese valor y `habilitado = false`, y se registra un Movimiento SALIDA (cantidad 1, con la unidad; comentario "Salida por DAÑO" / "Salida por PÉRDIDA", más la nota si la hay). El total baja en 1; el disponible **no cambia** respecto a antes de recibirla (corrige D1/D6). La nota es obligatoria en estos casos.
- **[R-33]** `recibirTodo(prestamoId)`: recibe como `BUENO` todos los detalles pendientes.
- **[R-34]** Cuando todos los detalles quedan devueltos → `estado = DEVUELTO`. Si queda alguno pendiente, sigue PRESTADO.
- **[R-35]** No se puede recibir nada de un préstamo DEVUELTO.

**Consultas** (con `Clock`):
- **[R-40]** Activos = `estado = PRESTADO`.
- **[R-41]** Vencidos = activos con `fechaLimite < hoy`. Se ordenan por `fechaLimite` ascendente. En el dashboard se muestran los 5 primeros; el reporte los lista todos.
- **[R-42]** Por vencer = activos con `hoy ≤ fechaLimite ≤ hoy + 7 días` (corrige D8). Alimenta el aviso del encabezado.
- **[R-43]** Historial = todos los préstamos, con filtro por texto (nombre o matrícula) y por estado; paginado en el servidor.
- **[R-44]** Pendientes por equipo = detalles no devueltos cuyas unidades son de ese equipo, con estudiante, matrícula, serial y fecha límite.
- **[R-45]** Buscar por serial: dado un serial, decir si está disponible y, si está prestado, en qué préstamo.
- **[R-46]** *(mejora 2026-12-12)* **Trazabilidad de una unidad**: dado un serial (o el id de la unidad), devolver sus datos (equipo, categoría, serial, estado, si está prestada, si está de baja) y la **línea de tiempo completa**, ordenada por fecha: la entrada (fecha, usuario, comentario, número de movimiento), cada préstamo (número, estudiante, matrícula, fecha de solicitud, fecha límite, entregado por, y si ya volvió: fecha de devolución, recibido por, resultado y nota) y la salida o baja si la hubo (fecha, usuario, motivo, número de movimiento). Si está prestada, se indica quién la tiene ahora. Acceso: `GESTIONAR_EQUIPO`, `GESTIONAR_PRESTAMO` o `GESTIONAR_MOVIMIENTO` (y ADMIN).

## 5. Usuarios y seguridad

- **[R-50]** Username obligatorio (3–50 caracteres: letras, números, `.`, `_`, `-`), único sin distinguir mayúsculas. Nombre obligatorio. Email con formato válido si se indica.
- **[R-51]** Al crear, la contraseña es obligatoria (mínimo 8 caracteres) y se guarda con BCrypt. Al editar, si la contraseña viene vacía se conserva la anterior; si no, se vuelve a codificar.
- **[R-52]** Hay que asignar al menos un rol.
- **[R-53]** Un usuario no puede deshabilitarse a sí mismo ni quitarse el rol ADMIN. Debe quedar siempre al menos un ADMIN habilitado.
- **[R-54]** Un usuario deshabilitado no puede iniciar sesión.
- **[R-55]** Al arrancar, si no hay ningún usuario se crea el admin con `GEC_ADMIN_USERNAME` (por defecto `admin`) y `GEC_ADMIN_PASSWORD` (obligatoria: si falta y no hay usuarios, el arranque falla con un mensaje claro). Si ya hay usuarios, no se hace nada.
- **[R-56]** Acceso por vista: Dashboard → cualquier usuario autenticado. Categorías → `GESTIONAR_CATEGORIA_EQUIPO`. Equipos → `GESTIONAR_EQUIPO`. Movimientos → `GESTIONAR_MOVIMIENTO`. Préstamos (todas sus vistas y reportes) → `GESTIONAR_PRESTAMO`. Usuarios → `GESTIONAR_USUARIO`. ADMIN accede a todo. El menú muestra solo lo permitido. También se protegen los métodos de servicio que modifican datos (`@PreAuthorize` / `@RolesAllowed`).
- **[R-57]** Sin consola de base de datos, sin endpoints públicos salvo el login, los recursos estáticos y `/actuator/health`. CSRF lo gestiona Vaadin.

## 6. Reportes (PDF, OpenPDF)

Todos llevan encabezado con el logo de la PUCMM (`src/main/resources/logopucmm.png`), "Pontificia Universidad Católica Madre y Maestra", debajo **"Escuela de Ing. en Computación y Telecomunicaciones"** *(mejora 2026-12-12)*, luego "Gestión de Equipos Controlados", el título del documento y la fecha de generación.
- **[R-60]** Comprobante de préstamo: número de préstamo, estudiante, matrícula, fecha de solicitud, fecha límite, observación y una tabla con equipo, serial y estado; al pie, líneas de firma "Entregado por" y "Recibido por (estudiante)".
- **[R-61]** Comprobante de recepción: lo mismo, más, por cada unidad, si fue devuelta, el resultado, quién la recibió, la fecha y la nota.
- **[R-62]** Listado de préstamos: título "Préstamos Activos" o "Préstamos Vencidos"; columnas: número, estudiante, matrícula, fecha de solicitud, fecha límite, días de atraso (en vencidos) y cantidad de unidades pendientes.
- **[R-63]** *(mejora 2026-12-12)* **Constancia de entrada de equipos**: "Constancia de Entrada No. <id del movimiento>", fecha y hora, registrado por, equipo, categoría, cantidad, comentario y una tabla con **todos los seriales** registrados en esa entrada (indicando si son de fabricante o generados). Al pie, firmas "Entregado por" y "Recibido por (<usuario>)".
- **[R-64]** *(mejora 2026-12-12)* **Constancia de salida de equipos**: "Constancia de Salida No. <id>", fecha y hora, registrado por, equipo, categoría, serial, estado de la unidad (Bueno/Dañado/Perdido), motivo. Si la salida viene de un préstamo (daño o pérdida), muestra el préstamo, el estudiante y la matrícula. Al pie, firmas "Autorizado por" y "Registrado por (<usuario>)".
- **[R-65]** *(mejora 2026-12-12)* **Ficha de trazabilidad de una unidad** (PDF): los datos y la línea de tiempo de R-46.

## 7. Pantallas

| Ruta | Vista | Contenido |
|---|---|---|
| `login` | Login | `LoginForm` en español con el logo |
| `` (raíz) | Dashboard | Tarjetas: equipos, unidades disponibles, préstamos activos y vencidos; tabla con los 5 vencidos (enlace a recibir) |
| `categorias` | Categorías | Grid + diálogo crear/editar |
| `equipos` | Equipos | Grid (nombre, categoría, requiere serial, total, disponible, prestado, habilitado) con filtro de texto; diálogo crear/editar; acción "Unidades" (lista de unidades y su estado) y "Préstamos pendientes" |
| `movimientos` | Movimientos | Grid del historial con acción "Constancia" por fila (R-17); botones "Registrar entrada" (diálogo: equipo; si requiere serial, campo para pegar un serial por línea; si no, cantidad) y "Registrar salida" (diálogo: buscar unidad disponible por serial o equipo + motivo). Tras registrar, abre la constancia |
| `prestamos` | Préstamos activos | Grid con filtro; marca visual de vencidos; acciones Recibir e Imprimir; botones "Nuevo préstamo", "Imprimir activos", "Imprimir vencidos" |
| `prestamos/nuevo` | Nuevo préstamo | Datos del estudiante, fechas (solicitud editable, límite), observación. Para agregar equipos: **elegir el equipo** (ComboBox con disponibles); si el equipo **requiere serial**, aparece un ComboBox con los **seriales disponibles de ese equipo** (con búsqueda) y se agrega esa unidad exacta; si **no** requiere serial, aparece la cantidad. Se mantiene además el campo de serial directo (para escribir o escanear) + Enter. Grid de líneas con quitar; Guardar → abre el comprobante y vuelve a la lista (R-24a) |
| `trazabilidad` (y `trazabilidad/:serial`) | Trazabilidad | *(mejora 2026-12-12)* Búsqueda por serial; datos de la unidad, quién la tiene ahora y la línea de tiempo (R-46); botón "Imprimir ficha" (R-65). Accesible también desde el diálogo "Unidades" de Equipos (acción por unidad) y desde el detalle de un préstamo (enlace en cada serial) |
| `prestamos/:id` | Recibir / detalle | Datos del préstamo; grid de unidades con estado; por fila pendiente: "Recibir", "Dañado", "Perdido" (los dos últimos con `ConfirmDialog` y nota obligatoria); "Recibir todo"; "Imprimir comprobante" |
| `prestamos/historial` | Historial | Grid paginado con filtro por texto y estado |
| `usuarios` | Usuarios | Grid + diálogo crear/editar (roles en `CheckboxGroup`) |

Encabezado: logo + nombre del sistema, aviso de préstamos por vencer y menú de usuario con "Cerrar sesión". Navegación lateral con `SideNav` filtrada por rol.
Los controles clave llevan `id` estable para Playwright (p. ej. `prestamo-matricula`, `prestamo-guardar`, `linea-serial`).
Las acciones exitosas muestran una `Notification` de éxito; los `ReglaNegocioException` se muestran como `Notification` de error con el mensaje.
