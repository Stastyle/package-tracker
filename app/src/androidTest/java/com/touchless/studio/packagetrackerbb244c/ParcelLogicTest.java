package com.touchless.studio.packagetrackerbb244c;

import org.junit.Test;
import static org.junit.Assert.*;

public class ParcelLogicTest {

    @Test public void parcelHomeDifferentTrackingCodes(){
        SmsParser.Result a=SmsParser.parse("יש לך חבילה הגיעה ל-Parcel Home, נא לאסוף את החבילה. קוד איסוף:18-6-1222-37\nכתובת: רח׳ האורגים 4, יבנה, בתוך החנות זול סטוק\nמשלוח מספר:PH8004240102", "ParcelHome");
        SmsParser.Result b=SmsParser.parse("החבילה ממתינה לאיסוף ב-Parcel Home. קוד איסוף:5-4-4497-00\nכתובת: רח׳ האורגים 4, יבנה, בתוך החנות זול סטוק\nמשלוח מספר:PH8004214497","ParcelHome");
        assertNotNull(a);assertNotNull(b);
        assertEquals("PH8004240102",a.tracking);
        assertEquals("PH8004214497",b.tracking);
        assertEquals("18-6-1222-37",a.pickupCode);
        assertNotEquals(a.tracking,b.tracking);
    }

    @Test public void orderAddressIsNotPickupPoint(){
        SmsParser.Result r=SmsParser.parse("החבילה מוכנה לאיסוף. כתובת שהוזנה בעת ההזמנה: דרך האורן 20, יבנה","ExampleDelivery");
        assertNotNull(r);
        assertEquals("",r.location);
    }
    @Test public void differentStoreLocationIsNotCode(){
        SmsParser.Result r=SmsParser.parse("נא לאסוף את החבילה בבית העסק זול סטוק, יבנה. קוד איסוף: 87432","HFD");
        assertNotNull(r);assertTrue(r.location.contains("זול סטוק"));
    }
    @Test public void readySmsHasPickupLocationAndCode(){
        SmsParser.Result r=SmsParser.parse("שלום, החבילה שלך מוכנה לאיסוף. נקודת איסוף: סופר יהודה הרצל 12, תל אביב. קוד איסוף: 445512","HFD");
        assertNotNull(r);
        assertEquals(SmsParser.READY,r.state);
        assertTrue(r.location.contains("סופר יהודה"));
        assertEquals("445512",r.pickupCode);
    }
    @Test public void courierToday(){
        SmsParser.Result r=SmsParser.parse("השליח יגיע היום בין 12:00 ל-17:00 עם המשלוח שלך","Delivers");
        assertNotNull(r);
        assertEquals(SmsParser.COURIER,r.state);
    }
    @Test public void deliveredIsNotReady(){
        SmsParser.Result r=SmsParser.parse("החבילה שלך נמסרה בהצלחה ליד הדלת. תודה","DHL");
        assertNotNull(r);assertEquals(SmsParser.DELIVERED,r.state);
    }
    @Test public void deliveredToPickupPointIsReady(){
        SmsParser.Result r=SmsParser.parse("החבילה נמסרה לנקודת איסוף: מכולת סמדר רחוב הרצל 7","Boxit");
        assertNotNull(r);assertEquals(SmsParser.READY,r.state);
    }
    @Test public void unrelatedAuthCodeIsIgnored(){
        assertNull(SmsParser.parse("קוד האימות שלך בכניסה לאתר הוא 519228","AUTH"));
    }
    @Test public void unsuccessfulDeliveryIsNotCompleted(){
        assertNull(SmsParser.parse("המשלוח לא נמסר. ניסיון מסירה נכשל היום.","HFD"));
    }
    @Test public void normalizeAddresses(){
        assertEquals(SmsParser.normalizeLocation("רחוב הרצל 12, יבנה"),SmsParser.normalizeLocation("הרצל 12 יבנה"));
    }
    @Test public void collectedCannotRegress(){
        assertEquals(SmsParser.COLLECTED,ParcelDb.nextState(SmsParser.COLLECTED,SmsParser.READY,100,200));
        assertEquals(SmsParser.DELIVERED,ParcelDb.nextState(SmsParser.COURIER,SmsParser.DELIVERED,100,200));
        assertEquals(SmsParser.READY,ParcelDb.nextState(SmsParser.READY,SmsParser.TRANSIT,100,200));
    }

    @Test public void merchantIsStoreNotShippingCompany(){
        String text="יש לך חבילה ממתינה לאיסוף. קוד איסוף:18-6-1222-37\nכתובת: רח׳ האורגים 4, יבנה, בתוך החנות זול סטוק, במעבר 6";
        assertEquals("זול סטוק יבנה",PickupPlace.merchant("רח׳ האורגים 4, יבנה, בתוך החנות זול סטוק, במעבר 6",text,"ParcelHome"));
    }
    @Test public void avoidOrderAddressAsStore(){
        String text="המשלוח שלך ממתין לאיסוף. כתובת שסופקה במועד ההזמנה: רחוב הרצל 3";
        String name=PickupPlace.merchant("שסופקה במועד ההזמנה",text,"payngo");
        assertFalse(name.contains("שסופקה"));
        assertTrue(name.contains("payngo"));
    }
    @Test public void conciseTwoDigitPickupCodeAndShelf(){
        String text="קוד איסוף:18-6-1222-37\n1.מספר ארונית:18\n2.מספר מדף:6\n3.מספר חבילה:1222\n4.קוד אימות:37";
        assertEquals("37",PickupPlace.compactCode(text,"18-6-1222-37"));
        assertTrue(PickupPlace.shelf(text).contains("ארונית 18"));
        assertTrue(PickupPlace.shelf(text).contains("חבילה 1222"));
    }
    @Test public void doNotTruncateUnrelatedPickupPin(){
        assertEquals("87432",PickupPlace.compactCode("קוד איסוף: 87432","87432"));
    }
    @Test public void sameLocationUsesSameKeyButOtherBranchDoesNot(){
        String first=PickupPlace.key("רח׳ האורגים 4, יבנה, בתוך החנות זול סטוק","חבילה לאיסוף","HFD");
        String second=PickupPlace.key("רח׳ האורגים 4, יבנה, בתוך החנות זול סטוק","משלוח לאיסוף","ParcelHome");
        String different=PickupPlace.key("רח׳ האורגים 8, יבנה, בתוך החנות זול סטוק","חבילה לאיסוף","HFD");
        assertEquals(first,second);
        assertNotEquals(first,different);
    }
    @Test public void oldestPickupUrgencyAfterThreeDays(){
        long today=PickupDates.addDays(0);
        long fourDays=PickupDates.addDays(-4);
        assertEquals(0,PickupDates.ageDays(today));
        assertEquals(4,PickupDates.ageDays(fourDays));
        assertEquals("אאסוף מחר",PickupDates.untilLabel(PickupDates.addDays(1)));
        assertEquals("אאסוף מחרתיים",PickupDates.untilLabel(PickupDates.addDays(2)));
    }

    @Test public void sameStoreDifferentShelfStillOneGroup(){
        String first=PickupPlace.key("רח׳ האורגים 4, יבנה, בתוך החנות זול סטוק, במעבר 6","חבילה לאיסוף","ParcelHome");
        String second=PickupPlace.key("רח׳ האורגים 4, יבנה, בתוך החנות זול סטוק, במעבר 2","חבילה לאיסוף","ParcelHome");
        assertEquals(first,second);
    }

    @Test public void futurePickupPointDoesNotMeanReady(){
        String text="שלום, משלוח RS1351926986Y מחו\"ל בדרכו לארץ. לאחר שחרורו ממכס, הוא ישלח לנקודת האיסוף המשויכת לכתובת שסופקה במועד ההזמנה. ניתן לבחור נקודת מסירה שונה.";
        SmsParser.Result r=SmsParser.parse(text,"Israel_Post");
        assertNotNull(r);
        assertEquals(SmsParser.TRANSIT,r.state);
        assertEquals("RS1351926986Y",r.tracking);
    }
    @Test public void deliveredToCollectionPointCountsAsReady(){
        SmsParser.Result r=SmsParser.parse("החבילה נמסרה לנקודת איסוף מכולת סמדר רחוב הרצל 7","HFD");
        assertNotNull(r);
        assertEquals(SmsParser.READY,r.state);
    }

    @Test public void futureCourierNotCountedAsToday(){
        long today=System.currentTimeMillis();
        assertFalse(SmsParser.courierToday(SmsParser.COURIER,"השליח יגיע מחר",today));
        assertTrue(SmsParser.courierToday(SmsParser.COURIER,"השליח יגיע היום",today));
        assertFalse(SmsParser.courierToday(SmsParser.DELIVERED,"השליח יגיע היום",today));
    }

    @Test public void chosenReminderTimeFormatsCorrectly(){
        assertEquals("09:00",ReminderTime.format(9,0));
        assertEquals("15:45",ReminderTime.format(15,45));
        assertEquals("00:05",ReminderTime.format(0,5));
    }
    @Test public void chosenReminderTimeSchedulesSameDayWhenStillAhead(){
        java.util.Calendar now=java.util.Calendar.getInstance();
        now.set(java.util.Calendar.HOUR_OF_DAY,10);
        now.set(java.util.Calendar.MINUTE,15);
        now.set(java.util.Calendar.SECOND,10);
        long next=ReminderTime.nextDailyMillis(now.getTimeInMillis(),18,35);
        java.util.Calendar result=java.util.Calendar.getInstance();
        result.setTimeInMillis(next);
        assertEquals(18,result.get(java.util.Calendar.HOUR_OF_DAY));
        assertEquals(35,result.get(java.util.Calendar.MINUTE));
        assertEquals(now.get(java.util.Calendar.DAY_OF_YEAR),result.get(java.util.Calendar.DAY_OF_YEAR));
        assertFalse(ReminderTime.passedToday(now.getTimeInMillis(),18,35));
    }
    @Test public void reminderMovesToNextDayIfUserTimeAlreadyPassed(){
        java.util.Calendar now=java.util.Calendar.getInstance();
        now.set(java.util.Calendar.HOUR_OF_DAY,19);
        now.set(java.util.Calendar.MINUTE,30);
        long next=ReminderTime.nextDailyMillis(now.getTimeInMillis(),14,10);
        java.util.Calendar result=java.util.Calendar.getInstance();
        result.setTimeInMillis(next);
        java.util.Calendar expected=java.util.Calendar.getInstance();
        expected.setTimeInMillis(now.getTimeInMillis());
        expected.add(java.util.Calendar.DAY_OF_MONTH,1);
        assertEquals(expected.get(java.util.Calendar.YEAR),result.get(java.util.Calendar.YEAR));
        assertEquals(expected.get(java.util.Calendar.DAY_OF_YEAR),result.get(java.util.Calendar.DAY_OF_YEAR));
        assertEquals(14,result.get(java.util.Calendar.HOUR_OF_DAY));
        assertEquals(10,result.get(java.util.Calendar.MINUTE));
        assertTrue(ReminderTime.passedToday(now.getTimeInMillis(),14,10));
    }
}