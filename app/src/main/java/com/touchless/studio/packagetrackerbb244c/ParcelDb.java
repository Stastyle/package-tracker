package com.touchless.studio.packagetrackerbb244c;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

public final class ParcelDb extends SQLiteOpenHelper {
    public static final class Parcel {
        public long id, updated, created;
        public String tracking="",sender="",location="",code="",body="";
        public int state,acknowledged;
    }
    public static final class Change {
        public long id;
        public int previous,now;
        public boolean newState;
        Change(long id,int previous,int now,boolean newState){this.id=id;this.previous=previous;this.now=now;this.newState=newState;}
    }
    public ParcelDb(Context c){super(c,"parcels.db",null,3);}
    @Override public void onCreate(SQLiteDatabase d){
        d.execSQL("CREATE TABLE parcels (id INTEGER PRIMARY KEY AUTOINCREMENT, tracking TEXT NOT NULL DEFAULT '', sender TEXT NOT NULL DEFAULT '', location TEXT NOT NULL DEFAULT '', code TEXT NOT NULL DEFAULT '', state INTEGER NOT NULL, body TEXT NOT NULL DEFAULT '', updated INTEGER NOT NULL, created INTEGER NOT NULL, acknowledged INTEGER NOT NULL DEFAULT 0)");
        d.execSQL("CREATE TABLE events (msg_id TEXT PRIMARY KEY, parcel_id INTEGER NOT NULL, sender TEXT NOT NULL, body TEXT NOT NULL, event_date INTEGER NOT NULL, state INTEGER NOT NULL)");
        d.execSQL("CREATE INDEX ix_parcels_tracking ON parcels(tracking)");
        d.execSQL("CREATE INDEX ix_events_parcel ON events(parcel_id)");
        d.execSQL("CREATE TABLE pickup_plans (group_key TEXT PRIMARY KEY, target_day INTEGER NOT NULL, alerted_day INTEGER NOT NULL DEFAULT 0)");
    }
    @Override public void onUpgrade(SQLiteDatabase d,int old,int now){
        if(old<3)d.execSQL("CREATE TABLE IF NOT EXISTS pickup_plans (group_key TEXT PRIMARY KEY, target_day INTEGER NOT NULL, alerted_day INTEGER NOT NULL DEFAULT 0)");
    }
    private Parcel read(Cursor c){
        Parcel p=new Parcel();p.id=c.getLong(0);p.tracking=c.getString(1);p.sender=c.getString(2);p.location=c.getString(3);p.code=c.getString(4);p.state=c.getInt(5);p.body=c.getString(6);p.updated=c.getLong(7);p.created=c.getLong(8);p.acknowledged=c.getInt(9);
        // Avoid displaying the customer\'s order address as if it were a pickup location.
        if(p.location.matches("(?iu)^(שהוזנה|שהזנת|שלך|של הלקוח|בעת ההזמנה|המשלוח|הזמנה).*"))p.location="";
        return p;
    }
    public synchronized List<Parcel> list(){
        ArrayList<Parcel> out=new ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT id,tracking,sender,location,code,state,body,updated,created,acknowledged FROM parcels ORDER BY updated DESC",null)){
            while(c.moveToNext())out.add(read(c));
        }
        return out;
    }
    public synchronized Parcel get(long id){
        try(Cursor c=getReadableDatabase().rawQuery("SELECT id,tracking,sender,location,code,state,body,updated,created,acknowledged FROM parcels WHERE id=?",new String[]{""+id})){
            return c.moveToFirst()?read(c):null;
        }
    }
    public synchronized List<String[]> events(long id){
        ArrayList<String[]> out=new ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT sender,body,event_date,state FROM events WHERE parcel_id=? ORDER BY event_date DESC",new String[]{""+id})){
            while(c.moveToNext())out.add(new String[]{c.getString(0),c.getString(1),""+c.getLong(2),""+c.getInt(3)});
        }
        return out;
    }
    /** Re-evaluate stored SMS without losing manual collected markers or pickup plans. */
    public synchronized void reanalyse(){
        SQLiteDatabase db=getWritableDatabase();
        List<Parcel> existing=list();
        db.beginTransaction();
        try{
            for(Parcel old:existing){
                int newState=SmsParser.UNKNOWN;
                long last=0, first=Long.MAX_VALUE;
                String body="",location="",code="",tracking="",sender="";
                ArrayList<String> invalid=new ArrayList<>();
                try(Cursor c=db.rawQuery("SELECT msg_id,sender,body,event_date FROM events WHERE parcel_id=? ORDER BY event_date ASC",new String[]{""+old.id})){
                    while(c.moveToNext()){
                        String msgId=c.getString(0),smsSender=c.getString(1),sms=c.getString(2);
                        long date=c.getLong(3);
                        SmsParser.Result r=SmsParser.parse(sms,smsSender);
                        if(r==null){invalid.add(msgId);continue;}
                        ContentValues ev=new ContentValues();ev.put("state",r.state);
                        db.update("events",ev,"msg_id=?",new String[]{msgId});
                        if(newState==SmsParser.UNKNOWN)newState=r.state;
                        else newState=nextState(newState,r.state,last,date);
                        if(!r.tracking.isEmpty())tracking=r.tracking;
                        if(!r.location.isEmpty())location=r.location;
                        if(!r.pickupCode.isEmpty())code=r.pickupCode;
                        first=Math.min(first,date);
                        last=date;body=sms;sender=smsSender;
                    }
                }
                for(String key:invalid)db.delete("events","msg_id=?",new String[]{key});
                if(newState==SmsParser.UNKNOWN){
                    db.delete("parcels","id=?",new String[]{""+old.id});
                    continue;
                }
                if(old.state==SmsParser.COLLECTED && newState==SmsParser.READY)newState=SmsParser.COLLECTED;
                ContentValues values=new ContentValues();
                values.put("state",newState);values.put("updated",last);values.put("created",first);
                values.put("body",body);values.put("sender",sender);
                values.put("location",location);values.put("tracking",tracking);values.put("code",code);
                db.update("parcels",values,"id=?",new String[]{""+old.id});
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    public synchronized void prune(int days){
        long cutoff=System.currentTimeMillis()-Math.max(1,days)*86400000L;
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            db.delete("events","event_date<?",new String[]{""+cutoff});
            db.execSQL("DELETE FROM parcels WHERE updated<? OR NOT EXISTS (SELECT 1 FROM events WHERE events.parcel_id=parcels.id)",new Object[]{cutoff});
            db.execSQL("DELETE FROM pickup_plans WHERE target_day<?",new Object[]{System.currentTimeMillis()-14L*86400000});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    public synchronized long readySince(long parcelId){
        try(Cursor c=getReadableDatabase().rawQuery("SELECT MIN(event_date) FROM events WHERE parcel_id=? AND state=?",new String[]{""+parcelId,""+SmsParser.READY})){
            if(c.moveToFirst()&&!c.isNull(0))return c.getLong(0);
        }
        Parcel p=get(parcelId);
        return p==null?System.currentTimeMillis():p.updated;
    }
    public synchronized void setPickupPlan(String key,long targetMidnight){
        ContentValues v=new ContentValues();
        v.put("group_key",key);v.put("target_day",targetMidnight);v.put("alerted_day",0);
        getWritableDatabase().insertWithOnConflict("pickup_plans",null,v,SQLiteDatabase.CONFLICT_REPLACE);
    }
    public synchronized long getPickupPlan(String key){
        try(Cursor c=getReadableDatabase().rawQuery("SELECT target_day FROM pickup_plans WHERE group_key=?",new String[]{key})){
            return c.moveToFirst()?c.getLong(0):0;
        }
    }
    public synchronized long alertedDay(String key){
        try(Cursor c=getReadableDatabase().rawQuery("SELECT alerted_day FROM pickup_plans WHERE group_key=?",new String[]{key})){
            return c.moveToFirst()?c.getLong(0):0;
        }
    }
    public synchronized void markAlerted(String key,long day){
        ContentValues v=new ContentValues();v.put("alerted_day",day);
        getWritableDatabase().update("pickup_plans",v,"group_key=?",new String[]{key});
    }
    public synchronized void clearPickupPlan(String key){
        getWritableDatabase().delete("pickup_plans","group_key=?",new String[]{key});
    }
    public synchronized void setState(long id,int state){
        ContentValues v=new ContentValues();v.put("state",state);v.put("acknowledged",1);
        getWritableDatabase().update("parcels",v,"id=?",new String[]{""+id});
    }
    public synchronized Change ingest(String msgId,String sender,String body,long timestamp,SmsParser.Result r){
        SQLiteDatabase db=getWritableDatabase();
        try(Cursor c=db.rawQuery("SELECT parcel_id FROM events WHERE msg_id=?",new String[]{msgId})){
            if(c.moveToNext())return null;
        }
        db.beginTransaction();
        try{
            Parcel old=findMatch(db,sender,timestamp,r);
            long id;int prev=SmsParser.UNKNOWN;
            if(old==null){
                ContentValues v=new ContentValues();v.put("tracking",r.tracking);v.put("sender",sender);
                v.put("location",r.location);v.put("code",r.pickupCode);v.put("state",r.state);v.put("body",body);
                v.put("updated",timestamp);v.put("created",timestamp);
                id=db.insertOrThrow("parcels",null,v);
            }else{
                id=old.id;prev=old.state;
                // Do not regress delivered/collected states based on out-of-order or older updates.
                int next=nextState(old.state,r.state,old.updated,timestamp);
                ContentValues v=new ContentValues();
                if(timestamp>=old.updated){
                    v.put("state",next);v.put("body",body);v.put("updated",timestamp);
                    if(next!=old.state)v.put("acknowledged",0);
                }
                if(old.tracking.isEmpty()&&!r.tracking.isEmpty())v.put("tracking",r.tracking);
                if(old.location.isEmpty()&&!r.location.isEmpty())v.put("location",r.location);
                if(old.code.isEmpty()&&!r.pickupCode.isEmpty())v.put("code",r.pickupCode);
                if(v.size()>0) db.update("parcels",v,"id=?",new String[]{""+id});
            }
            ContentValues e=new ContentValues();e.put("msg_id",msgId);e.put("parcel_id",id);
            e.put("sender",sender);e.put("body",body);e.put("event_date",timestamp);e.put("state",r.state);
            db.insertOrThrow("events",null,e);
            db.setTransactionSuccessful();
            Parcel after=get(id);
            boolean changed=old==null||after.state!=prev;
            return new Change(id,prev,after.state,changed&&timestamp>=oldTime(old));
        } finally {db.endTransaction();}
    }
    private long oldTime(Parcel p){return p==null?0:p.updated;}
    public static int nextState(int old,int incoming,long oldDate,long incomingDate){
        if(old==SmsParser.COLLECTED)return old;
        if(incomingDate<oldDate)return old;
        if(old==SmsParser.DELIVERED && incoming!=SmsParser.RETURNED)return old;
        if(old==SmsParser.RETURNED && incoming!=SmsParser.DELIVERED)return old;
        if(old==SmsParser.READY && incoming==SmsParser.TRANSIT)return old;
        if(old==SmsParser.COURIER && incoming==SmsParser.TRANSIT)return old;
        return incoming;
    }
    private Parcel findMatch(SQLiteDatabase db,String sender,long date,SmsParser.Result r){
        if(!r.tracking.isEmpty()){
            try(Cursor c=db.rawQuery("SELECT id,tracking,sender,location,code,state,body,updated,created,acknowledged FROM parcels WHERE tracking=? ORDER BY updated DESC LIMIT 1",new String[]{r.tracking})){
                if(c.moveToNext())return read(c);
            }
        }
        long fortyFiveDays=45L*24*60*60*1000;
        try(Cursor c=db.rawQuery("SELECT id,tracking,sender,location,code,state,body,updated,created,acknowledged FROM parcels WHERE sender=? AND updated>? AND updated<? ORDER BY updated DESC LIMIT 20",
                new String[]{sender,""+(date-fortyFiveDays),""+(date+24L*60*60*1000)})){
            while(c.moveToNext()){
                Parcel p=read(c);
                if(!p.tracking.isEmpty() && !r.tracking.isEmpty() && !p.tracking.equals(r.tracking))continue;
                if(!p.code.isEmpty() && !r.pickupCode.isEmpty() && !p.code.equals(r.pickupCode))continue;
                String a=SmsParser.normalizeLocation(p.location),b=SmsParser.normalizeLocation(r.location);
                if(!a.isEmpty()&&!b.isEmpty()){
                    if(a.equals(b) && (p.state!=SmsParser.COLLECTED || date-p.updated<2L*24*60*60*1000)){
                        // One shop can hold several distinct parcels. Merge only when the identifier or pickup code agrees.
                        if(!r.tracking.isEmpty() || !r.pickupCode.isEmpty()){
                            if((!r.tracking.isEmpty() && p.tracking.equals(r.tracking)) || (!r.pickupCode.isEmpty() && p.code.equals(r.pickupCode)))return p;
                        }
                    }
                    continue;
                }
                if(!r.tracking.isEmpty() && p.tracking.isEmpty() && !r.pickupCode.isEmpty() && r.pickupCode.equals(p.code) && date-p.updated<5L*24*60*60*1000)return p;
                // Link a courier-delivered SMS to a courier message without an ID.
                if(a.isEmpty() && b.isEmpty() && r.state==SmsParser.DELIVERED
                    && p.state==SmsParser.COURIER && Math.abs(date-p.updated)<4L*24*60*60*1000) return p;
            }
        }
        return null;
    }
}