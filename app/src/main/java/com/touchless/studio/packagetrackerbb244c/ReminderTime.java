package com.touchless.studio.packagetrackerbb244c;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Calendar;
import java.util.Locale;

/** Local reminder time, independent of the pickup day. */
public final class ReminderTime {
    public static final String HOUR_KEY="reminder_hour";
    public static final String MINUTE_KEY="reminder_minute";
    private ReminderTime(){}

    public static int hour(Context context) {
        return hour(context.getSharedPreferences(ParcelScanner.PREF,Context.MODE_PRIVATE));
    }
    public static int minute(Context context) {
        return minute(context.getSharedPreferences(ParcelScanner.PREF,Context.MODE_PRIVATE));
    }
    public static int hour(SharedPreferences prefs) {
        return Math.max(0,Math.min(23,prefs.getInt(HOUR_KEY,9)));
    }
    public static int minute(SharedPreferences prefs) {
        return Math.max(0,Math.min(59,prefs.getInt(MINUTE_KEY,0)));
    }
    public static void save(Context context,int hour,int minute) {
        if(hour<0||hour>23||minute<0||minute>59)
            throw new IllegalArgumentException("Invalid reminder time");
        context.getSharedPreferences(ParcelScanner.PREF,Context.MODE_PRIVATE)
            .edit().putInt(HOUR_KEY,hour).putInt(MINUTE_KEY,minute).apply();
    }
    public static String format(int hour,int minute) {
        return String.format(Locale.ROOT,"%02d:%02d",hour,minute);
    }
    public static String label(Context context) {
        return format(hour(context),minute(context));
    }
    public static long nextDailyMillis(long now,int hour,int minute) {
        Calendar next=Calendar.getInstance();
        next.setTimeInMillis(now);
        next.set(Calendar.HOUR_OF_DAY,hour);
        next.set(Calendar.MINUTE,minute);
        next.set(Calendar.SECOND,0);
        next.set(Calendar.MILLISECOND,0);
        if(next.getTimeInMillis()<=now)next.add(Calendar.DAY_OF_MONTH,1);
        return next.getTimeInMillis();
    }
    public static boolean passedToday(long now,int hour,int minute) {
        Calendar next=Calendar.getInstance();
        next.setTimeInMillis(now);
        next.set(Calendar.HOUR_OF_DAY,hour);
        next.set(Calendar.MINUTE,minute);
        next.set(Calendar.SECOND,0);
        next.set(Calendar.MILLISECOND,0);
        return next.getTimeInMillis()<=now;
    }
}
