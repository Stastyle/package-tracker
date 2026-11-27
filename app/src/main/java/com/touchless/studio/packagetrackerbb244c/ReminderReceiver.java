package com.touchless.studio.packagetrackerbb244c;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public final class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        final PendingResult pr=goAsync();
        Context app=context.getApplicationContext();
        new Thread(()->{
            try {
                ParcelScanner.scan(app,false,true);
                ParcelNotifications.remind(app);
                ParcelNotifications.schedule(app);
            }catch(Exception e){Log.e("ParcelTracker","reminder",e);}
            finally{pr.finish();}
        },"parcel-reminder").start();
    }
}