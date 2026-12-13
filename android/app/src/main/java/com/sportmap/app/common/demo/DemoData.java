package com.sportmap.app.common.demo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.sportmap.app.common.model.Place;

/**
 * 示範資料：後端功能還沒做好前，畫面先用這些資料顯示。
 * 負責人做好後端 API 後，把用到這裡的地方換成呼叫 API。
 *
 * Demo data shown until the real backend APIs exist.
 * Owners replace each use of this class with an API call once their backend is ready.
 */
public final class DemoData {

    private DemoData() {
    }

    /**
     * 已點亮的地點名稱（工作包 D 打卡完成前先用這份）。
     * Names of lit places, used until work package D's check-in API exists.
     */
    public static final Set<String> LIT_PLACES = new HashSet<>(Arrays.asList(
            "合歡山主峰", "七星山", "大佳河濱路跑", "日月潭環湖", "太魯閣峽谷"));

    /**
     * 連不到後端時的地點清單，內容與後端 PlaceSeeder 相同（39 個、本島 19 縣市；改一邊就要改另一邊）。
     * Fallback places when the backend is unreachable; same as the backend PlaceSeeder (keep both in sync).
     */
    public static List<Place> places() {
        List<Place> list = new ArrayList<>();
        add(list, 1, "合歡山主峰", "南投縣", "仁愛鄉", "HIKE", 24.14, 121.27, 3417, 2.2, 312, "入門");
        add(list, 2, "玉山主峰", "南投縣", "信義鄉", "HIKE", 23.47, 120.96, 3952, 10.9, 1340, "進階");
        add(list, 3, "雪山主峰", "台中市", "和平區", "HIKE", 24.38, 121.23, 3886, 10.9, 1750, "進階");
        add(list, 4, "七星山", "台北市", "北投區", "HIKE", 25.17, 121.55, 1120, 2.4, 320, "入門");
        add(list, 5, "小琉球浮潛", "屏東縣", "琉球鄉", "WATER", 22.34, 120.37, null, null, null, "入門");
        add(list, 6, "墾丁南灣", "屏東縣", "恆春鎮", "WATER", 22.00, 120.76, null, null, null, "入門");
        add(list, 7, "龜山島海泳", "宜蘭縣", "頭城鎮", "WATER", 24.84, 121.90, null, 1.5, null, "進階");
        add(list, 8, "大佳河濱路跑", "台北市", "中山區", "RUN", 25.06, 121.42, null, 5.0, null, "入門");
        add(list, 9, "台南古都馬拉松", "台南市", "東區", "RUN", 23.00, 120.20, null, 42.2, null, "進階");
        add(list, 10, "日月潭環湖", "南投縣", "魚池鄉", "BIKE", 23.86, 120.91, null, 30.0, null, "中級");
        add(list, 11, "太魯閣峽谷", "花蓮縣", "秀林鄉", "BIKE", 24.17, 121.55, null, 19.0, null, "中級");
        add(list, 12, "花東縱谷", "台東縣", "池上鄉", "BIKE", 23.15, 121.22, null, 40.0, null, "中級");
        add(list, 13, "和平島海水浴池", "基隆市", "中正區", "WATER", 25.16, 121.76, null, null, null, "入門");
        add(list, 14, "基隆山", "新北市", "瑞芳區", "HIKE", 25.12, 121.85, 588, null, null, "入門");
        add(list, 15, "福隆海水浴場", "新北市", "貢寮區", "WATER", 25.02, 121.95, null, null, null, "入門");
        add(list, 16, "淡水金色水岸自行車道", "新北市", "淡水區", "BIKE", 25.17, 121.44, null, null, null, "入門");
        add(list, 17, "拉拉山巨木步道", "桃園市", "復興區", "HIKE", 24.71, 121.43, null, null, null, "入門");
        add(list, 18, "石門水庫環湖", "桃園市", "龍潭區", "BIKE", 24.81, 121.24, null, null, null, "中級");
        add(list, 19, "十七公里海岸線", "新竹市", "香山區", "BIKE", 24.78, 120.92, null, 17.0, null, "入門");
        add(list, 20, "五指山", "新竹縣", "竹東鎮", "HIKE", 24.63, 121.02, 1062, null, null, "中級");
        add(list, 21, "大霸尖山", "新竹縣", "尖石鄉", "HIKE", 24.46, 121.26, 3492, null, null, "進階");
        add(list, 22, "火炎山", "苗栗縣", "三義鄉", "HIKE", 24.36, 120.73, null, null, null, "中級");
        add(list, 23, "通霄海水浴場", "苗栗縣", "通霄鎮", "WATER", 24.49, 120.68, null, null, null, "入門");
        add(list, 24, "大坑頭嵙山", "台中市", "北屯區", "HIKE", 24.18, 120.77, 859, null, null, "中級");
        add(list, 25, "東豐自行車綠廊", "台中市", "豐原區", "BIKE", 24.25, 120.73, null, 12.0, null, "入門");
        add(list, 26, "王功漁港自行車道", "彰化縣", "芳苑鄉", "BIKE", 23.97, 120.32, null, null, null, "入門");
        add(list, 27, "田中馬拉松", "彰化縣", "田中鎮", "RUN", 23.86, 120.59, null, 42.2, null, "進階");
        add(list, 28, "華山觀光步道", "雲林縣", "古坑鄉", "HIKE", 23.63, 120.59, null, null, null, "入門");
        add(list, 29, "蘭潭環湖路跑", "嘉義市", "東區", "RUN", 23.47, 120.48, null, null, null, "入門");
        add(list, 30, "阿里山大塔山", "嘉義縣", "阿里山鄉", "HIKE", 23.51, 120.80, 2663, null, null, "中級");
        add(list, 31, "漁光島海灘", "台南市", "安平區", "WATER", 22.98, 120.15, null, null, null, "入門");
        add(list, 32, "柴山", "高雄市", "鼓山區", "HIKE", 22.65, 120.26, 356, null, null, "入門");
        add(list, 33, "旗津海岸自行車道", "高雄市", "旗津區", "BIKE", 22.60, 120.27, null, null, null, "入門");
        add(list, 34, "愛河河畔路跑", "高雄市", "前金區", "RUN", 22.63, 120.29, null, null, null, "入門");
        add(list, 35, "抹茶山聖母步道", "宜蘭縣", "礁溪鄉", "HIKE", 24.84, 121.74, null, null, null, "中級");
        add(list, 36, "冬山河自行車道", "宜蘭縣", "冬山鄉", "BIKE", 24.66, 121.79, null, null, null, "入門");
        add(list, 37, "秀姑巒溪泛舟", "花蓮縣", "瑞穗鄉", "WATER", 23.50, 121.40, null, 24.0, null, "中級");
        add(list, 38, "砂卡礑步道", "花蓮縣", "秀林鄉", "HIKE", 24.16, 121.62, null, 4.1, null, "入門");
        add(list, 39, "杉原灣浮潛", "台東縣", "卑南鄉", "WATER", 22.84, 121.19, null, null, null, "入門");
        // 百岳編號，與後端 PlaceSeeder.BAIYUE 相同 / 100-peaks ranks, the same as the backend PlaceSeeder.BAIYUE
        for (Place p : list) {
            Integer rank = BAIYUE.get(p.name);
            p.baiyueRank = rank;
        }
        return list;
    }

    private static final java.util.Map<String, Integer> BAIYUE = new java.util.HashMap<>();

    static {
        BAIYUE.put("玉山主峰", 1);
        BAIYUE.put("雪山主峰", 2);
        BAIYUE.put("大霸尖山", 28);
        BAIYUE.put("合歡山主峰", 37);
    }

    /** 依 id 找示範地點，找不到回 null / Find a demo place by id, or null */
    public static Place place(long id) {
        for (Place p : places()) {
            if (p.id == id) {
                return p;
            }
        }
        return null;
    }

    // 名稱、縣市、鄉鎮、運動、緯度、經度、海拔、距離、爬升、難度
    // Name, county, township, sport, lat, lon, elevation, distance, climb, difficulty
    private static void add(List<Place> list, long id, String name, String county, String township, String sport,
                            double lat, double lng, Integer elevationM, Double distanceKm, Integer climbM, String difficulty) {
        Place p = new Place();
        p.id = id;
        p.name = name;
        p.county = county;
        p.sportType = sport;
        p.latitude = lat;
        p.longitude = lng;
        p.township = township;
        p.elevationM = elevationM;
        p.distanceKm = distanceKm;
        p.climbM = climbM;
        p.difficulty = difficulty;
        list.add(p);
    }

    /**
     * 好友與各自的頭像顏色（社群、排行榜、揪團共用）。
     * Friends and their avatar colors, shared by the feed, leaderboard and group-ups.
     */
    public static final String[] FRIENDS = {"阿哲", "小美", "大熊", "我", "小安", "阿凱", "Mia", "老王"};

    public static int avatarColor(String name) {
        switch (name) {
            case "阿哲": return 0xFF8E5BB5;
            case "小美": return 0xFF2F6DA8;
            case "大熊": return 0xFFA85F32;
            case "我": return 0xFF2F5D3A;
            case "小安": return 0xFF5E6658;
            case "阿凱": return 0xFFD07A34;
            case "Mia": return 0xFF6E3FA0;
            default: return 0xFF2E8540;
        }
    }
}
