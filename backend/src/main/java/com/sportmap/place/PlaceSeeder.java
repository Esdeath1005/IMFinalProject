package com.sportmap.place;

import java.util.List;
import java.util.Map;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 啟動時放入示範地點。
 * 已經有同名地點就不重複新增，只補上還沒有的詳細資料（海拔、距離、爬升、難度），
 * 所以舊的資料庫不用刪掉重建。
 *
 * 資料：前 12 個與 UI 原型相同，第 13 個起補齊本島 19 個縣市。座標精確到 0.01 度（約 1 公里），
 * 只用來在手繪地圖上放 pin；海拔、距離不確定的填 null，畫面就不顯示那一格。
 *
 * Seeds the demo places on start: the first 12 match the UI prototype, the rest cover all 19 main-island
 * counties. Coordinates are rounded to 0.01 degree (about 1 km) and only place pins on the drawn map;
 * uncertain elevations or distances are null, so the screen hides those boxes.
 * 爬升只填有把握的 4 條登山路線（合歡山主峰 312 m 依 UI 原型；玉山、雪山、七星山是登山口到山頂的高度差，取整數），
 * 其他地點規劃行程時由使用者自己填。
 * Climb is only filled for 4 hikes we are sure about (Hehuan 312 m from the prototype; Yushan, Xueshan and Qixing
 * as the trailhead-to-summit height difference, rounded); users enter it themselves for other places.
 *
 * A place whose name already exists is not added again; only its missing details are filled in,
 * so existing databases do not need to be recreated.
 */
// 最先執行，行程等資料會指向地點 / Runs first; trips and other data point at places
@Component
@Order(1)
public class PlaceSeeder implements CommandLineRunner {

    /**
     * 屬於百岳的地點與百岳編號（見 resources/data/baiyue.tsv）。地點名稱和百岳山名不完全一樣，所以寫在這裡。
     * Places that are one of the 100 peaks, with their rank (see resources/data/baiyue.tsv).
     * Place names differ slightly from peak names, so the mapping is written out here.
     */
    static final Map<String, Integer> BAIYUE = Map.of(
            "玉山主峰", 1,
            "雪山主峰", 2,
            "大霸尖山", 28,
            "合歡山主峰", 37);

    private final PlaceRepository placeRepository;

    public PlaceSeeder(PlaceRepository placeRepository) {
        this.placeRepository = placeRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // 名稱、縣市、鄉鎮、運動、緯度、經度、海拔、距離、爬升、難度
        // Name, county, township, sport, lat, lon, elevation, distance, climb, difficulty
        seed("合歡山主峰", "南投縣", "仁愛鄉", SportType.HIKE, 24.14, 121.27, 3417, 2.2, 312, "入門");
        seed("玉山主峰", "南投縣", "信義鄉", SportType.HIKE, 23.47, 120.96, 3952, 10.9, 1340, "進階");
        seed("雪山主峰", "台中市", "和平區", SportType.HIKE, 24.38, 121.23, 3886, 10.9, 1750, "進階");
        seed("七星山", "台北市", "北投區", SportType.HIKE, 25.17, 121.55, 1120, 2.4, 320, "入門");
        seed("小琉球浮潛", "屏東縣", "琉球鄉", SportType.WATER, 22.34, 120.37, null, null, null, "入門");
        seed("墾丁南灣", "屏東縣", "恆春鎮", SportType.WATER, 22.00, 120.76, null, null, null, "入門");
        seed("龜山島海泳", "宜蘭縣", "頭城鎮", SportType.WATER, 24.84, 121.90, null, 1.5, null, "進階");
        seed("大佳河濱路跑", "台北市", "中山區", SportType.RUN, 25.06, 121.42, null, 5.0, null, "入門");
        seed("台南古都馬拉松", "台南市", "東區", SportType.RUN, 23.00, 120.20, null, 42.2, null, "進階");
        seed("日月潭環湖", "南投縣", "魚池鄉", SportType.BIKE, 23.86, 120.91, null, 30.0, null, "中級");
        seed("太魯閣峽谷", "花蓮縣", "秀林鄉", SportType.BIKE, 24.17, 121.55, null, 19.0, null, "中級");
        seed("花東縱谷", "台東縣", "池上鄉", SportType.BIKE, 23.15, 121.22, null, 40.0, null, "中級");
        seed("和平島海水浴池", "基隆市", "中正區", SportType.WATER, 25.16, 121.76, null, null, null, "入門");
        seed("基隆山", "新北市", "瑞芳區", SportType.HIKE, 25.12, 121.85, 588, null, null, "入門");
        seed("福隆海水浴場", "新北市", "貢寮區", SportType.WATER, 25.02, 121.95, null, null, null, "入門");
        seed("淡水金色水岸自行車道", "新北市", "淡水區", SportType.BIKE, 25.17, 121.44, null, null, null, "入門");
        seed("拉拉山巨木步道", "桃園市", "復興區", SportType.HIKE, 24.71, 121.43, null, null, null, "入門");
        seed("石門水庫環湖", "桃園市", "龍潭區", SportType.BIKE, 24.81, 121.24, null, null, null, "中級");
        seed("十七公里海岸線", "新竹市", "香山區", SportType.BIKE, 24.78, 120.92, null, 17.0, null, "入門");
        seed("五指山", "新竹縣", "竹東鎮", SportType.HIKE, 24.63, 121.02, 1062, null, null, "中級");
        seed("大霸尖山", "新竹縣", "尖石鄉", SportType.HIKE, 24.46, 121.26, 3492, null, null, "進階");
        seed("火炎山", "苗栗縣", "三義鄉", SportType.HIKE, 24.36, 120.73, null, null, null, "中級");
        seed("通霄海水浴場", "苗栗縣", "通霄鎮", SportType.WATER, 24.49, 120.68, null, null, null, "入門");
        seed("大坑頭嵙山", "台中市", "北屯區", SportType.HIKE, 24.18, 120.77, 859, null, null, "中級");
        seed("東豐自行車綠廊", "台中市", "豐原區", SportType.BIKE, 24.25, 120.73, null, 12.0, null, "入門");
        seed("王功漁港自行車道", "彰化縣", "芳苑鄉", SportType.BIKE, 23.97, 120.32, null, null, null, "入門");
        seed("田中馬拉松", "彰化縣", "田中鎮", SportType.RUN, 23.86, 120.59, null, 42.2, null, "進階");
        seed("華山觀光步道", "雲林縣", "古坑鄉", SportType.HIKE, 23.63, 120.59, null, null, null, "入門");
        seed("蘭潭環湖路跑", "嘉義市", "東區", SportType.RUN, 23.47, 120.48, null, null, null, "入門");
        seed("阿里山大塔山", "嘉義縣", "阿里山鄉", SportType.HIKE, 23.51, 120.80, 2663, null, null, "中級");
        seed("漁光島海灘", "台南市", "安平區", SportType.WATER, 22.98, 120.15, null, null, null, "入門");
        seed("柴山", "高雄市", "鼓山區", SportType.HIKE, 22.65, 120.26, 356, null, null, "入門");
        seed("旗津海岸自行車道", "高雄市", "旗津區", SportType.BIKE, 22.60, 120.27, null, null, null, "入門");
        seed("愛河河畔路跑", "高雄市", "前金區", SportType.RUN, 22.63, 120.29, null, null, null, "入門");
        seed("抹茶山聖母步道", "宜蘭縣", "礁溪鄉", SportType.HIKE, 24.84, 121.74, null, null, null, "中級");
        seed("冬山河自行車道", "宜蘭縣", "冬山鄉", SportType.BIKE, 24.66, 121.79, null, null, null, "入門");
        seed("秀姑巒溪泛舟", "花蓮縣", "瑞穗鄉", SportType.WATER, 23.50, 121.40, null, 24.0, null, "中級");
        seed("砂卡礑步道", "花蓮縣", "秀林鄉", SportType.HIKE, 24.16, 121.62, null, 4.1, null, "入門");
        seed("杉原灣浮潛", "台東縣", "卑南鄉", SportType.WATER, 22.84, 121.19, null, null, null, "入門");
    }

    private void seed(String name, String county, String township, SportType sport, double lat, double lon,
                      Integer elevationM, Double distanceKm, Integer climbM, String difficulty) {
        List<Place> existing = placeRepository.findByName(name);
        if (existing.isEmpty()) {
            Place place = new Place(name, county, sport, lat, lon);
            place.fillMissing(township, elevationM, distanceKm, climbM, difficulty, BAIYUE.get(name));
            placeRepository.save(place);
            return;
        }
        // 舊資料庫的地點缺新欄位，補上 / Fill in columns added after the place was created
        for (Place p : existing) {
            if (p.fillMissing(township, elevationM, distanceKm, climbM, difficulty, BAIYUE.get(name))) {
                placeRepository.save(p);
            }
        }
    }
}
