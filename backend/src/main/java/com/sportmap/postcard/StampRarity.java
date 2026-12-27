package com.sportmap.postcard;

import java.util.Set;

import com.sportmap.gamification.Rarity;
import com.sportmap.place.Place;

/**
 * 地點郵票的稀有度：百岳前 10 名是傳說、其他百岳是史詩、離島或難度「進階」是稀有，其他是普通。
 * A place stamp's rarity: top-10 peaks are legendary, other 100-peaks epic, islands or 進階 (hard) rare, else common.
 */
final class StampRarity {

    // places 沒有「離島」欄位，所以列出名稱（地點名稱不能改）/ No island column in places, so names are listed
    private static final Set<String> ISLANDS = Set.of("小琉球浮潛", "龜山島海泳");

    private StampRarity() {
    }

    static Rarity of(Place place) {
        Integer rank = place.getBaiyueRank();
        if (rank != null) {
            return rank <= 10 ? Rarity.LEGENDARY : Rarity.EPIC;
        }
        return ISLANDS.contains(place.getName()) || "進階".equals(place.getDifficulty()) ? Rarity.RARE : Rarity.COMMON;
    }
}
