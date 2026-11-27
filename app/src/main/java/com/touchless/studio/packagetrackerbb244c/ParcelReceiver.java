package com.touchless.studio.packagetrackerbb244c;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public final class ParcelReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        if(intent==null)return;
        String a=intent.getAction();
        final boolean boot=Intent.ACTION_BOOT_COMPLETED.equals(a);
        final boolean reminder="com.touchless.studio.PARCEL_REMIND".equals(a);
        final boolean sms="android.provider.Telephony.SMS_RECEIVED".equals(a);
        if(!boot&&!reminder&&!sms)return;
        final PendingResult pr=goAsync();
        Context app=context.getApplicationContext();
        new Thread(()->{
            try{
                if(boot){ParcelNotifications.init(app);ParcelNotifications.schedule(app);}
                else if(reminder){ParcelScanner.scan(app,false,true);ParcelNotifications.remind(app);ParcelNotifications.schedule(app);}
                else{
                    try{Thread.sleep(1500);}catch(InterruptedException ignored){}
                    ParcelScanner.scan(app,false,true);
                }
            }catch(Exception e){Log.e("ParcelTracker","receiver",e);}
            finally{pr.finish();}
        },"parcel-monitor").start();
    }
}