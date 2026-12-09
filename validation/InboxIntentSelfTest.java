import com.jruiz.nexo.communications.NotificationCandidateFilter;
import com.jruiz.nexo.core.RuleClassifier;
import org.json.JSONObject;

/**
 * Nexo 3.8.0 · Inbox solo propone lo que es un compromiso real.
 * Fechas relativas o con año futuro para que el test no caduque.
 */
public final class InboxIntentSelfTest {
    private static int failures = 0;

    private static void check(String text, String expectedType) {
        for (boolean gmail : new boolean[]{false, true}) {
            JSONObject c = RuleClassifier.classify(text).toJson();
            boolean captured = gmail
                    ? NotificationCandidateFilter.shouldCaptureGmail(text, c)
                    : NotificationCandidateFilter.shouldCapture(text, c);
            String channel = gmail ? "Gmail" : "SMS/notificación";
            if (expectedType == null) {
                if (captured) { failures++; System.err.println("FALSO POSITIVO [" + channel + "] (" + c.optString("type") + "): " + text); }
            } else {
                if (!captured) { failures++; System.err.println("NO CAPTURADO [" + channel + "]: " + text + " · " + c.optString("inboxIntentReason")); }
                else if (!expectedType.equals(c.optString("type"))) {
                    failures++; System.err.println("TIPO " + c.optString("type") + " ≠ " + expectedType + " [" + channel + "]: " + text);
                } else if (c.optString("candidateReason").isBlank()) {
                    failures++; System.err.println("Sin motivo explicado: " + text);
                }
            }
        }
    }

    public static void main(String[] args) {
        // ---- Informativos: no deben entrar en Inbox ----
        String[] info = {
                "Tu pedido 402-1234 ha sido enviado. Llegará el jueves",
                "Tu paquete está en reparto hoy. Consulta el estado en la app",
                "Black Friday: hasta 50% de descuento solo hasta el domingo",
                "Rebajas de invierno. Consulta nuestras ofertas",
                "Hola! Qué tal estás? Mañana te cuento",
                "Jajaja vale, nos vemos luego",
                "Te he enviado las fotos de la cena del sábado",
                "Tu factura de diciembre ya está disponible. Importe: 45,30 €",
                "Se ha realizado un cargo de 23,50 € en tu tarjeta hoy a las 14:32",
                "Tu código de verificación es 482913",
                "Nuevo inicio de sesión en tu cuenta desde Chrome mañana a las 10:15",
                "Newsletter: los mejores eventos de la semana en Madrid",
                "Webinar gratuito: inscríbete al evento online del 15 de enero de 2031",
                "Tu suscripción se renovará automáticamente el 20/12/2031",
                "Juan ha comentado tu publicación",
                "Ana: te he mandado un audio",
                "Mercadona: tu pedido online llegará mañana entre las 10:00 y las 11:00",
                "Amazon: tu devolución se ha procesado. El reembolso llegará en 3-5 días",
                "El partido empieza a las 21:00",
                "Oferta exclusiva: compra hoy y llévate 2x1",
                "Vodafone: consulta tu consumo de datos de este mes",
                "BBVA: has recibido una transferencia de 300 €",
                "Tu consulta ha sido recibida. Te responderemos en 48 horas",
                "LinkedIn: tienes 3 nuevas invitaciones",
                "Ya puedes descargar tu nómina de noviembre",
                "Hacienda: tu declaración ha sido presentada correctamente",
                "Glovo: tu pedido está en camino, llegará en 20 min",
                "Uber: tu conductor llegará a las 18:42",
                "Cabify: valora tu viaje de ayer",
                "El evento de lanzamiento fue un éxito, gracias por venir",
                "Mañana hay huelga de metro de 7 a 10",
                "Quedan 3 días para que caduque tu oferta",
                "Pago realizado con éxito el 08/12/2025",
                "Spotify: tu resumen del año ya está aquí",
                "Cita médica del 03/02/2020 a las 10:00",
                "03/10/2031",
                "Mañana",
        };
        for (String t : info) check(t, null);

        // ---- Compromisos reales: deben entrar con el tipo correcto ----
        check("Cita con el dentista el martes a las 10:30", "event");
        check("Recuerda: reunión de padres el jueves a las 18:00 en el colegio", "event");
        check("Mañana a las 9 quedamos en la puerta del cine", "event");
        check("Tu vuelo IB3456 sale mañana a las 07:15 desde Madrid T4", "event");
        check("Recordatorio de tu cita en el Centro de Salud el 18/12/2031 a las 09:40", "event");
        check("Mamá: el domingo comemos en casa a las 14:00", "event");
        check("Tu entrada para el concierto del 21/12/2031 a las 20:30", "event");
        check("Tu reserva en Hotel Sol del 20/12/2031 al 22/12/2031 está confirmada", "event");
        check("Cita previa para renovar el DNI: 22/12/2031 11:20, Comisaría Centro", "event");
        check("Reserva confirmada para el 12/10/2031 a las 21:30", "event");
        check("Tienes que llevar el coche al taller el lunes", "task");
        check("¿Puedes comprar pan al volver?", "task");
        check("Llama al fontanero antes del viernes", "task");
        check("Recibo pendiente de pago: 120 € antes del 15/12/2031", "task");
        check("Recoge tu pedido mañana", "task");
        check("No olvides firmar la autorización de la excursión", "task");
        check("Tu ITV caduca el 30/01/2031", "expiry");
        check("Tu póliza vence el 30/11/2031", "expiry");

        if (failures > 0) throw new AssertionError(failures + " fallos de clasificación de Inbox");
        System.out.println("Inbox intent: informativos fuera, citas/tareas/vencimientos dentro (OK)");
    }
}
