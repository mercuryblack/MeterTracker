package com.metertracker.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class DateUtils {

    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
    private static final SimpleDateFormat SHORT_DATE_FORMAT = new SimpleDateFormat("MMM dd", Locale.getDefault());
    private static final SimpleDateFormat TIME_FORMAT = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private static final SimpleDateFormat FULL_FORMAT = new SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault());

    /**
     * Get the start of day timestamp for the given date
     */
    public static long getStartOfDay(long timestamp) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(timestamp);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    /**
     * Get the end of day timestamp for the given date
     */
    public static long getEndOfDay(long timestamp) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(timestamp);
        calendar.set(Calendar.HOUR_OF_DAY, 23);
        calendar.set(Calendar.MINUTE, 59);
        calendar.set(Calendar.SECOND, 59);
        calendar.set(Calendar.MILLISECOND, 999);
        return calendar.getTimeInMillis();
    }

    /**
     * Get today's start of day timestamp
     */
    public static long getTodayStart() {
        return getStartOfDay(System.currentTimeMillis());
    }

    /**
     * Get timestamp for start of week (Sunday)
     */
    public static long getWeekStart() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.DAY_OF_WEEK, calendar.getFirstDayOfWeek());
        return getStartOfDay(calendar.getTimeInMillis());
    }

    /**
     * Get timestamp for start of month
     */
    public static long getMonthStart() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.DAY_OF_MONTH, 1);
        return getStartOfDay(calendar.getTimeInMillis());
    }

    /**
     * Get timestamp for N days ago
     */
    public static long getDaysAgo(int days) {
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.DAY_OF_YEAR, -days);
        return getStartOfDay(calendar.getTimeInMillis());
    }

    /**
     * Format date for display
     */
    public static String formatDate(long timestamp) {
        return DATE_FORMAT.format(new Date(timestamp));
    }

    /**
     * Format short date for display
     */
    public static String formatShortDate(long timestamp) {
        return SHORT_DATE_FORMAT.format(new Date(timestamp));
    }

    /**
     * Format time for display
     */
    public static String formatTime(long timestamp) {
        return TIME_FORMAT.format(new Date(timestamp));
    }

    /**
     * Format full date and time for display
     */
    public static String formatDateTime(long timestamp) {
        return FULL_FORMAT.format(new Date(timestamp));
    }

    /**
     * Check if timestamp is today
     */
    public static boolean isToday(long timestamp) {
        long todayStart = getTodayStart();
        long todayEnd = getEndOfDay(System.currentTimeMillis());
        return timestamp >= todayStart && timestamp <= todayEnd;
    }

    /**
     * Check if timestamp is yesterday
     */
    public static boolean isYesterday(long timestamp) {
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.DAY_OF_YEAR, -1);
        long yesterdayStart = getStartOfDay(calendar.getTimeInMillis());
        long yesterdayEnd = getEndOfDay(calendar.getTimeInMillis());
        return timestamp >= yesterdayStart && timestamp <= yesterdayEnd;
    }

    /**
     * Get a friendly date string (Today, Yesterday, or formatted date)
     */
    public static String getFriendlyDate(long timestamp) {
        if (isToday(timestamp)) {
            return "Today";
        } else if (isYesterday(timestamp)) {
            return "Yesterday";
        } else {
            return formatDate(timestamp);
        }
    }

    /**
     * Format time from hour and minute
     */
    public static String formatTime(int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        return TIME_FORMAT.format(calendar.getTime());
    }

    /**
     * Get number of days between two dates
     */
    public static int getDaysBetween(long startDate, long endDate) {
        long diff = endDate - startDate;
        return (int) (diff / (24 * 60 * 60 * 1000));
    }
}
