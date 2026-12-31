package com.mashrafe.mycalculatorpro;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;

import org.json.JSONObject;

/**
 * Fires when the timer ends while the app is in the background, and
 * owns (re)arming that alarm. The PendingIntent request code (99) and
 * the explicit intent are the SAME ones MainActivity uses, so an alarm
 * armed here is cancelled by MainActivity.cancelTimerAlarm() and vice
 * versa — do not change one side without the other.
 */
public class TimerReceiver extends BroadcastReceiver {
    static final int REQUEST_CODE = 99;
    static final String EXTRA_END_AT = "timer_end_at";
    /** A timer that expired while the phone was off still alerts if it
     *  was missed by at most this much; older than that it is cleared
     *  silently instead of surprising the user with a stale alert. */
    static final long MISSED_ALERT_WINDOW_MS = 12L * 3600 * 1000;

    private static PendingIntent pendingIntent(Context context, long endAt) {
        Intent i = new Intent(context, TimerReceiver.class);
        if (endAt > 0) i.putExtra(EXTRA_END_AT, endAt);
        return PendingIntent.getBroadcast(context, REQUEST_CODE, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** True when an exact alarm may be set right now (always true
     *  before Android 12; afterwards needs the user's grant). */
    public static boolean canScheduleExact(Context context) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    /** Opens the system "Alarms & reminders" grant screen for this app
     *  (Android 12+). Returns false when there is nothing to open. */
    public static boolean openExactAlarmSettings(Context context) {
        if (Build.VERSION.SDK_INT < 31) return false;
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:" + context.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(i);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Arm the timer alarm for {@code endAt} (wall-clock millis).
     * Exact when the grant allows it, otherwise the same inexact
     * allow-while-idle alarm MainActivity has always used, so the
     * timer still fires (possibly a little late under battery saving)
     * instead of not firing at all.
     */
    public static void schedule(Context context, long endAt) {
        try {
            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (am == null || endAt <= 0) return;
            PendingIntent pi = pendingIntent(context, endAt);
            if (canScheduleExact(context)) {
                try {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pi);
                    return;
                } catch (SecurityException ignored) {
                    // Grant revoked between check and call: fall through.
                }
            }
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pi);
        } catch (Exception ignored) {}
    }

    public static void cancel(Context context) {
        try {
            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (am != null) am.cancel(pendingIntent(context, 0));
        } catch (Exception ignored) {}
    }

    /**
     * Re-arm the timer alarm from the persisted ui_state. Called after
     * reboot / app update / clock change, when every alarm the app had
     * set is gone (audit 11). Returns true when an alarm is now armed.
     *
     * <ul>
     *   <li>Running timer still in the future: alarm re-armed.</li>
     *   <li>Running timer already expired (phone was off): state is
     *       cleared; the user is alerted once if it was missed by at
     *       most {@link #MISSED_ALERT_WINDOW_MS}, silently cleared if
     *       older than that.</li>
     *   <li>Paused / stopped / no timer: any stale alarm is cancelled.</li>
     * </ul>
     */
    public static boolean rescheduleFromPrefs(Context context) {
        try {
            String raw = context.getSharedPreferences("calc", Context.MODE_PRIVATE)
                    .getString("ui_state", "");
            if (raw == null || raw.isEmpty()) { cancel(context); return false; }
            JSONObject o = new JSONObject(raw);
            boolean running = o.optBoolean("timerRunning", false);
            long endAt = o.optLong("timerEndAt", 0);
            if (!running || endAt <= 0) { cancel(context); return false; }
            long now = System.currentTimeMillis();
            if (endAt > now) { schedule(context, endAt); return true; }
            // Expired while no alarm could fire.
            clearTimerState(context, o);
            cancel(context);
            if (now - endAt <= MISSED_ALERT_WINDOW_MS) {
                notifyTimerDone(context);
                vibrate(context);
            }
            return false;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void clearTimerState(Context context, JSONObject o) {
        try {
            o.put("timerRunning", false);
            o.put("timerPaused", false);
            context.getSharedPreferences("calc", Context.MODE_PRIVATE)
                    .edit().putString("ui_state", o.toString()).apply();
        } catch (Exception ignored) {}
    }

    private static void vibrate(Context context) {
        try {
            Vibrator vib = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            if (vib != null) vib.vibrate(VibrationEffect.createWaveform(
                    new long[]{0, 400, 200, 400, 200, 600}, -1));
        } catch (Exception ignored) {}
    }

    @Override public void onReceive(Context context, Intent intent) {
        // Stale/duplicate guard: if persisted state says the timer is
        // no longer running (finished in the foreground tick, paused
        // or cancelled after this alarm was armed), do not alert again.
        // If the state says it now ends later (+1 min, resume), re-arm
        // for the real end instead of alerting early. Unreadable state
        // falls through and alerts: the alarm itself is the evidence.
        try {
            String raw = context.getSharedPreferences("calc", Context.MODE_PRIVATE)
                    .getString("ui_state", "");
            if (raw != null && !raw.isEmpty()) {
                JSONObject o = new JSONObject(raw);
                boolean running = o.optBoolean("timerRunning", false);
                long endAt = o.optLong("timerEndAt", 0);
                if (!running) return;
                if (endAt > System.currentTimeMillis() + 5000) {
                    schedule(context, endAt);
                    return;
                }
                // Clear BEFORE alerting so a duplicate delivery sees
                // "not running" above and stays silent.
                clearTimerState(context, o);
            }
        } catch (Exception ignored) {}
        notifyTimerDone(context);
        vibrate(context);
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
                    .setCategory(Notification.CATEGORY_ALARM)
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build();
            nm.notify(9801, n);
        } catch (Exception ignored) {}
    }
}
