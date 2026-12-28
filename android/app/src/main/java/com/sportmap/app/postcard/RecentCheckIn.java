package com.sportmap.app.postcard;

import android.content.Context;
import android.content.Intent;

import androidx.lifecycle.LifecycleOwner;

import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.PlaceApi;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 找 2 小時內還能寄明信片的 GPS 打卡，這樣離開打卡畫面後也還能回來寄，收到明信片後也能在現場直接回信。
 * Finds a GPS check-in from the last 2 hours, so a postcard can still be sent after leaving the check-in screen, and a
 * received one can be answered on the spot.
 */
final class RecentCheckIn {

    interface Found {
        void run(PostcardApi.CheckIn checkIn, Intent write);
    }

    private RecentCheckIn() {
    }

    static void find(Context c, LifecycleOwner owner, PostcardApi api, Found found, Runnable none, Api.Fail fail) {
        Api.call(api.checkIns(), owner, list -> {
            PostcardApi.CheckIn latest = null;
            LocalDateTime now = PostcardTexts.now();
            for (PostcardApi.CheckIn ci : list) {
                Duration left = PostcardTexts.timeLeft(ci.checkedInAt, now);
                boolean open = "GPS".equals(ci.method) && ci.verified && left != null && !left.isNegative() && !left.isZero();
                // 同樣格式的時間可以直接比字串 / Times in the same format compare as text
                if (open && (latest == null || ci.checkedInAt.compareTo(latest.checkedInAt) > 0)) {
                    latest = ci;
                }
            }
            if (latest == null) {
                none.run();
                return;
            }
            PostcardApi.CheckIn chosen = latest;
            // 寫明信片要用地點的座標檢查照片 / The write screen checks the photo against the place's coordinates
            Api.call(ApiClient.create(PlaceApi.class).getPlace(chosen.placeId), owner,
                    place -> found.run(chosen, PostcardWriteActivity.intent(c, chosen.id, chosen.checkedInAt, place)), fail);
        }, fail);
    }
}
