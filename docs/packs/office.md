# 創意設計單：上班族（第 2 份）

檔案：`backend/src/main/resources/data/packs/office.json`

```
主題包名稱：下班動一動
給誰：上班族
一句故事：坐了一整天，下班先別急著回家。平日晚上動 30 分鐘就算數。
任務：
  1. 平日 18 點後打卡 3 次
  2. 河濱路跑：大佳河濱、愛河河畔，擇一打卡 1 次
  3. 平日累積 15 公里
  4. 參加 1 次揪團
專屬徽章：下班俠／公事包／稀有
自創一般徽章 1：月光騎士／晚上 6 點到凌晨 4 點騎車打卡 5 次／普通
想要但系統沒有的條件：雨天打卡（不做，因為要存當時的天氣）
```

設計說明：
- 從 `docs/WORK_PACKAGES_2.md` 的範例改來。第 2 版把大佳河濱（台北）和愛河（高雄）合成「擇一」，因為下班後很難兩邊都跑。
- 之後改內容時，`office.json` 的 `version` 要加 1，後端才會重新匯入。
- 專屬徽章圖示是 `android/app/src/main/res/drawable/ic_pack_briefcase.xml`，代碼 `briefcase`，需要第 4 份登記進 `AchievementsFragment.iconRes`。
- 徽章代碼 PACK_OFFICE、MOON_RIDER，和其他主題包、GamificationSeeder 現有的徽章不重複。
