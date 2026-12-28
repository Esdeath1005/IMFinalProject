package com.sportmap.postcard;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 寄明信片時 App 送來的 data（照片另外放在 photo）。不收郵戳欄位，郵戳全部由後端產生。
 * The "data" part the app sends (the photo travels as "photo"). Postmark fields are not accepted; the backend makes them.
 */
public record PostcardRequest(
        @NotNull(message = "缺少打卡 id") Long checkInId,
        @NotNull(message = "請選寄法") DeliveryType deliveryType,
        String recipientUsername,       // FRIEND 必填 / Required for FRIEND
        Long replyToId,                 // 回信時填 / Set when replying
        @NotBlank(message = "請寫幾個字") @Size(max = 100, message = "最多 100 個字") String message,
        boolean handwriting,
        LocalDateTime photoTakenAt,
        Double photoLatitude,
        Double photoLongitude,
        DeliverAfter deliverAfter) {    // SELF 必填 / Required for SELF
}
