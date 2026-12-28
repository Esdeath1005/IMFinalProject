package com.sportmap.app.postcard;

import java.util.ArrayList;
import java.util.List;

/**
 * 示範資料（和原型畫面相同），沒登入或連不到後端時用，畫面上會標「示範資料」。id 是負數，不會和真的混在一起。
 * Demo data (same as the prototype), used when signed out or offline and labeled 示範資料. Ids are negative so they never
 * mix with real ones.
 */
final class PostcardDemo {

    static final long BEAR = -1;
    static final long MEI = -2;
    static final long SELF = -3;

    private PostcardDemo() {
    }

    static List<Postcard> inbox(boolean skipped) {
        List<Postcard> list = new ArrayList<>();
        list.add(skipped ? find(SELF) : waiting());
        list.add(find(BEAR));
        list.add(find(MEI));
        return list;
    }

    static List<Postcard> sent(boolean skipped) {
        List<Postcard> list = new ArrayList<>();
        list.add(skipped ? find(SELF) : waiting());
        list.add(sentTo(-4, "阿哲", "七星山", 1120, "2026-12-14", true));
        list.add(sentTo(-5, "小美", "日月潭環湖", null, "2026-11-02", false));
        return list;
    }

    static Postcard find(long id) {
        for (Postcard p : new Postcard[]{bear(), mei(), self(),
                sentTo(-4, "阿哲", "七星山", 1120, "2026-12-14", true), sentTo(-5, "小美", "日月潭環湖", null, "2026-11-02", false)}) {
            if (p.id == id) {
                return p;
            }
        }
        return null;
    }

    private static Postcard waiting() {
        Postcard p = new Postcard();
        p.id = SELF;
        p.status = "IN_TRANSIT";
        p.deliveryType = "SELF";
        p.fromPlace = "合歡山主峰";
        p.sentAt = "2026-12-28T09:20:00";
        p.deliverAfter = "ONE_YEAR";
        p.deliverAt = "2027-12-28T09:20:00";
        return p;
    }

    private static Postcard bear() {
        Postcard p = card(BEAR, "FRIEND", "大熊", "山林小徑", "雪山主峰", 3886, "2026-12-26", "多雲", 1, "SNOW");
        p.message = "清晨四點從三六九出發，圈谷還有殘雪。站上來的時候太陽剛好出來，第一個想到要寫給你。";
        stamp(p, "HIKE", "LEGENDARY", "傳說");
        p.canReply = true;
        p.demoScene = "xueshan";
        return p;
    }

    private static Postcard mei() {
        Postcard p = card(MEI, "FRIEND", "小美", "山林小徑", "小琉球浮潛", null, "2026-08-15", "晴", 30, "SUMMER");
        p.message = "今天看到三隻海龜！水很清楚。你老是往山上跑，下次換我帶你下水。";
        stamp(p, "WATER", "RARE", "稀有");
        p.openedAt = "2026-08-15T20:00:00";
        p.canReply = true;
        p.demoScene = "liuqiu";
        return p;
    }

    private static Postcard self() {
        Postcard p = card(SELF, "SELF", "山林小徑", "山林小徑", "合歡山主峰", 3417, "2026-12-28", "晴", 3, "SNOW");
        p.message = "今天第四次上來，腳沒有第一次那麼抖了。一年後的我，還有在爬山嗎？";
        stamp(p, "HIKE", "EPIC", "史詩");
        p.deliveredAt = "2027-12-28T09:20:00";
        p.demoScene = "hehuan";
        return p;
    }

    private static Postcard sentTo(long id, String friend, String place, Integer elevation, String date, boolean read) {
        Postcard p = card(id, "FRIEND", "山林小徑", friend, place, elevation, date, null, null, "WINTER");
        p.message = "下次一起來" + place + "！";
        stamp(p, elevation == null ? "BIKE" : "HIKE", "COMMON", "普通");
        p.openedAt = read ? date + "T21:00:00" : null;
        p.demoScene = "hehuan";
        return p;
    }

    private static Postcard card(long id, String type, String from, String to, String place, Integer elevation,
                                 String date, String weather, Integer temperature, String design) {
        Postcard p = new Postcard();
        p.id = id;
        p.status = "DELIVERED";
        p.deliveryType = type;
        p.sender = person(from);
        p.recipient = person(to);
        p.handwriting = true;
        p.sentAt = date + "T09:20:00";
        p.deliveredAt = p.sentAt;
        p.postmark = new Postcard.Postmark();
        p.postmark.place = place;
        p.postmark.elevationM = elevation;
        p.postmark.date = date;
        p.postmark.weather = weather;
        p.postmark.temperature = temperature;
        p.postmark.design = design;
        return p;
    }

    private static void stamp(Postcard p, String sport, String rarity, String label) {
        p.stamp = new Postcard.Stamp();
        p.stamp.sport = sport;
        p.stamp.rarity = rarity;
        p.stamp.rarityLabel = label;
    }

    private static Postcard.Person person(String name) {
        Postcard.Person person = new Postcard.Person();
        person.displayName = name;
        return person;
    }
}
