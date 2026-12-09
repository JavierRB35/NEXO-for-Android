package com.jruiz.nexo.communications;

import com.jruiz.nexo.core.InboxIntentClassifier;

import org.json.JSONObject;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Filtros deterministas del Inbox.
 *
 * Desde 3.8.0 todas las fuentes pasan por InboxIntentClassifier: una fecha u
 * hora aislada no basta; hace falta una cita, una petición o un vencimiento
 * dirigido al usuario.
 */
public final class NotificationCandidateFilter {
    public static final String GMAIL_FILTER_RULE = "gmail-filter-v7";
    private static final Pattern OTP_PATTERN = Pattern.compile("\\b\\d{4,8}\\b");

    /**
     * Señales que justifican por sí mismas revisar un correo. Deliberadamente no
     * incluye palabras genéricas como "factura", "seguro", "fecha", "run" o
     * "failed": necesitan contexto adicional para no llenar el Inbox.
     */
    private static final String[] GMAIL_STRONG_TERMS = {
            "tu reserva","su reserva","reserva confirmada","confirmacion de reserva","confirmación de reserva","reservado para",
            "tu vuelo","su vuelo","embarque","boarding","tren sale","salida del tren",
            "appointment","meeting","save the date","convocatoria","te esperamos",
            "pedido listo","recoge tu pedido","recoge el pedido","puedes recoger","puede recoger","recogida","entrega prevista","entrega programada",
            "pago pendiente","debes pagar","debe pagar","pagar antes","recibo pendiente",
            "renovar antes","renovacion pendiente","renovación pendiente"
    };

    private static final String[] TECHNICAL_MAIL_TERMS = {
            "workflow run","all jobs have failed","job annotations","view workflow run",
            "run failed","github actions","continuous integration","ci / validate","build failed",
            "commit ","branch ","pull request","package-beta","gradle"
    };

    private static final String[] NOISE_TERMS = {
            "mensajes nuevos","mensaje nuevo","new messages","new message","esta escribiendo","está escribiendo",
            "typing","ha reaccionado","reacciono","reaccionó","reaccionado","notificacion silenciosa",
            "notificación silenciosa"
    };

    private static final String[] SENSITIVE_TERMS = {
            "codigo de verificacion","código de verificación","codigo verificacion","verification code","otp",
            "autenticacion","autenticación","authentication","inicio de sesion","inicio de sesión","login code",
            "contrasena","contraseña","password","clave de acceso","security code"
    };

    private NotificationCandidateFilter() {}

    /**
     * Filtro para SMS y notificaciones. Hasta 3.7.x bastaba con una fecha, una hora
     * o palabras como «consulta» para entrar en Inbox, y casi cualquier mensaje
     * acababa propuesto como evento. Desde 3.8.0 decide {@link InboxIntentClassifier}:
     * solo entran citas/planes con fecha, peticiones dirigidas al usuario,
     * vencimientos, recordatorios y medicación.
     */
    public static boolean shouldCapture(String text, JSONObject classification) {
        String raw = text == null ? "" : text.trim();
        if (!basicSafety(raw)) return false;
        InboxIntentClassifier.Decision decision = InboxIntentClassifier.apply(raw, classification);
        if (!decision.actionable()) return false;
        return accept(classification, decision.reason, evidence(raw, decision.evidence), InboxIntentClassifier.RULE);
    }

    /**
     * Filtro Gmail. Además de la intención, descarta los correos técnicos (CI,
     * GitHub…) salvo que contengan una acción inequívoca.
     */
    public static boolean shouldCaptureGmail(String text, JSONObject classification) {
        String raw = text == null ? "" : text.trim();
        if (!basicSafety(raw)) return false;
        String n = norm(raw);
        String strongTerm = firstMatching(n, GMAIL_STRONG_TERMS);
        if (containsAny(n, TECHNICAL_MAIL_TERMS) && strongTerm.isBlank()) return false;
        InboxIntentClassifier.Decision decision = InboxIntentClassifier.apply(raw, classification);
        if (!decision.actionable()) return false;
        String ev = !strongTerm.isBlank() ? strongTerm : decision.evidence;
        return accept(classification, decision.reason, evidence(raw, ev), GMAIL_FILTER_RULE + " · " + InboxIntentClassifier.RULE);
    }

    private static boolean basicSafety(String raw) {
        if (raw == null || raw.trim().length() < 5) return false;
        String n = norm(raw);
        for (String noise : NOISE_TERMS) if (n.contains(norm(noise))) return false;
        for (String sensitive : SENSITIVE_TERMS) {
            if (n.contains(norm(sensitive)) && OTP_PATTERN.matcher(n).find()) return false;
        }
        return true;
    }

    private static boolean isActionableType(String type) {
        return "event".equals(type) || "task".equals(type) || "reminder".equals(type) ||
                "expiry".equals(type);
    }

    private static String firstMatching(String normalized, String[] terms) {
        if (normalized == null || normalized.isBlank()) return "";
        for (String term : terms) if (normalized.contains(norm(term))) return term;
        return "";
    }

    private static boolean containsAny(String normalized, String[] terms) {
        return !firstMatching(normalized, terms).isBlank();
    }

    private static String temporalEvidence(JSONObject classification) {
        if (classification == null) return "";
        String date = classification.optString("dueDate", "");
        String time = classification.optString("dueTime", "");
        if (!date.isBlank() && !time.isBlank()) return date + " " + time;
        if (!date.isBlank()) return date;
        return time;
    }

    private static String evidence(String raw, String needle) {
        if (raw == null || raw.isBlank() || needle == null || needle.isBlank()) return "";
        String lower = raw.toLowerCase(Locale.ROOT);
        String wanted = needle.toLowerCase(Locale.ROOT);
        int at = lower.indexOf(wanted);
        if (at < 0) return needle;
        int from = Math.max(0, at - 34), to = Math.min(raw.length(), at + wanted.length() + 58);
        String out = raw.substring(from, to).replaceAll("\\s+", " ").trim();
        if (from > 0) out = "…" + out;
        if (to < raw.length()) out = out + "…";
        return out;
    }

    private static boolean accept(JSONObject classification, String reason, String evidence, String rule) {
        if (classification != null) {
            try {
                classification.put("candidateReason", reason);
                classification.put("candidateEvidence", evidence == null ? "" : evidence);
                classification.put("filterRevision", rule == null ? "" : rule);
            } catch (Exception ignored) {}
        }
        return true;
    }

    private static String norm(String value) {
        return Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }
}
