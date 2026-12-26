package com.sportmap.app.map;

import com.sportmap.app.gamification.GamificationModels;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;

/**
 * 徽章和地點的關係，由第 4 份的後端計算（docs/WORK_PACKAGES_2.md 第 4 份）。要登入。
 * 第 4 份還沒做好時會回 404，畫面改用 BadgeMapDemo 的示範資料。
 *
 * Which places relate to which badges, computed by share 4's backend (docs/WORK_PACKAGES_2.md, share 4). Needs sign-in.
 * Until share 4 builds it the backend answers 404 and the screens use BadgeMapDemo.
 */
public interface BadgePlacesApi {

    /** 這枚徽章和哪些地點有關、哪些已經算進去 / The places related to a badge and which of them already count */
    @GET("api/achievements/{code}/places")
    Call<BadgePlaces> places(@Path("code") String code);

    /** 在這個地點打卡能推進的徽章 / Badges that a check-in at this place helps with */
    @GET("api/achievements/for-place/{placeId}")
    Call<GamificationModels.Achievements> forPlace(@Path("placeId") long placeId);

    /** GET /api/achievements/{code}/places */
    class BadgePlaces {
        public String code;
        public String name;
        public String description;
        public String rarityLabel;   // 普通、稀有、史詩、傳說
        public int current;
        public int target;
        public String unit;          // 進度的單位：個地點、次、km、m / Unit of the progress
        public boolean earned;
        public boolean anyPlace;     // true = 任何地點都算 / true = any place counts
        public List<Item> places;
    }

    /** 一個相關的地點 / One related place */
    class Item {
        public long placeId;
        public boolean lit;          // true = 已算進這枚徽章 / true = already counts

        public Item() {
        }

        Item(long placeId, boolean lit) {
            this.placeId = placeId;
            this.lit = lit;
        }
    }
}
