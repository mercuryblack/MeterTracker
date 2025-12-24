package com.metertracker.notification;

import android.content.Context;

import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.Calendar;
import java.util.concurrent.TimeUnit;

public class ReminderScheduler {

    /**
     * Schedule daily reminder at the specified time
     *
     * @param context Application context
     * @param hour Hour of day (0-23)
     * @param minute Minute (0-59)
     */
    public static void scheduleReminder(Context context, int hour, int minute) {
        // Calculate initial delay to first reminder
        long initialDelay = calculateInitialDelay(hour, minute);

        // Create periodic work request (every 24 hours)
        PeriodicWorkRequest reminderRequest = new PeriodicWorkRequest.Builder(
                ReminderWorker.class,
                24, TimeUnit.HOURS
        )
                .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
                .addTag(ReminderWorker.WORK_TAG)
                .build();

        // Enqueue the work, replacing any existing reminder
        WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                        ReminderWorker.WORK_TAG,
                        ExistingPeriodicWorkPolicy.UPDATE,
                        reminderRequest
                );
    }

    /**
     * Cancel scheduled reminders
     */
    public static void cancelReminder(Context context) {
        WorkManager.getInstance(context)
                .cancelUniqueWork(ReminderWorker.WORK_TAG);
    }

    /**
     * Calculate milliseconds until the next occurrence of the specified time
     */
    private static long calculateInitialDelay(int targetHour, int targetMinute) {
        Calendar now = Calendar.getInstance();
        Calendar target = Calendar.getInstance();

        target.set(Calendar.HOUR_OF_DAY, targetHour);
        target.set(Calendar.MINUTE, targetMinute);
        target.set(Calendar.SECOND, 0);
        target.set(Calendar.MILLISECOND, 0);

        // If target time has passed today, schedule for tomorrow
        if (target.before(now)) {
            target.add(Calendar.DAY_OF_YEAR, 1);
        }

        return target.getTimeInMillis() - now.getTimeInMillis();
    }
}
