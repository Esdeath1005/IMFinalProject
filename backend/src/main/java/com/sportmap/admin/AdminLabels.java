package com.sportmap.admin;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.sportmap.place.PlaceSource;
import com.sportmap.place.PlaceStatus;
import com.sportmap.place.SportType;

/**
 * 後台網頁共用的中文標籤和固定顏色（依 docs/ui/STYLE_GUIDE.md）。
 * Chinese labels and fixed colors shared by the admin pages (per docs/ui/STYLE_GUIDE.md).
 */
final class AdminLabels {

    private AdminLabels() {
    }

    // 運動標籤，順序固定：登山 → 水上 → 路跑 → 自行車 / Sport labels in the fixed order
    static final Map<SportType, String> SPORT = ordered(
            SportType.HIKE, "登山", SportType.WATER, "水上", SportType.RUN, "路跑", SportType.BIKE, "自行車");

    // 運動固定色 / Fixed sport colors
    static final Map<SportType, String> SPORT_COLOR = ordered(
            SportType.HIKE, "#2E8540", SportType.WATER, "#2F6DA8", SportType.RUN, "#D07A34", SportType.BIKE, "#8E5BB5");

    static final Map<PlaceStatus, String> STATUS = ordered3(
            PlaceStatus.LISTED, "上架中", PlaceStatus.PENDING, "待審核", PlaceStatus.HIDDEN, "已下架");

    static final Map<PlaceSource, String> SOURCE = Map.of(PlaceSource.OFFICIAL, "官方資料", PlaceSource.USER, "使用者提報");

    // 本島 19 個縣市（地圖只畫本島）/ The 19 main-island counties (the map only draws the main island)
    static final List<String> COUNTIES = List.of(
            "台北市", "新北市", "基隆市", "桃園市", "新竹市", "新竹縣", "苗栗縣", "台中市", "彰化縣", "南投縣",
            "雲林縣", "嘉義市", "嘉義縣", "台南市", "高雄市", "屏東縣", "宜蘭縣", "花蓮縣", "台東縣");

    static final List<String> DIFFICULTIES = List.of("入門", "中級", "進階");

    private static <K, V> Map<K, V> ordered(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4) {
        Map<K, V> m = new LinkedHashMap<>();
        m.put(k1, v1);
        m.put(k2, v2);
        m.put(k3, v3);
        m.put(k4, v4);
        return m;
    }

    private static <K, V> Map<K, V> ordered3(K k1, V v1, K k2, V v2, K k3, V v3) {
        Map<K, V> m = new LinkedHashMap<>();
        m.put(k1, v1);
        m.put(k2, v2);
        m.put(k3, v3);
        return m;
    }
}
