/**
 * 工作包 F 統計儀表板（功能 #14）。
 * 運動量、地區分布、習慣分析、進步趨勢 / Activity, regions, habits, trends
 *
 * API：GET /api/stats?range=week|month|year&date=yyyy-MM-dd（StatsController → StatsService）
 * 所有數字都由打卡資料算出來；打卡資料只從 CheckinSource 讀。
 * All figures are computed from check-ins, which are read only through CheckinSource.
 *
 * 【給第 3 份】checkins 做好後，請照 CheckinSource 的說明加一個 @Primary 的實作，並在打卡成功後呼叫
 * GamificationService.evaluate(userId)。之後 SampleCheckin* 四個檔案和 /api/stats/sample-checkins 可以刪掉。
 * [For share 3] Once checkins exist, add a @Primary implementation as CheckinSource describes and call
 * GamificationService.evaluate(userId) after a successful check-in. The four SampleCheckin* files and
 * /api/stats/sample-checkins can then be deleted.
 *
 * 只有本工作包的負責人修改這個資料夾 / Only this work package's owner edits this folder.
 * 畫面規格見 docs/ui/SCREENS.md / Screen specs: docs/ui/SCREENS.md
 */
package com.sportmap.stats;
