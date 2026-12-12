package com.sportmap.trip.weather;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 回傳給 App 的天氣預報（GET /api/weather）。
 * demo = true 代表沒有授權碼或氣象署連不到，hours 是示範資料，App 要標「示範資料」。
 *
 * The forecast sent to the app (GET /api/weather). demo = true means there is no API key or the Central
 * Weather Administration could not be reached, so hours are demo data and the app must say so.
 */
public record WeatherForecast(
        String placeName,
        // 預報對應的地區，例如「南投縣仁愛鄉」/ The area forecast, e.g. 南投縣仁愛鄉
        String area,
        // 資料來源說明 / Where the data comes from
        String source,
        LocalDateTime fetchedAt,
        boolean demo,
        // 每筆代表幾小時：鄉鎮預報 1，登山預報 12 / Hours per entry: 1 for township, 12 for the mountain forecast
        int periodHours,
        // 沒有預報時的說明，例如超過 3 天；有預報是 null / Why there is no forecast (e.g. over 3 days ahead), or null
        String note,
        List<HourForecast> hours) {
}
