package com.sportmap.checkin;

/**
 * 三種打卡方式 / The three check-in methods.
 * GPS、PHOTO 驗證通過才算「已驗證」；MANUAL 一律是「補登」，不列入排行榜。
 * GPS and PHOTO count as verified when they pass the checks; MANUAL is always a backfill and never ranks.
 */
public enum CheckInMethod {
    GPS,    // 現場 GPS 定位 / On-site GPS location
    PHOTO,  // 照片 EXIF 拍攝位置與時間 / Photo EXIF location and time
    MANUAL  // 手動補登，沒有定位資料 / Manual backfill without location data
}
