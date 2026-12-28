package com.sportmap.app.postcard;

import androidx.annotation.Nullable;

/**
 * 一張明信片，欄位名稱必須和後端 PostcardView 的 JSON 一樣。運送中時只有信封的欄位，其他都是 null。
 * A postcard; field names must match the backend's PostcardView JSON. In transit only the envelope fields are set.
 */
public class Postcard {

    public long id;
    public String status;           // IN_TRANSIT、DELIVERED
    public String deliveryType;     // FRIEND、SELF
    public String sentAt;           // 台灣時間，例如 2026-12-28T09:20:00 / Taiwan time

    // 運送中（信封）/ In transit (the envelope)
    public String fromPlace;
    public String deliverAfter;     // ONE_MONTH、HALF_YEAR、ONE_YEAR、NEXT_VISIT
    public String deliverAt;        // 「下次回到這裡」是 null / null for the next visit

    // 已送達 / Delivered
    public Person sender;
    public Person recipient;
    public String message;
    public boolean handwriting;
    public String photoUrl;
    public Postmark postmark;
    public Stamp stamp;
    public String deliveredAt;
    public String openedAt;         // 收件人第一次打開的時間 / When the recipient first opened it
    public Long replyToId;
    public boolean canReply;

    /** 示範資料用的畫面代號，後端不會傳 / Scene name for demo data; never sent by the backend */
    @Nullable
    transient String demoScene;

    public boolean inTransit() {
        return "IN_TRANSIT".equals(status);
    }

    public boolean toSelf() {
        return "SELF".equals(deliveryType);
    }

    public static class Person {
        public String username;
        public String displayName;
        public String avatarUrl;
    }

    /** 海拔、天氣、溫度沒有資料時是 null，就不印 / Elevation, weather and temperature are left out when null */
    public static class Postmark {
        public String place;
        public Integer elevationM;
        public String date;         // 2026-12-28
        public String weather;
        public Integer temperature;
        public String design;       // SPRING、SUMMER、AUTUMN、WINTER、SNOW
    }

    public static class Stamp {
        public Long placeId;
        public String sport;        // HIKE、WATER、RUN、BIKE
        public String rarity;       // COMMON、RARE、EPIC、LEGENDARY
        public String rarityLabel;
    }
}
