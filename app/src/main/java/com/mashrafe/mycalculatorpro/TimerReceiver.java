package com.mashrafe.mycalculatorpro;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** Fires when the timer ends while the app is in the background. */
public class TimerReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        notifyTimerDone(context);
        try {
            Vibrator vib = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            if (vib != null) vib.vibrate(VibrationEffect.createWaveform(
                    new long[]{0, 400, 200, 400, 200, 600}, -1));
        } catch (Exception ignored) {}
        // Clear the persisted timer state so reopening does not
        // immediately re-fire the finish handling.
        try {
            String raw = context.getSharedPreferences("calc", Context.MODE_PRIVATE)
                    .getString("ui_state", "");
            if (!raw.isEmpty()) {
                org.json.JSONObject o = new org.json.JSONObject(raw);
                o.put("timerRunning", false);
                o.put("timerPaused", false);
                context.getSharedPreferences("calc", Context.MODE_PRIVATE)
                        .edit().putString("ui_state", o.toString()).apply();
            }
        } catch (Exception ignored) {}
    }

    static void notifyTimerDone(Context context) {
        try {
            NotificationManager nm = (NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            String channelId = "timer_done";
            NotificationChannel ch = new NotificationChannel(channelId,
                    "Timer", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Timer finished alerts");
            nm.createNotificationChannel(ch);
            Intent open = new Intent(context, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pi = PendingIntent.getActivity(context, 98, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(context, channelId)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("⏰ Timer শেষ!")
                    .setContentText("My Calculator Pro-র timer শেষ হয়েছে।")
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build();
            nm.notify(9801, n);
        } catch (Exception ignored) {}
    }
}
