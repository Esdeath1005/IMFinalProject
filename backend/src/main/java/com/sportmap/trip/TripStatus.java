package com.sportmap.trip;

/**
 * 行程狀態 / Trip status.
 * 規劃中 → 進行中 → （逾時 → 已通知緊急聯絡人）→ 已完成
 * Planned → active → (overdue → emergency contact notified) → done
 */
public enum TripStatus {
    PLANNED,   // 已規劃，還沒出發 / Planned, not started
    ACTIVE,    // 出發中，安全分享開啟 / Under way, safety sharing on
    OVERDUE,   // 超過預計下山時間 / Past the planned return time
    NOTIFIED,  // 逾時 30 分鐘沒回應，已通知緊急聯絡人 / No reply 30 minutes after overdue; contact notified
    DONE       // 已平安下山 / Back safely
}
