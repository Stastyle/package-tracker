package com.touchless.studio.packagetrackerbb244c;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ParcelNotifications {
    private static final String CH_UPDATE="parcel_updates",CH_REMINDER="parcel_reminders";
    private ParcelNotifications(){}
    public static void init(Context c){
        NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm==null)return;
        NotificationChannel updates=new NotificationChannel(CH_UPDATE,"עדכוני משלוחים",NotificationManager.IMPORTANCE_HIGH);
        updates.setDescription("חבילה מוכנה לאיסוף, שליח בדרך ואישור מסירה");
        NotificationChannel reminders=new NotificationChannel(CH_REMINDER,"תזכורות איסוף",NotificationManager.IMPORTANCE_DEFAULT);
        reminders.setDescription("תזכורות איסוף בשעה שנבחרה בהגדרות, בהתאם לתאריך האיסוף המתוכנן");
        nm.createNotificationChannel(updates);nm.createNotificationChannel(reminders);
    }
    private static boolean granted(Context c) {
        return Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED;
    }
    private static PendingIntent open(Context c){
        return PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private static Notification.Builder base(Context c,String channel){
        return new Notification.Builder(c,channel).setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(open(c)).setAutoCancel(true).setColor(c.getColor(R.color.primary))
            .setVisibility(Notification.VISIBILITY_PRIVATE);
    }
    public static void event(Context c,ParcelDb.Parcel p){
        if(p==null||!granted(c))return;
        init(c);
        String title,body;
        String where=p.location.isEmpty()?"":(" • "+p.location);
        if(p.state==SmsParser.READY){title="חבילה מוכנה לאיסוף";body=(p.sender.isEmpty()?"משלוח":p.sender)+where;}
        else if(p.state==SmsParser.COURIER){title="שליח בדרך אליך";body=(p.sender.isEmpty()?"משלוח":p.sender)+" • בדוק את ההודעה לפרטים";}
        else if(p.state==SmsParser.DELIVERED){title="המשלוח נמסר";body=(p.sender.isEmpty()?"משלוח":p.sender)+" • אפשר לבדוק מתי והיכן נמסר";}
        else return;
        Notification n=base(c,CH_UPDATE).setContentTitle(title).setContentText(body)
            .setStyle(new Notification.BigTextStyle().bigText(body)).build();
        NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm!=null)nm.notify(10000+(int)(p.id%100000),n);
    }
    public static void schedule(Context c){
        AlarmManager alarms=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(alarms==null)return;
        PendingIntent pi=PendingIntent.getBroadcast(c,831,new Intent(c,ReminderReceiver.class).setAction("com.touchless.studio.PARCEL_REMIND"),
            PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        alarms.cancel(pi);
        if(!c.getSharedPreferences(ParcelScanner.PREF,Context.MODE_PRIVATE).getBoolean("reminders",true))return;
        long now=System.currentTimeMillis();
        int reminderHour=ReminderTime.hour(c);
        int reminderMinute=ReminderTime.minute(c);
        boolean afterTime=ReminderTime.passedToday(now,reminderHour,reminderMinute);
        long due=ReminderTime.nextDailyMillis(now,reminderHour,reminderMinute);
        // A pickup planned for today after the chosen time has passed still gets a prompt.
        if(afterTime){
            long today=PickupDates.startOfToday();
            try(ParcelDb db=new ParcelDb(c)){
                for(ParcelDb.Parcel p:db.list()){
                    if(p.state!=SmsParser.READY)continue;
                    String key=PickupPlace.key(p);
                    long planned=db.getPickupPlan(key);
                    if(planned>0 && planned<=today && db.alertedDay(key)!=today) {
                        due=Math.min(due,now+90_000L);
                    }
                }
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,pi);
    }
    public static void remind(Context c){
        if(!granted(c))return;
        if(!c.getSharedPreferences(ParcelScanner.PREF,Context.MODE_PRIVATE).getBoolean("reminders",true))return;
        long today=PickupDates.startOfToday();
        int lookback=c.getSharedPreferences(ParcelScanner.PREF,Context.MODE_PRIVATE).getInt("lookback_days",14);
        long cutoff=System.currentTimeMillis()-lookback*86400000L;
        Map<String,Integer> due=new LinkedHashMap<>();
        Map<String,String> labels=new LinkedHashMap<>();
        try(ParcelDb db=new ParcelDb(c)){
            for(ParcelDb.Parcel p:db.list()){
                if(p.state!=SmsParser.READY||p.updated<cutoff)continue;
                String key=PickupPlace.key(p);
                long planned=db.getPickupPlan(key);
                if(planned>today)continue; // Do not remind about a pickup planned for tomorrow.
                if(planned>0 && db.alertedDay(key)==today)continue;
                due.put(key,due.containsKey(key)?due.get(key)+1:1);
                labels.put(key,PickupPlace.merchant(p));
            }
            if(due.isEmpty())return;
            int count=0;
            StringBuilder text=new StringBuilder();
            for(Map.Entry<String,Integer> entry:due.entrySet()){
                int amount=entry.getValue();count+=amount;
                if(text.length()>0)text.append(" • ");
                text.append(labels.get(entry.getKey()));
                if(amount>1)text.append(" (").append(amount).append(")");
                long planned=db.getPickupPlan(entry.getKey());
                if(planned>0 && planned<=today)db.markAlerted(entry.getKey(),today);
            }
            init(c);
            Notification n=base(c,CH_REMINDER)
                .setContentTitle(count==1?"חבילה מחכה לך לאיסוף":count+" חבילות מחכות לך לאיסוף")
                .setContentText(text.toString())
                .setStyle(new Notification.BigTextStyle().bigText(text.toString())).build();
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            if(nm!=null)nm.notify(911,n);
        }
    }
}
