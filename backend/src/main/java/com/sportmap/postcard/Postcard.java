package com.sportmap.postcard;

import java.time.LocalDateTime;

import com.sportmap.place.Place;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * 一張明信片。對應資料表 postcards。寄出後內容不能改，只會更新送達和打開的時間。
 * One postcard, in the postcards table. Its content never changes after sending; only the arrival and opening times do.
 */
@Entity
@Table(name = "postcards", indexes = {
        @Index(name = "idx_postcards_recipient", columnList = "recipient_user_id"),
        @Index(name = "idx_postcards_sender", columnList = "sender_user_id"),
        @Index(name = "idx_postcards_check_in", columnList = "check_in_id")})
public class Postcard {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "sender_user_id", nullable = false)
    Long senderUserId;

    // 收件人；寄給未來的自己時是自己 / The recipient; yourself for a postcard to your future self
    @Column(name = "recipient_user_id")
    Long recipientUserId;

    @Column(name = "check_in_id", nullable = false)
    Long checkInId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "place_id", nullable = false)
    Place place;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_type", nullable = false, length = 10)
    DeliveryType deliveryType;

    // 只有 SELF 有值 / Only set for SELF
    @Enumerated(EnumType.STRING)
    @Column(name = "deliver_after", length = 12)
    DeliverAfter deliverAfter;

    // 回哪一張 / The postcard this one answers
    @Column(name = "reply_to_id")
    Long replyToId;

    @Column(nullable = false, length = 100)
    String message;

    @Column(nullable = false)
    boolean handwriting;

    // 檔名，不是網址；照片只能從有權限檢查的 API 讀 / A file name, not a URL; photos are only served by the checked API
    @Column(name = "photo_file", nullable = false, length = 100)
    String photoFile;

    @Column(name = "photo_taken_at", nullable = false)
    LocalDateTime photoTakenAt;

    // 只用來檢查，不回傳給任何人 / Only for checks; never sent to anyone
    @Column(name = "photo_latitude", nullable = false)
    double photoLatitude;

    @Column(name = "photo_longitude", nullable = false)
    double photoLongitude;

    // 郵戳：寄出時存下來，之後地點資料改了也不變 / The postmark, stored when sent so later place edits do not change it
    @Column(name = "postmark_place", nullable = false, length = 100)
    String postmarkPlace;

    @Column(name = "postmark_elevation_m")
    Integer postmarkElevationM;

    @Column(name = "postmark_weather", length = 50)
    String postmarkWeather;

    @Column(name = "postmark_temperature")
    Integer postmarkTemperature;

    @Enumerated(EnumType.STRING)
    @Column(name = "postmark_design", nullable = false, length = 10)
    PostmarkDesign postmarkDesign;

    @Column(name = "sent_at", nullable = false)
    LocalDateTime sentAt;

    // 預計送達；「下次回到這裡」是 null / Planned arrival; null for the next visit
    @Column(name = "deliver_at")
    LocalDateTime deliverAt;

    // 實際送達；null 就是運送中 / Actual arrival; null means in transit
    @Column(name = "delivered_at")
    LocalDateTime deliveredAt;

    // 收件人第一次打開 / When the recipient first opened it
    @Column(name = "opened_at")
    LocalDateTime openedAt;

    protected Postcard() {
    }

    boolean inTransit() {
        return deliveredAt == null;
    }

    boolean sentBy(long userId) {
        return senderUserId == userId;
    }

    boolean addressedTo(long userId) {
        return recipientUserId != null && recipientUserId == userId;
    }
}
