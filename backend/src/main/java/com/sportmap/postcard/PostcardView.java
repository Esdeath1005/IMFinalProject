package com.sportmap.postcard;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.sportmap.gamification.Rarity;
import com.sportmap.place.SportType;

/**
 * 回傳給 App 的明信片。運送中用 Envelope，裡面根本沒有文字和照片的欄位，所以不會不小心洩漏。
 * A postcard as sent to the app. One in transit is an Envelope, which has no message or photo field at all, so they
 * cannot leak by accident.
 */
public sealed interface PostcardView {

    /** 運送中 / In transit */
    record Envelope(Long id, String status, DeliveryType deliveryType, String fromPlace, LocalDateTime sentAt,
                    DeliverAfter deliverAfter,
                    LocalDateTime deliverAt) implements PostcardView {  // 「下次回到這裡」是 null / null for the next visit
    }

    /** 已送達 / Delivered */
    record Delivered(Long id, String status, DeliveryType deliveryType, Person sender, Person recipient,
                     String message, boolean handwriting, String photoUrl, Postmark postmark, Stamp stamp,
                     LocalDateTime sentAt, LocalDateTime deliveredAt, LocalDateTime openedAt, Long replyToId,
                     boolean canReply) implements PostcardView {
    }

    record Person(String username, String displayName, String avatarUrl) {
    }

    /** 海拔、天氣、溫度沒有資料時是 null，App 就不印 / Elevation, weather and temperature are null when unknown; skip them */
    record Postmark(String place, Integer elevationM, LocalDate date, String weather, Integer temperature,
                    PostmarkDesign design) {
    }

    record Stamp(Long placeId, SportType sport, Rarity rarity, String rarityLabel) {
    }
}
