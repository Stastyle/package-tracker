package com.touchless.studio.packagetrackerbb244c;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public final class PickupDates {
    private PickupDates(){}
    public static LocalDate local(long when){
        return Instant.ofEpochMilli(when).atZone(ZoneId.systemDefault()).toLocalDate();
    }
    public static long startOfToday(){return local(System.currentTimeMillis()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();}
    public static long addDays(int days){
        return local(System.currentTimeMillis()).plusDays(days).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
    public static long ageDays(long then){
        return local(System.currentTimeMillis()).toEpochDay()-local(then).toEpochDay();
    }
    public static String untilLabel(long target){
        if(target==0)return "טרם תוכנן איסוף";
        long days=local(target).toEpochDay()-local(System.currentTimeMillis()).toEpochDay();
        if(days==0)return "אאסוף היום";
        if(days==1)return "אאסוף מחר";
        if(days==2)return "אאסוף מחרתיים";
        return days<0?"מועד האיסוף עבר":""+days+" ימים עד האיסוף";
    }
}