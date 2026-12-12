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
 * 解析中央氣象署「育樂天氣預報」（登山，例如 F-B0053-033，每 12 小時一段）的 JSON。
 * 讀「平均溫度」「最低溫度」（結冰提醒用）「天氣現象」「降雨機率」。
 * 格式（2026-12-12 用真的資料確認）：cwaopendata → Dataset → … → 每個地點有 LocationName、Latitude、Longitude、
 * WeatherElement[]；每個因子有 ElementName（例如「平均溫度」）和 Time[]，每段有 StartTime、EndTime、
 * ElementValue（單一物件，例如 {"Temperature": "9"}）。
 * 為了不依賴中間的層數，這裡直接在整份 JSON 裡找「有 LocationName 和 WeatherElement 的物件」。
 *
 * Parses the CWA recreation (mountain) forecast JSON, e.g. F-B0053-033 in 12-hour periods. Format checked with
 * real data on 2026-12-12: each location has LocationName, Latitude, Longitude and WeatherElement[]; each element
 * has ElementName (e.g. 平均溫度) and Time[] with StartTime, EndTime and a single ElementValue object. To avoid
 * depending on the nesting in between, it searches the whole document for objects with LocationName and
 * WeatherElement.
 */
public final class MountainForecastParser {

    private static final ObjectMapper JSON = new ObjectMapper();

    /** 一個登山預報點 / One mountain forecast spot */
    public record Spot(String name, double latitude, double longitude, List<HourForecast> periods) {
    }

    private MountainForecastParser() {
    }

    public static List<Spot> parse(String json) throws Exception {
        List<JsonNode> locations = new ArrayList<>();
        collect(JSON.readTree(json), locations);
        List<Spot> spots = new ArrayList<>();
        for (JsonNode loc : locations) {
            Double lat = decimal(CwaForecastParser.field(loc, "latitude"));
            Double lon = decimal(CwaForecastParser.field(loc, "longitude"));
            String name = text(CwaForecastParser.field(loc, "locationName"));
            if (lat == null || lon == null || name == null) {
                continue;
            }
            spots.add(new Spot(name, lat, lon, periods(CwaForecastParser.field(loc, "weatherElement"))));
        }
        return spots;
    }

    /** 離這個座標最近、而且在 maxKm 公里內的預報點；沒有就是 null / Nearest spot within maxKm, or null */
    public static Spot nearest(List<Spot> spots, double lat, double lon, double maxKm) {
        Spot best = null;
        double bestKm = maxKm;
        for (Spot s : spots) {
            double km = distanceKm(lat, lon, s.latitude(), s.longitude());
            if (km <= bestKm) {
                best = s;
                bestKm = km;
            }
        }
        return best;
    }

    // 兩點距離（公里，球面近似）/ Distance between two points in km (spherical approximation)
    static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * r * Math.asin(Math.sqrt(a));
    }

    private static void collect(JsonNode node, List<JsonNode> out) {
        if (node == null) {
            return;
        }
        if (node.isObject()) {
            if (CwaForecastParser.field(node, "locationName") != null && CwaForecastParser.field(node, "weatherElement") != null) {
                out.add(node);
                return;
            }
            Iterator<JsonNode> it = node.elements();
            while (it.hasNext()) {
                collect(it.next(), out);
            }
        } else if (node.isArray()) {
            for (JsonNode child : node) {
                collect(child, out);
            }
        }
    }

    private static List<HourForecast> periods(JsonNode elements) {
        Map<LocalDateTime, Integer> temps = new TreeMap<>();
        Map<LocalDateTime, String> weather = new TreeMap<>();
        Map<LocalDateTime, Integer> rain = new TreeMap<>();
        Map<LocalDateTime, Integer> mins = new TreeMap<>();
        if (elements == null || !elements.isArray()) {
            return List.of();
        }
        for (JsonNode element : elements) {
            String name = text(CwaForecastParser.field(element, "elementName"));
            if (name == null) {
                continue;
            }
            // 溫度用「平均溫度」或「溫度」，不用最高、最低 / Use average temperature, not the max or min
            boolean isTemp = name.equals("平均溫度") || name.equals("溫度");
            boolean isWeather = name.contains("天氣現象");
            boolean isRain = name.contains("降雨機率");
            boolean isMin = name.equals("最低溫度");
            if (!isTemp && !isWeather && !isRain && !isMin) {
                continue;
            }
            JsonNode times = CwaForecastParser.field(element, "time");
            if (times == null || !times.isArray()) {
                continue;
            }
            for (JsonNode t : times) {
                LocalDateTime start = time(CwaForecastParser.field(t, "startTime"));
                if (start == null) {
                    start = time(CwaForecastParser.field(t, "dataTime"));
                }
                JsonNode value = CwaForecastParser.field(t, "elementValue");
                if (value != null && value.isArray()) {
                    value = value.size() > 0 ? value.get(0) : null;   // 鄉鎮預報是陣列 / Township data uses an array
                }
                if (start == null || value == null) {
                    continue;
                }
                if (isTemp) {
                    Integer v = number(CwaForecastParser.field(value, "temperature"));
                    if (v != null) {
                        temps.put(start, v);
                    }
                } else if (isMin) {
                    // 欄位名稱沒看過真的資料，找不到 MinTemperature 就取第一個數字
                    // Field name not seen in real data yet: take MinTemperature, else the first number
                    Integer v = number(CwaForecastParser.field(value, "minTemperature"));
                    if (v == null) {
                        v = firstNumber(value);
                    }
                    if (v != null) {
                        mins.put(start, v);
                    }
                } else if (isWeather) {
                    String v = text(CwaForecastParser.field(value, "weather"));
                    if (v != null) {
                        weather.put(start, v);
                    }
                } else {
                    rain.put(start, number(CwaForecastParser.field(value, "probabilityOfPrecipitation")));
                }
            }
        }
        List<HourForecast> out = new ArrayList<>();
        for (Map.Entry<LocalDateTime, Integer> e : temps.entrySet()) {
            out.add(new HourForecast(e.getKey(), e.getValue(), weather.get(e.getKey()), rain.get(e.getKey()),
                    mins.get(e.getKey())));
        }
        return out;
    }

    private static Integer firstNumber(JsonNode value) {
        if (value == null || !value.isObject()) {
            return null;
        }
        Iterator<JsonNode> it = value.elements();
        while (it.hasNext()) {
            Integer v = number(it.next());
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    private static String text(JsonNode node) {
        return node == null || node.isNull() ? null : node.asText();
    }

    private static Double decimal(JsonNode node) {
        try {
            return node == null ? null : Double.parseDouble(node.asText().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer number(JsonNode node) {
        Double d = decimal(node);
        return d == null ? null : (int) Math.round(d);   // 「-」代表沒資料 / "-" means no value
    }

    private static LocalDateTime time(JsonNode node) {
        String s = text(node);
        if (s == null) {
            return null;
        }
        try {
            return OffsetDateTime.parse(s).toLocalDateTime();
        } catch (Exception e) {
            try {
                return LocalDateTime.parse(s.replace(' ', 'T'));
            } catch (Exception ignored) {
                return null;
            }
        }
    }
}
