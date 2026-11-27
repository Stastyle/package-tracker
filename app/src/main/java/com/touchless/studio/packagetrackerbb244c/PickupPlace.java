package com.touchless.studio.packagetrackerbb244c;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Stable, offline location labels and pickup details parsed from the owner's SMS. */
public final class PickupPlace {
    private PickupPlace(){}
    private static String capture(String text, String expression){
        if(text==null)return "";
        Matcher m=Pattern.compile(expression,Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE).matcher(text);
        return m.find()?m.group(1).trim():"";
    }
    private static String clean(String s){
        return s==null?"":s.replaceAll("[\\r\\n]+"," ").replaceAll("[\\u200e\\u200f]","")
            .replaceAll("^[\\s,:–\\-]+|[\\s,:–\\-]+$","").replaceAll("\\s+"," ").trim();
    }
    public static String merchant(ParcelDb.Parcel p){
        return merchant(p.location,p.body,p.sender);
    }
    public static String merchant(String location,String body,String sender){
        String full=clean((location==null?"":location)+"\n"+(body==null?"":body));
        // Use the real collection store instead of the delivery company's name.
        String name=capture(full,"(?:בתוך\\s+(?:החנות|בית\\s+העסק)|בחנות|בבית\\s+העסק|בסניף\\s+של)\\s*[:\\-]?\\s*([^,\\n.;:]{2,50})");
        if(name.isEmpty())name=capture(full,"(?:שם\\s+(?:בית\\s+העסק|החנות|נקודת\\s+האיסוף)|נקודת\\s+(?:איסוף|מסירה)\\s*[:\\-])\\s*([^,\\n.;:]{2,50})");
        if(name.isEmpty() && Pattern.compile("(?iu)(?:ג[\\x27׳\\x22\\.]?\\s*סנטר|G\\s*center)").matcher(full).find())name="ג׳ סנטר";
        if(name.isEmpty())name=capture(location,"^([^,\\d]{3,35})(?:\\s*[,\\-]|$)");
        if(!name.isEmpty()){
            name=clean(name).replaceAll("(?iu)^(?:ב|ל)?(?:חנות|סניף|מרכז\\s+חלוקה)\\s+","");
            if(name.matches("(?iu).*(?:רחוב|רח'|שד(?:רה)?|street|כתובת|רח׳|דרך\\s+ה|בשדרות).*")||name.matches(".*\\d.*")||
                name.matches("(?iu)^(?:אצל|שירותי|נמצא|שהוזנה|שסופקה|שסיפקת|בעת\u0020ההזמנה|במועד\u0020ההזמנה|הממוקמת|הממוקם).*") || name.matches("(?iu).*(?:בעת\u0020ההזמנה|במועד\u0020ההזמנה|מועד\u0020הרכישה).*"))name="";
        }
        if(name.isEmpty()){
            String s=sender==null?"":sender.trim();
            // Better a known sender than inventing a local shop.
            if(s.matches("(?iu)^(parcelhome|hfd|israel_post|israelpost|boxit|exelot|dhl|ups|fedex|cheetah)$"))
                return "נקודת איסוף · "+s;
            return s.isEmpty()?"נקודת איסוף":"נקודת איסוף · "+s;
        }
        String city=capture(location,"(?:,|\\s)\\s*(יבנה|ראשון\\s+לציון|תל\\s+אביב|רחובות|אשדוד|אשקלון|פתח\\s+תקווה|נס\\s+ציונה|חולון|בת\\s+ים|גדרה|רמלה|לוד|באר\\s+שבע|ירושלים|חיפה|נתניה|הרצליה|רעננה|כפר\\s+סבא)(?:\\s*[,\\n]|\\b)");
        if(city.isEmpty())city=capture(body,"\\b(יבנה|רחובות|אשדוד|אשקלון|גדרה|רמלה|לוד)\\b");
        if(!city.isEmpty()&&!name.contains(city))name+=" "+city;
        return clean(name);
    }
    public static String key(ParcelDb.Parcel p){
        return key(p.location,p.body,p.sender);
    }
    public static String key(String location,String body,String sender){
        String normalizedAddress=location==null?"":location.replaceAll("(?iu),?\\s*(?:במעבר|מעבר|מדף|במדף|שורה|ארונית|לוקר|תא)\\s*(?:מספר)?\\s*[:\\-]?\\s*\\d+.*$","");
        String loc=SmsParser.normalizeLocation(normalizedAddress);
        String merchant=SmsParser.normalizeLocation(merchant(location,body,sender));
        if(loc.isEmpty())return "merchant:"+merchant;
        return "place:"+loc; // Two branches of the same chain must not merge.
    }
    public static String compactCode(String body,String raw){
        String pin=capture(body,"(?:קוד\\s+אימות|מספר\\s+אימות|סיסמת\\s+איסוף|verification\\s+code)\\s*[:#\\-]?\\s*(\\d{2,8})\\b");
        if(!pin.isEmpty())return pin;
        if(raw!=null && raw.matches("\\d+(?:-\\d+){3,}")){
            String[] a=raw.split("-");return a[a.length-1];
        }
        return raw==null?"":raw; // Never truncate an unrelated four-digit PIN.
    }
    public static String shelf(String body){
        String locker=capture(body,"(?:מספר\\s+ארונית|ארונית\\s*מספר|תא\\s*מספר|לוקר\\s*מספר)\\s*[:#\\-]?\\s*(\\d+)");
        String shelf=capture(body,"(?:מספר\\s+מדף|מדף\\s*מספר|שורה)\\s*[:#\\-]?\\s*([\\p{L}\\d\\-]+)");
        String part=capture(body,"(?:מספר\\s+חבילה|מס(?:פר)?\\s*פריט)\\s*[:#\\-]?\\s*([\\p{L}\\d\\-]+)");
        String aisle=capture(body,"(?:מעבר|aisle)\\s*(?:מספר)?\\s*[:#\\-]?\\s*([\\p{L}\\d\\-]+)");
        String center=capture(body,"(?<![\\p{L}\\d])((?:ג|G)\\s*[-\\x27׳]?\\s*\\d{1,5})(?!\\d)");
        StringBuilder s=new StringBuilder();
        if(!center.isEmpty())s.append("מספר חבילה: ").append(center.trim());
        if(!locker.isEmpty())append(s,"ארונית "+locker);
        if(!shelf.isEmpty())append(s,"מדף/שורה "+shelf);
        if(!aisle.isEmpty())append(s,"מעבר "+aisle);
        if(!part.isEmpty() && !part.equals(center))append(s,"חבילה "+part);
        return s.toString();
    }
    private static void append(StringBuilder s,String text){
        if(s.length()>0)s.append(" · ");
        s.append(text);
    }
}
