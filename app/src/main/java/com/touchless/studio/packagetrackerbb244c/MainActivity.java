package com.touchless.studio.packagetrackerbb244c;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import com.touchless.studio.packagetrackerbb244c.kit.EdgeToEdge;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private static final int REQUEST_PERMISSIONS=301;
    private int tab=0;
    private LinearLayout root, content, navbar;
    private boolean scanning=false;
    private String scanMessage="";
    private int matches=0;
    private final SimpleDateFormat dateFormat=new SimpleDateFormat("dd/MM · HH:mm",new Locale("he","IL"));
    private final String[] tabs={"לאיסוף","היסטוריה","הגדרות"};
    private final int[] tabIcons={R.drawable.ic_box,R.drawable.ic_history,R.drawable.ic_settings};

    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private int color(int res){return getColor(res);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView type(String value,int style,int textColor){
        TextView v=new TextView(this);v.setText(value);v.setTextAppearance(style);v.setTextColor(color(textColor));v.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);v.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);return v;
    }
    private TextView body(String value){return type(value,R.style.Text_Body,R.color.on_surface);}
    private void gap(LinearLayout parent,int dp){View v=new View(this);parent.addView(v,new LinearLayout.LayoutParams(1,dp(dp)));}
    private LinearLayout.LayoutParams width(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    private void add(LinearLayout to,View v){to.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private LinearLayout card(){
        LinearLayout l=vertical();l.setPadding(dp(16),dp(16),dp(16),dp(16));l.setBackgroundResource(R.drawable.kit_card);
        l.setElevation(dp(1));return l;
    }
    private GradientDrawable round(int col,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color(col));d.setCornerRadius(dp(radius));return d;
    }
    private ImageView icon(int id,int tint,int size){
        ImageView i=new ImageView(this);i.setImageResource(id);
        i.setImageTintList(ColorStateList.valueOf(color(tint)));i.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        i.setContentDescription(null);i.setPadding(dp(4),dp(4),dp(4),dp(4));
        i.setLayoutParams(width(size,size));return i;
    }
    private Button button(String label,boolean primary,Runnable run){
        Button b=new Button(this);
        b.setText(label);b.setAllCaps(false);b.setTextSize(14);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));
        b.setBackgroundResource(primary?R.drawable.kit_btn_filled:R.drawable.kit_btn_tonal);
        b.setTextColor(color(primary?R.color.on_primary:R.color.on_secondary_container));
        b.setOnClickListener(v->run.run());return b;
    }
    private TextView pill(String txt,int bg,int fg){
        TextView t=type(txt,R.style.Text_Label,fg);t.setGravity(Gravity.CENTER);
        t.setBackground(round(bg,50));t.setPadding(dp(12),dp(6),dp(12),dp(6));return t;
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);getWindow().setNavigationBarColor(color(R.color.surface));
        ParcelNotifications.init(this);ParcelNotifications.schedule(this);
        buildShell();refresh();
    }
    @Override protected void onResume(){
        super.onResume();
        if(root!=null){refresh();
            if(ParcelScanner.canRead(this))scanNow(false);
        }
    }
    private void buildShell(){
        root=vertical();root.setBackgroundColor(color(R.color.background));
        setContentView(root);EdgeToEdge.apply(root);
        ScrollView sc=new ScrollView(this);sc.setFillViewport(false);sc.setVerticalScrollBarEnabled(false);
        LinearLayout shell=vertical();
        content=vertical();
        int screen=getResources().getConfiguration().screenWidthDp;
        int pad=screen>=600?24:16;
        content.setPadding(dp(pad),dp(22),dp(pad),dp(24));
        FrameLayout frame=new FrameLayout(this);
        FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(screen>780?dp(760):-1,-2,Gravity.CENTER_HORIZONTAL);
        frame.addView(content,fp);
        shell.addView(frame,new LinearLayout.LayoutParams(-1,-2));
        sc.addView(shell);
        root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        navbar=horizontal();navbar.setBackgroundColor(color(R.color.surface));
        navbar.setPadding(dp(4),dp(8),dp(4),dp(4));navbar.setElevation(dp(8));
        root.addView(navbar,new LinearLayout.LayoutParams(-1,dp(72)));
    }
    private void nav(){
        navbar.removeAllViews();
        for(int i=0;i<tabs.length;i++){
            final int at=i;
            LinearLayout item=vertical();item.setGravity(Gravity.CENTER);
            item.setPadding(dp(4),dp(4),dp(4),dp(3));item.setContentDescription(tabs[i]);
            boolean selected=i==tab;
            if(selected)item.setBackground(round(R.color.primary_container,20));
            ImageView im=icon(tabIcons[i],selected?R.color.primary_text:R.color.on_surface_variant,24);
            item.addView(im,width(28,28));
            TextView label=type(tabs[i],R.style.Text_Caption,selected?R.color.primary_text:R.color.on_surface_variant);
            label.setGravity(Gravity.CENTER);item.addView(label,width(-1,-2));
            item.setOnClickListener(v->{tab=at;refresh();});
            navbar.addView(item,new LinearLayout.LayoutParams(0,-1,1));
        }
    }
    private void refresh(){
        if(content==null)return;
        nav();content.removeAllViews();
        header();
        if(!ParcelScanner.canRead(this) && tab!=3){permissionsIntro();return;}
        List<ParcelDb.Parcel> parcels=new ArrayList<>();
        try(ParcelDb db=new ParcelDb(this)){parcels=db.list();}
        if(tab==0)home(parcels);
        else if(tab==1)history(parcels);
        else settings(parcels);
    }
    private void header(){
        LinearLayout bar=horizontal();
        ImageView logo=icon(R.drawable.ic_brand,R.color.primary_text,42);
        logo.setBackground(round(R.color.primary_container,14));
        bar.addView(logo,width(52,52));
        LinearLayout titles=vertical();titles.setPadding(dp(12),0,dp(12),0);
        titles.addView(type("PACKAGE TRACKER",R.style.Text_Caption,R.color.primary_text),width(-1,-2));
        titles.addView(type(tabs[tab].equals("לאיסוף")?"החבילות שלי":tabs[tab],R.style.Text_Headline,R.color.on_surface),width(-1,-2));
        bar.addView(titles,new LinearLayout.LayoutParams(0,-2,1));
        TextView refreshed=pill("רענון",R.color.surface_variant,R.color.primary_text);
        refreshed.setContentDescription("סריקת הודעות מחדש");refreshed.setMinHeight(dp(48));refreshed.setGravity(Gravity.CENTER);
        refreshed.setOnClickListener(v->scanNow(true));bar.addView(refreshed,width(-2,48));
        add(content,bar);gap(content,20);
    }
    private void permissionsIntro(){
        LinearLayout hero=vertical();
        hero.setBackgroundResource(R.drawable.kit_hero);hero.setPadding(dp(22),dp(24),dp(22),dp(24));
        ImageView pic=icon(R.drawable.ic_box,R.color.on_hero,50);hero.addView(pic,width(56,56));gap(hero,12);
        hero.addView(type("משלוחים בלי ללכת לאיבוד",R.style.Text_Headline,R.color.on_hero));
        gap(hero,8);
        TextView p=type("האפליקציה מזהה הודעות על איסוף חבילות, משלוחים בדרך ומסירות שהושלמו - הכל מקומית בטלפון שלך.",R.style.Text_Body,R.color.on_hero);
        add(hero,p);gap(hero,18);
        Button grant=button("אשר גישה להודעות SMS",true,this::requestAccess);add(hero,grant);
        add(content,hero);gap(content,20);
        LinearLayout explanation=card();
        add(explanation,type("איך זה עובד?",R.style.Text_Title,R.color.on_surface));gap(explanation,8);
        add(explanation,body("1. סריקה חד-פעמית של הודעות העבר.\n2. סיווג וקיבוץ לפי נקודת איסוף או בית עסק.\n3. התראות על שליחים, מסירה ותזכורת יומית לאיסוף."));
        gap(explanation,12);
        add(explanation,type("פרטיות: תוכן ההודעות נשאר במכשיר. אין שרת ואין העלאה לענן.",R.style.Text_BodySmall,R.color.on_surface_variant));
        gap(explanation,12);add(explanation,button("פתח הגדרות הרשאות",false,this::openAppSettings));
        add(content,explanation);
    }
    private boolean activeReady(ParcelDb.Parcel p){return p.state==SmsParser.READY && p.updated>=System.currentTimeMillis()-getSharedPreferences(ParcelScanner.PREF,MODE_PRIVATE).getInt("lookback_days",14)*86400000L;}
    private boolean activeCourier(ParcelDb.Parcel p){return SmsParser.courierToday(p.state,p.body,p.updated);}
    private static final class PickupGroup {
        String key,title;
        long oldest=Long.MAX_VALUE, plan;
        final List<ParcelDb.Parcel> parcels=new ArrayList<>();
    }
    private List<PickupGroup> groups(List<ParcelDb.Parcel> list){
        LinkedHashMap<String,PickupGroup> map=new LinkedHashMap<>();
        try(ParcelDb db=new ParcelDb(this)){
            for(ParcelDb.Parcel p:list){
                if(!activeReady(p))continue;
                String key=PickupPlace.key(p);
                PickupGroup g=map.get(key);
                if(g==null){
                    g=new PickupGroup();
                    g.key=key;g.title=PickupPlace.merchant(p);
                    g.plan=db.getPickupPlan(key);
                    map.put(key,g);
                }
                g.parcels.add(p);
                g.oldest=Math.min(g.oldest,db.readySince(p.id));
            }
        }
        ArrayList<PickupGroup> result=new ArrayList<>(map.values());
        java.util.Collections.sort(result,(a,b)->Long.compare(a.oldest,b.oldest));
        return result;
    }
    private void home(List<ParcelDb.Parcel> list){
        List<PickupGroup> grouped=groups(list);
        int count=0,homeToday=0;
        for(PickupGroup g:grouped)count+=g.parcels.size();
        for(ParcelDb.Parcel p:list)if(activeCourier(p))homeToday++;
        LinearLayout hero=vertical();
        hero.setBackgroundResource(R.drawable.kit_hero);
        hero.setPadding(dp(20),dp(22),dp(20),dp(22));
        add(hero,type("חבילות שממתינות לאיסוף",R.style.Text_Body,R.color.on_hero));
        LinearLayout ctr=horizontal();
        ctr.addView(type(""+count,R.style.Text_Display,R.color.on_hero));
        TextView side=type(count==0?"הכל מסודר":count==1?"חבילה לאיסוף":"חבילות לאיסוף",R.style.Text_Subtitle,R.color.on_hero);
        side.setPadding(dp(16),dp(6),dp(16),dp(6));
        ctr.addView(side);
        add(hero,ctr);gap(hero,14);
        add(hero,type(homeToday+" חבילות יימסרו היום בבית",R.style.Text_Body,R.color.on_hero));
        add(content,hero);
        gap(content,14);
        String status=scanning?"סורק הודעות...":(scanMessage.length()>0?scanMessage:lastScanInfo());
        add(content,type(status,R.style.Text_Caption,R.color.on_surface_variant));
        if(scanning){
            ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
            progress.setIndeterminate(true);add(content,progress);
        }
        gap(content,18);
        add(content,type("לאיסוף",R.style.Text_Title,R.color.on_surface));
        gap(content,12);
        if(grouped.isEmpty()){
            empty("אין חבילות לאיסוף","כשתתקבל הודעה על חבילה שמחכה בחנות, היא תופיע כאן.",R.drawable.ic_check);
            return;
        }
        for(PickupGroup g:grouped){pickupGroupCard(g);gap(content,12);}
    }
    private void pickupGroupCard(PickupGroup g){
        LinearLayout panel=card();
        LinearLayout heading=horizontal();
        ImageView symbol=icon(R.drawable.ic_pin,R.color.item_blue,32);
        symbol.setBackground(round(R.color.item_blue_container,14));
        heading.addView(symbol,width(50,50));
        LinearLayout captions=vertical();
        captions.setPadding(dp(12),0,dp(8),0);
        add(captions,type(g.title,R.style.Text_Subtitle,R.color.on_surface));
        add(captions,type(g.parcels.size()==1?"חבילה אחת":g.parcels.size()+" חבילות",R.style.Text_BodySmall,R.color.on_surface_variant));
        heading.addView(captions,new LinearLayout.LayoutParams(0,-2,1));
        add(panel,heading);
        long days=Math.max(0,PickupDates.ageDays(g.oldest));
        gap(panel,12);
        LinearLayout indicators=horizontal();
        String age=days==0?"הגיעה היום":days==1?"ממתינה מאתמול":"הוותיקה ממתינה "+days+" ימים";
        TextView ageBadge=pill(age,days>3?R.color.item_red_container:R.color.surface_variant,days>3?R.color.item_red:R.color.on_surface_variant);
        indicators.addView(ageBadge);
        if(days>3){
            indicators.addView(new View(this),width(8,1));
            indicators.addView(pill("דחוף לאיסוף",R.color.item_red_container,R.color.item_red));
        }
        add(panel,indicators);
        if(g.plan!=0){
            gap(panel,8);
            add(panel,type(PickupDates.untilLabel(g.plan),R.style.Text_Label,R.color.primary_text));
        }
        gap(panel,14);
        LinearLayout controls=horizontal();
        Button details=button("הצג חבילות",false,()->pickupPopup(g));
        controls.addView(details,new LinearLayout.LayoutParams(0,dp(48),1));
        controls.addView(new View(this),width(8,1));
        Button when=button("מתי אאסוף",true,()->choosePickupPlan(g));
        controls.addView(when,new LinearLayout.LayoutParams(0,dp(48),1));
        add(panel,controls);
        panel.setOnClickListener(v->pickupPopup(g));
        add(content,panel);
    }
    private void choosePickupPlan(PickupGroup g){
        String[] options={"היום","מחר","מחרתיים"};
        AlertDialog.Builder builder=new AlertDialog.Builder(this)
            .setTitle("מתי אאסוף מ-"+g.title+"?")
            .setItems(options,(d,which)->{
                long day=PickupDates.addDays(which);
                try(ParcelDb db=new ParcelDb(this)){db.setPickupPlan(g.key,day);}
                ParcelNotifications.schedule(this);
                Toast.makeText(this,"האיסוף תוכנן: "+options[which],Toast.LENGTH_SHORT).show();
                refresh();
            }).setNegativeButton("ביטול",null);
        if(g.plan!=0)builder.setNeutralButton("בטל תכנון",(d,which)->{
            try(ParcelDb db=new ParcelDb(this)){db.clearPickupPlan(g.key);}
            ParcelNotifications.schedule(this);
            refresh();
        });
        builder.show();
    }
    private void pickupPopup(PickupGroup group){
        ScrollView scroll=new ScrollView(this);
        LinearLayout stack=vertical();
        stack.setPadding(dp(14),dp(10),dp(14),dp(12));
        add(stack,type(group.parcels.size()==1?"חבילה אחת לאיסוף":group.parcels.size()+" חבילות לאיסוף",R.style.Text_Subtitle,R.color.primary_text));
        gap(stack,12);
        final AlertDialog[] dialogRef=new AlertDialog[1];
        int number=1;
        for(ParcelDb.Parcel p:group.parcels){
            LinearLayout item=card();
            add(item,type("חבילה "+number++,R.style.Text_Subtitle,R.color.on_surface));
            String shelf=PickupPlace.shelf(p.body);
            if(!shelf.isEmpty()){gap(item,6);add(item,body(shelf));}
            String pin=PickupPlace.compactCode(p.body,p.code);
            if(!pin.isEmpty()){
                gap(item,8);
                TextView code=pill("קוד איסוף: "+pin,R.color.item_amber_container,R.color.item_amber);
                code.setGravity(Gravity.CENTER_VERTICAL);
                code.setMinHeight(dp(48));code.setOnClickListener(v->copy(pin));
                add(item,code);
            }
            if(!p.tracking.isEmpty()){
                gap(item,6);
                add(item,type("מספר מעקב: "+p.tracking,R.style.Text_BodySmall,R.color.on_surface_variant));
            }
            if(shelf.isEmpty() && pin.isEmpty() && p.tracking.isEmpty()){
                add(item,type("פרטי האיסוף זמינים בהודעה המקורית.",R.style.Text_BodySmall,R.color.on_surface_variant));
            }
            gap(item,12);
            LinearLayout actions=horizontal();
            Button original=button("הודעה מקורית",false,()->{
                if(dialogRef[0]!=null)dialogRef[0].dismiss();
                detail(p.id);
            });
            actions.addView(original,new LinearLayout.LayoutParams(0,dp(48),1));
            actions.addView(new View(this),width(8,1));
            Button collected=button("נאספה",true,()->{
                if(dialogRef[0]!=null)dialogRef[0].dismiss();
                setState(p.id,SmsParser.COLLECTED);
            });
            actions.addView(collected,new LinearLayout.LayoutParams(0,dp(48),1));
            add(item,actions);
            add(stack,item);gap(stack,12);
        }
        scroll.addView(stack);
        dialogRef[0]=new AlertDialog.Builder(this).setTitle(group.title)
            .setView(scroll)
            .setPositiveButton("סגור",null)
            .setNeutralButton("מתי אאסוף",(d,which)->choosePickupPlan(group))
            .create();
        dialogRef[0].show();
    }
    private void parcelCard(ParcelDb.Parcel p,boolean action){
        LinearLayout card=card();
        LinearLayout first=horizontal();
        int ic=p.state==SmsParser.COURIER?R.drawable.ic_truck:p.state==SmsParser.READY?R.drawable.ic_box:p.state==SmsParser.DELIVERED?R.drawable.ic_check:R.drawable.ic_history;
        int fg=p.state==SmsParser.COURIER?R.color.item_blue:p.state==SmsParser.READY?R.color.item_orange:p.state==SmsParser.DELIVERED?R.color.item_green:R.color.item_violet;
        int bg=p.state==SmsParser.COURIER?R.color.item_blue_container:p.state==SmsParser.READY?R.color.item_orange_container:p.state==SmsParser.DELIVERED?R.color.item_green_container:R.color.item_violet_container;
        ImageView leading=icon(ic,fg,34);leading.setBackground(round(bg,14));first.addView(leading,width(48,48));
        LinearLayout info=vertical();info.setPadding(dp(12),0,dp(8),0);
        String statusLabel=SmsParser.label(p.state);
        if((p.state==SmsParser.READY&&!activeReady(p))||(p.state==SmsParser.COURIER&&!activeCourier(p)))statusLabel+=" · ישנה";
        add(info,type(statusLabel,R.style.Text_Subtitle,R.color.on_surface));
        add(info,type(p.location.isEmpty()?safeSender(p.sender):p.location,R.style.Text_BodySmall,R.color.on_surface_variant));
        first.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        first.addView(pill(dateFormat.format(new Date(p.updated)),R.color.surface_variant,R.color.on_surface_variant));
        add(card,first);
        gap(card,10);
        if(!p.location.isEmpty()&&!p.sender.isEmpty()) add(card,type(p.sender,R.style.Text_Caption,R.color.on_surface_variant));
        if(!p.tracking.isEmpty()){
            gap(card,5);add(card,type("מעקב: "+p.tracking,R.style.Text_Caption,R.color.on_surface_variant));
        }
        if(!p.code.isEmpty()){
            gap(card,6);
            TextView code=pill("קוד איסוף: "+p.code,R.color.item_amber_container,R.color.item_amber);
            code.setGravity(Gravity.CENTER_VERTICAL);code.setMinHeight(dp(42));
            code.setOnClickListener(v->copy(p.code));
            add(card,code);
        }
        gap(card,12);
        LinearLayout actions=horizontal();
        Button details=button("פרטי ההודעה",false,()->detail(p.id));
        actions.addView(details,new LinearLayout.LayoutParams(0,dp(48),1));
        if(action&&p.state==SmsParser.READY){
            View sp=new View(this);actions.addView(sp,width(8,1));
            Button picked=button("נאספה",true,()->setState(p.id,SmsParser.COLLECTED));
            actions.addView(picked,new LinearLayout.LayoutParams(0,dp(48),1));
        }
        add(card,actions);add(content,card);
    }
    private String safeSender(String sender){return sender==null||sender.isEmpty()?"משלוח ללא שם שולח":sender;}
    private void history(List<ParcelDb.Parcel> list){
        add(content,type("נאספו, נמסרו ועדכונים נוספים",R.style.Text_Subtitle,R.color.primary_text));gap(content,12);
        boolean any=false;
        for(ParcelDb.Parcel p:list){
            if(p.state==SmsParser.COLLECTED||p.state==SmsParser.DELIVERED||p.state==SmsParser.RETURNED ||
               (p.state==SmsParser.READY&&!activeReady(p)) || (p.state==SmsParser.COURIER&&!activeCourier(p))){
                parcelCard(p,false);gap(content,10);any=true;
            }
        }
        if(!any)empty("עוד אין היסטוריה","אישורי מסירה וחבילות שסימנת שנאספו יופיעו כאן.",R.drawable.ic_history);
    }
    private void settings(List<ParcelDb.Parcel> list){
        SharedPreferences prefs=getSharedPreferences(ParcelScanner.PREF,MODE_PRIVATE);
        LinearLayout permissions=card();add(permissions,type("הרשאות ואבטחה",R.style.Text_Title,R.color.on_surface));gap(permissions,8);
        add(permissions,body(ParcelScanner.canRead(this)?"גישה ל-SMS: פעילה":"גישה ל-SMS: חסומה"));
        add(permissions,type("הודעות נשמרות בבסיס נתונים מקומי בלבד. אין גישה לאינטרנט ואין סנכרון חיצוני.",R.style.Text_BodySmall,R.color.on_surface_variant));gap(permissions,12);
        add(permissions,button("ניהול הרשאות Android",false,this::openAppSettings));add(content,permissions);gap(content,12);
        LinearLayout reminders=card();add(reminders,type("תזכורות איסוף",R.style.Text_Title,R.color.on_surface));
        gap(reminders,10);
        Switch toggle=new Switch(this);
        toggle.setText("הפעל תזכורות לאיסוף");
        toggle.setTextColor(color(R.color.on_surface));
        toggle.setMinHeight(dp(48));
        toggle.setChecked(prefs.getBoolean("reminders",true));
        toggle.setOnCheckedChangeListener((v,checked)->{
            prefs.edit().putBoolean("reminders",checked).apply();
            ParcelNotifications.schedule(this);
            Toast.makeText(this,checked?"התזכורות הופעלו":"התזכורות כובו",Toast.LENGTH_SHORT).show();
        });
        add(reminders,toggle);
        gap(reminders,14);
        add(reminders,type("מתי להתריע?",R.style.Text_Subtitle,R.color.on_surface));
        gap(reminders,8);
        Button timeButton=button("שעה נבחרת: "+ReminderTime.label(this)+"  ·  שינוי שעה",false,()->{
            int hour=ReminderTime.hour(this);
            int minute=ReminderTime.minute(this);
            android.app.TimePickerDialog picker=new android.app.TimePickerDialog(
                this,(view,h,mn)->{
                    ReminderTime.save(this,h,mn);
                    ParcelNotifications.schedule(this);
                    Toast.makeText(this,"שעת ההתראה עודכנה ל-"+ReminderTime.label(this),Toast.LENGTH_SHORT).show();
                    refresh();
                },hour,minute,true);
            picker.setTitle("בחר שעת התראה");
            picker.show();
        });
        timeButton.setContentDescription("שנה שעת תזכורות, השעה הנוכחית "+ReminderTime.label(this));
        add(reminders,timeButton);
        gap(reminders,10);
        add(reminders,type("בחבילות עם תכנון: ההתראה תתחיל ביום שבחרת, בשעה שהגדרת, ותמשיך מדי יום עד האיסוף. בחבילות ללא תכנון: תזכורת יומית בשעה זו. אם תכננת איסוף להיום והשעה כבר חלפה, תישלח תזכורת בקרוב.",R.style.Text_BodySmall,R.color.on_surface_variant));
        add(content,reminders);gap(content,12);
        LinearLayout scan=card();add(scan,type("היקף סריקה היסטורית",R.style.Text_Title,R.color.on_surface));gap(scan,8);
        add(scan,type("בחר טווח לסריקה ולשמירה באפליקציה. הודעות ישנות יוסרו מהאפליקציה בלבד, לא מתיבת ה-SMS שלך.",R.style.Text_BodySmall,R.color.on_surface_variant));gap(scan,12);
        LinearLayout options=horizontal();
        final int[] days={7,14,30};String[] names={"שבוע","שבועיים","חודש"};
        for(int i=0;i<3;i++){
            final int n=days[i];boolean selected=n==prefs.getInt("lookback_days",14);
            TextView opt=pill(names[i],selected?R.color.primary_container:R.color.surface_variant,selected?R.color.primary_text:R.color.on_surface_variant);
            opt.setMinHeight(dp(48));opt.setGravity(Gravity.CENTER);
            opt.setOnClickListener(v->{prefs.edit().putInt("lookback_days",n).apply();scanNow(true);});
            options.addView(opt,new LinearLayout.LayoutParams(0,dp(48),1));
            if(i<2)options.addView(new View(this),width(8,1));
        }
        add(scan,options);gap(scan,12);add(scan,button("סריקת כל ההודעות בטווח שנבחר",true,()->scanNow(true)));
        add(scan,type(lastScanInfo(),R.style.Text_Caption,R.color.on_surface_variant));
        add(content,scan);gap(content,12);
        LinearLayout about=card();add(about,type("מידע חשוב",R.style.Text_Title,R.color.on_surface));gap(about,8);
        add(about,body("זיהוי ההודעות מבוסס על טקסט, ולכן ייתכנו משלוחים שלא זוהו או קיבוצים לא מושלמים. המסך הראשי מציג רק חבילות לאיסוף; משלוחים שנאספו או נמסרו עוברים להיסטוריה.  כדי למנוע סימון שגוי, חבילה מסומנת כנאספה רק בלחיצה שלך או לפי אישור מסירה מפורש."));
        add(content,about);
    }
    private String lastScanInfo(){
        long t=getSharedPreferences(ParcelScanner.PREF,MODE_PRIVATE).getLong("last_scan",0);
        return t==0?"עדיין לא בוצעה סריקה":"סריקה אחרונה: "+dateFormat.format(new Date(t));
    }
    private void empty(String title,String description,int iconId){
        LinearLayout blank=vertical();blank.setGravity(Gravity.CENTER);
        blank.setPadding(dp(20),dp(30),dp(20),dp(28));blank.setBackgroundResource(R.drawable.kit_card);
        ImageView graphic=icon(iconId,R.color.item_green,56);graphic.setBackground(round(R.color.item_green_container,24));
        blank.addView(graphic,width(76,76));gap(blank,14);
        TextView heading=type(title,R.style.Text_Title,R.color.on_surface);heading.setGravity(Gravity.CENTER);add(blank,heading);gap(blank,6);
        TextView desc=type(description,R.style.Text_BodySmall,R.color.on_surface_variant);desc.setGravity(Gravity.CENTER);add(blank,desc);
        add(content,blank);
    }
    private void detail(long id){
        try(ParcelDb db=new ParcelDb(this)){
            ParcelDb.Parcel p=db.get(id);if(p==null)return;
            List<String[]> timeline=db.events(id);
            StringBuilder msg=new StringBuilder();
            msg.append("סטטוס: ").append(SmsParser.label(p.state)).append("\n");
            if(!p.location.isEmpty())msg.append("מיקום: ").append(p.location).append("\n");
            if(!p.tracking.isEmpty())msg.append("מספר מעקב: ").append(p.tracking).append("\n");
            if(!p.code.isEmpty())msg.append("קוד איסוף: ").append(p.code).append("\n");
            msg.append("\n");
            for(String[] ev:timeline){
                msg.append(dateFormat.format(new Date(Long.parseLong(ev[2])))).append(" · ").append(SmsParser.label(Integer.parseInt(ev[3]))).append("\n");
                msg.append(ev[1]).append("\n\n");
            }
            AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(safeSender(p.sender))
                .setMessage(msg.toString()).setPositiveButton("סגור",(d,w)->{});
            if(p.state==SmsParser.READY) dialog.setNeutralButton("סמן כנאספה",(d,w)->setState(id,SmsParser.COLLECTED));
            else if(p.state==SmsParser.COLLECTED)dialog.setNeutralButton("החזר לאיסוף",(d,w)->setState(id,SmsParser.READY));
            if(!p.code.isEmpty())dialog.setNegativeButton("העתק קוד",(d,w)->copy(p.code));
            dialog.show();
        }
    }
    private void setState(long id,int state){
        try(ParcelDb db=new ParcelDb(this)){
            ParcelDb.Parcel p=db.get(id);
            String key=p==null?"":PickupPlace.key(p);
            db.setState(id,state);
            if(state==SmsParser.COLLECTED&&!key.isEmpty()){
                boolean hasMore=false;
                for(ParcelDb.Parcel other:db.list())if(other.state==SmsParser.READY&&PickupPlace.key(other).equals(key)){hasMore=true;break;}
                if(!hasMore)db.clearPickupPlan(key);
            }
        }
        ParcelNotifications.schedule(this);
        Toast.makeText(this,state==SmsParser.COLLECTED?"החבילה סומנה כנאספה":"החבילה הוחזרה לרשימת האיסוף",Toast.LENGTH_SHORT).show();
        refresh();
    }
    private void copy(String text){
        ClipboardManager c=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
        if(c!=null)c.setPrimaryClip(ClipData.newPlainText("Pickup code",text));
        Toast.makeText(this,"הקוד הועתק",Toast.LENGTH_SHORT).show();
    }
    private void requestAccess(){
        ArrayList<String> requests=new ArrayList<>();
        if(Build.VERSION.SDK_INT>=23){
            if(checkSelfPermission(Manifest.permission.READ_SMS)!=PackageManager.PERMISSION_GRANTED)requests.add(Manifest.permission.READ_SMS);
            if(checkSelfPermission(Manifest.permission.RECEIVE_SMS)!=PackageManager.PERMISSION_GRANTED)requests.add(Manifest.permission.RECEIVE_SMS);
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requests.add(Manifest.permission.POST_NOTIFICATIONS);
            if(!requests.isEmpty()){requestPermissions(requests.toArray(new String[0]),REQUEST_PERMISSIONS);return;}
        }
        scanNow(true);
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results){
        super.onRequestPermissionsResult(requestCode,permissions,results);
        if(requestCode==REQUEST_PERMISSIONS){
            if(ParcelScanner.canRead(this)){scanNow(true);}else{
                new AlertDialog.Builder(this).setTitle("גישה ל-SMS לא אושרה")
                    .setMessage("ללא גישה להודעות אין אפשרות לזהות חבילות. אפשר להפעיל את ההרשאה בהגדרות Android.")
                    .setNegativeButton("סגור",null).setPositiveButton("הגדרות", (d,w)->openAppSettings()).show();
            }
            refresh();
        }
    }
    private void openAppSettings(){
        Intent i=new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()));
        startActivity(i);
    }
    private void scanNow(boolean full){
        if(scanning||!ParcelScanner.canRead(this)){refresh();return;}
        scanning=true;scanMessage="סורק הודעות...";refresh();
        new Thread(()->{
            ParcelScanner.ScanResult r=ParcelScanner.scan(getApplicationContext(),full,true);
            runOnUiThread(()->{
                scanning=false;matches=r.matched;
                scanMessage=r.error.isEmpty()?"נסרקו "+r.inspected+" הודעות • זוהו "+r.matched+" עדכוני משלוח":r.error;
                ParcelNotifications.schedule(this);refresh();
            });
        },"parcel-scan").start();
    }
}