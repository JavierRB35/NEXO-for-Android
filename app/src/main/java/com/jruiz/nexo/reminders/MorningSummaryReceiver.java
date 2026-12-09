package com.jruiz.nexo.reminders;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Dispara el resumen matinal de las 08:00 y programa el del día siguiente. */
public class MorningSummaryReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        PendingResult pending = goAsync();
        new Thread(() -> {
            try { MorningSummary.fire(context); }
            finally { pending.finish(); }
        }, "nexo-morning-summary").start();
    }
}
