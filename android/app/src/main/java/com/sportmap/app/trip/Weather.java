package com.sportmap.app.trip;

import java.util.ArrayList;
import java.util.List;

/**
 * 天氣預報，欄位名稱對應後端 WeatherForecast 的 JSON。demo = true 時是示範資料，畫面要標出來。
 * A forecast; field names match the backend WeatherForecast JSON. When demo is true the data is demo data and
 * the screen must say so.
 */
public class Weather {

    public String placeName;
    public String area;        // 例如「南投縣仁愛鄉」/ e.g. 南投縣仁愛鄉
    public String source;      // 資料來源 / Data source
    public String fetchedAt;   // 後端向氣象署拿資料的時間 / When the backend fetched it
    public boolean demo;
    public int periodHours = 1;   // 每筆幾小時：鄉鎮 1、登山 12 / Hours per entry: 1 township, 12 mountain
    public String note;        // 沒有預報時的說明 / Why there is no forecast
    public List<Hour> hours = new ArrayList<>();

    /** 某個時間的天氣 / The weather at one time */
    public static class Hour {
        public String time;        // "2026-12-19T06:00:00"
        public Integer temperature;
        public String weather;     // 例如「晴」「多雲短暫雨」/ e.g. 晴 (sunny)
        public Integer rainChance; // 降雨機率 %，可能是 null / Chance of rain in %, may be null
        public Integer minTemperature; // 這段時間的最低溫，結冰提醒用 / The period's minimum, for the ice warning

        /** 判斷冷不冷用的溫度：有最低溫用最低溫 / The temperature to judge cold by: the minimum when known */
        public Integer coldest() {
            return minTemperature != null ? minTemperature : temperature;
        }

        public int hour() {
            return Integer.parseInt(time.substring(11, 13));
        }
    }
}
