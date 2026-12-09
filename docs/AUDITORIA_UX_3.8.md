# Nexo 3.8 · Auditoría de producto y experiencia de usuario

Auditoría realizada sobre `main` en 3.7.98 (versionCode 191), con la app real
instalada en un emulador Pixel 7a (1080×2400, 420 dpi, Android 14) y datos de
uso realistas: 10 citas (con solapes, recurrencias, día completo y ubicación),
5 tareas (2 vencidas, 1 sin fecha), un recordatorio, una pauta de medicación,
una nota y una lista de la compra.

Gravedad: **Crítica** (se pierde información o se induce a error) · **Alta**
(la función existe pero el usuario no la encuentra o le cuesta usarla) ·
**Media** (fricción o ruido) · **Baja** (pulido).

## 1. Hallazgos y soluciones

| # | Área | Problema detectado | Gravedad | Solución en 3.8 |
|---|------|--------------------|----------|-----------------|
| 1 | Datos | `reconcileTemporalStatuses` marcaba como **completadas** las tareas cuya fecha había pasado. «Pagar recibo» vencido desaparecía como si se hubiera hecho. | Crítica | Las tareas ya no se cierran solas: siguen pendientes y se muestran como *vencidas*. Avisos y vencimientos conservan su comportamiento; los eventos, la semántica de Nexo Familia. No se reabren tareas cerradas antes (sin alterar datos existentes). |
| 2 | Inicio | Las tareas vencidas no aparecían en ninguna parte de Inicio. | Crítica | Bloque **Requiere atención** con casilla de un toque y *Deshacer*. |
| 3 | Inicio | La primera pantalla la ocupaban buscador, «Frase del día» y contadores 0/0/0. La agenda real empezaba bajo el pliegue y sin hora visible. | Alta | Inicio como **centro del día**: fecha y resumen, foco (*en curso* / *siguiente*), atención, agenda cronológica con marca de *ahora*, próximos días y tareas sin fecha. La frase pasa al final, discreta. |
| 4 | Inicio | Las citas simultáneas no se advertían. | Alta | Detección de solapes entre eventos con hora: aviso en el foco y marca en cada fila. Tareas y avisos no cuentan como ocupación. |
| 5 | Inicio | La medicación pendiente solo se veía dentro del módulo. | Alta | Tomas pendientes (hasta 1 h vista) en *Requiere atención*, con **Tomada** de un toque y *Deshacer*. |
| 6 | Tareas | Las tareas sin fecha no tenían sitio visible; el panel Agenda solo era accesible desde las tarjetas-contador de Inicio. | Alta | Bloque *Tareas sin fecha* en Inicio y acceso **Tareas y agenda** en Herramientas (filtros Pendientes · Sin fecha · Completadas · Todas). |
| 7 | Navegación | Tres accesos a la búsqueda (icono de cabecera, campo en Inicio, pestaña Buscar). | Media | Un único acceso: la pestaña **Buscar** de la barra inferior, al alcance del pulgar. |
| 8 | Navegación | Notas e Inbox, pestañas raíz, mostraban una flecha «atrás» de panel. | Media | Sin «atrás» en pestañas raíz; el encabezado recupera todo el ancho. |
| 9 | Herramientas | Encabezado vacío «Aplicaciones»; Personas solo existía dentro de Ajustes; Notas duplicada con la barra inferior; agrupación arbitraria. | Media | Grupos por intención: **Organizar** (Tareas y agenda, Listas, Medicación, Personas) · **Guardar y recordar** · **Ocio** · **Lugares y vehículos**. |
| 10 | Cabecera | La versión (`v3.7.98`) ocupaba espacio en cada pantalla; la fecha se repetía en Inicio. | Baja | La versión vive en *Acerca de Nexo*; en Inicio la fecha la protagoniza el propio día. |
| 11 | Connect | Restos: llamadas `openConnectShareChoice` en Libros y Películas, icono `nx-icon-chat` sin uso. | Media | Eliminados. Prueba permanente `test-connect-removed.py` vigila clases, rutas, permisos, dependencias y llamadas. |
| 12 | Copias | Una copia anterior a 3.7.91 con conversaciones de Connect **no se podía restaurar** en absoluto. | Alta | Se restauran todos los datos de Nexo y el historial cifrado se **archiva intacto** en `files/legacy_connect_archive/` (ni se descifra ni se borra). |
| 13 | Calendario | Desde 3.7.95 las vistas **Semana** y **Agenda** eran inalcanzables (se retiró el selector). La semana, además, era una rejilla horaria ilegible en móvil. | Crítica | Selector segmentado Mes · Semana · Agenda. Semana rediseñada como planificador por días: carga ocupada, horarios completos, tareas vencidas, solapes y «+» por día. *Atrás* desde un día vuelve a la vista de origen. |
| 14 | Calendario | El alta rápida proponía siempre 09:00 aunque fuera por la tarde, e inicio/fin ocupaban dos filas. | Media | Propone la siguiente hora en punto (hoy) y muestra inicio y fin en una fila. |
| 15 | Inbox | El filtro de SMS/notificaciones aceptaba cualquier mensaje con una fecha, una hora o palabras como «consulta» o «evento»; el clasificador etiquetaba como *Cita* textos como «Consulta tu consumo» o «Tu consulta ha sido recibida». Resultado: la mayoría de mensajes entraban como evento. | Crítica | `InboxIntentClassifier` (`inbox-intent-v1`) común a las tres fuentes: exige cita/plan con fecha futura, petición dirigida al usuario, vencimiento, recordatorio o medicación; descarta promociones, envíos, cargos, seguridad, actividad social, hechos pasados y fechas ya ocurridas. Explica el motivo en «Por qué entró». |
| 16 | Inbox | Lo ya acumulado seguía ahí; y al reanalizar una captura propuesta como tarea, el formulario la forzaba a evento. | Alta | Tarjeta «N mensajes sin cita ni tarea» → *Descartar juntos* con *Deshacer* (no borra). El reanálisis conserva el tipo fijado. |

## 2. Criterios de aceptación verificables

| Criterio | Antes (3.7.98) | 3.8 |
|----------|----------------|-----|
| Ver la siguiente cita con hora y lugar sin desplazar | No (bajo el pliegue, sin hora) | Sí, primera pantalla |
| Completar una tarea vencida desde Inicio | Imposible (no visible) | 1 toque, con *Deshacer* |
| Registrar una toma de medicación desde Inicio | 3 toques (Herramientas → Medicación → Tomada) | 1 toque, con *Deshacer* |
| Saber si hay citas solapadas hoy | Solo abriendo la vista diaria | Aviso en el foco + marca por fila |
| Llegar a tareas sin fecha | Inicio → tarjeta *Agenda* → filtro | Visible en Inicio; 1 toque al listado |
| Accesos a la búsqueda | 3 redundantes | 1 |
| Coste de pintar Inicio (emulador) | — | ~5 ms; resumen nativo ~99 ms, una sola llamada |
| Índice global de búsqueda al abrir Inicio | No se crea | No se crea (verificado en `test-beta22-runtime.mjs`) |
| Llegar a la vista Semana o Agenda | Imposible desde 3.7.95 | 1 toque (selector) |
| Mensajes informativos que entran en Inbox (corpus de 37) | 27 de 37 por SMS/notificación, 8 de 37 por Gmail | 0 de 37 en ambas vías |
| Compromisos reales capturados con su tipo (corpus de 18) | Tipos erróneos (nota/vencimiento para citas, nota para tareas) | 18 de 18 con el tipo correcto |

## 3. Validación

* `validation/validate-project.sh` + pruebas de runtime de CI: verde.
* `test-beta22-runtime.mjs` ejecuta la app completa en jsdom con un resumen
  realista y comprueba foco en curso, solape, vencidas, tomas, sin fecha y
  próximos días, además de la navegación de pestañas raíz y Herramientas.
* Nuevas pruebas permanentes: `test-connect-removed.py`,
  `test-home-today-data.py` (semántica de tareas vencidas y datos de Inicio),
  `test-inbox-intent.sh` (55 mensajes reales por SMS/notificación y por Gmail).
* Capturas antes/después en emulador en los temas Vivo, Mediterráneo y Noche.
