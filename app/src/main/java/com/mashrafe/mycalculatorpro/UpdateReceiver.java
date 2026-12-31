package com.mashrafe.mycalculatorpro;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 15-minute background update check (armed by UpdateChecker.schedule). */
public class UpdateReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        // Auto-update OFF: never wake for this again (audit 51). The
        // repeating alarm is cancelled here too, so even an alarm
        // armed before the toggle was flipped self-heals on first fire.
        if (!UpdateChecker.autoUpdateEnabled(c)) {
            UpdateChecker.cancelSchedule(c);
            return;
        }
        // goAsync keeps the process alive until the check finishes;
        // a bare thread here could be killed before notifying.
        final PendingResult pr = goAsync();
        new Thread(() -> {
            try {
                String[] r = UpdateChecker.fetchLatest();
                UpdateChecker.markChecked(c, true);
                if (UpdateChecker.cmp(r[0], UpdateChecker.current(c)) > 0) {
                    // Digest stays bound to the version it came with.
                    UpdateChecker.saveDigest(c, r[0], r.length > 3 ? r[3] : "");
                    // No snooze: Cancel only dismisses the popup, so
                    // the 15-minute check still notifies (once per
                    // version) until the update is installed.
                    UpdateChecker.clearSnooze(c);
                    UpdateChecker.notifyOnce(c, r[0]);
                } else {
                    UpdateChecker.clearDigest(c);
                }
            } catch (Exception ignored) {
                UpdateChecker.markChecked(c, false);
            } finally {
                pr.finish();
            }
        }).start();
    }
}
