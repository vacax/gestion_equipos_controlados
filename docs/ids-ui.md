# Identificadores estables de la interfaz (para Playwright)

Todos los ids se asignan con `setId(...)` sobre el componente Vaadin, es decir, **sobre el elemento host**
(`<vaadin-text-field id="categoria-nombre">`). Para escribir en un campo hay que apuntar al control interno:

| Componente | Selector de entrada |
|---|---|
| `TextField`, `IntegerField`, `PasswordField`, `EmailField`, `DatePicker`, `ComboBox` | `#id input` |
| `TextArea` | `#id textarea` |
| `Button`, `Anchor` | `#id` (clic directo) |
| `Checkbox` | `#id` (clic directo); `CheckboxGroup`: `#usuario-roles vaadin-checkbox` con `has_text` |
| `Select` | `#id` (abre la lista) y luego `vaadin-select-item` con el texto |
| `Grid` | `#id`; celdas: `#id vaadin-grid-cell-content` |

Esperar a Vaadin entre acciones con
`window.Vaadin.Flow.clients` (todos `!isActive()`), nunca con `sleep`. Las opciones de un `ComboBox` son
`vaadin-combo-box-item` (en un overlay, fuera del componente). Las notificaciones son `vaadin-notification-card`.
Los `DatePicker` se rellenan con `dd/MM/yyyy` + Enter.

**Importante con los `ComboBox`**: al hacer clic en un combo se dispara (por el blur) la validación del campo anterior en el
servidor; si se escribe y se elige la opción sin esperar a que Vaadin quede inactivo, la selección puede perderse. Secuencia
segura: `click` en el input, esperar inactividad, `fill`, esperar inactividad, clic en `vaadin-combo-box-item`.
Una URL inexistente (p. ej. `/xyz`) muestra la página "Página no encontrada" (`NoEncontradoView`) si hay sesión, y redirige al login si no la hay.
El acceso denegado a una vista existente muestra su propia página (`#acceso-denegado`).

## Login (`/login`)
`LoginForm` de Vaadin. Selectores comprobados en el navegador:
- usuario: `input[name=username]`
- contraseña: `input[name=password]`
- enviar: `vaadin-button[slot=submit]`
- contenedor: `#login-form`; en caso de error aparece `vaadin-login-form` con `[part=error-message]` / título "Usuario o contraseña incorrectos".

## Encabezado / navegación (todas las vistas autenticadas)
| id | Qué es |
|---|---|
| `aviso-por-vencer` | Insignia "Por vencer: N" (N = `contarPorVencer`). Es un enlace a `prestamos` si el usuario tiene `GESTIONAR_PRESTAMO`; si no, un `Span`. El elemento con el id lleva además `data-cantidad` |
| `menu-usuario` | `MenuBar` con el nombre del usuario |
| `cerrar-sesion` | Elemento del submenú de `menu-usuario` (hay que abrir el menú primero) |
| `navegacion` | `SideNav`; entradas = `vaadin-side-nav-item` |

## Dashboard (`/`)
| id | Qué es |
|---|---|
| `dash-equipos` | `Span` con **solo el número** de equipos habilitados |
| `dash-disponibles` | Número de unidades disponibles |
| `dash-activos` | Número de préstamos activos |
| `dash-vencidos` | Número de préstamos vencidos |
| `dash-grid-vencidos` | Grid con los 5 vencidos (más atrasados primero) |
| `dash-ver-<idPrestamo>` | Enlace "No. X" por fila (solo con `GESTIONAR_PRESTAMO`) a `prestamos/<id>` |

## Categorías (`/categorias`)
`categoria-nueva`, `categoria-grid`, `categoria-editar-<id>` (por fila). Diálogo: `categoria-nombre`,
`categoria-habilitado`, `categoria-guardar`, `categoria-cancelar`.

## Equipos (`/equipos`)
`equipo-filtro`, `equipo-nuevo`, `equipo-grid`. Por fila: `equipo-editar-<id>`, `equipo-unidades-<id>`,
`equipo-pendientes-<id>`. Diálogo de formulario: `equipo-nombre`, `equipo-categoria`, `equipo-requiere-serial`,
`equipo-habilitado`, `equipo-guardar`, `equipo-cancelar`. Diálogo de unidades: grid `unidades-grid`, botón
`unidades-cerrar`, y por unidad el botón `unidad-traza-<idUnidad>` (cierra el diálogo y abre `trazabilidad/<serial>`). Diálogo de pendientes (R-44): grid `pendientes-grid`, botón `pendientes-cerrar`.

## Movimientos (`/movimientos`)
- Lista (paginada en servidor): `movimiento-grid`. Por fila, `movimiento-constancia-<idMovimiento>`: `<a target=_blank>` con
  `href` de descarga PDF (constancia de entrada R-63 o de salida R-64). Al registrar una entrada o una salida con éxito la
  constancia se abre además automáticamente en una pestaña nueva.
- Entrada: `entrada-abrir`, `entrada-equipo` (ComboBox), `entrada-cantidad` (visible si el equipo **no** requiere serial),
  `entrada-seriales` (TextArea, un serial por línea; visible solo si el equipo requiere serial), `entrada-comentario`,
  `entrada-guardar`, `entrada-cancelar`.
- Salida: `salida-abrir`, `salida-unidad` (ComboBox con búsqueda por serial), `salida-comentario` (TextArea,
  obligatorio), `salida-guardar`, `salida-cancelar`.

## Préstamos activos (`/prestamos`)
`prestamo-nuevo`, `prestamo-filtro`, `prestamo-grid`, `imprimir-activos`, `imprimir-vencidos` (los dos últimos son
`<a target=_blank>` con `href` de descarga PDF). Por fila: `prestamo-recibir-<id>` (botón, navega a `prestamos/<id>`) y
`prestamo-imprimir-<id>` (enlace PDF). Los vencidos llevan un `Span` con `theme="badge error"` y texto
"Vencido (N días)"; los vigentes, `badge success` "Vigente".

## Nuevo préstamo (`/prestamos/nuevo`)
Datos: `prestamo-nombre`, `prestamo-matricula`, `prestamo-fecha-solicitud`, `prestamo-fecha-limite`,
`prestamo-observacion`.
Líneas: `linea-serial` (Enter o `linea-serial-agregar` busca y agrega), `linea-equipo` (ComboBox, "Nombre (N disp.)"; los
que requieren serial añaden " - requiere serial"), `linea-cantidad` y `linea-cantidad-agregar` (visibles solo si el equipo elegido
**no** requiere serial o aún no hay equipo), `linea-unidad` (ComboBox con búsqueda parcial de los seriales disponibles **del equipo
elegido**, sin los ya agregados) y `linea-unidad-agregar` (visibles solo si el equipo elegido **requiere** serial; R-24a), `lineas-grid`
(columnas: Tipo, Equipo, Serial, Cantidad, Quitar), `linea-quitar-<indice>` (índice base 0 de la línea en la
lista; se renumera al quitar). Acciones: `prestamo-guardar`, `prestamo-cancelar`.
Al guardar: notificación "Préstamo No. X registrado", se abre el comprobante en una pestaña nueva y se navega a
`prestamos/<id>`.

## Recibir / detalle (`/prestamos/<id>`)
`prestamo-detalle-info`, `prestamo-estado` (texto exacto `PRESTADO` o `DEVUELTO`), `detalle-grid`. Por fila pendiente:
`detalle-recibir-<detalleId>`, `detalle-danado-<detalleId>`, `detalle-perdido-<detalleId>`; el serial de cada línea es un
enlace `detalle-serial-<detalleId>` a `trazabilidad/<serial>`. Diálogo de anomalía:
`anomalia-nota` (TextArea, obligatoria), `anomalia-confirmar`, `anomalia-cancelar`. Además `recibir-todo`,
`recibir-todo-confirmar` (botón de confirmación del `ConfirmDialog`), `imprimir-comprobante` (PDF de recepción) y
`volver`. Si el préstamo no existe: notificación de error y redirección a `prestamos`.

## Trazabilidad (`/trazabilidad` y `/trazabilidad/<serial>`)
Visible en el menú (`navegacion`, entrada "Trazabilidad") solo para `GESTIONAR_EQUIPO`, `GESTIONAR_PRESTAMO`, `GESTIONAR_MOVIMIENTO` y ADMIN.
`traza-serial` (TextField; Enter busca), `traza-buscar`. Tras una búsqueda con éxito aparecen: `traza-info` (tarjeta con serial, equipo,
categoría, estado de la unidad, origen del serial y situación actual), `traza-estado` (texto exacto: "Prestada a <estudiante> (<matrícula>),
préstamo No. X", "Disponible", "De baja", "De baja (Dañado)", "De baja (Perdido)"), `traza-eventos` (grid; columnas Fecha, Evento, Detalle,
Usuario, Enlaces; eventos Entrada, Préstamo, Devolución y Salida en orden cronológico) y `traza-imprimir` (`<a target=_blank>` con la ficha
PDF, R-65). Enlaces por fila, con el índice base 0 del evento en la lista: `traza-prestamo-<i>` (a `prestamos/<id>`, solo con
`GESTIONAR_PRESTAMO`) y `traza-constancia-<i>` (PDF de la constancia, en eventos Entrada/Salida y solo con `GESTIONAR_MOVIMIENTO`).
Un serial inexistente muestra una notificación de error "El serial X no existe".

## Historial (`/prestamos/historial`)
`historial-filtro`, `historial-estado` (Select: Todos / Prestado / Devuelto), `historial-grid`,
`historial-ver-<id>` por fila.

## Usuarios (`/usuarios`)
`usuario-nuevo`, `usuario-grid`, `usuario-editar-<id>`. Diálogo: `usuario-username`, `usuario-nombre`,
`usuario-email`, `usuario-password`, `usuario-habilitado`, `usuario-roles` (CheckboxGroup con etiquetas
"Administrador", "Gestionar equipos", "Gestionar categorías", "Gestionar movimientos", "Gestionar usuarios",
"Gestionar préstamos"), `usuario-guardar`, `usuario-cancelar`.

## Páginas de error
`acceso-denegado` (contenedor), `acceso-denegado-titulo`, `acceso-denegado-inicio`; `no-encontrado` (404).
