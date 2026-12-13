package com.sportmap.stats;

import java.util.List;

/**
 * 統計與成就讀打卡資料的唯一入口。
 *
 * 現在用的是暫時的 SampleCheckinSource（示範打卡）。第 3 份的 checkins 資料表和 API 做好後：
 *   1. 寫一個 class 實作這個介面，把 checkins 每一筆轉成 CheckinRecord（可用 CheckinRecord.of 補距離和時間），
 *      加上 @Component 和 @Primary。
 *   2. 打卡成功後呼叫 GamificationService.evaluate(userId)，就會拿到新解鎖的徽章、章、稱號給打卡結果畫面顯示。
 *   3. 確認沒問題後刪掉 SampleCheckin、SampleCheckinRepository、SampleCheckinSeeder、SampleCheckinSource。
 * 統計和成就的程式完全不用改。
 *
 * The single way statistics and achievements read check-ins.
 * For now the temporary SampleCheckinSource (sample check-ins) is used. Once share 3's checkins table and API exist:
 *   1. Write a class implementing this interface that converts each check-in to a CheckinRecord
 *      (CheckinRecord.of fills in distance and minutes), annotated @Component and @Primary.
 *   2. After a successful check-in call GamificationService.evaluate(userId) to get the newly unlocked badges,
 *      stamps and titles for the check-in result screen.
 *   3. Then delete SampleCheckin, SampleCheckinRepository, SampleCheckinSeeder and SampleCheckinSource.
 * The statistics and achievement code does not change.
 */
public interface CheckinSource {

    /** 某人的所有打卡，依時間由舊到新 / All of a user's check-ins, oldest first */
    List<CheckinRecord> forUser(long userId);

    /** true＝資料是示範打卡，App 會標「示範資料」/ true = sample data; the app labels it 示範資料 */
    boolean isSample();
}
