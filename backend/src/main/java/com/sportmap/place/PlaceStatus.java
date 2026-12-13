package com.sportmap.place;

/**
 * 地點的上架狀態（管理後台用，工作包 K）。只有 LISTED 會出現在 App 的地圖和搜尋。
 * A place's listing status (set from the admin back office, package K). Only LISTED places show in the app.
 */
public enum PlaceStatus {
    LISTED,   // 上架中 / Listed
    PENDING,  // 待審核（使用者提報、還沒通過）/ Waiting for review (reported by a user, not approved yet)
    HIDDEN    // 已下架 / Taken down
}
