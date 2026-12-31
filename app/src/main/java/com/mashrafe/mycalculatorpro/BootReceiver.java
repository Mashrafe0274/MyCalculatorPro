package com.mashrafe.mycalculatorpro;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Re-arms everything that does not survive a restart (audit 11, 51):
 * the running timer's alarm (from persisted ui_state) and the
 * 15-minute update check — the latter only when auto-update is ON;
 * UpdateChecker.schedule() cancels instead of waking the phone when
 * it is OFF. Also runs after the app itself is updated
 * (MY_PACKAGE_REPLACED clears alarms too) and after wall-clock /
 * timezone changes, which move RTC alarms.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i == null ? null : i.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(a)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)
                || Intent.ACTION_TIME_CHANGED.equals(a)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(a)) {
            TimerReceiver.rescheduleFromPrefs(c);
            UpdateChecker.schedule(c);
        }
    }
}
