package com.sportmap.gamification;

import java.util.List;

/**
 * 台灣 22 個縣市（集章冊的順序）、短名稱與所屬地區。名稱寫法和 places.county 一樣用「台」。
 * Taiwan's 22 counties and cities in stamp-book order, their short labels and regions.
 * Names use 台 like places.county does.
 */
public final class Counties {

    // 地區代碼 / Region codes
    public static final String NORTH = "NORTH";      // 北部 / North
    public static final String CENTRAL = "CENTRAL";  // 中部 / Central
    public static final String SOUTH = "SOUTH";      // 南部 / South
    public static final String EAST = "EAST";        // 東部 / East
    public static final String ISLANDS = "ISLANDS";  // 離島 / Outlying islands

    /** 集章冊順序：北 → 中 → 南 → 東 → 離島 / Stamp-book order: north, central, south, east, islands */
    public static final List<String> ALL = List.of(
            "基隆市", "台北市", "新北市", "桃園市", "新竹市", "新竹縣", "苗栗縣", "台中市", "彰化縣", "南投縣", "雲林縣",
            "嘉義市", "嘉義縣", "台南市", "高雄市", "屏東縣", "宜蘭縣", "花蓮縣", "台東縣", "澎湖縣", "金門縣", "連江縣");

    private Counties() {
    }

    /** 統一寫法：臺 → 台、去掉空白 / Normalize: 臺 → 台, trimmed */
    public static String normalize(String county) {
        return county == null ? null : county.trim().replace('臺', '台');
    }

    /**
     * 集章冊上的短名稱：「台北市」→「台北」；新竹、嘉義的市和縣要分開，所以保留全名。
     * Short label for the stamp book: 台北市 → 台北; 新竹 and 嘉義 keep 市/縣 to tell city and county apart.
     */
    public static String shortName(String county) {
        String c = normalize(county);
        if (c == null || c.length() < 3 || c.startsWith("新竹") || c.startsWith("嘉義")) {
            return c;
        }
        return c.substring(0, c.length() - 1);
    }

    /**
     * 本島東部（宜蘭、花蓮、台東）回傳 "EAST"，其他本島縣市回傳 "WEST"，離島和不認得的回傳 null。給「環島騎士」稱號用。
     * "EAST" for the main island's east coast (Yilan, Hualien, Taitung), "WEST" for the rest of the main island,
     * null for outlying islands or unknown counties. Used by the 環島騎士 title.
     */
    public static String side(String county) {
        String r = region(county);
        if (r == null || ISLANDS.equals(r)) {
            return null;
        }
        return EAST.equals(r) || "宜蘭縣".equals(normalize(county)) ? "EAST" : "WEST";
    }

    /** 所屬地區，不認得的縣市是 null / Region of a county, null if unknown */
    public static String region(String county) {
        String c = normalize(county);
        if (c == null) {
            return null;
        }
        switch (c) {
            case "基隆市": case "台北市": case "新北市": case "桃園市": case "新竹市": case "新竹縣": case "宜蘭縣":
                return NORTH;
            case "苗栗縣": case "台中市": case "彰化縣": case "南投縣": case "雲林縣":
                return CENTRAL;
            case "嘉義市": case "嘉義縣": case "台南市": case "高雄市": case "屏東縣":
                return SOUTH;
            case "花蓮縣": case "台東縣":
                return EAST;
            case "澎湖縣": case "金門縣": case "連江縣":
                return ISLANDS;
            default:
                return null;
        }
    }
}
