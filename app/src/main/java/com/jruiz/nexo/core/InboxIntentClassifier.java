package com.jruiz.nexo.core;

import org.json.JSONObject;

import java.util.regex.Pattern;

/**
 * Decide si un mensaje recibido (SMS, notificación o correo) contiene un compromiso
 * real para el usuario y de qué tipo es. Es deliberadamente conservador: un mensaje
 * solo es «evento» si nombra una cita/plan concreto con fecha u hora futura, y solo es
 * «tarea» si pide al usuario hacer algo. Todo lo demás (promociones, envíos, cargos,
 * avisos de seguridad, chats, confirmaciones en pasado…) es informativo y no entra.
 *
 * Funciona sobre la clasificación local de {@link RuleClassifier}: no repite el
 * análisis de fechas, solo corrige el tipo y explica el porqué.
 */
public final class InboxIntentClassifier {
    public static final String RULE = "inbox-intent-v1";
    public static final String INFO = "info";

    private InboxIntentClassifier() {}

    // ---------- Señales informativas (el mensaje no pide nada al usuario) ----------

    private static final Pattern MARKETING = Pattern.compile(
            "\\b(?:descuentos?|ofertas?|rebajas|black friday|cyber monday|promocion(?:es)?|promo|cupon(?:es)?|2x1|3x2|"
                    + "gratis|gratuit[oa]s?|rebajad[oa]s?|outlet|newsletter|suscribete|date de alta|ultimas unidades|"
                    + "solo (?:hoy|hasta)|no te lo pierdas|aprovecha|exclusiv[oa]s?|novedades|precio especial|"
                    + "envio gratis|codigo promocional|hasta (?:un )?-?\\d{1,2} ?%|\\d{1,2} ?% (?:de )?dto|"
                    + "tu resumen|black week|sorteo|participa y gana|darse de baja|darte de baja|unsubscribe)\\b");

    private static final Pattern TRANSACTIONAL = Pattern.compile(
            "\\b(?:ha sido (?:enviad[oa]|entregad[oa]|recibid[oa]|procesad[oa]|aprobad[oa]|cancelad[oa]|confirmad[oa] (?:el|tu) pago|"
                    + "presentad[oa]|registrad[oa]|actualizad[oa])|"
                    + "se ha (?:realizado|procesado|enviado|entregado|completado|registrado|cobrado|efectuado|emitido|cancelado|actualizado)|"
                    + "has recibido|hemos recibido|acabas de recibir|pago realizado|compra realizada|cargo de|"
                    + "transferencia (?:recibida|realizada|de)|bizum (?:recibido|de)|reembolso|devolucion (?:procesada|aceptada|en curso)|"
                    + "(?:ya )?esta disponible|ya puedes (?:descargar|consultar|ver)|presentada correctamente|"
                    + "en camino|en reparto|esta de camino|ha salido (?:de|del)|ha llegado a|llegara en \\d+ ?min|"
                    + "tu conductor|tu repartidor|valora (?:tu|tus|el|la)|deja tu opinion|que te ha parecido|"
                    + "saldo (?:disponible|actual)|extracto|movimiento en tu cuenta|"
                    + "se renovara automaticamente|renovacion automatica|te responderemos|"
                    + "gracias por (?:tu|su) (?:compra|pedido|visita|reserva)|numero de seguimiento|tracking)\\b");

    private static final Pattern SECURITY = Pattern.compile(
            "\\b(?:inicio de sesion|nuevo dispositivo|alerta de seguridad|codigo de (?:verificacion|seguridad|acceso)|"
                    + "verification code|security alert|contrasena|password|pin de un solo uso|clave de un solo uso)\\b");

    private static final Pattern SOCIAL = Pattern.compile(
            "\\b(?:ha comentado|han comentado|le gusta|les gusta|ha reaccionado|te ha mencionado|te ha etiquetado|"
                    + "ha compartido|ha publicado|nuevas? invitaciones|te ha seguido|nuevos? seguidores|"
                    + "te (?:he|ha) (?:enviado|mandado) (?:un |una |las |los |el |la )?(?:audio|foto|fotos|video|videos|mensaje|sticker|gif|enlace|archivo|documento)|"
                    + "mensaje de voz|ha cambiado su foto|esta en directo|ha subido)\\b");

    /** Hechos ya ocurridos o retransmisiones/avisos generales que no requieren acudir. */
    private static final Pattern PAST_OR_GENERAL = Pattern.compile(
            "\\b(?:fue (?:un|una|todo)|gracias por (?:venir|asistir|participar)|ayer|la semana pasada|"
                    + "huelga|corte de (?:luz|agua|trafico)|retransmision|en directo|empieza (?:a las|el partido)|"
                    + "el partido|programacion de hoy|tiempo para (?:hoy|manana)|prevision)\\b");

    // ---------- Señales de compromiso ----------

    /** Sustantivos de cita o plan concreto. «consulta» solo cuenta como sustantivo. */
    private static final Pattern APPOINTMENT_NOUN = Pattern.compile(
            "\\b(?:cita(?: previa)?|reunion|entrevista|consulta(?!\\s+(?:tu|tus|su|sus|nuestr\\w*|aqui|mas|el estado|los detalles|las condiciones|la web|la app|en ))|"
                    + "revision medica|analitica|dentista|vacuna(?:cion)?|tutoria|clase de|examen|"
                    + "vuelo|embarque|tren|autobus sale|check-in|reserva(?:do|da)? (?:confirmada|para|en)|tu reserva|su reserva|"
                    + "entradas?(?: para)?|concierto|funcion|espectaculo|partido de|boda|bautizo|comunion|funeral|"
                    + "cumpleanos|cumple de|celebracion|fiesta|invitacion:|has sido invitad[oa]|te invit[oa]|"
                    + "save the date|appointment|meeting|convocatoria|junta|asamblea|ensayo|entrenamiento)\\b");

    /** Planes sociales expresados con verbo: «quedamos», «comemos en casa». */
    private static final Pattern PLAN_VERB = Pattern.compile(
            "\\b(?:quedamos|quedar|nos vemos (?:el|a las|manana|en)|te espero|os espero|te esperamos|os esperamos|"
                    + "comemos|cenamos|desayunamos|vamos a (?:ir|comer|cenar|ver)|venid|ven a|pasamos a|pasare a|"
                    + "recogemos|te recojo|os recojo|nos juntamos|hay reunion|tenemos (?:cita|reunion|clase|consulta))\\b");

    /** Petición o obligación dirigida al usuario. */
    private static final Pattern TASK_REQUEST = Pattern.compile(
            "(?:^|[\\s,.:;!¡¿?])(?:tienes que|tenemos que|tengo que|hay que|debes|deberias|debera|necesito que|necesitamos que|"
                    + "no te olvides|no olvides|acuerdate de|recuerda (?:traer|llevar|comprar|pagar|llamar|enviar|firmar|recoger|pedir)|"
                    + "puedes (?:comprar|traer|llevar|llamar|recoger|pasar|enviar|mandar|pagar|firmar|mirar|reservar|pedir)|"
                    + "podrias (?:comprar|traer|llevar|llamar|recoger|pasar|enviar|mandar|pagar|firmar|mirar|reservar|pedir)|"
                    + "compra(?:r)? (?:el|la|los|las|un|una|pan|leche|agua|fruta)|trae(?:me)? |lleva(?:te)? (?:el|la|los|las|a )|"
                    + "llama (?:a|al) |llamame|recoge (?:tu|el|la|los|las)|puede recoger|puedes recoger|"
                    + "pendiente de (?:pago|firma|entrega|envio)|pago pendiente|recibo pendiente|pagar antes|"
                    + "firma(?:r)? (?:el|la|los|las) (?:documento|contrato|autorizacion)|rellena(?:r)? (?:el|la) (?:formulario|encuesta de)|"
                    + "envia(?:me)? (?:el|la|los|las)|mandame|confirma (?:tu|su) asistencia|confirmar asistencia|"
                    + "aporta(?:r)? (?:la|el) documentacion|presenta(?:r)? (?:la|el) documentacion)");

    private static final Pattern EXPIRY = Pattern.compile(
            "\\b(?:vence|vencimiento|caduca|caducidad|expira|renovar antes|fecha limite|plazo (?:para|hasta|finaliza))\\b");

    private static final Pattern EXPLICIT_YEAR = Pattern.compile("\\b20\\d{2}\\b");

    public static final class Decision {
        public final String intent;
        public final String reason;
        public final String evidence;
        Decision(String intent, String reason, String evidence) {
            this.intent = intent; this.reason = reason; this.evidence = evidence == null ? "" : evidence;
        }
        public boolean actionable() { return !INFO.equals(intent); }
    }

    /** Usa la hora del sistema. */
    public static Decision decide(String raw, JSONObject classification) {
        return decide(raw, classification, System.currentTimeMillis());
    }

    public static Decision decide(String raw, JSONObject classification, long nowMillis) {
        String text = raw == null ? "" : raw.trim();
        String n = " " + RuleClassifier.norm(text).replaceAll("\\s+", " ") + " ";
        JSONObject c = classification == null ? new JSONObject() : classification;
        String type = c.optString("type", "");
        long dueAt = c.optLong("dueAt", 0L);
        boolean hasTime = c.optBoolean("hasTime", false);
        String recurrence = c.optString("recurrence", "");

        if ("medication".equals(type)) return new Decision("medication", "Pauta de medicación", "");

        boolean temporal = dueAt > 0L || hasTime;
        boolean stale = false;
        if (dueAt > 0L) {
            boolean explicitYear = EXPLICIT_YEAR.matcher(n).find();
            long day = 24L * 60L * 60L * 1000L;
            // Una fecha ya pasada (año explícito) o una fecha sin año que el parser ha
            // empujado casi un año hacia delante (fechas de los últimos ~30 días) («el 05/12» de un cargo) describe algo
            // ocurrido, no un compromiso.
            if (dueAt < nowMillis - day) stale = true;
            else if (!explicitYear && dueAt - nowMillis > 335L * day) stale = true;
        }
        boolean futureTemporal = temporal && !stale;
        boolean annual = "annual".equals(recurrence) || "yearly".equals(recurrence);

        String marketing = first(MARKETING, n);
        String transactional = first(TRANSACTIONAL, n);
        String security = first(SECURITY, n);
        String social = first(SOCIAL, n);
        String pastOrGeneral = first(PAST_OR_GENERAL, n);
        String noun = first(APPOINTMENT_NOUN, n);
        String plan = first(PLAN_VERB, n);
        String task = first(TASK_REQUEST, n);
        String expiry = first(EXPIRY, n);

        boolean birthday = n.contains("cumpleanos") || n.contains("cumple de") || n.contains("birthday");
        boolean eventEvidence = (!noun.isEmpty() || !plan.isEmpty()) && (futureTemporal || (birthday && (annual || temporal)));

        if (!security.isEmpty()) return new Decision(INFO, "Aviso de seguridad o de acceso", security);
        if (!social.isEmpty() && task.isEmpty()) return new Decision(INFO, "Actividad de una red social o chat", social);
        if (!marketing.isEmpty()) return new Decision(INFO, "Promoción o publicidad", marketing);
        if (!transactional.isEmpty() && task.isEmpty() && !(eventEvidence && !noun.isEmpty() && hasTime)) {
            return new Decision(INFO, "Confirmación o aviso informativo", transactional);
        }
        if (!pastOrGeneral.isEmpty() && task.isEmpty() && noun.isEmpty() && plan.isEmpty()) {
            return new Decision(INFO, "Información general sin compromiso", pastOrGeneral);
        }
        if (pastOrGeneral.startsWith("fue") || pastOrGeneral.startsWith("gracias por")) {
            return new Decision(INFO, "Hecho ya ocurrido", pastOrGeneral);
        }

        if (eventEvidence) return new Decision("event", "Cita o plan con fecha", !noun.isEmpty() ? noun : plan);
        if (!task.isEmpty()) return new Decision("task", "Petición dirigida a ti", task.trim());
        if (!expiry.isEmpty() && futureTemporal) return new Decision("expiry", "Vencimiento con fecha", expiry);
        boolean explicitReminder = n.contains(" recuerdame") || n.contains(" avisame") || n.startsWith(" recordatorio");
        if (explicitReminder && futureTemporal) return new Decision("reminder", "Recordatorio con fecha", "recordatorio");
        if (!noun.isEmpty() && !stale && !"cumpleanos".equals(noun)) {
            // Cita mencionada sin fecha clara: merece revisión, pero solo si no hay
            // nada que indique que el mensaje es meramente informativo.
            if (!"consulta".equals(noun) || temporal) return new Decision("event", "Cita sin fecha confirmada", noun);
        }
        if (stale) return new Decision(INFO, "La fecha se refiere a algo ya ocurrido", "");
        return new Decision(INFO, "No pide nada ni fija un compromiso", temporal ? "solo fecha u hora" : "");
    }

    /**
     * Aplica la decisión sobre la clasificación local: corrige el tipo y deja trazado
     * el motivo para que el Inbox explique «por qué entró».
     */
    public static Decision apply(String raw, JSONObject classification) {
        return apply(raw, classification, System.currentTimeMillis());
    }

    public static Decision apply(String raw, JSONObject classification, long nowMillis) {
        Decision d = decide(raw, classification, nowMillis);
        if (classification == null) return d;
        try {
            String previous = classification.optString("type", "");
            String target = d.actionable() ? d.intent : "note";
            classification.put("inboxIntent", d.intent);
            classification.put("inboxIntentReason", d.reason);
            classification.put("inboxIntentRule", RULE);
            if (!target.equals(previous)) {
                classification.put("type", target);
                String category = classification.optString("category", "Otro");
                String location = classification.optString("locationText", "");
                String description = classification.optString("description", "");
                classification.put("title", LocalTitleEngine.derive(raw == null ? "" : raw, target, category, location, description));
                if ("task".equals(target) && ("Otro".equals(category) || category.isBlank())) classification.put("category", "Tarea / Recado");
            }
        } catch (Exception ignored) {}
        return d;
    }

    private static String first(Pattern p, String n) {
        java.util.regex.Matcher m = p.matcher(n);
        return m.find() ? m.group().trim() : "";
    }
}
