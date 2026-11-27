package com.touchless.studio.packagetrackerbb244c;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SmsParser {
    public static final int UNKNOWN=0, READY=1, COURIER=2, DELIVERED=3, TRANSIT=4, RETURNED=5, COLLECTED=6;
    public static final class Result {
        public final int state;
        public final String tracking, location, pickupCode;
        public final int confidence;
        Result(int s,String t,String l,String c,int confidence) {
            state=s; tracking=t; location=l; pickupCode=c; this.confidence=confidence;
        }
    }
    private SmsParser() {}
    private static boolean has(String s,String regex) {
        return Pattern.compile(regex,Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE).matcher(s).find();
    }
    private static String extract(String body,String pattern) {
        Matcher m=Pattern.compile(pattern,Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE).matcher(body);
        if (!m.find()) return "";
        return m.group(1).trim();
    }
    public static Result parse(String text,String sender) {
        if(text==null) return null;
        String body=text.replace('\u00a0',' ').replace('\u200f',' ').replace('\u200e',' ').trim();
        if(body.length()<12) return null;
        String b=body.toLowerCase(Locale.ROOT);
        String s=sender==null?"":sender.toLowerCase(Locale.ROOT);
        boolean parcel=has(b,"חביל|משלוח|הזמנ|פריט|דואר|איסוף|לוקר|נקודת מסירה|שליח|parcel|package|shipment|delivery|delivered|pickup|pick.up|boxit|hfd|צ'יטה|ציטה|תפוז|דואר ישראל|fedex|dhl|ups|דיליברי");
        boolean senderParcel=has(s,"israelpost|hfd|boxit|cheetah|dhl|ups|fedex|exelot|cargo|delivery|mail|ship|post|דואר|שליח");
        if(!parcel && !senderParcel) return null;
        boolean negativeDelivery=has(b,"לא נמסר|טרם נמסר|לא הצליח.*למסור|ניסיון מסירה|מסירה נכשלה|failed delivery|delivery attempt|not delivered");
        boolean ready=has(b,"מוכנ[הים]*\\s+לאיסוף|זמינ[הים]*\\s+לאיסוף|ממתינ[הים]*\\s+(?:לך|עבורך|לאיסוף|בסניף|בנקודת)|נא\\s+לאסוף|יש לאסוף|ניתן\\s+לאסוף|לאיסוף\\s+(?:מ|ב|כ)|הגיע[ה]?\\s+(?:לנקודת|לסניף|ללוקר|למרכז המסירה|למרכז חלוקה)|נמסר[ה]?\\s+(?:לנקודת\\s+(?:איסוף|מסירה)|לסניף|ללוקר)|החבילה\\s+נמסרה\\s+לנקודת\\s+(?:איסוף|מסירה)|ready for (?:pick.?up|collection)|available for (?:pick.?up|collection)|awaiting collection|collect your parcel|לאסוף את");
        boolean delivered=!negativeDelivery && has(b,"נמסר[ה]?\\s+(?:בהצלחה|לנמען|אליך|לידיך|לכתובת|ללקוח|בבית|בפתח)|החבילה\\s+נמסרה|המשלוח\\s+נמסר|ההזמנה\\s+נמסרה|השליח\\s+מסר|הושאר[ה]?\\s+(?:ליד|בפתח|בכניסה|בארון|בדלת|אצל|בחצר)|delivered(?: successfully| to you| at your| at the door)?\\b|package has been delivered");
        boolean courier=has(b,"שליח.*(?:היום|בדרך|יגיע|מגיע|עתיד|לקראתך|בקרוב)|(?:היום|בדרך).*שליח|בדרך\\s+אליך|out for delivery|courier.*today|delivery scheduled for today|נמצא\\s+בחלוקה");
        boolean returned=has(b,"הוחזר[ה]?\\s+לשולח|החזרה\\s+לשולח|returned to sender|לא נאספ[ה]?\\s+ו.*הוחזר");
        boolean transit=has(b,"בדרך\\s+(?:אליך|לארץ|לישראל)|בדרכו\\s+(?:לארץ|לישראל|אליך)|נשלח[ה]?\\s+(?:אליך|אליכם)|יצא[ה]?\\s+לדרך|נמצא\\s+בדרך|in transit|on the way|shipped|נשלחה\\s+החבילה");
        int state=UNKNOWN;
        if(returned)state=RETURNED;
        else if(ready)state=READY; // "Delivered to pickup point" is not home delivery
        else if(delivered)state=DELIVERED;
        else if(courier)state=COURIER;
        else if(transit)state=TRANSIT;
        if(state==UNKNOWN)return null;
        String tracking=extract(body,"(?:משלוח\\s*(?:מספר|מס')|מספר\\s*(?:משלוח|מעקב|חבילה|פריט|הזמנה)|מס'\\s*(?:משלוח|מעקב)|tracking\\s*(?:number|no\\.?|id)?|shipment\\s*(?:number|no\\.?|id)?|מספר\\s+דואר)\\s*[:#\\-]?\\s*([A-Za-z0-9][A-Za-z0-9\\-]{5,29})");
        if(tracking.length()<6)tracking="";
        if(tracking.isEmpty())tracking=extract(body,"(?:משלוח|פריט)\\s+([A-Za-z]{2}\\d{7,}[A-Za-z0-9]{0,5})\\b");
        String location=extract(body,"(?:נקודת\\s+(?:איסוף|מסירה|חלוקה)|כתובת(?:\\s+האיסוף)?|בכתובת|בסניף|סניף|בית\\s+העסק|חנות|לוקר|מרכז\\s+מסירה|אצל\\s+בית\\s+העסק)\\s*[:\\-–]?\\s*([^\\n\\r.;]{3,95})");
        location=cleanLocation(location);
        String code=extract(body,"(?:קוד\\s*(?:איסוף|מסירה|פתיחה|לוקר)?|סיסמ[הת]|pickup\\s*(?:code|pin)|pin\\s*code)\\s*[:#\\-]?\\s*([A-Za-z0-9][A-Za-z0-9\\-]{3,27})");
        if(code.length()>0 && !code.matches(".*\\d.*"))code="";
        int confidence=(ready||delivered||courier||returned)?3:2;
        return new Result(state,tracking,location,code,confidence);
    }
    private static String cleanLocation(String input){
        if(input==null)return "";
        String r=input.replaceAll("(?iu)\\s*(?:קוד\\s*(?:איסוף|מסירה)?|מספר\\s*(?:הזמנה|מעקב)|לפרטים|לפרטים נוספים|שעות פתיחה|לשעות|למיקום|עד\\s+לתאריך|להצגת|נא\\s+להגיע|https?://|לחצו|בקישור|החבילה|אפשר\\s+לאסוף|ניתן\\s+לאסוף|תודה|פרטים נוספים).*","").replaceAll("^[\\s,:\\-–]+|[\\s,:\\-–]+$","").replaceAll("\\s+"," ").trim();
        if(r.length()>58)r=r.substring(0,58).trim();
        if(r.length()<3 || has(r,"^\\d{1,2}$") || has(r,"^(שהוזנה|שהזנת|שלך|של הלקוח|במערכת|בעת ההזמנה|המשלוח|הזמנה|האספקה)"))return "";
        return r;
    }
    public static String normalizeLocation(String s){
        if(s==null)return "";
        return s.toLowerCase(Locale.ROOT).replaceAll("(?iu)\\b(?:רחוב|רח'|street|st\\.)\\s*","").replaceAll("[\\u0591-\\u05C7]","").replaceAll("[^\\p{L}\\p{N}]","").trim();
    }
    public static boolean courierToday(int state,String message,long receivedAt){
        if(state!=COURIER || PickupDates.ageDays(receivedAt)!=0)return false;
        String lower=message==null?"":message.toLowerCase(Locale.ROOT);
        // A message about *tomorrow* does not mean a delivery is expected today.
        return !has(lower,"(?:^|\\W)מחר(?:\\W|$)|tomorrow|מחרתיים");
    }
    public static String label(int state) {
        switch(state){
            case READY:return "ממתינה לאיסוף";
            case COURIER:return "שליח בדרך";
            case DELIVERED:return "נמסרה";
            case TRANSIT:return "בדרך";
            case RETURNED:return "הוחזרה לשולח";
            case COLLECTED:return "נאספה";
            default:return "לבדיקה";
        }
    }
}