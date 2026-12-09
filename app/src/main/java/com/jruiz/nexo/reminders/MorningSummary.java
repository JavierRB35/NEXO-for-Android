package com.jruiz.nexo.reminders;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import com.jruiz.nexo.MainActivity;
import com.jruiz.nexo.R;
import com.jruiz.nexo.data.DatabaseHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Resumen matinal (3.8.1): a las 08:00 avisa de los eventos del día. Si ese día
 * no hay eventos, no notifica nada. Local, sin servicios externos.
 */
public final class MorningSummary {
    public static final String PREFS = "nexo_settings";
    public static final String KEY_ENABLED = "morning_summary_enabled";
    public static final int HOUR = 8;
    private static final String CHANNEL_ID = "nexo_morning_summary";
    private static final int REQUEST_CODE = 0x4E58_0800;
    private static final int NOTIFICATION_ID = 0x4E58_0801;
    private static final int MAX_LINES = 5;

    private MorningSummary() {}

    public static boolean isEnabled(Context c) {
        return prefs(c).getBoolean(KEY_ENABLED, true);
    }

    public static void setEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean(KEY_ENABLED, enabled).apply();
        schedule(c);
    }

    /** Programa (o cancela) el próximo disparo a las 08:00. Idempotente. */
    public static void schedule(Context context) {
        Context app = context.getApplicationContext();
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pendingIntent(app);
        am.cancel(pi);
        if (!isEnabled(app)) return;
        long at = nextTrigger(System.currentTimeMillis(), ZoneId.systemDefault());
        try {
            if (Build.VERSION.SDK_INT >= 31 && am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    /** Próximas 08:00 estrictamente posteriores a {@code now}. */
    public static long nextTrigger(long now, ZoneId zone) {
        LocalDateTime current = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone);
        LocalDateTime target = current.toLocalDate().atTime(LocalTime.of(HOUR, 0));
        if (!target.isAfter(current)) target = target.plusDays(1);
        return target.atZone(zone).toInstant().toEpochMilli();
    }

    /** Lo ejecuta el receptor: publica el resumen solo si hay eventos hoy. */
    public static void fire(Context context) {
        Context app = context.getApplicationContext();
        try {
            if (!isEnabled(app)) return;
            JSONArray events;
            try (DatabaseHelper db = new DatabaseHelper(app)) {
                events = db.getTodayEventsForSummary();
            }
            if (events.length() == 0) return; // Sin eventos: silencio.
            post(app, events);
        } catch (Exception ignored) {
        } finally {
            schedule(app);
        }
    }

    static String lineFor(JSONObject e, ZoneId zone) {
        String title = e.optString("title", "Evento").trim();
        if (title.isEmpty()) title = "Evento";
        boolean timed = e.optBoolean("hasTime", false) && !e.optBoolean("allDay", false);
        if (!timed) return "Todo el día · " + title;
        String time = Instant.ofEpochMilli(e.optLong("dueAt")).atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm"));
        return time + " · " + title;
    }

    private static void post(Context app, JSONArray events) {
        NotificationManager nm = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Resumen del día", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("Resumen de los eventos del día a las 8:00");
            nm.createNotificationChannel(ch);
        }
        ZoneId zone = ZoneId.systemDefault();
        int n = events.length();
        String title = "Hoy · " + n + (n == 1 ? " evento" : " eventos");
        StringBuilder body = new StringBuilder();
        Notification.InboxStyle style = new Notification.InboxStyle().setBigContentTitle(title);
        for (int i = 0; i < n && i < MAX_LINES; i++) {
            String line = lineFor(events.optJSONObject(i), zone);
            style.addLine(line);
            if (body.length() > 0) body.append(" · ");
            body.append(line);
        }
        if (n > MAX_LINES) style.setSummaryText("y " + (n - MAX_LINES) + " más");

        Intent open = new Intent(app, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent content = PendingIntent.getActivity(app, REQUEST_CODE, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(app, CHANNEL_ID) : new Notification.Builder(app);
        b.setSmallIcon(R.drawable.ic_notification_nexo)
                .setContentTitle(title)
                .setContentText(body.toString())
                .setStyle(style)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setContentIntent(content);
        try { nm.notify(NOTIFICATION_ID, b.build()); } catch (Exception ignored) {}
    }

    private static PendingIntent pendingIntent(Context app) {
        Intent i = new Intent(app, MorningSummaryReceiver.class);
        i.setAction("com.jruiz.nexo.MORNING_SUMMARY");
        return PendingIntent.getBroadcast(app, REQUEST_CODE, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Usado en pruebas: inicio del día local. */
    static long startOfDay(LocalDate d, ZoneId z) { return d.atStartOfDay(z).toInstant().toEpochMilli(); }
}
