package com.sportmap.admin;

/**
 * 可疑打卡的審核狀態 / Review status of a flagged check-in.
 */
public enum ReviewStatus {
    PENDING,   // 待審核 / Waiting for an admin
    APPROVED,  // 通過：維持已驗證 / Approved: stays verified
    REJECTED   // 駁回：改為補登 / Rejected: turned into a backfill
}
