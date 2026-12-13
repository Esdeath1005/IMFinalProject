package com.sportmap.footprint;

import jakarta.validation.constraints.Size;

/**
 * App 送來的日誌內容（PUT /api/checkins/{id}/journal 的 JSON）。空白的欄位會存成 null。
 * Journal contents sent by the app (JSON body of PUT /api/checkins/{id}/journal). Blank fields are stored as null.
 *
 * 範例 / Example: {"title": "雪季登頂", "note": "...", "weather": "雪", "mood": "超開心", "difficulty": "剛好"}
 */
public record JournalRequest(
        @Size(max = 100) String title,
        @Size(max = 2000) String note,
        @Size(max = 20) String weather,       // 晴、多雲、雨、雪
        @Size(max = 20) String mood,          // 超開心、還不錯、好累
        @Size(max = 20) String difficulty) {  // 輕鬆、剛好、吃力
}
