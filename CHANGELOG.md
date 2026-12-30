## Nexo 3.12.1 — La nota, a un toque desde el evento

- Al abrir un evento con vínculos se ve «Vinculado a» bajo los datos principales, con acceso a la nota, la lista o el documento. Antes quedaba escondido tras el botón «Vínculos».
- Vale también para los eventos ya creados y para las series.
- Misma base de datos (esquema 35), formato de copia y firma. Actualización opcional, versionCode 201.

## Nexo 3.12.0 — Fotos y archivos en notas y eventos

- **Adjuntos**: notas y eventos tienen una sección «Adjuntos». «Añadir» permite hacer una foto, elegir una o varias de la galería o adjuntar un archivo (PDF, Word, Excel u otro, hasta 25 MB). No pide permiso de cámara.
- **Visor de fotos**: a pantalla completa, pasando de una a otra y ampliando con dos dedos o doble toque. Desde ahí se comparte, se guarda una copia o se quita, siempre con confirmación.
- **Fotos reducidas**: se guardan con 2048 píxeles de lado mayor, porque la copia de seguridad es un único archivo que se vuelve a subir entero. Los archivos se conservan intactos.
- **Copias**: los adjuntos entran en la copia del teléfono y en la de Google Drive, y vuelven al restaurar.
- **En una nota nueva** se puede empezar por la foto; si ya hay texto, la nota se guarda antes de abrir la cámara.
- **En una serie**, los adjuntos se ven en todas las repeticiones. Al compartir una cita con otro Nexo, los adjuntos no viajan.
- **Crear evento** desde una nota, una lista o un documento: queda vinculado a su origen.
- **Título de las notas**: se puede borrar entero y escribir otro sin que reaparezca el anterior.
- Misma base de datos (esquema 35), formato de copia y firma. Actualización opcional, versionCode 200.

## Nexo 3.11.0 — Compartir agenda

- **Vincular dos Nexo**: en *Ajustes → Compartir agenda* cada persona pone su nombre; una muestra un QR (o un código de seis cifras) y la otra lo lee. Se hace una vez, sin cuentas ni permiso de cámara.
- **Compartir citas**: «Compartir con…» en cualquier cita con fecha. Le aparece sola en su calendario con «Compartida por…», con su descripción y su lugar. En una serie se elige toda o solo una aparición.
- **La cambian los dos**: los cambios se mezclan por bloques (título, horario, lugar…); si coinciden en el mismo, queda el último. Los avisos, la categoría, los adjuntos y «completada» son de cada uno.
- **Borrar**: si la borra quien la compartió, desaparece en los dos; si la borra quien la recibe, solo en su móvil. «Dejar de compartir» y «Desvincular» conservan las citas propias.
- **En el Calendario**, las citas recibidas llevan una rayita verde bajo su símbolo.
- **Sin conexión** todo sigue funcionando y lo pendiente se envía después. Con Nexo cerrado, lo nuevo puede tardar 15 minutos o más.
- **Copias**: el vínculo viaja en la copia. Al restaurarla en un móvil nuevo, Nexo pregunta si sustituye al anterior.
- El servidor (Supabase) solo guarda las citas compartidas y las borra al desvincular. Su código está en `server/compartir/`.
- Misma base de datos (esquema 35), formato de copia y firma. Actualización opcional, versionCode 199.

## Nexo 3.10.0 — Copias de seguridad automáticas

- **Copia tras cada cambio**: a los pocos segundos de guardar algo, Nexo crea una copia verificada en el teléfono. También cubre lo que llega en segundo plano (avisos, medicación, capturas).
- **Google Drive u otro destino**: el archivo elegido se actualiza solo poco después. Sin conexión queda pendiente y se sube al recuperarla, aunque Nexo esté cerrado.
- **Una sola copia**: tanto la del teléfono como la del destino se sobrescriben; no se acumulan archivos. La anterior solo se sustituye cuando la nueva está completa y verificada. Ajustes permite restaurar también la del teléfono.
- **Protección**: si Nexo aparece con menos de la mitad de los datos, no sustituye ninguna copia sin confirmación.
- Los audios siguen exportándose por separado.
- Misma base de datos (esquema 35), formato de copia, permisos y firma. Actualización opcional, versionCode 198.

## Nexo 3.9.0 — Notas con índice, Inicio por prioridades y panel de añadir

- **Notas**: índice de títulos al principio con enlace a cada nota, buscador, filtro por etiquetas, notas fijadas y listado compacto por fechas. Fijar o etiquetar no cambia la fecha de modificación.
- **Inicio**: destaca lo que está en curso o lo siguiente, con «Ir» para abrir la ruta; *Pendiente de ti* reúne tomas y tareas vencidas; *Después* muestra solo lo que queda de hoy.
- **Panel «Añadir a Nexo»**: una frase escrita o dictada para guardar una cita, una tarea o una nota. Cada dato se puede corregir antes de guardar y «Más opciones» abre el formulario completo. Se abre desde Inicio, Calendario (con el día o la franja elegidos) y Agenda, y sustituye al alta rápida del calendario.
- **Corrección**: al elegir un día y decir solo la hora («Dentista a las 10»), la cita se guarda en el día elegido.
- **Calendario**: los días marcados son círculos a cualquier ancho de pantalla.
- **Ajustes**: todas las secciones se abren contraídas.
- Misma base de datos (esquema 35), formato de copia, permisos y firma. Actualización opcional, versionCode 197.

## Nexo 3.8.4 — Preferencias de apariencia e icono

Nexo recuerda el tema elegido al volver a abrir la app. El modo Noche mejora el contraste en formularios y ajustes. Las cabeceras de los editores tienen más espacio y el logo está centrado en el icono de inicio. Actualización opcional.

Se mantiene el esquema 35 de la base de datos. Código de versión 196.

## Nexo 3.8.3 — Diseño y modo Noche

Nuevo diseño de Inicio, Calendario, Herramientas y los paneles de Nexo. El modo Noche elimina fondos blancos en formularios, tarjetas y diálogos, y ajusta el contraste para facilitar la lectura. Actualización opcional.

Se mantiene el esquema 35 de la base de datos. Código de versión 195.

## Nexo 3.8.2 — Rendimiento y batería

- **Menos escrituras**: la conciliación de estados solo actualiza los eventos cuyo estado cambia de verdad. Antes reescribía todos los eventos (y su fecha de modificación) en cada apertura y en cada consulta de Hoy, Tareas o Citas, lo que además alteraba el orden «editado recientemente».
- **Volver a Nexo sin tirones**: la conciliación de estados y la reprogramación de medicación al volver al primer plano se hacen en segundo plano.
- **Arranque más rápido**: la limpieza de las claves de la IA retirada (AndroidKeyStore) sale del hilo principal.
- **Batería**: el respaldo periódico de SMS y Calendario pasa de 15 minutos a 1 hora. La detección inmediata sigue a cargo del vigilante de cambios y del escaneo al abrir Nexo.
- Misma base de datos (esquema 35), permisos y firma. Actualización opcional, versionCode 194.

## Nexo 3.8.1 — Avisos por categoría, resumen matinal, medicación y menos ruido

- **Avisos por categoría**: al crear un evento o tarea con fecha sin pedir aviso, Nexo propone los de su categoría (Mi salud y Acompañar: 1 día y 1 hora antes; Analítica: 1 día; Cumpleaños: el día y 1 semana antes; Vehículos/ITV: 30 días y 1 día; Seguros: 30 días; Trabajo: 15 min…). Son visibles y se pueden quitar en cada evento. *Ajustes › Avisos* permite editarlos o restablecerlos. Funciona también en el alta rápida del calendario, que ahora detecta la categoría por el título. Los eventos ya guardados no cambian.
- **Resumen del día a las 8:00**: notificación con los eventos de hoy; si no hay ninguno, silencio. Se activa o desactiva en *Ajustes › Avisos* y se reprograma tras reiniciar el móvil.
- **Medicación**: casilla *No se puede omitir* (sin *Omitir* en la app, la notificación ni la voz; la base de datos rechaza la omisión venga de donde venga). *Unidades disponibles* y *Avisar cuando queden*: cada toma marcada como tomada descuenta una unidad y *Deshacer* la devuelve; la tarjeta muestra lo que queda e Inicio avisa de *Reponer*.
- **Aparcamiento** se integra en **Lugares** como tarjeta fija (ir al coche, actualizar, eliminar). Desaparece el módulo aparte en Herramientas; los accesos antiguos llevan a Lugares.
- **IA externa retirada** (Gemini/Groq): la interpretación es 100 % local. Las claves que hubiera guardadas se borran del dispositivo al abrir la app.
- Esquema 35 (`medications.skip_allowed`, aditiva). Pruebas nuevas: `test-medication-no-skip.py`, `test-decisiones-3_8_1.py`; alta rápida con avisos por categoría en `test-calendar-redesign.cjs`; Aparcamiento en `test-places-ui.mjs`. Actualización opcional, versionCode 193.

## Nexo 3.8.0 — Inicio como centro del día, semana planificable, Inbox fiable y Connect retirado

- **Inicio**: fecha y resumen del día; foco con lo que está en curso (con progreso) o lo siguiente, ruta y aviso de solapes; bloque *Requiere atención* con tareas vencidas y tomas de medicación resolubles con un toque y *Deshacer*; agenda de hoy cronológica con la marca de *ahora*; próximos días agrupados; tareas sin fecha. La frase del día pasa al final.
- **Tareas**: dejan de autocompletarse al pasar su fecha; siguen pendientes como *vencidas*. Avisos, vencimientos y eventos conservan su semántica. No se reabren tareas cerradas en versiones anteriores.
- **Calendario**: selector Mes · Semana · Agenda; la semana es un planificador por días con carga ocupada, horarios completos, tareas vencidas, solapes y «+» por día. Desde un día abierto en Semana o Agenda, *atrás* vuelve a esa vista. El alta rápida propone la siguiente hora en punto y muestra inicio y fin en una fila.
- **Inbox**: nuevo clasificador de intención (`InboxIntentClassifier`, regla `inbox-intent-v1`) común a SMS, notificaciones y Gmail. Una fecha, una hora o palabras como «consulta» o «evento» ya no bastan: solo entran citas y planes con fecha futura, peticiones dirigidas a ti, vencimientos, recordatorios y medicación, cada uno con su tipo correcto. Quedan fuera promociones, envíos y seguimientos, cargos y transferencias, avisos de seguridad, actividad social, confirmaciones en pasado y fechas ya ocurridas. Las capturas pendientes que el filtro anterior dejó pasar se pueden descartar juntas con *Deshacer*. Al reanalizar una captura, una tarea ya no se convierte en evento.
- **Navegación**: una sola búsqueda (pestaña Buscar); Notas e Inbox sin «atrás»; la versión vive en *Acerca de Nexo*. Herramientas agrupada en Organizar · Guardar y recordar · Ocio · Lugares y vehículos, con *Tareas y agenda* y *Personas*.
- **Nexo Connect**: retirados los últimos restos (llamadas en Libros y Películas, icono de chat). Las copias anteriores a 3.7.91 con conversaciones se restauran y el historial cifrado se archiva intacto en el dispositivo.
- Pruebas permanentes nuevas: `test-connect-removed.py`, `test-home-today-data.py`, `test-inbox-intent.sh` (55 mensajes reales: informativos fuera, compromisos dentro con su tipo); prueba de ejecución de Inicio con datos realistas. Auditoría en `docs/AUDITORIA_UX_3.8.md`.
- Misma base de datos (esquema 34), permisos y firma. Actualización opcional, versionCode 192.

## Nexo 3.7.98 — Agenda diaria más compacta

- Cada hora ocupa 81 px CSS en lugar de 96 (15,6 % menos). Conserva las 24 horas y los horarios originales.
- Ajuste proporcional de las tarjetas de 15 minutos para evitar solapamientos; se conservan creación, arrastre, redimensionado y línea de hora actual.
- Misma base de datos, permisos y firma. Actualización opcional, versionCode 191.

## Nexo 3.7.97 — Solo símbolos en el calendario mensual

- Restaurados los símbolos originales de categoría en las casillas del mes, con sus colores. Eliminados los chips de texto con horas y títulos que quedaban truncados.
- Al pulsar una fecha se sigue abriendo su horario diario; allí permanecen todos los detalles de las citas y tareas. Se conserva el ajuste del mes completo en pantalla y el diseño de la cabecera diaria.
- Misma base SQLite, permisos, certificado y funciones. Versión opcional, versionCode 190.

## Nexo 3.7.96 — Calendario mensual completo y cabecera diaria compacta

- Recuperados los iconos de categoría dentro de las etiquetas de eventos del mes.
- Altura de las semanas ajustada al espacio real entre la cabecera y la navegación inferior: los meses de seis filas caben sin desplazar la pantalla para llegar al último día.
- Corregida la cabecera del horario: cinco controles en una sola fila (volver, fecha abreviada, Hoy, anterior y siguiente), sin título descompuesto ni flecha en otra línea.
- Se mantienen las entradas y los datos locales, las alarmas, la navegación y la creación de eventos y tareas. Sin migración; versión opcional, versionCode 189.

## Nexo 3.7.95 — Navegación mensual y alta horaria inmediata

- Calendario mensual como entrada principal: selección de fecha o evento abre el detalle diario por horas; si se pulsa un evento, el horario se desplaza a su hora real.
- Pulsación breve sobre hora libre prepara un evento con fecha y franja preseleccionadas; se conserva el gesto prolongado.
- Flecha y botón Atrás regresan desde el día al mes sin salir de Calendario; retirado el selector desplegable de vistas.
- VersionCode 188 y versionName 3.7.95; mismos datos, firma, permisos, SDK y esquema SQLite. Actualización opcional.

## Nexo 3.7.94 — Rediseño de Inicio y Calendario

- Calendario autónomo con vistas Mes, Semana, Día y Agenda, recordando localmente la última vista usada; al tocar un día del mes se abre su agenda diaria.
- Tareas fechadas sin hora en la cabecera diaria, separadas de eventos y tareas con horario; conservación de recurrencias, estados y avisos existentes.
- Panel inferior de creación rápida de Evento o Tarea con fecha y hora precargadas y acceso al formulario completo; guardado mediante el servicio y la base de datos existentes.
- Frase del día trasladada a Inicio, sin duplicar los datos del Cuaderno; calendario con más espacio y controles compactos.
- Versión 3.7.94, versionCode 187; firma, applicationId, permisos, SDK y esquema SQLite sin modificaciones. Actualización opcional.

## Nexo 3.7.88 — Posponer avisos de medicación 10 minutos

- Las notificaciones de medicación incorporan «POSPONER 10 MIN», además de «TOMADO» y «OMITIR».
- Aplaza el aviso de esa toma diez minutos desde la pulsación, pausa sus recordatorios intermedios y conserva los horarios de la pauta.
- Reprograma avisos pospuestos tras un reinicio sin cambiar el esquema SQLite, permisos, firma ni versiones de SDK. `versionCode 181`; actualización opcional.

## Nexo 3.7.87 — Búsqueda en la barra inferior

- La pestaña inferior se llama Buscar y abre la búsqueda global de Nexo, con búsqueda de datos guardados y filtros por tipo.
- Nexo Connect y sus notificaciones siguen funcionando desde sus accesos y servicios existentes. `versionCode 180`; actualización opcional.

## Nexo 3.7.86 — Icono de búsqueda en el acceso a Chat

- El acceso fijo de Chat en la barra inferior muestra el icono de búsqueda.
- Sin cambios de datos, permisos, firma o SDK. `versionCode 179`; actualización opcional.

## Nexo 3.7.85 — Cuadrícula visible en el calendario

- El calendario mensual muestra de nuevo una rejilla: cada día es una celda delimitada (superficie + borde fino sobre un plato suave), de modo que los iconos de categorías pertenecen siempre a su fecha.
- La rejilla se adapta a los tres temas con tokens; hoy conserva el círculo del acento y el día seleccionado su anillo.
- Sin cambios de base de datos, permisos, firma o SDK. `versionCode 178`; actualización opcional.

## Nexo 3.7.84 — Rediseño visual premium integral

- Sistema de diseño unificado por tokens (`--nx-*`): las tres identidades (Vivo, Mediterráneo y Noche) se definen una vez y cubren todas las pantallas, sin parches dispersos ni fugas claras en modo oscuro.
- Tipografía y ritmo renovados: pesos moderados, jerarquía de secciones con microtítulos neutros y espaciado consistente.
- Componentes repasados: botones con estados, campos con foco anillado, tarjetas más ligeras con acento lateral de categoría, chips, hojas modales con tirador, toast, estados vacíos y FAB.
- Inicio: tarjetas de pulso con cifra protagonista, pistas contextuales y tarjetas de próximos eventos más legibles.
- Calendario sin bordes internos por celda, hoy y día seleccionado más claros; agenda horaria y vehículos adaptadas a cada tema.
- Navegación inferior con indicador de píldora Material 3 y etiqueta «Herramientas» en español.
- La barra de estado y de navegación del sistema se alinean con el tema activo mediante el nuevo puente `applyChromeTheme`; paleta nativa y pantallas de Nexo Connect actualizadas a la identidad Vivo.
- Accesibilidad: contraste AA verificado por los tests (incluidos los tres temas), foco visible consistente y movimiento reducido respetado.
- Sin cambios de base de datos, permisos, firma o SDK. `versionCode 177`; actualización opcional.

## Nexo 3.7.83 — Reproducción con pausa, continuación y detener

- El reproductor de grabaciones ofrece controles separados de Reproducir/Continuar, Pausar y Detener.
- La pausa conserva la posición y la reanudación continúa desde ese punto. Detener reinicia la reproducción.
- Se mantienen velocidades 1×, 1,5× y 2×, el desplazamiento por la barra de progreso y las transcripciones.
- Sin cambios de base de datos, permisos, firma o SDK. `versionCode 176`; actualización opcional.

## Nexo 3.7.82 — Calendario completo y títulos de citas

- Las siete columnas del calendario se adaptan al ancho disponible sin recortar el domingo.
- Integra el motor local de títulos validado V8.1 solo en AppointmentParser; conserva el texto original y respeta títulos editados y registros existentes.
- Las instrucciones largas se conservan completas y requieren revisión; no se eliminan alertas del parser.
- Sin cambios de base de datos, firma, SDK, Gradle ni mecanismo de actualización. VersionCode 175; actualización opcional.

## Nexo 3.7.81 — Fichas de citas centradas en la información
- Fecha, día de la semana, horario, descripción, estado y avisos configurados visibles sin abrir el editor, también en apariciones recurrentes.
- Editar destacado junto al título. Vínculos desplegables y Maps compactos; se conservan las acciones de compartir, duplicar, posponer y eliminar.
- Sin cambios en almacenamiento, permisos, firma Release o base de datos 34. Actualización opcional con `versionCode 174`.

## Nexo 3.7.80 — Mi salud y acompañamiento familiar
- Nuevas categorías «Mi salud» (corazón rojo) y «Acompañar (salud)» (mano con corazón azul), distinguibles en agenda, calendario y fichas.
- Los registros históricos «Salud / Médico» se visualizan como «Mi salud» sin migración ni modificación masiva de datos.
- Mismos permisos, base de datos SQLite 34, firma Release y entorno AndroidIDE. Actualización opcional con `versionCode 173`.

## Nexo 3.7.76 — Línea de hora actual en agenda diaria
- Agenda horaria de **hoy**: línea horizontal roja/coral cruzando todo el horario exactamente donde corresponde a la hora real, con etiqueta HH:MM y sin interceptar toques.
- Al acceder a la agenda de hoy, desplazamiento automático hasta la hora presente con unos 45 minutos anteriores visibles arriba; en Calendario solo se mueve el panel horario, no el mes.
- Actualización cada 30 segundos y al volver de segundo plano; una vez situado, no persigue al usuario ni mueve la agenda si desplaza manualmente.
- En días distintos de hoy no se muestra la línea; se conserva la lógica anterior que sitúa la agenda en su primera cita.
- Sin cambios a creación por pulsación larga, movimiento y redimensionado de citas, base de datos, permisos, firma ni SDK.
- Actualización opcional `versionCode 169`; regresión nueva `test-calendar-now-line.cjs`.

## Nexo 3.7.75 — Más color y legibilidad en los tres temas
- Tarjetas de Inicio, Herramientas e información familiar con cinco tonos suaves distintos y una línea cromática discreta de 2 px bajo la cabecera, sin modificar alturas ni distribución.
- Mejora de contraste del día actual del calendario, icono del buscador y textos secundarios de agenda del tema Noche. Conservadas las mejoras visuales y WCAG AA previas.
- Selector en Ajustes → Apariencia con Vivo, Mediterráneo y Noche; memoria local del tema y animaciones reducidas según preferencia Android.
- Exclusivamente CSS visual. Sin cambios en navegación, gestos, alarmas, fichas, permisos, firma Release, SQLite 34 ni versiones AndroidIDE.
- Actualización opcional `versionCode 168`.

## Nexo 3.7.74 — Pulido de los tres temas visuales
- Corrige paneles y barras de edición claros heredados cuando está seleccionado el tema Noche. Solo se modifican los colores de fondo, texto y borde.
- Mejora el contraste de acentos de Vivo y Mediterráneo según WCAG AA en las superficies principales.
- Ajusta el color de la banda horaria de Noche para respetar los 50 px del calendario original en pantallas estrechas, sin alterar gestos ni posiciones de citas.
- Actualización opcional `versionCode 167`, con la misma firma Release y esquema SQLite 34. Sin cambios de lógica, datos, navegación ni avisos.

## Nexo 3.7.73 — Nexo Vivo, Mediterráneo y Noche
- Ajustes → Apariencia incorpora tres temas de color seleccionables. La elección se aplica al instante, se guarda de forma local y se restablece al abrir Nexo.
- Más color en cabecera, Inicio, Herramientas, calendario, tarjetas y botones; modo Noche con superficies oscuras legibles.
- Transiciones discretas y respeto a la preferencia Android de reducir animaciones. Sin cambios de flujo, navegación, calendario, gestos, permisos, alertas ni datos.
- Actualización opcional `versionCode 166`, mismo `applicationId`, firma Release y esquema SQLite 34.

## Nexo 3.7.72 — Nueva cita desde la agenda horaria
- Mantener pulsado unos 450 ms sobre una hora libre crea un borrador de cita con el día seleccionado y el tramo horario de 60 minutos, incluso 23:00–00:00 del día siguiente.
- Mantener pulsado sobre una cita existente conserva los gestos habituales para moverla y ajustar por separado inicio o final (15 min). No se guardan borradores automáticamente.
- Desplazar la agenda, tocar brevemente o cancelar un gesto no abre nuevas citas. Compatible con Inicio y Calendario.
- Actualización opcional, `versionCode 165`. Misma firma Release, applicationId, SQLite 34 y entorno AndroidIDE. Pruebas específicas incorporadas a CI.

## Nexo 3.7.71 — Calendario mensual visible y navegación sin saltos
- La pestaña Calendario abre por el mes actual, con hoy seleccionado, sin desplazar automáticamente toda la página hasta la agenda horaria.
- La agenda de 24 horas tiene desplazamiento independiente y enfoca su primera cita. Los eventos «Todo el día» permanecen fijos en su cabecera.
- Al abrir y cerrar una ficha, se conserva la posición previa de la agenda. Inicio mantiene su funcionamiento habitual.
- Actualización opcional `versionCode 164`, mismo `applicationId com.jruiz.nexo`, identidad Release y base de datos SQLite 34. Sin migración de datos ni cambios en SDK, JDK o Gradle.
- Añadida regresión de navegación y foco de agenda a la validación del proyecto.

## Nexo 3.7.70 — Compartir el enlace de instalación
- Ajustes → General incorpora Compartir Nexo mediante el menú de compartir de Android, sin enviar datos personales ni establecer vinculaciones Connect.
- Versión oficial opcional `versionCode 163`, misma firma y esquema SQLite 34.

## Nexo 3.7.69 — Micrófono visible durante la edición
- Citas y Captura rápida: botón de dictado en el extremo superior derecho de la tarjeta, alcanzable incluso con el teclado abierto; deja de depender del botón flotante oculto por el teclado.
- Notas, Cuaderno, Frases, Medicación, Lugares y Documentos: micrófono contextual en el encabezado del editor; conserva el contenido previo y permite ampliar el dictado sin crear registros al iniciarlo.
- Cambio de interfaz: `versionCode 162`, actualización opcional, misma firma Release, `applicationId` y esquema SQLite 34.

## Nexo 3.7.59 — Agenda 24 horas y redimensionamiento desde bordes
- Inicio → HOY y Calendario: la rejilla muestra de 00:00 a 24:00 y abre junto a las primeras citas/hora actual, sin recortar la madrugada ni la noche.
- Tarjetas simplificadas: solo horario, icono de categoría, título y, si cabe, una etiqueta; los demás detalles están en la ficha inferior.
- Pulsación larga sobre el centro: mover cita conservando duración. Arrastre desde borde superior: cambiar solo hora de inicio; desde el inferior: cambiar solo fin. Ajuste cada 15 minutos, vista previa, duración mínima 15 minutos y autodesplazamiento cerca de los extremos de pantalla.
- Guardado asíncrono con opción Deshacer y reversión tras errores; aparición recurrente aislada. Citas de varios días visibles pero protegidas contra arrastres accidentales.
- Actualización opcional `versionCode 152`. Misma firma Release, `applicationId` y esquema SQLite 33. Pruebas ampliadas de horario completo, arrastre y redimensionamiento.

## Nexo 3.7.58 — Agenda diaria por horas (Time-Grid)
- Inicio → HOY y Calendario muestran los eventos de cada día en una rejilla cronológica de 24 horas, con bloques proporcionales a su duración, colores y barras laterales por categoría y columnas para citas simultáneas.
- Pulsación abre la ficha inferior; pulsación larga de 300 ms y vibración permiten mover una cita en pasos de 15 minutos. Guardado asíncrono y notificación con Deshacer; recuperación de hora original en caso de error.
- Las series recurrentes solo modifican la aparición seleccionada. Los eventos de todo el día se agrupan aparte; se evita arrastrar citas que atraviesan varios días.
- Actualización opcional `versionCode 151`, misma firma Release y esquema SQLite 33. Añadidas pruebas JavaScript de calendario, solapamientos, arrastre, persistencia, recurrencias, errores y Deshacer.

## Nexo 3.7.57 — Borrado local de conversaciones y mensajes
- Chat: deslizar la fila a la izquierda revela la papelera roja y mantenerla pulsada abre el menú contextual «Eliminar conversación».
- Dentro de la conversación: mantener pulsada una burbuja durante un segundo activa la selección, permite añadir mensajes y eliminarlos «para mí» con confirmación.
- Cancelación de selección con la flecha atrás, resaltado de burbujas, animaciones discretas y Toast de confirmación.
- Exclusión de mensajes eliminados en sincronización y futuras copias/restauraciones; preserva recibos de entrega, claves, otros contactos y mensajes del interlocutor.
- Actualización opcional `versionCode 150` y misma firma Release. No realiza desvinculaciones en el servidor.

## Nexo 3.7.56 — Perfil personal y vinculación integrada
- Ajustes → Nexo Connect: Mi perfil, Generar vinculación y Vincular dispositivo; conservado el código independiente de seguridad de 16 caracteres junto al QR.
- Nombre propio y fotografía opcional. La foto se reduce a JPEG pequeño y solo se transmite a contactos verificados mediante la entrega cifrada existente; no se hace pública.
- Listados de contactos, destinatarios y Chat muestran avatar y nombre. Alias privados locales prevalecen sobre nombres recibidos.
- Chat abre con cabecera coherente y sin formulario fugaz de autenticación. Los perfiles se sincronizan al conectar y abrir Chat, con control de reintentos.
- Release opcional versionCode 149, misma firma oficial, mismo applicationId, SQLite esquema 33.

## Nexo 3.7.55 — Personas y conexión más sencilla
- Un único código de seguridad de 16 caracteres en cuatro grupos sustituye la introducción manual de dos huellas completas. Debe comprobarse con la otra persona por un medio independiente; el dispositivo conserva y verifica las dos claves públicas completas.
- Pantallas de invitaciones y aceptación de contacto renovadas con estética Nexo, botones destacados y textos claros.
- Si una invitación se vuelve a aceptar cuando la relación ya está activa, Nexo comprueba de forma firmada el contacto existente antes de permitir continuar. Un código incorrecto o una relación no autorizada nunca activa la conexión.
- Confirmación de la segunda persona simplificada, con comprobación automática cuando hay relación autorizada.
- Actualización opcional, versionCode 148, misma aplicación, esquema SQLite 33 y firma Release oficial.

## Nexo 3.7.54 — Continuar el registro de Connect sin bloqueo
- Cuando el usuario ya verificó su correo pero aún no ha terminado la confirmación del teléfono, Connect puede reanudar desde la sesión guardada sin exigir un teléfono ya autorizado.
- El estado confirmado sigue exigiendo comprobación firmada; un teléfono nuevo o sustituido necesita un código nuevo y consentimiento explícito. Un estado inconcluso nunca autoriza automáticamente.
- Se añade «Volver a verificar mi correo» sin borrar la sesión cifrada ni las claves de identidad del dispositivo.
- El límite de solicitudes de Supabase Auth (HTTP 429) muestra un mensaje de espera específico, sin reintentar ni reenviar OTP automáticamente.
- Actualización **opcional**; versionCode 147, mismo applicationId, mismo esquema SQLite 33. La APK debe publicarse firmada con la identidad Release oficial y pasar pruebas de actualización de datos.

## Nexo 3.7.53 — Maps directamente desde citas y eventos
- Cuando la cita tiene ubicación, la ficha muestra un bloque diferenciado «Ver ubicación en Maps» y un botón Maps en el pie fijo, junto a Editar, Vincular y Más.
- Funciona sin abrir Editar y también para citas recurrentes. Si no hay ubicación, se omiten los accesos.
- Se unifica la apertura de ubicaciones: búsquedas de texto, direcciones y enlaces de Google Maps. La app Google Maps es preferente y el navegador queda como respaldo.
- Se corrigen los botones Maps de edición y alta, manteniendo enlaces heredados y evitando que un enlace antiguo prevalezca tras cambiar la ubicación.
- Actualización **opcional**, versionCode 146. Mismo applicationId, certificado oficial y esquema SQLite 33, sin migración ni eliminación de datos.

## Nexo 3.7.52 — Inicio simplificado y avisos claros
- Se elimina el bloque «Accesos directos» de Inicio (Notas, Medicación, Listas y Documentos) para dar prioridad al listado «Próximamente» bajo «Lo importante ahora».
- Todos los módulos eliminados del Inicio siguen disponibles en Herramientas; Notas se conserva además en la navegación inferior.
- El aviso de nueva versión muestra un resumen breve para usuarios, separado de las notas técnicas; se mantiene la distinción entre actualizaciones opcionales y necesarias.
- Publicación **opcional** con versionCode 145, firma Release oficial y base de datos SQLite 33 sin cambios de esquema ni pérdida de datos.

## Nexo 3.7.51 — Actualizaciones críticas y opcionales
- El aviso de nueva versión y las notificaciones identifican explícitamente la importancia de la actualización.
- Las opcionales conservan «Actualizar» y «Más tarde».
- Las críticas explican el motivo, bloquean la continuación y ofrecen «Actualizar ahora» o «Salir de Nexo». La instalación sigue requiriendo confirmación de Android.
- `latest.json` recibe `critical` y `criticalReason` desde la política versionada de la APK firmada; se prohíbe reclasificar la misma versión sin incrementar versionCode.
- Manifiestos anteriores compatibles y tratados como opcionales; se mantienen SHA-256, firma oficial, SQLite 33 y el entorno AndroidIDE.
- La 3.7.51 se distribuye como **opcional**. Solo los clientes con esta funcionalidad pueden aplicar la obligatoriedad en futuras versiones.

## Nexo 3.7.50 — Chat integrado y diseño renovado

- Connect y Chat integrados en una sola aplicación. Uso local sin registro; cuenta al conversar o compartir.
- Personas identificadas por su nombre elegido, invitaciones y transferencia desde Connect.
- Chat con burbujas y acuses de lectura con iniciales, siguiendo Nexo Familia.
- Historial de chat incluido en la copia de seguridad protegida por contraseña.
- Inicio, calendario, notas y herramientas con un sistema visual común y controles más legibles.
- Chat sustituye a Buscar en la barra inferior; búsqueda disponible en Inicio y cabecera.
- Inbox muestra el número de elementos pendientes y se oculta cuando está vacío.
- Conserva Argumento / sinopsis y los datos existentes de la versión 3.7.49.

## Nexo 3.7.49 — Argumento / sinopsis en libros y filmoteca
- Campo de texto libre y opcional en el alta y edición de libros, películas y series, incluso cuando están pendientes.
- Sinopsis visible íntegra en la ficha y al compartir, con saltos de línea conservados.
- Independiente de «Mi resumen personal» y «Mis notas y opinión»: el argumento no se borra al comenzar o reiniciar una lectura o visionado.
- SQLite 32 → 33: dos columnas nuevas de texto con valores predeterminados vacíos; migración no destructiva.
- VersionCode 142. La detección e instalación de actualizaciones oficiales usa el repositorio público `JavierRB35/nexo-android-updates` y su `latest.json`, generado por el workflow de APK Release firmada.

## Nexo 3.7.48 — Actualizaciones consultadas y ofrecidas al abrir
- Al terminar la pantalla inicial se consulta el canal de actualizaciones sin el límite diario de las verificaciones periódicas.
- Si se publica una versión superior, aparece un diálogo con dos opciones: Actualizar o Más tarde.
- Elegir Más tarde no desactiva avisos en aperturas posteriores; se evitan consultas y avisos duplicados por cambios breves de actividad.
- Se conservan la actualización manual, la notificación de segundo plano, la validación SHA-256, la firma oficial y la confirmación de instalación Android.
- Sin migración de datos, cambio de permisos ni de herramientas de compilación.

## Nexo 3.7.47 — Datos y seguridad se traslada a Ajustes
- Se retira el grupo «Datos y seguridad» de Herramientas/Aplicaciones.
- Se incorpora «Datos y seguridad» a Ajustes, desplegable desde la rueda dentada superior.
- Historial y Copia de seguridad conservan las mismas pantallas, acciones, almacenamiento y funcionamiento.
- La navegación Atrás devuelve a Ajustes; sin cambios de esquema de base de datos ni permisos.
- Publicación como Release firmada para probar la actualización integrada desde 3.7.46.

## Nexo 3.7.46 — Actualizaciones verificadas desde la aplicación
- Se consulta una versión oficial publicada en un canal de distribución separado del código privado.
- Aviso en primer plano y notificación diaria (sujeta a las restricciones de Android).
- Descarga de APK comprobando SHA-256, tamaño, paquete, versionCode y firma Release anclada.
- Instalación mediante instalador Android con confirmación; sin perder datos por reinstalación.
- Requiere la configuración inicial del repositorio público y credencial de publicación en GitHub Actions.

## Nexo 3.7.45 — Guardar solo como disquete en toda Nexo
- Se elimina el texto visible de todos los botones CRUD de guardado; se preservan el icono de disquete, el aria-label y el title para accesibilidad.
- Libros y Películas/series utilizan el mismo pie de acciones inferior fijo, con Cancelar y Guardar compactos; sin desbordes de texto.
- Los estilos globales evitan botones Guardar sobredimensionados en el resto de editores y mantienen las cuatro columnas del alta de citas.
- Se conserva «Revisar pauta» como acción de revisión (no de guardado), y las exportaciones no se alteran.
- Prueba de idempotencia: no aparecen iconos duplicados ni bucles del observador tras normalizar.
- Mantiene datos SQLite, clave Release y baseline AndroidIDE 34 / JDK17 / Gradle8.9 / AGP8.7.3. versionCode 138.

## Nexo 3.7.44 — Cabecera compacta y acciones despejadas
- Cabecera: fecha abreviada en español (por ejemplo, «mar, 20 oct 2026»), justo bajo Nexo y sin crear una segunda fila del encabezado.
- Nueva cita: Adjuntar, Vincular, Limpiar y Guardar tienen la misma altura. Guardar elimina el margen superior heredado que lo desalineaba.
- El micrófono flotante permanece disponible sobre la barra de acciones, a distancia calculada según el alto real, y nunca tapa Guardar.
- Conserva applicationId com.jruiz.nexo, firma Release, base de datos 32 y entorno JDK17/SDK34/Gradle8.9/AGP8.7.3; versionCode 137.

## Nexo 3.7.43 — Corrección de barras inferiores en alta y edición
- La barra de Nueva cita ya no desaparece porque un campo conserve el foco con el teclado cerrado.
- El teclado se detecta por la reducción real del área visible.
- En el editor normal y recurrente, la barra vive fuera del contenedor desplazable y se mantiene visible en el pie.
- Se elimina la barra persistente al cerrar o sustituir un modal.
- Conserva la firma, los datos y el entorno de compilación; versionCode 136.

## Nexo 3.7.43 — Acciones inferiores persistentes y fecha en cabecera

- Fecha completa en español bajo la cabecera, actualizada al reabrir la app y al cambiar de día.
- Alta de cita: comienza por texto libre; relaciones al final; barra inferior fija con Guardar, Adjuntar, Vincular y Limpiar, alineados con icono y texto.
- Edición de citas y apariciones recurrentes: controles disponibles en el pie de la ficha mientras se desplaza; se reutilizan acciones y manejadores ya existentes.
- Iconos semánticos y texto visibles para las acciones habituales; controles solo icónicos mantienen etiquetas accesibles.
- Se conservan la base de datos, los avisos, la recurrencia y el entorno AndroidIDE original. versionCode 136.

## Nexo 3.7.34 — Acciones superiores de Libros y puntuación visible

- Ficha completa: iconos Editar (lápiz), Compartir y Eliminar (papelera roja) arriba, con la iconografía de Notas. Ya no quedan ocultos al final de resúmenes largos.
- Editor de libros: disquete Guardar y botón Cancelar situados al principio del formulario, accesibles durante el desplazamiento. Una sola acción de guardado y misma protección ante cambios sin guardar.
- Listado: todas las tarjetas muestran cinco estrellas pequeñas, rellenas según la valoración (sin valorar = vacías); la puntuación se cambia únicamente desde la ficha completa, manteniendo la independencia de Favoritos.
- Sin modificación de base de datos ni de los datos personales. Versión 3.7.34 (versionCode 127), AndroidIDE SDK34/JDK17/Gradle8.9/AGP8.7.3.

## Nexo 3.7.33 — Lectura de notas sin entrar en edición

- Tarjetas de notas compactas con título, fecha, extracto de hasta tres líneas y acceso evidente a la lectura.
- Tocar la tarjeta abre una vista completa de solo lectura, desplazable y con saltos de línea conservados. El encabezado y la X permanecen accesibles mientras se desplaza el texto.
- Botones de tamaño de letra A− / A+, edición y compartir desde la ficha. Eliminar permanece bajo una acción roja diferenciada con confirmación y opción Deshacer.
- Las acciones de editar, compartir y borrar de las tarjetas siguen independientes: tocar el contenido no modifica la nota.
- También se abre en modo lectura una nota desde vínculos internos y el visor de elementos. Cerrar devuelve al listado y a su posición previa.
- Nexo 3.7.33, versionCode 126, SQLite 30, firma Release habitual, SDK 34, Gradle 8.9, AGP 8.7.3 y AndroidIDE ARM64.

## Nexo 3.7.32 — Listas de creación inmediata y presentación compacta

- Nueva lista: primero se elige Compra, Pendientes, Viaje, Libre u otros tipos; no se obliga a nombrarla. Se crea con un nombre automático y se abre para añadir el primer elemento.
- Tarjetas de listas más compactas, con icono, pendientes, progreso y un único menú de acciones. Renombrar, compartir, duplicar y eliminar accesibles desde el menú.
- Dentro de una lista: campo Añadir protagonista, progreso visible, renombrado a un toque, y sugerencias de voz plegadas. Se mantiene la navegación bidireccional con tareas y eventos.
- Nexo 3.7.32, versionCode 125, DB 30, misma firma Release y baseline AndroidIDE.

## Nexo 3.7.32 — Fichas compactas y relaciones entre contenidos

- Tareas y citas enlazan varias listas, notas y documentos sin duplicarlos. Selector con búsqueda y creación desde la ficha, con acceso de vuelta desde cada recurso.
- Botonera más pequeña: Editar/Guardar contextual y Compartir/Eliminar en menú Más; editor plegado inicialmente.
- Nueva tabla `record_links` con migración SQLite 29→30, validación de tipos y ausencia de duplicados. Las relaciones de citas recurrentes se asocian a la serie.
- versionCode 125, versionName 3.7.32; firma, SDK 34, Gradle 8.9 y AGP 8.7.3 intactos.

## Nexo 3.7.30 — Meteorología precargada durante la splashscreen

- Comienza a consultar Open-Meteo al arrancar Android, antes de que se termine de crear la WebView.
- Recupera la última medición local válida al entrar en splash (máximo 2 h), señalizando claramente si es anterior a 20 min. No presenta información antigua como temperatura actual.
- Coordina splash, Inbox y meteorología: mínimo 3,5 s y tope de seguridad 8,5 s. Cuando no hay conexión o GPS, Inicio no queda bloqueado; muestra estado explícito y actualiza cuando llegan nuevos datos.
- GPS reciente y suficientemente preciso permite consultar más rápido sin esperar el timeout completo.
- La temperatura se muestra tan pronto como responde Open-Meteo: el nombre exacto de la localidad se obtiene después de forma asíncrona, sin retrasar la temperatura.
- Sin cambios de base de datos (29), SDK 34, AGP 8.7.3, Gradle 8.9 ni clave de firma.
- Nexo 3.7.30 (versionCode 123).

## Nexo 3.7.29 — Lugares y GPS «Aquí»; volver al listado desde Libros

- Lugares tiene tarjetas compactas, búsqueda instantánea, tipos separados de Quiero ir / He estado y filtros rápidos con contadores y favoritos.
- En cada tarjeta, Maps utiliza la ubicación guardada (dirección/enlace/coordenadas) o busca por nombre si no existe.
- Ficha completa con corazón favorito independiente de valoración de 1 a 5 estrellas, fecha opcional de visita, compartir, editar y eliminar.
- Nuevo botón «Aquí» junto a la ubicación del editor: captura coordenadas GPS frescas, indica precisión y pide aceptación explícita si resulta impreciso.
- Guardar Libro o Lugar regresa al listado original conservando filtro, búsqueda y scroll. Editor de Lugares previene descartar cambios por error.
- Base de datos 28→29 migración aditiva y preservación de lugares existentes; etiquetas inequívocas Quiero ir / He estado pasan a estado, otras antiguas quedan sin clasificar hasta revisión.
- Nexo 3.7.29 (versionCode 122); misma firma Release y entorno AndroidIDE.

## Nexo 3.7.28 — Corazón y valoración únicamente en la ficha del libro

- Desaparecen el checkbox de Favoritos y su texto largo del formulario Nuevo libro / Editar libro, así como las estrellas dentro del editor.
- En la ficha completa aparece un único corazón pulsable junto al título: vacío si no es favorito, rojo relleno si lo es. No hay casilla, texto, confirmación ni paso de guardar adicional.
- Cinco estrellas pulsables de 1 a 5 dentro de la ficha completa, independientes del corazón; cada toque se guarda inmediatamente y pulsar de nuevo la puntuación actual permite dejarlo sin valorar.
- Tras guardar un libro nuevo o editar uno existente, se abre automáticamente su ficha completa. La edición conserva el favorito y puntuación anteriores, sin modificarlos accidentalmente.
- versionCode 121, versionName 3.7.28; misma DB 28, applicationId, firma Release y toolchain AndroidIDE.

## Nexo 3.7.27 — Biblioteca: fecha real, favoritos, estrellas y estadísticas

- Libros ordenados por fecha significativa descendente (terminados por finalización, abandonados por abandono, en lectura por inicio). Los libros sin fecha quedan al final y usan la última actualización como desempate. Editar una ficha antigua no cambia su orden cronológico.
- Fecha en las tarjetas compactas y contadores en Todos, Quiero leer, En lectura, Terminado, Abandonado y nuevo filtro Favoritos; los contadores responden también a la búsqueda.
- Corazón como favorito, independiente de la valoración de 0 a 5 estrellas. Cinco estrellas pulsables dentro de la ficha completa; pulsar de nuevo la estrella seleccionada deja Sin valorar. Favoritos y valoración guardados localmente.
- Fecha de inicio editable, con registro automático al comenzar desde Quiero leer. Resumen desplegable de estadísticas (terminados este año, total histórico, lectura, pendientes, abandonados y favoritos) sin aumentar las tarjetas.
- Búsqueda, filtro y scroll conservados al volver de una ficha o editar. Prevención de duplicados por título y autor (insensible a acentos, espacios y mayúsculas). Confirmación antes de reiniciar progreso, fechas y resumen al devolver un libro a pendientes, conservando corazón y estrellas.
- Migración incremental segura de base de datos 27→28: añade start_date, favorite y rating sin borrar libros. versionCode 120, versionName 3.7.27; firma Release, JDK17, SDK34, Gradle8.9 y AGP8.7.3 mantenidos.

## Nexo 3.7.26 — Libros: fichas compactas y filtros por estado

- Tarjetas de biblioteca en formato compacto, sin botones de editar, empezar o eliminar en el listado. Icono de estado a la izquierda y solo título, autor y porcentaje si procede.
- Iconos diferentes y codificación cromática clara: pendiente (marcapáginas ámbar), leyendo (libro abierto azul), terminado (libro con marca verde) y abandonado (libro con aspa roja).
- Selector bajo el buscador con cinco filtros: Todos, Quiero leer, En lectura, Terminado y Abandonado. La búsqueda incremental por título/autor continúa funcionando sin acentos y ahora respeta el filtro activo.
- Al tocar una tarjeta se abre la ficha con todos los datos, resumen completo, fechas y las acciones Editar / Eliminar / Empezar lectura según corresponda.
- El editor ofrece los cuatro estados para libros nuevos y existentes, incluyendo pasar de cualquier estado a Quiero leer. Confirma antes de perder información si ese cambio borrará progreso, fechas o resumen.
- versionCode 119, versionName 3.7.26; esquema de base de datos 27, firma Release y entorno AndroidIDE sin cambios.

## Nexo 3.7.25 — Ubicación del tiempo fiable y manual

- Cabecera: símbolo del tiempo y temperatura algo más grandes, nombre de la localidad debajo, separación mayor respecto al engranaje y áreas táctiles diferenciadas.
- Se corrige la preferencia anterior por NETWORK_PROVIDER y la reutilización de posiciones inexactas; el GPS preciso tiene prioridad, se descartan posiciones antiguas y se señala la ubicación aproximada.
- Geocodificación inversa del municipio mediante Android Geocoder, sin inferir nombres a partir de coordenadas redondeadas en Google.
- Ajustes → Tiempo y ubicación permite elegir «Ubicación actual del teléfono» o buscar y fijar una localidad con Open-Meteo Geocoding; se conserva la elección entre reinicios y se cambia sin desinstalar.
- Pronóstico detallado por nombre de localidad identificado; sin redondeo a dos decimales y sin permisos de ubicación en modo manual.
- versionCode 118, versionName 3.7.25; DB 27 sin migración, SDK 34/Gradle 8.9/AGP 8.7.3 y firma Release sin cambios.

## Nexo 3.7.24 — Biblioteca personal (esquema 27)

- Nueva aplicación «Libros» en Herramientas → Ideas y escritos, con las pestañas «Leídos y empezados» y «Quiero leer».
- Buscador incremental superior por título y autor, con coincidencias parciales, sin distinguir mayúsculas ni acentos; al escribir busca en ambas listas.
- Progreso del 0 al 100 %, estados En lectura, Terminado y Abandonado, fechas editables de finalización o abandono.
- Resumen personal dictado a texto mediante el reconocimiento de Android ya integrado, editable antes de guardar y sin archivos de audio adicionales.
- Botón «Empezar lectura» para mover pendientes conservando título y autor; edición y eliminación con confirmación.
- Tabla SQLite «books» añadida con migración aditiva 26→27. Las copias .nexo existentes incluyen la tabla al respaldar la base de datos.
- versionCode 117, versionName 3.7.24; JDK 17, SDK 34, Gradle 8.9 y firma Release sin modificaciones.

## Nexo 3.7.23 — Frases Radical Face (esquema 26)

- Biblioteca inicial ampliada con 40 reflexiones originales en castellano inspiradas en canciones de Radical Face, con canción, álbum y artista identificados.
- Conservadas las 40 frases previas y todas las entradas personales. Las nuevas frases aparecen en la sección «Frases» y en la selección aleatoria de Nexo.
- Migración 25→26 aditiva, identificadores estables y deduplicación por contenido y fuente; instalación nueva y actualización compatibles.
- Referencias indicadas como paráfrasis originales, no letras literales.
- APK 3.7.23 (versionCode 116), manteniendo la compilación AndroidIDE y la firma Release existente.

## 3.7.22 (2026-10-16)\n\n- Calendario: nuevo desplegable «Frase del día» que selecciona una frase guardada aleatoriamente en cada apertura, sin repetir consecutivamente si hay varias.\n- Cabecera: icono y temperatura aproximada actual del dispositivo obtenidos con Open-Meteo y permiso de ubicación; enlace a la información meteorológica ampliada de Google.\n- Consultas del tiempo fuera de WebView, con caché de 20 minutos, refresco periódico y tratamiento de errores de red/ubicación.\n- Referencias de versión y pruebas automatizadas actualizadas.\n\n# Nexo 3.7.21 · Jeringuilla reconocible para Analítica

- Rediseño exclusivo del icono de **Analítica**: jeringuilla en diagonal con aguja, cuerpo, émbolo, sangre en el cilindro y una gota roja, legible incluso en casillas pequeñas.
- Conserva categoría, color granate `#7F1D1D`, eventos existentes, avisos, Android ID y base de datos local.
- `versionCode 114`, `versionName 3.7.21`; misma firma Release.

---

# Nexo 3.7.20 · Categoría Analítica

- Nueva categoría **Analítica** entre Salud / Médico y Farmacia, con icono vectorial personalizado de jeringuilla gris y gota de sangre roja.
- Color exclusivo granate `#7F1D1D` en tarjetas, calendario, leyenda y selectores, conservando intactas las 19 categorías anteriores.
- Detección de «analítica», «análisis de sangre» y «extracción de sangre» en la clasificación de nuevas capturas, sin migrar ni recategorizar los eventos existentes.
- `versionCode 113`, `versionName 3.7.20`; firma Release y base de datos sin cambios.

---

# Nexo 3.7.19 · Calendario y tarjetas de eventos

- Iconos de las 19 categorías con colores fijos en los días del calendario, su leyenda y las tarjetas de eventos.
- Fondo de calendario gris azulado y casillas de días claras, con estados hoy/seleccionado diferenciados.
- Tarjetas sin botones en Agenda, vistas de 7 días y calendario, reutilizando el formato y la apertura de Inicio.
- Eventos pasados más discretos, tarjetas sin fecha correctas, indicador +N cuando hay demasiados eventos en un día.
- Se conservan acciones completas en el detalle del evento, avisos, recurrencias y gestión de datos.

---

# Changelog de Nexo

## 3.7.17 · versionCode 110 · Inicio con Mañana e Inbox inferior

- «Lo importante ahora» pasa a mostrar exactamente **Hoy, Mañana, 7 días y Agenda**.
- Se añade un contador real de eventos pendientes para mañana, calculado desde el resumen ligero de Inicio y protegido frente a series recurrentes.
- La tarjeta **Mañana** abre una vista de Agenda limitada al día siguiente; los botones de añadir y dictar respetan esa fecha contextual.
- La tarjeta **Agenda** deja de mostrar el texto «Completa».
- **Inbox** desaparece de «Lo importante ahora» y pasa a la barra de navegación inferior, colocado entre **Buscar** y **Herramientas**.
- La navegación inferior pasa de cinco a seis destinos y mantiene el estado activo correcto al entrar en Inbox.
- Se actualizan las regresiones de estructura, navegación contextual y paridad visual de Inicio.
- Sin cambio de base de datos: `nexo.db v25`. Se mantiene AndroidIDE-Rv2, JDK 17, SDK 34, Gradle 8.9 y AGP 8.7.3.

## 3.7.16 · versionCode 109 · Documentos alineados con Nexo Familia

- Documentos adopta la misma estructura de tarjetas que Nexo Familia: categoría, título, caducidad opcional, tamaño y descripción.
- Cada tarjeta muestra una fila inferior de cuatro acciones equivalentes: **Editar**, **Abrir**, **Descargar** y **Eliminar**.
- Pulsar el cuerpo de la tarjeta abre una ficha de detalle con metadatos del archivo y accesos a abrir y descargar.
- El editor incorpora **Título**, **Categoría**, **Caducidad opcional**, **Descripción opcional** y archivo, conservando los documentos existentes.
- La colección Documentos deja de mezclar adjuntos pertenecientes a otros tipos de registros.
- El tamaño se obtiene del archivo local real sin añadir columnas ni migraciones de base de datos.
- Sin cambio de base de datos: `nexo.db v25`. Se mantiene AndroidIDE-Rv2, JDK 17, SDK 34, Gradle 8.9 y AGP 8.7.3.

## 3.7.15 · versionCode 108 · Fichas de próximos eventos alineadas con Nexo Familia

- Inicio / **Próximamente** adopta la misma distribución acordada para Nexo Familia.
- La categoría se muestra bajo el contenido principal de la ficha.
- Los participantes pasan a la línea inferior, a la izquierda del bloque de aviso y horario.
- Los eventos con hora final muestran **hora de inicio – hora de fin**; si no existe una hora final explícita, se mantiene solo la hora de inicio.
- Los eventos de día completo no muestran horas artificiales; la campanilla puede permanecer si tienen avisos.
- Se añade la previsualización compacta de la nota/descripción para mantener la misma jerarquía visual.
- Sin cambio de base de datos: `nexo.db v25`. Se mantiene AndroidIDE-Rv2, JDK 17, SDK 34, Gradle 8.9 y AGP 8.7.3.

## 3.7.14 · versionCode 107 · Respetar eventos eliminados localmente

- Un evento procedente de Nexo Familia que se elimina en Nexo Android queda **suprimido solo en Android** y no vuelve a importarse al pulsar **Sincronizar eventos**.
- La decisión se conserva por UUID en la metadata local de compatibilidad, sin escribir ni borrar nada en Nexo Familia.
- Restaurar el evento desde la papelera de Nexo Android elimina la supresión y permite que vuelva a sincronizarse normalmente.
- Vaciar la papelera conserva la supresión para que el evento tampoco reaparezca después de un borrado definitivo local.
- Se mantiene compatibilidad con eventos eliminados en versiones anteriores: un mapping conocido con item local eliminado se interpreta como supresión intencional.
- Las supresiones locales dejan de contarse como mappings rotos, evitando falsos errores de integridad durante sincronizaciones posteriores.
- Se amplían las regresiones de sincronización incremental y el workflow de publicación las ejecuta antes de generar la Release.
- Sin cambio de base de datos: `nexo.db v25`. Se mantiene AndroidIDE-Rv2, JDK 17, SDK 34, Gradle 8.9 y AGP 8.7.3.

## 3.7.13 · versionCode 106 · Reparación automática de reservas de coche

- Al arrancar, Nexo repara automáticamente las reservas de vehículo ya importadas que todavía no tenían el subtipo local `vehicle_reservation`.
- La reparación se basa en la metadata original conservada de Nexo Familia (`event_kind`, `vehicle_id` o `reservation_user_id`) y no depende de una nueva sincronización.
- Es idempotente: solo corrige el marcador local y no modifica fechas, títulos, participantes, estados, recurrencias ni avisos.
- La reparación se ejecuta antes de inicializar la WebView, para que el Calendario pueda mostrar 🚗 desde el primer render tras actualizar.
- Se amplía la regresión de reservas de coche para proteger este caso en futuras versiones.
- Sin cambio de base de datos: `nexo.db v25`. Se mantiene AndroidIDE-Rv2, JDK 17, SDK 34, Gradle 8.9 y AGP 8.7.3.

## 3.7.12 · versionCode 105 · Reservas de coche en Calendario

- Nexo Android deja de excluir las reservas de vehículo de la sincronización con Nexo Familia.
- Se sincronizan `event_kind=event` y `event_kind=vehicle_reservation`, manteniendo el UUID y la metadata original de Nexo Familia.
- Las reservas se marcan localmente con el subtipo `vehicle_reservation` sin modificar el esquema SQLite (`nexo.db v25`).
- En la cuadrícula mensual del Calendario una reserva se representa con **🚗**, igual que en Nexo Familia.
- Si un día tiene más de tres elementos, la reserva de coche tiene prioridad para que el icono siga siendo visible.
- En el detalle diario del Calendario la categoría se identifica como **Reserva coche** con icono de coche.
- La detección de cambios remotos incluye `event_kind`, `vehicle_id`, `reservation_user_id` y `reservation_reason`.
- Se añaden regresiones específicas para proteger la sincronización y la representación visual de las reservas.
- Sin cambio de base de datos. Se mantiene AndroidIDE-Rv2, JDK 17, SDK 34, Gradle 8.9 y AGP 8.7.3.

## 3.7.11 · versionCode 104 · Acerca de Nexo y arranque del Calendario

- El logo y la versión de la cabecera pasan a ser pulsables y abren una nueva pantalla **Acerca de Nexo**.
- La pantalla muestra identidad, versión instalada, tipo Release, `versionCode`, información de privacidad y desarrollo.
- Los detalles técnicos quedan plegados e incluyen `applicationId`, API mínima/objetivo, esquema de base de datos, arquitectura, dispositivo y API Android instalada.
- Se añade **Copiar diagnóstico**, limitado a información técnica y sin contraseñas, tokens, claves ni contenido personal.
- Corrige el primer arranque con Calendario como pantalla inicial: el estado se reinicia explícitamente a la fecha de hoy antes de navegar.
- El Calendario pinta primero el mes y la cuadrícula base y después solicita eventos y festivos, evitando la pantalla vacía si una consulta nativa falla durante la inicialización.
- La consulta de eventos y la carga de festivos son tolerantes a fallos; además se realiza un segundo render seguro en el siguiente frame cuando Calendario es la pantalla de apertura.
- Sin cambio de base de datos: `nexo.db v25`. Se mantiene AndroidIDE-Rv2, JDK 17, SDK 34, Gradle 8.9 y AGP 8.7.3.

## 3.7.10 · versionCode 103 · Sincronización incremental con Nexo Familia

- Corrige el caso en que Nexo Android descargaba correctamente Nexo Familia pero ignoraba cualquier cambio en eventos cuyo UUID ya había sido importado.
- La sincronización incorpora ahora eventos nuevos y vuelve a procesar eventos existentes únicamente cuando cambian sus datos fuente o sus reglas de aviso.
- Las actualizaciones usan una mezcla de tres vías: última versión remota conocida, estado local actual y nueva versión remota. Un campo modificado localmente se conserva en lugar de ser sobrescrito.
- Los campos exclusivamente locales de Nexo Android, como favorito, prioridad o aviso por voz, no se pisan durante la sincronización.
- Las reglas de aviso importadas se actualizan cuando cambian en Nexo Familia sin eliminar recordatorios creados manualmente en Nexo Android.
- Las nuevas reservas de vehículo de Nexo Familia quedan fuera de la agenda Android y sus reglas no contaminan el lote de importación.
- Se elimina una segunda escritura redundante del estado al actualizar un evento importado, evitando dos entradas de Historial para una sola sincronización.
- La interfaz pasa de «Importar eventos nuevos» a **«Sincronizar eventos»** y distingue eventos nuevos, actualizados y sin cambios.
- Se conserva la campanilla de avisos de 3.7.9 en la línea inferior de la tarjeta, inmediatamente a la izquierda del reloj.
- Sin cambio de base de datos: `nexo.db v25`. Se mantiene AndroidIDE-Rv2, JDK 17, SDK 34, Gradle 8.9 y AGP 8.7.3.

## 3.7.9 · versionCode 102 · Campanilla alineada con la hora

- En Inicio, la campanilla de aviso se mueve desde el título a la línea inferior, inmediatamente a la izquierda del icono del reloj.
- En Agenda y Calendario, la campanilla acompaña al bloque horario del evento.
- En tarjetas genéricas de eventos, la campanilla queda integrada en el metadato de fecha/hora.
- Las búsquedas dejan de mostrar la campanilla pegada al título cuando no existe una zona horaria equivalente.
- El icono se simplifica para funcionar como indicador, sin burbuja circular adicional.
- Sin cambios en la lógica de avisos, base de datos v25, sincronización, permisos ni baseline AndroidIDE.

## 3.7.8 · versionCode 101 · Campanilla de avisos en eventos

- Las tarjetas de eventos muestran una **campanilla** cuando el elemento tiene una o más reglas de aviso configuradas.
- El indicador aparece en **Inicio / Próximamente**, **Agenda**, el detalle diario del **Calendario**, tarjetas genéricas de eventos y resultados de búsqueda.
- En series recurrentes, la campanilla representa los avisos configurados para la serie.
- SQLite entrega el indicador junto con el evento mediante una consulta `EXISTS`, evitando consultas adicionales por cada tarjeta.
- La campanilla es informativa, no un botón, e incluye etiqueta accesible **“Aviso configurado”**.
- Sin cambio de base de datos: `nexo.db v25`. Se mantiene el baseline AndroidIDE/JDK17/SDK34/Gradle8.9/AGP8.7.3.

## 3.7.7 · versionCode 100 · Integridad al editar series recurrentes

- Corrige un fallo reproducido en cumpleaños anuales importados de Nexo Familia: al editar participantes desde una aparición futura y aplicar el cambio a **Toda la serie**, el `endAt` de esa aparición podía copiarse sobre el evento base sin desplazar su `dueAt`, creando duraciones de meses o un año.
- El backend deja de copiar `endAt` de una aparición de forma incondicional; los límites temporales de la serie solo se recalculan cuando realmente cambia fecha, hora, fin o modo Todo el día.
- La detección de cambio temporal incluye también la hora de fin y el cambio Todo el día.
- Editar participantes ya no provoca una segunda actualización redundante solo para volver a guardar `voiceEnabled` cuando ese valor no ha cambiado, evitando entradas dobles en Historial.
- Se añade una regresión específica para proteger duración e historial de las series recurrentes.
- Sin cambio de base de datos: `nexo.db v25`. Se mantiene el baseline AndroidIDE/JDK17/SDK34/Gradle8.9/AGP8.7.3.

## 3.7.6 · versionCode 99 · Reenvíos Gmail y mensajes a uno mismo

- Corrige un caso real en el que Gmail etiqueta simultáneamente un mensaje como `INBOX` y `SENT`, habitual en reenvíos o mensajes enviados a uno mismo.
- La consulta directa deja de usar `-in:sent` de forma absoluta y pasa a conservar mensajes recibidos aunque también tengan etiqueta de enviados.
- Los enviados normales continúan excluidos y los borradores siguen fuera del escaneo.
- Se añade una regresión con un recordatorio reenviado de cumpleaños para asegurar que llegue al filtro contextual y al Inbox.
- Sin cambios en el filtro Gmail v7, base de datos v25, permisos, OAuth ni baseline AndroidIDE.

## 3.7.5 · versionCode 98 · Gmail contextual e Inbox explicable

- Gmail automático deja de aceptar fechas u horas aisladas como motivo suficiente para crear una captura.
- El filtro Gmail v7 exige contexto accionable: cita, tarea, recordatorio, vencimiento, reserva, recogida, pago u otra acción concreta para el usuario.
- `TemporalParser` y el filtro comparten la misma interpretación temporal; versiones como `v3.7.4`, `fix/3.7.4-transcription-settings` o `1.13.7` dejan de confundirse con fechas, mientras `03.07.2027` sigue siendo válida.
- La primera conexión con Gmail crea únicamente el baseline. Los correos anteriores no se reevalúan automáticamente ni al cambiar la revisión del filtro; solo se reintentan errores reales.
- El respaldo mediante NotificationListener usa el mismo filtro contextual que Gmail API para evitar falsos positivos por una ruta alternativa.
- Inbox muestra `candidateReason`, `candidateEvidence` y `filterRevision` para explicar por qué entró una captura.
- Las capturas técnicas acumuladas de GitHub/CI pueden descartarse juntas, con Deshacer, sin borrar los correos originales ni permitir que reaparezcan en el siguiente escaneo.
- Se añaden regresiones ejecutables para CI, versiones técnicas, fechas legítimas, citas, pólizas, reservas, pedidos y facturas informativas.
- Sin cambio de base de datos: `nexo.db v25`. Se mantiene AndroidIDE-Rv2, JDK 17, SDK 34, Gradle 8.9 y AGP 8.7.3.

## 3.7.4 · versionCode 97 · Hotfix selector de transcripción

- Corrige el caso en que **Grabadora / Transcripción** se abría pero las opciones Rápida, Alta precisión y Máxima precisión no se mostraban.
- El estado nativo de modelos ya no puede dejar la interfaz vacía: cada perfil conserva una estructura válida aunque falle una consulta concreta de RAM, almacenamiento o archivos.
- La interfaz incorpora un fallback seguro y visible para seguir mostrando los tres perfiles cuando el estado nativo llegue incompleto.
- En modo degradado, Nexo mantiene únicamente el perfil Rápida disponible por seguridad y deshabilita los perfiles pesados hasta poder comprobar recursos.
- Se añade una regresión de runtime que simula una respuesta nativa incompleta y exige que aparezcan las tres tarjetas.
- Sin cambios en el motor sherpa-onnx, los modelos, las grabaciones, las transcripciones existentes, la base de datos v25 ni el baseline AndroidIDE.

## 3.7.3 · versionCode 96 · Notas y calidad de transcripción

- El micrófono vuelve a estar disponible al editar una nota existente y permite continuar dictando sobre esa misma nota.
- El texto dictado queda en el editor como cambio pendiente; la nota real sigue guardándose únicamente al pulsar el disquete.
- La X, el botón Atrás y el cierre del editor ya no pueden descartar cambios de una nota sin mostrar “Cambios sin guardar”.
- Grabadora / Transcripción incorpora tres perfiles locales: **Rápida** (Whisper Base INT8), **Alta precisión** (Whisper Small INT8) y **Máxima precisión** (Whisper Medium INT8), siempre multilingües.
- Los modelos se descargan bajo demanda fuera del APK, se verifican antes de utilizarse, se conservan localmente y pueden eliminarse desde Ajustes.
- Nexo muestra RAM y almacenamiento disponibles, recomienda un perfil según el dispositivo y bloquea la carga de modelos cuando no existe un margen razonable de memoria.
- Cada transcripción conserva la calidad con la que se inició, muestra nivel, estado, progreso y cancelación, y continúa ejecutándose en el proceso local aislado `:transcription`.
- Se mantienen sin cambios las grabaciones existentes, los TXT ya transcritos, la base de datos `nexo.db v25`, sherpa-onnx 1.13.7 y el baseline AndroidIDE/JDK 17/SDK 34/Gradle 8.9/AGP 8.7.3.

## 3.7.2 · versionCode 95 · Fiabilidad e integridad de datos

- Notas elimina el autoguardado de la nota real: el usuario guarda explícitamente con el botón de disquete.
- Los cambios de una nota se protegen al salir y un borrador temporal local permite recuperar una edición interrumpida sin modificar la nota guardada.
- Cuaderno conserva el editor abierto si falla una escritura al cerrar.
- El esquema local sube a **nexo.db v25** y repara también bases v24 defectuosas que no llegaron a incorporar `journal_entries.revisit`.
- La primera importación desde Nexo Familia pasa a ser transaccional; si falla, la agenda anterior permanece intacta y las alarmas del sistema solo cambian después del commit.
- Se retira de la APK la snapshot familiar histórica y sus rutas de compatibilidad.
- La conversión de una captura de Inbox en un elemento nuevo se realiza de forma atómica.
- Calendar y Gmail vuelven a intentar capturas cuya persistencia falló en lugar de consolidarlas como procesadas.
- La deduplicación de comunicaciones exige compatibilidad de remitente; un texto idéntico de dos personas distintas ya no basta para fusionarlas.
- Las advertencias del parser de citas dejan de silenciarse antes de la revisión.
- La creación fallida de una lista conserva el formulario en pantalla.


## 3.7.1 · versionCode 94 · Hotfix Calendar/Inbox

- Corrige el error `no column named revisit` al guardar elementos en instalaciones actualizadas desde esquemas anteriores.
- `revisit` queda limitado al Cuaderno (`journal_entries`); `items` deja de depender de una columna que no existía en todas las bases v24.
- Calendar busca una coincidencia inequívoca por título, fecha/hora y tipo de día completo antes de crear un elemento nuevo.
- Las capturas de Calendar ya existentes en Inbox también intentan ese enlace al abrirse, evitando duplicados cuando el evento ya está en Nexo.
- El esquema lógico continúa en **nexo.db v24** y no se aplica ninguna migración destructiva.

## 3.7.0 · versionCode 93 · Base estable

- Se consolida como versión estable la línea validada hasta **3.7.0-beta22.4**.
- Inicio usa un resumen ligero para evitar expansiones costosas del calendario y mantiene accesos directos operativos.
- Splash de Nexo con fondo pastel, logo estático y puntos animados; permanece visible un mínimo de 3,5 s y tiene salida de seguridad a los 5 s.
- Durante el splash se ejecuta un escaneo resiliente de Inbox y se precarga en paralelo la información necesaria de Inicio.
- Notas recupera la lectura completa y el desplazamiento vertical dentro de la ficha sin entrar en edición.
- Se mantienen la navegación contextual, voz por pantalla, Agenda/Calendario, Medicación, Listas, Documentos, Cuaderno, Frases, Grabaciones, Lugares, Aparcamiento, Inbox, Historial y Copia de seguridad.
- Se conserva la sincronización/importación de Nexo Familia y el esquema local **nexo.db v24**.
- La APK Release conserva la identidad de firma permanente de Nexo.
- GitHub Actions pasa a ser el flujo oficial de validación y compilación; AndroidIDE se mantiene como fallback.
- Baseline: JDK 17, SDK 34, targetSdk 34, Gradle 8.9 y AGP 8.7.3.

## 3.7.0-beta21 · versionCode 86 · Formularios compactos y nuevo branding

- Fecha inicio + Fecha fin se muestran en la misma línea en móvil.
- Hora inicio + Hora fin se muestran en la misma línea en móvil.
- La misma composición compacta se aplica al alta, edición y apariciones recurrentes.
- Los selectores de hora usan el control nativo de Android.
- Los eventos nuevos arrancan con **Todo el día desactivado** y horario visible 09:00–10:00.
- Medicación sustituye las horas escritas a mano por selectores horarios nativos.
- Se integra el nuevo branding de Nexo en launcher, cabecera e iconos de notificación.
- La validación de release cubre también formularios compactos y branding.
- Se mantienen JDK 17, SDK 34, Build Tools 34.0.4, Gradle 8.9 y AGP 8.7.3.

## 3.7.0-beta18 · versionCode 83 · Sincronización directa con Nexo Familia

- Sustituye el panel antiguo de reparación/JSON por una vinculación directa con **Nexo Familia mediante Supabase Auth**.
- La vinculación usa el correo y contraseña del usuario de Nexo Familia; la contraseña no se guarda.
- Access/refresh token se almacenan cifrados con **Android Keystore + AES-GCM**.
- La primera importación descarga y valida los eventos antes de sustituir únicamente la agenda local; no toca notas, listas, medicación, documentos, lugares, Cuaderno ni grabaciones.
- Cada evento conserva el **UUID original de Supabase** y el estado fuente (`pending`, `completed`, `cancelled`).
- Tras la migración inicial, **solo se añaden UUID nuevos**. Un evento ya existente en Nexo Android no vuelve a modificarse aunque cambie después en Nexo Familia.
- Se importan eventos pasados, presentes y futuros, junto con las reglas de aviso de los eventos nuevos.
- La snapshot empaquetada deja de ejecutarse automáticamente al arrancar y queda solo como compatibilidad histórica.
- Rediseño responsive del panel para evitar desbordes laterales en móvil.
- Baseline AndroidIDE sin cambios: JDK 17, SDK 34, Build Tools 34.0.4, Gradle 8.9 y AGP 8.7.3.

## 3.7.0-beta17 · versionCode 82 · Estado, edición y acceso a Agenda

- Corrige la persistencia del estado manual de citas: **Completada**, **Pospuesta**, **Cancelada** y **Pendiente** ya no son sustituidos por la fecha durante el guardado.
- La reconciliación temporal conserva citas no recurrentes completadas manualmente.
- Los eventos importados de Nexo Familia respetan también un estado manual completado o pospuesto.
- **Guardar** pasa a la zona superior de acciones de la ficha, con distribución 2×2 en móvil y 4 columnas cuando hay espacio.
- Google Maps se integra en el mismo campo **Ubicación**; desaparece el campo visible «Enlace de Google Maps».
- La tarjeta **Calendario** de Inicio abre la Agenda; se elimina el enlace redundante «Ver agenda».
- El mes del botón Calendario usa capital inicial en lugar de mayúsculas completas.
- Sin cambios en el esquema de base de datos ni en el baseline AndroidIDE.

## 3.7.0-beta16 · versionCode 81 · Franjas horarias y voz en tareas

- Corrige «esta tarde a las cinco y media»: ahora se interpreta como **17:30**, no 05:30.
- La franja horaria puede aparecer antes o después de la hora: «mañana por la tarde a las 5:30» y «a las 5:30 de la tarde» producen 17:30.
- «mañana por la mañana» mantiene la hora AM y la fecha del día siguiente.
- «esta tarde», «esta noche» y «esta madrugada» se consideran referencias explícitas al día de hoy.
- El botón flotante **Habla con Nexo** se muestra también en la pantalla de creación de tareas/citas.
- El dictado dentro de una captura existente conserva el contexto de esa captura y añade el texto sin reiniciar el formulario.
- Se añaden casos de regresión específicos para las franjas mañana/tarde/noche.
- Sin cambios en esquema de base de datos ni baseline AndroidIDE.

# Changelog de Nexo

## 3.7.0-beta15 · versionCode 80 · Voz inteligente y festivos

- El micrófono flotante general deja de iniciar la grabadora y abre **Habla con Nexo**.
- La voz universal vuelve a usar el enrutador local de intención y ya no fuerza todas las frases al flujo de cita.
- Se conservan los dictados especializados de listas, Cuaderno/Frases y Medicación.
- “Lo importante ahora” sustituye **Grabar audio / REC** por **Calendario**; Grabaciones sigue disponible en Herramientas.
- El calendario incorpora festivos de La Pobla de Vallbona con las capas nacional, autonómica, provincial y local.
- Se usa el mismo proveedor de Nexo Familia, caché local y fallback nacional sin conexión.
- Los festivos se muestran con el mismo círculo granate y con nombre, nivel y fuente en el día seleccionado.
- Se corrige el texto de Captura rápida para no afirmar que existe un micrófono flotante dentro del formulario.
- Sin cambios en esquema de base de datos ni baseline AndroidIDE.

## 3.7.0-beta14 · versionCode 79 · Gmail sencillo

- Gmail pasa a un flujo directo de usuario: **Conectar Gmail → Escanear Gmail → Desconectar**.
- Se elimina el interruptor técnico de “Gmail directo” de la interfaz.
- La pantalla normal muestra solo el estado de conexión, la cuenta conectada y el último escaneo.
- El escaneo de Gmail puede lanzarse de forma independiente, sin escanear SMS ni Calendar.
- El modo **Manual** sigue siendo el predeterminado; Gmail no programa consultas periódicas salvo que el usuario active el escaneo automático.
- Los errores de Google se traducen a mensajes comprensibles. El detalle técnico y el código real quedan ocultos en **Ver diagnóstico**.
- El error 10 / DEVELOPER_ERROR se presenta como “Google todavía no reconoce esta versión de Nexo”, sin exponer OAuth al usuario normal.
- Desconectar Gmail cancela su scheduler, limpia el estado local y cierra la sesión Google de Nexo.
- Conectar Gmail ya no solicita permisos de notificaciones como efecto secundario.
- Sin cambios en esquema de base de datos ni baseline AndroidIDE.

## 3.7.0-beta13 · versionCode 78 · Reparación global de interacción

- Corrige un fallo de inicialización causado por usar un selector simple (`) donde se requería una lista (`$`). El error detenía el enlace de los controles posteriores.
- Repara los accesos de **Herramientas**, la **X de los formularios**, el **FAB +**, las tarjetas de Inicio y otras acciones que quedaban sin manejador.
- Corrige además los selectores de tarjetas de Inicio y acordeones de Ajustes para evitar el mismo fallo al renderizar.
- Los dos botones flotantes se muestran **en horizontal** para ocupar menos altura en orientación vertical.
- Las fichas de citas y apariciones recurrentes muestran arriba acciones visibles de **Editar, Compartir y Eliminar**.
- Se añade una regresión específica para impedir que vuelva a usarse `$().forEach` y para comprobar los controles críticos.
- Sin cambios en esquema de base de datos ni baseline AndroidIDE.

## 3.7.0-beta12 · versionCode 77 · Escaneo manual por defecto

- Input Hub arranca en **modo Manual** en instalaciones nuevas.
- Calendar, SMS y Gmail no programan escaneos periódicos hasta que el usuario active expresamente **Escaneo automático**.
- El botón **Escanear ahora** sigue consultando manualmente las fuentes directas activadas.
- WhatsApp y Telegram mediante acceso a notificaciones siguen siendo independientes de este ajuste.
- Sin cambios en esquema de base de datos ni baseline AndroidIDE.

## 3.7.0-beta11 · versionCode 76 · Navegación, batería y consistencia Nexo Familia

- Las tarjetas de eventos de Inicio, búsqueda, Agenda, Calendario y listados abren directamente el formulario del evento.
- Los flotantes **Grabar audio** y **+ evento** se gestionan desde un único controlador y se restauran al navegar, volver de segundo plano o regresar a Inicio.
- El flotante de micrófono inicia grabación de audio en pantallas generales; conserva dictado contextual en listas, Cuaderno/Frases y Medicación.
- Input Hub incorpora **Escaneo automático / manual**. Manual cancela jobs periódicos y observadores directos y evita escanear al volver a Nexo; “Escanear ahora” sigue disponible.
- La escucha de notificaciones de WhatsApp/Telegram permanece independiente del modo directo automático/manual.
- Ajustes pasa a acordeones por categorías siguiendo el patrón de Nexo Familia.
- Cumpleaños replica el icono de Familia, incluida la tarta 🎂 en el calendario.
- “Información familiar” pasa a llamarse **Accesos directos**.
- Eventos, notas, documentos, lugares, listas, Cuaderno/Frases, medicación y grabaciones muestran acciones compactas de editar, compartir y eliminar.
- La versión en ejecución aparece en la cabecera junto a Nexo.
- Formularios de evento, aparición recurrente, captura y lugares disponen de acceso directo a Google Maps.
- Sin cambios en esquema de base de datos ni baseline AndroidIDE.

## 3.7.0-beta10 · versionCode 75 · FAB contextual para crear eventos

- Añade un único botón flotante **+** de creación de eventos en las pantallas donde la acción corresponde: **Inicio, Calendario y Agenda / Próximos 7 días**.
- En Calendario respeta la fecha seleccionada; en Inicio y Agenda parte de hoy.
- El botón no aparece en Buscar, Herramientas, Inbox ni módulos no relacionados con eventos.
- Mantiene el flotante de voz como acción independiente.
- Sin cambios en base de datos, migraciones, Input Hub ni baseline AndroidIDE.

## 3.7.0-beta9 · versionCode 74 · Inicio y búsqueda con paridad Nexo Familia

- Pantalla Inicio reconstruida con la misma jerarquía visual de Nexo Familia.
- Buscador superior con el algoritmo exacto de relevancia de Familia y resultados en línea.
- La búsqueda global incluye Personas, Agenda, Notas, Medicación, Listas, Documentos, Lugares, Cuaderno/Frases, Grabaciones e Inbox.
- Los eventos históricos se excluyen por defecto; la pestaña Buscar permite incluirlos explícitamente.
- “Lo importante ahora” queda formado por **Hoy, 7 días, Inbox y Grabar audio**.
- Hoy navega al calendario en la fecha actual; 7 días abre la Agenda para hoy + 6 días; Inbox abre la bandeja; Grabar audio inicia la grabación local inmediatamente y abre Grabaciones.
- “Información familiar” ofrece accesos directos a **Notas, Medicación, Listas y Documentos**.
- “Próximamente” muestra hasta 10 próximas apariciones con fecha, ubicación, participantes, categoría e icono; las recurrencias usan su siguiente aparición.
- Paleta e iconos de categorías copiados de los valores canónicos de Nexo Familia.
- Ciclo temporal de eventos alineado con la función `sync_family_event_statuses`: pasado no recurrente = completado, hoy/futuro = pendiente, recurrente = pendiente y cancelado se conserva.
- Reprogramar un evento completado a hoy o futuro lo reactiva automáticamente como pendiente.
- Se mantiene la corrección SQLite beta8 con `CAST(? AS INTEGER)` para eventos no recurrentes.
- Baseline AndroidIDE sin cambios: JDK 17, SDK 34, Build Tools 34.0.4, Gradle 8.9 y AGP 8.7.3.

## 3.7.0-beta8 · versionCode 73 · Corrección SQL del calendario no recurrente

- Causa raíz reproducida sobre el patrón real de Android/SQLite: los límites de `rawQuery` llegan mediante `String[] selectionArgs`.
- Una expresión `CASE WHEN end_at>0 THEN end_at ELSE due_at END` no hereda afinidad numérica, de modo que compararla directamente con `?` podía evaluar contra TEXT y excluir todas las filas no recurrentes.
- `getCalendar()` usa ahora `CAST(? AS INTEGER)` en los límites temporales de la consulta no recurrente.
- La conciliación temporal aplica el mismo CAST en comparaciones `CASE` para evitar marcar futuros como finalizados.
- Prueba de regresión SQLite: consulta antigua = 0; consulta corregida = 18 eventos no recurrentes.
- Caso de control: “Medicina digestiva”, 30/10/2026 09:30, debe aparecer sin volver a importarse.
- Los 15 cumpleaños/aniversarios recurrentes no dependían de esta consulta, lo que explica que sí aparecieran.
- Baseline AndroidIDE sin cambios: JDK 17, SDK 34, Build Tools 34.0.4, Gradle 8.9 y AGP 8.7.3.

## 3.7.0-beta7 · versionCode 72 · Corrección de estados selected en Nexo Familia

- Diagnóstico realizado sobre una copia real `nexo.db` del teléfono: los 33 eventos estaban importados, pero los 16 con visibilidad `selected` habían quedado marcados como `done`.
- La vista Agenda abre por defecto en Pendientes, por lo que esos eventos desaparecían aunque existieran en SQLite.
- La conciliación temporal genérica ya no modifica los eventos cuyo origen es `nexo-familia`.
- Los estados de Nexo Familia se recalculan con el estado fuente de Supabase y `System.currentTimeMillis()`.
- `completed` y `cancelled` se respetan; los demás quedan `pending` mientras su fecha/hora final no haya pasado.
- Los cumpleaños locales mantienen su lógica propia y excluyen Nexo Familia para evitar dobles reglas de estado.
- Al abrir la app, incluso si la migración ya estaba marcada como completa, se concilian los estados antes de cargar la interfaz.
- En la copia real analizada, la regla corregida deja 14 eventos `selected` pendientes y 2 finalizados; “Medicina digestiva” pasa a `pending`.
- La pantalla de Nexo Familia muestra también pendientes/finalizados por tipo de visibilidad.
- Baseline AndroidIDE sin cambios: JDK 17, SDK 34, Build Tools 34.0.4, Gradle 8.9 y AGP 8.7.3.

## 3.7.0-beta6 · versionCode 71 · Reconstrucción limpia de Nexo Familia

- Sustituye la reparación incremental por una reconstrucción limpia de los datos importados desde Nexo Familia.
- Elimina únicamente las copias locales cuyo origen es `nexo-familia`, junto con sus avisos y mapeos; no toca eventos manuales ni otras fuentes.
- Reimporta los 33 eventos de la snapshot completa.
- Verifica por UUID, título y fecha/hora que cada evento existe realmente en la BD Android.
- Verifica por separado **17/17 eventos `family`** y **16/16 eventos `selected`**.
- Verifica las **46/46 reglas de aviso**.
- Si falta un solo evento o regla, la migración no se marca como completada.
- La pantalla de Nexo Familia muestra el desglose family/selected y enumera títulos faltantes.
- Caso de control: “Medicina digestiva” del 30/10/2026 debe quedar materializado como evento `selected`.
- Baseline AndroidIDE sin cambios: JDK 17, SDK 34, Build Tools 34.0.4, Gradle 8.9 y AGP 8.7.3.

## 3.7.0-beta5 · versionCode 70 · Reparación verificable de Nexo Familia

- Fuerza una nueva snapshot de reparación aunque una instalación anterior hubiera quedado marcada como migrada.
- Auditoría local por UUID: compara la BD Android contra los 33 eventos y 46 reglas empaquetados.
- La pantalla Copia de seguridad > Nexo Familia muestra eventos y avisos verificados y enumera títulos faltantes.
- Nuevo botón “Comprobar y reparar” que reimporta idempotentemente la snapshot incluida sin duplicar los eventos existentes.
- La migración ya no confía solo en la marca de SharedPreferences: si el snapshot coincide pero la auditoría local no está completa, vuelve a ejecutar la importación.
- Caso verificado: “Medicina digestiva”, 30/10/2026, 09:30 Europe/Madrid, está presente en Supabase y en la snapshot empaquetada y debe materializarse en Android tras la reparación.
- Baseline AndroidIDE sin cambios: JDK 17, SDK 34, Build Tools 34.0.4, Gradle 8.9 y AGP 8.7.3.

## 3.7.0-beta4 · versionCode 69 · Input Hub fiable y migración Nexo Familia verificada

- SMS y Calendar finalizan correctamente los jobs disparados por cambios de contenido y vuelven a armar sus observadores.
- El filtro de Inbox pasa a priorizar sensibilidad: fechas, horas, recurrencias, ubicaciones, recordatorios y señales accionables llegan a revisión salvo ruido inequívoco u OTP.
- SMS conserva reintentos ante errores y reevalúa siete días recientes al activar o recuperar la fuente.
- Gmail deja de limitarse a la etiqueta Inbox, revisa correo recibido reciente aunque una regla lo archive y mantiene fuera enviados y borradores.
- Gmail recupera texto MIME almacenado mediante attachmentId para no perder invitaciones o detalles que no estén en el snippet.
- SMS y Gmail mantienen simultáneamente la vía directa y el respaldo por notificación, con deduplicación por contenido/remitente/ventana temporal.
- Ajustes muestra vistos, candidatos, descartados y errores por cada fuente directa para diagnosticar falsos negativos.
- Snapshot de Nexo Familia regenerado directamente desde Supabase de producción: 33 eventos, 46 reglas de aviso y 4 miembros.
- La migración valida UUID, referencias, integridad y conteos antes de importar y verifica después 33/33 eventos y 46/46 reglas.
- Cada evento migrado conserva los campos de uso diario en el modelo Android y el JSON original completo de Nexo Familia, incluidas visibilidad, participantes, invitados, origen, UID externo y metadatos sociales.
- Los null legítimos de Supabase se conservan como ausencia de valor; no se convierten en la cadena "null".
- La nueva snapshotVersion fuerza una reimportación idempotente sobre instalaciones que ya ejecutaron una migración anterior.
- Baseline AndroidIDE sin cambios: JDK 17, SDK 34, Build Tools 34.0.4, Gradle 8.9 y AGP 8.7.3.

## 3.7.0-beta3 · versionCode 68 · Inbox fiable y migración Nexo Familia corregida

- Gmail reevalúa los correos recientes ya vistos pero no capturados; la revisión está versionada para no duplicar entradas.
- Gmail analiza ahora asunto, snippet y cuerpo completo del mensaje, mejorando citas, cumpleaños e invitaciones de calendario.
- SMS recupera mensajes accionables recientes incluso si quedaron marcados como referencia inicial o fueron descartados por un filtro anterior.
- Al abrir Inbox se fuerza una consulta inmediata de SMS, Gmail y Calendar, además de los trabajos en segundo plano.
- Inbox muestra si las fuentes directas SMS/Gmail están realmente activas y permite lanzar “Buscar ahora”.
- Se amplían las señales de cita: fechas con mes en texto, más formatos horarios, confirmaciones, invitaciones y recordatorios.
- La instantánea de Nexo Familia se actualiza y fuerza una reimportación idempotente de los 33 eventos y 46 reglas de aviso.
- Los valores JSON null de Supabase dejan de convertirse en texto “null”; los campos opcionales vacíos permanecen vacíos.
- La pantalla de copia de seguridad muestra cuántos eventos de Nexo Familia están vinculados respecto al total esperado.
- La compilación valida que el paquete contiene exactamente la instantánea esperada de migración.

## 3.7.0-beta2 · versionCode 67 · Eventos Nexo Familia y migración automática

- Migración automática inicial de los 33 eventos actuales de Nexo Familia (familia Ruiz-Villena) al almacenamiento local de Nexo Android.
- Importación idempotente por UUID: una segunda ejecución actualiza el registro asociado y no duplica eventos.
- Se migran también las 46 reglas de aviso existentes y se programan localmente cuando siguen pendientes.
- Modelo local de eventos ampliado a esquema 20 con fecha/hora de inicio, fecha/hora de fin, todo el día, zona horaria, enlace de Maps, RRULE original y participantes legibles.
- Los eventos de varios días aparecen en cada día que cubren dentro del calendario.
- Estado temporal alineado con Nexo Familia: los no recurrentes se completan al quedar su final en el pasado; los recurrentes continúan pendientes; los cancelados permanecen cancelados.
- Recurrencias sin fecha final pasan a ser realmente indefinidas, como en Nexo Familia.
- Formularios de creación y edición muestran inicio, fin y Todo el día de forma explícita.
- Se conservan en la capa de compatibilidad el UUID y el JSON original de Supabase, incluidos datos familiares que no tiene sentido mostrar en la interfaz local.
- Se mantienen intactos los datos locales existentes de Nexo Android.


## 3.7.0-beta1 · versionCode 66 · Navegación Nexo Familia y compatibilidad de migración

- Inicio simplificado con Inbox visible y resumen de lo importante.
- Nueva navegación inferior: Inicio, Calendario, Buscar y Herramientas.
- Herramientas agrupadas por función, eliminando accesos duplicados de Inicio.
- Se eliminan de Inicio los accesos redundantes Mi compra, Historial y Agenda/Citas.
- Hablar pasa a ser una acción flotante contextual; Añadir cita es flotante en Calendario.
- Paleta, densidad, jerarquía y categorías alineadas con Nexo Familia.
- Categorías de eventos unificadas con el catálogo canónico de Nexo Familia.
- Nueva capa local de compatibilidad para importar eventos de Nexo Familia sin perder UUID, familia, creador, participantes, visibilidad, metadatos sociales, zona horaria ni datos originales.
- Importación idempotente de eventos y reglas de aviso desde un JSON de migración de Nexo Familia.
- BD local actualizada a esquema 19.
- CI reforzada: valida estructura HTML, navegación, versión, sintaxis JavaScript y compilación Android antes de empaquetar.

## 3.6.0-beta3 · versionCode 65 · Corrección de navegación del rediseño

- Corrige un cierre HTML sobrante introducido en beta2 que desplazaba Inbox/Historial/Mi compra fuera de Inicio y rompía la presentación de Buscar y Calendario.
- Elimina un literal `\\n` visible en la parte superior de la interfaz.
- Restaura Inbox dentro de Inicio sin cambiar su lógica ni sus datos.
- Añade validación automática estricta de estructura HTML y presencia de pantallas/accesos antes de compilar.
- Mantiene el rediseño visual de beta2 y la invalidación de caché de WebView.


## 3.6.0-beta2 · versionCode 64 · Rediseño visual claramente perceptible

- Inicio reconstruido con una jerarquía nueva: título de contexto, bloque de captura rápida y herramientas separadas.
- Accesos principales en rejilla compacta de 3 columnas con iconos grandes y menor sensación de botones/cajas.
- Blanco y neutros claros dominan; verde, amarillo y rojo se usan como acentos de identidad.
- Formularios de Agenda divididos visualmente en bloques funcionales en lugar de una única tarjeta extensa.
- Cabeceras de panel más limpias y editoriales.
- Listas y tarjetas con mayor densidad y menos borde visual.
- Frases/Cuaderno con tratamiento visual más editorial.
- Navegación inferior refinada con indicador activo más claro.
- Se elimina la versión técnica de la cabecera principal; permanece disponible en Ajustes.
- La WebView invalida la caché de assets al cambiar de versión para garantizar que el CSS/JS empaquetado nuevo se muestre tras actualizar.
- Sin cambios en lógica de negocio ni baseline AndroidIDE.


## 3.6.0-beta1 · versionCode 63 · Rediseño visual global

- Nuevo sistema visual común documentado en DESIGN_SYSTEM.md.
- Blanco como superficie dominante; verde como primario; amarillo para atención moderada; rojo solo para error/destrucción.
- Rediseño coherente de cabecera, navegación inferior, módulos de Inicio, tarjetas, filas, botones, formularios, filtros, estados, ajustes, diálogos y feedback.
- Menos sombras y menos sensación de "cajas"; jerarquía basada en tipografía, espaciado y bordes suaves.
- Objetivos táctiles de 48 px o superiores en acciones principales.
- Formularios con foco verde, etiquetas consistentes y superficies neutras.
- Bottom navigation con indicador activo tipo Material 3.
- Inicio más compacto y legible, con acciones principales y módulos claramente diferenciados.
- Frase del día usa acento amarillo discreto; alertas y acciones destructivas usan rojo únicamente cuando corresponde.
- Calendario conserva colores de categoría diferenciados por utilidad funcional.
- Tema Android nativo alineado con la nueva identidad para status bar, navigation bar y colorAccent.
- Sin cambios en lógica de negocio, permisos, servicios, alarmas, notificaciones, almacenamiento ni integraciones.
- Baseline técnico intacto: JDK 17, SDK 34, Build Tools 34.0.4, Gradle 8.9 y AGP 8.7.3.


## 3.5.0-beta7 · versionCode 62 · Agenda, Frases y Cuaderno separados

- El módulo principal antes llamado "Citas" pasa a llamarse "Agenda".
- Se añade un acceso principal "Frases" para citas textuales, autores y referencias.
- "Cuaderno" queda orientado a pensamientos y reflexiones.
- Frases y Cuaderno usan vistas separadas aunque compartan almacenamiento interno.
- Cada sección conserva búsqueda, favoritas y Releer.
- El buscador general denomina "Agenda" a los compromisos y "Cuaderno / Frases" al contenido textual.
- No se migran ni duplican datos existentes.


## 3.5.0-beta6 · versionCode 61 · Citas/frases simplificadas

- Citas del Cuaderno separadas claramente de las citas de agenda.
- Nueva cita: solo texto, título, autor/referencia y favorito.
- Sin fecha, hora, recordatorios, recurrencia ni campos de agenda.
- El dictado dentro de Cuaderno > Citas mantiene siempre el tipo cita/frase.
- La referencia/autor de las citas manuales se muestra también en Inicio.
- Las citas siguen participando en la selección aleatoria de Inicio.
- El dictado general distingue frases/citas de autor de las citas de agenda cuando hay señales claras de contexto.


## 3.5.0-beta5 · versionCode 60 · Input Hub reliability audit

- Corrige Calendar y SMS: los trabajos con `TriggerContentUri` ya no usan `setPersisted(true)`, combinación incompatible en Android.
- Calendar y SMS rearman su observador de contenido después de cada ejecución.
- Calendar conserva escaneo periódico de respaldo cada 15 minutos.
- SMS añade escaneo periódico de respaldo cada 15 minutos.
- Al volver a Nexo, Calendar/SMS/Gmail realizan recuperación o escaneo según corresponda.
- WhatsApp y Telegram siguen dependiendo de NotificationListener, pero ahora solicitan rebind si Android desconecta el listener y reprocesan notificaciones activas al reconectar.
- Si se desactiva la fuente directa de Gmail o SMS, se reactiva su fallback por notificación.


## 3.5.0-beta4 · versionCode 59 · Calendar Inbox reliability

- Corrección de detección de cambios de Calendar en Inbox.
- Al volver a Nexo se ejecuta un escaneo de recuperación antes de rearmar el observador.
- Se mantiene la detección rápida mediante TriggerContentUri sobre Calendar Provider.
- Se añade un escaneo periódico de respaldo cada 15 minutos para evitar cambios perdidos por el proveedor/OEM.
- El botón "Buscar entradas ahora" sigue forzando un escaneo inmediato.


## 3.5.0-beta3 · versionCode 58 · Nexo Input Hub v0.3

- Nueva arquitectura de entradas desacoplada de las notificaciones.
- SMS directo: lectura opcional de la bandeja SMS de Android mediante READ_SMS + Calendar-style content watcher.
- La primera activación de SMS crea una línea base silenciosa para no importar mensajes históricos.
- Gmail directo: autorización de cuenta Google + Gmail API de solo lectura.
- Gmail se consulta al abrir Nexo y periódicamente en segundo plano mediante JobScheduler.
- La primera conexión Gmail crea una línea base de correos recientes para no importar el histórico.
- Los nuevos SMS/correos se clasifican localmente y solo los candidatos accionables llegan a Inbox.
- Gmail y SMS directos desactivan su captura por notificación para reducir duplicados.
- Calendar directo se mantiene como fuente del Input Hub.
- WhatsApp y Telegram continúan mediante NotificationListener por no existir acceso general a los datos privados de esas apps.
- Nueva tabla external_watch_items para deduplicar fuentes directas. DB schema 18.
- Ajustes reorganizados en fuentes directas y fuentes por notificación.
- Botón "Buscar entradas ahora".
- APK móvil: /storage/emulated/0/Download/Nexo_Input_Hub_v0_3.apk.

## 3.5.0-beta2 · versionCode 57 · Calendar → Inbox

- Observación del Calendar Provider de Android mediante JobScheduler + TriggerContentUri.
- Permiso READ_CALENDAR solicitado solo al activar la función.
- Primera activación crea una línea base silenciosa para no importar todo el calendario existente.
- Eventos nuevos de Calendar se incorporan a Nexo Inbox con título, descripción, fecha, hora, duración y ubicación.
- Cambios posteriores en un evento ya vinculado se reconocen por su Calendar event ID.
- Si el evento ya fue convertido a una cita Nexo, la revisión propone actualizar ese mismo elemento en vez de duplicarlo.
- Persistencia de fingerprints y vínculos Calendar ↔ Nexo en DB schema 17.
- Notificación Nexo con Revisar / Ignorar cuando se detecta un evento nuevo o modificado.
- El seguimiento funciona sobre el Calendar Provider del dispositivo, independientemente de qué app haya creado el evento.
- No se importan ni eliminan eventos automáticamente sin revisión humana.

## 3.5.0-beta1 · versionCode 56 · Nexo Inbox v0.2

- Captura automática opcional de información útil desde notificaciones.
- Fuentes iniciales: WhatsApp, Gmail, Telegram y SMS.
- Acceso explícito del usuario mediante el permiso especial de acceso a notificaciones de Android.
- Lista blanca configurable por aplicación desde Ajustes.
- Filtro local para conservar candidatos accionables y descartar ruido habitual.
- Exclusión de códigos OTP/verificación detectables para evitar almacenar información sensible de autenticación.
- Persistencia en Inbox con aplicación de origen y remitente.
- Notificación propia de Nexo con acciones Revisar e Ignorar.
- La acción Revisar abre directamente la captura en el formulario existente.
- Ninguna cita, tarea o recordatorio se crea sin confirmación humana.
- Esquema de base de datos 16.
- APK de prueba copiado directamente a /storage/emulated/0/Download/Nexo_Inbox_v0_2.apk.

## 3.4.9 · versionCode 55

- Conciliación automática de citas/tareas con fechas pasadas.
- Reprogramación a hoy/futuro restablece el estado a pendiente.
- Cumpleaños completados según la aparición del año actual y reinicio del ciclo anual.
- Se conserva la lógica de transcripción, reproductor y medicación de 3.4.8.
- Fuente reconstruido de forma controlada a partir de 3.3.2 y del historial validado de 3.4.x.

## 3.4.8 · versionCode 54

- Frases de avisos de medicación editables desde Ajustes.
- Variables `{medicacion}` y `{hora}`.
- Restauración de frases por defecto.

## 3.4.7 · versionCode 53

- Avisos de medicación fijos en -5, 0, +5, +10, +15 y +20 min.
- Fin definitivo de avisos después de +20 min.
- Eliminación de “Posponer 10 min” para no crear avisos fuera de la secuencia.
- Nombre y dosis presentes en los mensajes.
- Humor progresivo en los avisos tardíos.

## 3.4.6 · versionCode 52

- Dependencia explícita `kotlin-stdlib 1.9.24` para el AAR Android de sherpa-onnx.
- Corrige `NoClassDefFoundError: kotlin/jvm/internal/Intrinsics`.
- Primera versión de la serie 3.4.x confirmada funcional para transcripción local en dispositivo.

## 3.4.5 · versionCode 51

- Motor de transcripción aislado en proceso Android `:transcription`.
- Diagnóstico interno persistente por fases.
- Reproductor con posición y velocidades 1×/1,5×/2×.

## 3.4.4 · versionCode 50

- Reproductor mejorado con barra arrastrable y velocidad variable.
- Transcripción desactivada temporalmente durante diagnóstico de fallos nativos.

## 3.4.3 · versionCode 49

- Adaptación a la API Kotlin/JVM incluida realmente en el AAR Android de sherpa-onnx.

## 3.4.2 · versionCode 48

- Sustitución de reflexión por API Java directa de sherpa-onnx; descartada posteriormente por discrepancia con el AAR Android.

## 3.4.1 · versionCode 47

- Estado visual persistente de transcripción: preparando, transcribiendo, terminada o error.
- Acceso directo a ver/guardar TXT.
- Corrección del detalle de errores de transcripción.

## 3.4.0 · versionCode 46

- Transcripción 100 % local con Whisper Base multilingüe INT8 + sherpa-onnx.
- Descarga del modelo fuera del APK.
- Procesamiento por bloques y exportación de transcripciones.

## 3.3.2 · versionCode 45

- Base estable conservada: grabadora local, documentos, copias, agenda, medicación, notas, listas, lugares, calendario y resto de módulos previos.
