package com.sportmap.trip.weather;

import java.util.Map;

/**
 * 各縣市「鄉鎮天氣預報－未來 3 天」的資料集代號（來源：氣象署 API 文件 https://opendata.cwa.gov.tw/apidoc/v1）。
 * 氣象署用「臺」，我們的地點用「台」，查之前先換字。
 *
 * Dataset ids of each county's 3-day township forecast (source: the CWA API docs). CWA writes 臺 where our
 * places write 台, so the county name is normalized first.
 */
final class CwaDatasets {

    private static final Map<String, String> THREE_DAY = Map.ofEntries(
            Map.entry("宜蘭縣", "F-D0047-001"), Map.entry("桃園市", "F-D0047-005"), Map.entry("新竹縣", "F-D0047-009"),
            Map.entry("苗栗縣", "F-D0047-013"), Map.entry("彰化縣", "F-D0047-017"), Map.entry("南投縣", "F-D0047-021"),
            Map.entry("雲林縣", "F-D0047-025"), Map.entry("嘉義縣", "F-D0047-029"), Map.entry("屏東縣", "F-D0047-033"),
            Map.entry("臺東縣", "F-D0047-037"), Map.entry("花蓮縣", "F-D0047-041"), Map.entry("澎湖縣", "F-D0047-045"),
            Map.entry("基隆市", "F-D0047-049"), Map.entry("新竹市", "F-D0047-053"), Map.entry("嘉義市", "F-D0047-057"),
            Map.entry("臺北市", "F-D0047-061"), Map.entry("高雄市", "F-D0047-065"), Map.entry("新北市", "F-D0047-069"),
            Map.entry("臺中市", "F-D0047-073"), Map.entry("臺南市", "F-D0047-077"), Map.entry("連江縣", "F-D0047-081"),
            Map.entry("金門縣", "F-D0047-085"));

    private CwaDatasets() {
    }

    /** 縣市的資料集代號，沒有就是 null / The county's dataset id, or null */
    static String threeDay(String county) {
        return county == null ? null : THREE_DAY.get(county.replace('台', '臺'));
    }
}
