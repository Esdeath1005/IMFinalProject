package com.sportmap.profile;

import java.util.List;

/**
 * 台灣 22 縣市（個人資料的「居住縣市」只能選這些）。寫法和地點資料 place/PlaceSeeder 一致，用「台」不用「臺」。
 * Taiwan's 22 counties and cities, the only values allowed for a profile's county. Spelled like the place data
 * (place/PlaceSeeder): 台, not 臺.
 */
public final class TaiwanCounties {

    public static final List<String> ALL = List.of(
            "基隆市", "台北市", "新北市", "桃園市", "新竹市", "新竹縣", "苗栗縣", "台中市", "彰化縣", "南投縣", "雲林縣",
            "嘉義市", "嘉義縣", "台南市", "高雄市", "屏東縣", "宜蘭縣", "花蓮縣", "台東縣", "澎湖縣", "金門縣", "連江縣");

    private TaiwanCounties() {
    }

    /** 「臺」統一成「台」、去空白；不在清單回傳 null / Normalizes 臺 to 台; null when not one of the 22 */
    public static String normalize(String county) {
        if (county == null) {
            return null;
        }
        String c = county.trim().replace('臺', '台');
        return ALL.contains(c) ? c : null;
    }
}
