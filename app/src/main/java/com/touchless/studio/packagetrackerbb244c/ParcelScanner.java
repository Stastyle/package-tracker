package com.touchless.studio.packagetrackerbb244c;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.Telephony;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;

public final class ParcelScanner {
    public static final String PREF="settings";
    public static final class ScanResult {
        public int inspected,matched,newPackages;
        public String error="";
        public final List<ParcelDb.Change> changes=new ArrayList<>();
    }
    private ParcelScanner(){}
    public static boolean canRead(Context c){
        return Build.VERSION.SDK_INT<23 || c.checkSelfPermission(Manifest.permission.READ_SMS)==PackageManager.PERMISSION_GRANTED;
    }
    public static ScanResult scan(Context c,boolean full,boolean alert){
        ScanResult out=new ScanResult();
        if(!canRead(c)){out.error="נדרשת הרשאה לקריאת הודעות SMS";return out;}
        SharedPreferences p=c.getSharedPreferences(PREF,Context.MODE_PRIVATE);
        boolean migrated=p.getInt("filter_version",0)!=2;
        if(migrated){p.edit().putInt("lookback_days",14).putInt("filter_version",2).apply();}
        boolean imported=p.getBoolean("history_imported",false)&&!migrated;
        int lookback=p.getInt("lookback_days",14);
        long cutoff=System.currentTimeMillis()-lookback*86400000L;
        long previous=p.getLong("last_scan",0);
        long since=(full||!imported||migrated)?cutoff:Math.max(cutoff,previous-2*86400000L);
        long began=System.currentTimeMillis();
        try(ParcelDb db=new ParcelDb(c)){
            db.prune(lookback);
            if(p.getInt("parser_version",0)!=4)db.reanalyse();
            Uri uri=Telephony.Sms.Inbox.CONTENT_URI;
            String[] columns={Telephony.Sms._ID,Telephony.Sms.ADDRESS,Telephony.Sms.BODY,Telephony.Sms.DATE};
            try(Cursor cursor=c.getContentResolver().query(uri,columns,Telephony.Sms.DATE+">=?",new String[]{""+since},Telephony.Sms.DATE+" ASC")){
                if(cursor==null){out.error="לא התקבלה תשובה ממאגר ההודעות";return out;}
                while(cursor.moveToNext()){
                    out.inspected++;
                    String key="sms:"+cursor.getLong(0);
                    String sender=cursor.getString(1);
                    String body=cursor.getString(2);
                    long date=cursor.getLong(3);
                    if(sender==null)sender="";
                    if(body==null)continue;
                    SmsParser.Result result=SmsParser.parse(body,sender);
                    if(result==null)continue;
                    out.matched++;
                    ParcelDb.Change change=db.ingest(key,sender,body,date,result);
                    if(change==null)continue;
                    if(change.previous==SmsParser.UNKNOWN)out.newPackages++;
                    out.changes.add(change);
                    // Historical import must not generate a flood of notifications.
                    if(alert && imported && change.newState && date>=previous-180000 && date>=began-15*60000L)
                        ParcelNotifications.event(c,db.get(change.id));
                }
            }
            db.prune(lookback);
            p.edit().putBoolean("history_imported",true).putInt("parser_version",4).putLong("last_scan",began).apply();
        }catch(SecurityException se){
            out.error="Android חסם גישה ל-SMS. יש לאשר את ההרשאה בהגדרות.";
            Log.w("ParcelTracker","SMS permission denied",se);
        }catch(Exception e){
            out.error="הסריקה נכשלה: "+e.getClass().getSimpleName();
            Log.e("ParcelTracker","scan failed",e);
        }
        return out;
    }
}