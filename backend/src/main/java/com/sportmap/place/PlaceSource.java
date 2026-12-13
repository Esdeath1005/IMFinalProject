package com.sportmap.place;

/**
 * 地點資料來源 / Where a place's data came from.
 */
public enum PlaceSource {
    OFFICIAL,  // 官方資料（PlaceSeeder 或管理員新增）/ Official data (seeded or added by an admin)
    USER       // 使用者提報 / Reported by a user
}
