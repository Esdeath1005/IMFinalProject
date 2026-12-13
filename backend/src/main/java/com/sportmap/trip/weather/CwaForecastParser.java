package com.sportmap.trip.weather;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 解析中央氣象署「鄉鎮天氣預報」（F-D0047-xxx）的 JSON，取出某個鄉鎮每 3 小時的溫度、天氣、降雨機率。
 * 欄位名稱的大小寫在氣象署不同版本間有變過，所以這裡找欄位時不分大小寫。
 *
 * Parses the Central Weather Administration township forecast JSON (F-D0047-xxx) into 3-hourly temperature,
 * conditions and chance of rain for one township. Field-name casing has changed between CWA versions, so
 * fields are looked up case-insensitively.
 */
public final class CwaForecastParser {

    // 氣象署的天氣因子名稱 / CWA weather element names
    static final String TEMPERATURE = "溫度";
    static final String WEATHER = "天氣現象";
    static final String RAIN = "3小時降雨機率";

    private static final ObjectMapper JSON = new ObjectMapper();

    private CwaForecastParser() {
    }

    /** 回傳這個鄉鎮的逐時預報（依時間排序）；找不到鄉鎮回傳空清單 / Hourly forecast for the township, or empty */
    public static List<HourForecast> parse(String json, String township) throws Exception {
        JsonNode root = JSON.readTree(json);
        JsonNode location = findLocation(field(root, "records"), township);
        if (location == null) {
            return List.of();
        }
        Map<LocalDateTime, Integer> temps = new TreeMap<>();
        Map<LocalDateTime, String> weather = new TreeMap<>();
        Map<LocalDateTime, Integer> rain = new TreeMap<>();
        for (JsonNode element : each(field(location, "weatherElement"))) {
            String name = text(field(element, "elementName"));
            for (JsonNode t : each(field(element, "time"))) {
                // 溫度用 DataTime（某個時間點），其他用 StartTime（一段時間的開始）
                // Temperature uses DataTime (a moment); the others use StartTime (start of a period)
                LocalDateTime at = time(field(t, "dataTime"), field(t, "startTime"));
                JsonNode value = first(field(t, "elementValue"));
                if (at == null || value == null) {
                    continue;
                }
                if (TEMPERATURE.equals(name)) {
                    Integer v = number(field(value, "temperature"));
                    if (v != null) {
                        temps.put(at, v);
                    }
                } else if (WEATHER.equals(name)) {
                    String v = text(field(value, "weather"));
                    if (v != null) {
                        weather.put(at, v);
                    }
                } else if (RAIN.equals(name)) {
                    rain.put(at, number(field(value, "probabilityOfPrecipitation")));
                }
            }
        }
        // 以溫度的時間點為主，天氣和降雨取「涵蓋這個時間點」的那一段
        // Use the temperature times; take the weather and rain of the period covering each time
        List<HourForecast> hours = new ArrayList<>();
        for (Map.Entry<LocalDateTime, Integer> e : temps.entrySet()) {
            hours.add(new HourForecast(e.getKey(), e.getValue(), covering(weather, e.getKey()), covering(rain, e.getKey()),
                    e.getValue()));
        }
        return hours;
    }

    // records.Locations[].Location[] 裡名稱相同的鄉鎮 / The township with this name under records.Locations[].Location[]
    private static JsonNode findLocation(JsonNode records, String township) {
        for (JsonNode group : each(field(records, "locations"))) {
            for (JsonNode loc : each(field(group, "location"))) {
                if (township.equals(text(field(loc, "locationName")))) {
                    return loc;
                }
            }
        }
        return null;
    }

    private static <T> T covering(Map<LocalDateTime, T> periods, LocalDateTime at) {
        T found = null;
        for (Map.Entry<LocalDateTime, T> e : periods.entrySet()) {
            if (e.getKey().isAfter(at)) {
                break;
            }
            found = e.getValue();
        }
        return found;
    }

    // 不分大小寫找欄位 / Case-insensitive field lookup
    static JsonNode field(JsonNode node, String name) {
        if (node == null || !node.isObject()) {
            return null;
        }
        Iterator<Map.Entry<String, JsonNode>> it = node.fields();
        while (it.hasNext()) {
            Map.Entry<String, JsonNode> e = it.next();
            if (e.getKey().equalsIgnoreCase(name)) {
                return e.getValue();
            }
        }
        return null;
    }

    private static Iterable<JsonNode> each(JsonNode array) {
        return array != null && array.isArray() ? array : List.of();
    }

    private static JsonNode first(JsonNode array) {
        return array != null && array.isArray() && array.size() > 0 ? array.get(0) : null;
    }

    private static String text(JsonNode node) {
        return node == null || node.isNull() ? null : node.asText();
    }

    private static Integer number(JsonNode node) {
        String s = text(node);
        if (s == null) {
            return null;
        }
        try {
            return (int) Math.round(Double.parseDouble(s.trim()));
        } catch (NumberFormatException e) {
            return null;   // 氣象署沒資料時會給 "-" / CWA sends "-" when there is no value
        }
    }

    // "2026-12-19T06:00:00+08:00" → 台灣時間 2026-12-19T06:00 / Taiwan local time
    private static LocalDateTime time(JsonNode... candidates) {
        for (JsonNode n : candidates) {
            String s = text(n);
            if (s == null) {
                continue;
            }
            try {
                return OffsetDateTime.parse(s).toLocalDateTime();
            } catch (Exception e) {
                try {
                    return LocalDateTime.parse(s.replace(' ', 'T'));
                } catch (Exception ignored) {
                    // 試下一個 / Try the next one
                }
            }
        }
        return null;
    }
}
