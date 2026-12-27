# 第二輪工作包：老師的新點子（2026-12-26）

第一輪六份都已合進 `main`。這一輪把老師上次開會給的點子分成六份，**沿用原本的份**，不用重新認領。

- 可以點的新畫面：https://claude.ai/artifact/8UubJRkMxCZjnqx566JhLs （標題「老師的新點子 · 第七批」，畫面 31～36，加上既有畫面的新入口）
- 畫面編號與連結：`docs/ui/SCREENS.md`
- 寫程式前先看 `docs/DEVELOPMENT.md`；把 `docs/AI_MANUAL.md` 和你那一份的內容一起貼給 AI

## 老師的點子變成什麼

| 點子 | 做成什麼 | 畫面 | 主要負責 |
|---|---|---|---|
| 願望清單（年、月） | 「足跡」多一個「願望」分頁：選年份，看 12 個月想去哪裡；去打卡就自動變成「已實現」，並算出年度達成率 | 31 | 第 3 份 |
| 運動清單（主題 package） | 「我的 → 運動清單」：選一個主題包，照任務打卡，全部完成拿專屬徽章 | 32、33 | 第 1 份 |
| 看朋友的獎章 | 排行榜點朋友 → 獎章牆，看他有、我還沒有的徽章；同時補完「加好友」 | 35、36 | 第 5 份 |
| 按鈕看地圖上的徽章點亮 | 地圖首頁「徽章」按鈕：選一枚徽章，地圖只強調有關的地點 | 34 | 第 2 份（畫面）＋第 4 份（計算） |
| 規劃行程加圖形 | 登山行程的爬升剖面圖，拖動看該點海拔和預計到達時間 | 27 | 第 2 份 |
| （管理與分析） | 後台「主題包管理」：上下架、改任務、看哪個主題受歡迎、大家卡在哪一關 | 20 | 第 6 份 |

**交友只透過揪團**：揪團可以標主題包，主題包頁面列出同主題的揪團。不做一對一配對，也不顯示陌生人名單，因為這會牽涉位置隱私和騷擾問題。

---

## 每個人都要做：設計一個主題包和徽章

主題包剛好六個，**一人認領一個，內容自己發揮**：名稱、故事、任務、專屬徽章，再另外自創 1～2 枚一般徽章。

| 老師給的方向 | 起頭的點子（可以整個換掉） | 代碼 | 誰認領 |
|---|---|---|---|
| 提升體態、猛男 | 一週運動 3 次、七星山 | `body` | 第 1 份 |
| 約會 | 淡水金色水岸看夕陽、日月潭環湖 | `date` | |
| 聯誼、交友 | 秀姑巒溪泛舟、參加 1 次揪團 | `friends` | 第 5 份（[設計單](packs/friends.md)） |
| 老人 | 只放難度「入門」的步道 | `senior` | 第 3 份（[設計單](packs/senior.md)） |
| 上班族 | 平日 18 點後打卡、河濱路跑（下面的範例） | `office` | 第 2 份（[設計單](packs/office.md)） |
| 紓壓 | 砂卡礑步道、十七公里海岸線 | `relax` | 第 6 份（[設計單](packs/relax.md)） |

想做老師沒提到的主題也可以，代碼自己取（小寫英文，15 個字以內），先在群組說一聲避免重複。

**四條底線：**
1. 地點要用資料庫裡有的 39 個（見本文最後），名稱要一字不差。
2. 任務要能從打卡或揪團算出來，只能用下面「可以用的條件」。
3. 名稱不要讓人不舒服。例如「把妹」改成「約會」，也不要評論別人的身材或年紀。
4. 徽章圖案用風格指南的線條圖示（線寬 1.8，不用 emoji），稀有度顏色照 `docs/ui/STYLE_GUIDE.md`。

### 創意設計單（空白，複製去填）

```
主題包名稱（10 字內）：
給誰：
一句故事（40 字內）：
任務（3～5 個，寫清楚條件和目標數字）：
  1.
  2.
  3.
專屬徽章：名字（6 字內）／圖案想畫什麼／稀有度（稀有、史詩、傳說）
自創一般徽章 1：名字／怎樣拿到／稀有度
自創一般徽章 2（可不填）：
想要但系統沒有的條件：
```

### 填好的範例

```
主題包名稱：下班動一動
給誰：上班族
一句故事：坐了一整天，下班先別急著回家。平日晚上動 30 分鐘就算數。
任務：
  1. 平日 18 點後打卡 3 次
  2. 大佳河濱路跑打卡 1 次
  3. 平日累積 15 公里
  4. 愛河河畔路跑打卡 1 次
  5. 參加 1 次揪團
專屬徽章：下班俠／公事包／稀有
自創一般徽章 1：月光騎士／晚上 6 點後騎車打卡 5 次／普通
想要但系統沒有的條件：雨天打卡（不做，因為要存當時的天氣）
```

### 可以用的條件

| 欄位 | 意思 | 主題包任務 | 一般徽章 |
|---|---|---|---|
| `type` = `CHECKINS` | 打卡幾次 | ✓ | ✓ |
| `type` = `PLACES` | 去過幾個不同的地點 | ✓ | ✓ |
| `type` = `BAIYUE` | 登上幾座不同的百岳 | ✓ | ✓ |
| `type` = `COUNTIES` | 幾個不同的縣市 | ✓ | ✓ |
| `type` = `SPORTS` | 幾種不同的運動 | ✓ | ✓ |
| `type` = `DISTANCE_KM` | 累積公里 | ✓ | ✓ |
| `type` = `CLIMB_M` | 累積爬升公尺（目前只有合歡山、玉山、雪山、七星山有爬升資料，其他山算 0） | ✓ | ✓ |
| `type` = `GROUP_JOIN` | 參加幾次揪團（報名了，而且集合時間已過） | ✓ | ✗ |
| `sport` | 只算 `HIKE`、`WATER`、`RUN` 或 `BIKE` | ✓ | ✓ |
| `region` | 只算 `NORTH`、`CENTRAL`、`SOUTH`、`EAST` | ✓ | ✓ |
| `months` | 只算這些月份，例如 `"12,1,2"` | ✓ | ✓ |
| `minElevation` | 海拔至少幾公尺（沒有海拔資料的地點不算） | ✓ | ✓ |
| `hourFrom`、`hourTo` | 開始時間在幾點到幾點之間；`18`、`4` 代表晚上 6 點到凌晨 4 點 | ✓ | ✓ |
| `places` | 只算這些地點名稱 | ✓（新） | ✗ |
| `weekdays` | 只算星期幾，`1` 是星期一，`7` 是星期日 | ✓（新） | ✗ |
| `difficulty` | 只算難度 `入門`、`中級` 或 `進階` 的地點 | ✓（新） | ✗ |
| `perWeek` = `true` | 要在同一週內達成（只能配 `CHECKINS`） | ✓（新） | ✗ |

標「新」的由第 1 份做。一般徽章用現有的 `gamification/Rule`，所以少四個條件。

### 檔案格式

每個人只加**自己的一個檔案**：`backend/src/main/resources/data/packs/<代碼>.json`。六個人六個檔，不會衝突。

```json
{
  "code": "office",
  "version": 1,
  "name": "下班動一動",
  "audience": "給上班族",
  "story": "坐了一整天，下班先別急著回家。平日晚上動 30 分鐘就算數。",
  "designer": "範例",
  "icon": "briefcase",
  "tasks": [
    { "title": "平日 18 點後打卡", "hint": "任何地點、任何運動", "type": "CHECKINS", "target": 3, "weekdays": [1, 2, 3, 4, 5], "hourFrom": 18, "hourTo": 24 },
    { "title": "大佳河濱路跑打卡", "hint": "指定地點", "type": "CHECKINS", "target": 1, "places": ["大佳河濱路跑"] },
    { "title": "平日累積公里", "hint": "任何運動", "type": "DISTANCE_KM", "target": 15, "weekdays": [1, 2, 3, 4, 5] },
    { "title": "愛河河畔路跑打卡", "hint": "指定地點", "type": "CHECKINS", "target": 1, "places": ["愛河河畔路跑"] },
    { "title": "參加揪團", "hint": "在社群報名並完成", "type": "GROUP_JOIN", "target": 1 }
  ],
  "badge": { "code": "PACK_OFFICE", "name": "下班俠", "description": "完成「下班動一動」全部任務", "rarity": "RARE", "icon": "briefcase" },
  "extraBadges": [
    { "code": "MOON_RIDER", "name": "月光騎士", "description": "晚上 6 點後騎車打卡 5 次", "rarity": "COMMON", "icon": "bike",
      "rule": { "type": "CHECKINS", "target": 5, "sport": "BIKE", "hourFrom": 18, "hourTo": 4 } }
  ]
}
```

- `code`：主題包用小寫，徽章用大寫。都不能和別人重複，徽章也不能和 `GamificationSeeder` 裡現有的重複。
- 徽章 `name` 最多 20 字、`description` 最多 100 字（資料表的欄位長度）。
- `designer` 寫「第 N 份」，不要寫真名。
- **改內容要把 `version` 加 1**。後端啟動時只匯入版本比較新的檔案，所以管理員在後台改過的目標不會被蓋掉。
- 圖示：可以用現有的 `pin`、`mountain`、`snow`、`moon`、`bike`、`wave`、`sun`、`run`、`flag`、`target`、`route`、`star`。要新的圖示，就自己加一個 `android/app/src/main/res/drawable/ic_pack_<代碼>.xml`，再請第 4 份把代碼登記進 `AchievementsFragment.iconRes`。

---

## 目前進度（2026-12-28，第 1、2、3、5、6 份合在一起之後）

| 份 | 做好了 | 還沒做 | 在等誰 |
|---|---|---|---|
| 1 | 運動清單兩個畫面、進度計算、`body` 主題包 | 主題包頁面列出同主題的揪團（第 5 份的 `GET /api/groups?pack=` 已經好了）、`PackProgressSource`、`users.role`、刪除帳號時清掉 `user_packs` | — |
| 2 | 爬升剖面圖、徽章地圖畫面、加入願望（已接上第 3 份）、`office` 主題包 | — | 第 4 份的徽章 API |
| 3 | 願望清單後端和畫面、`senior` 主題包 | — | — |
| 4 | — | 三個徽章 API、匯入主題包徽章、登記圖示 `battery`（`ic_pack_relax`）、`tea`（`ic_pack_senior`）和 `briefcase`（`ic_pack_briefcase`）、認領主題包 | — |
| 5 | 加好友、朋友的獎章畫面、揪團標主題、`GroupJoinCounter`（已接上第 1 份）、`friends` 主題包 | 刪除帳號時清掉 `friend_requests` | 第 4 份的「別人的徽章」API |
| 6 | 打卡審核、累積打卡、主題包管理畫面（數字還是示範）、`relax` 主題包 | 主題包管理改讀第 1 份的資料表（已經可以接）、後台登入、使用者管理 | 後台登入等第 1 份的 `users.role` |

只剩 `date`（約會）還沒有人認領，留給第 4 份。

---

## 開工順序

| 階段 | 誰 | 做什麼 |
|---|---|---|
| 0 | 全組 | 認領主題，填創意設計單（不用等程式） |
| 1 | 第 1、3、4 份 | 先把 API 和資料表做出來，回傳格式照本文，內容先用示範資料也可以 |
| 2 | 第 2、5、6 份 | 同時用示範資料做畫面，API 好了再接 |
| 3 | 組長 | 整合、測試、準備 Demo |

**組長先做的共用準備**（其他人不要自己改這些檔案）：
- `AndroidManifest.xml` 註冊：`.goal.PacksActivity`、`.goal.PackDetailActivity`、`.map.BadgeMapActivity`、`.social.FriendBadgesActivity`、`.social.AddFriendActivity`。類別存在之後才能註冊，所以由組長先放空白的 Activity，或等各份第一次上傳時補。
- `res/values/`：測試要用的新 id。各份在群組列出需要的名稱。
- `docs/DEVELOPMENT.md` 的資料夾表：加上 `goal/`（第 1 份）和 `wish/`（第 3 份）。

**跨份的約定**（避免互相改對方的檔案）：

| 誰需要 | 誰提供 | 怎麼接 |
|---|---|---|
| 第 1 份要知道「參加過幾次揪團」 | 第 5 份 | 第 1 份在 `goal/` 定義介面 `GroupJoinCounter`，第 5 份在 `social/` 寫 `@Component` 實作。做法和現有的 `profile/FriendshipChecker` 一樣 |
| 第 4 份要知道「這個人完成主題包了嗎」 | 第 1 份 | 第 4 份在 `gamification/` 定義介面 `PackProgressSource`，第 1 份在 `goal/` 實作 |
| 第 4 份要讀主題包檔案裡的徽章 | 第 1 份 | 第 1 份提供 `goal/PackFiles.load()`，兩份共用，不要各寫一套讀檔 |
| 第 6 份要改主題包 | 第 1 份 | 第 6 份用第 1 份的 Repository，自己的規則寫在 `admin/AdminPackService` |
| 第 6 份的後台登入 | 第 1 份 | `users.role` 欄位和 `SecurityConfig` 由第 1 份加，登入頁由第 6 份做 |

```java
// goal/GroupJoinCounter.java：第 5 份實作 / implemented by share 5
int joinedSince(long userId, LocalDateTime since);

// gamification/PackProgressSource.java：第 1 份實作 / implemented by share 1
// verifiedOnly = true 時只算已驗證的打卡 / counts verified check-ins only when true
boolean isCompleted(long userId, String packCode, boolean verifiedOnly);
```

---

## 第 1 份　運動清單（主題包）

**畫面：** 32 運動清單、33 主題包詳情、15 我的（設定區最上面多一列「運動清單」）

**可以改的資料夾：** 兩邊的 `goal/`（新）、`profile/`、`auth/`

**API**（都要登入）

| 方法 | 路徑 | 做什麼 |
|---|---|---|
| GET | `/api/packs` | 上架中的主題包，含我有沒有開始、完成幾個任務 |
| GET | `/api/packs/{code}` | 一個主題包的任務與進度 |
| POST | `/api/packs/{code}/start` | 開始這個主題包。重複按不會重新計算 |

`GET /api/packs/office` 回傳：

```json
{
  "code": "office", "name": "下班動一動", "audience": "給上班族", "story": "坐了一整天……", "icon": "briefcase",
  "startedAt": "2026-12-20T09:00:00", "completedAt": null, "doneTasks": 2, "totalTasks": 5,
  "tasks": [
    { "id": 1, "title": "平日 18 點後打卡", "hint": "任何地點、任何運動", "current": 2, "target": 3, "unit": "次", "done": false }
  ],
  "badge": { "code": "PACK_OFFICE", "name": "下班俠", "rarityLabel": "稀有", "icon": "briefcase", "earned": false }
}
```

`GET /api/packs` 回傳同樣欄位的清單，不含 `tasks` 和 `badge`，多一個 `nextStep` 文字（例如「平日 18 點後再打卡 1 次」）。

**資料表**

| 表 | 欄位 |
|---|---|
| `theme_packs` | `id`、`code`（唯一）、`name`、`audience`、`story`、`designer`、`icon`、`listed`、`file_version`、`updated_at` |
| `theme_pack_tasks` | `id`、`pack_id`、`seq`、`title`、`hint`、`task_type`、`target`、`sport`、`region`、`months`、`min_elevation`、`hour_from`、`hour_to`、`place_names`、`weekdays`、`difficulty`、`per_week` |
| `user_packs` | `id`、`user_id`、`pack_id`、`started_at`、`completed_at`（`user_id` + `pack_id` 唯一） |

**怎麼算進度**
1. 用 `stats/CheckinSource.forUser(userId)` 拿打卡，留下 `startedAt` 之後的。
2. 先用新條件（`places`、`weekdays`、`difficulty`、`perWeek`）過濾。
3. 其他條件組成 `gamification/Rule`，交給現成的 `RuleEvaluator.evaluate(rule, false, 打卡)`。不要重寫一套。
4. `GROUP_JOIN` 改問 `GroupJoinCounter`；還沒有實作時當成 0，不能壞掉。

補登也會讓任務前進，但專屬徽章只認已驗證的打卡（和現有的稀有徽章規則一致），畫面上要寫清楚。

**展示：** 我的 → 運動清單 → 開始「下班動一動」→ 用模擬器打一次卡 → 回來看任務前進 → 全部完成後徽章解鎖。

**加分項：** 體重紀錄（自己輸入、折線圖用 `stats/LineChartView`）。**只有自己看得到**，不進排行榜、動態和朋友頁面，也不給健康建議。

---

## 第 2 份　爬升剖面圖、徽章地圖（組長）

**進度（2026-12-28）：** 剖面圖、徽章地圖畫面、「加入願望」、真的造訪紀錄都做好了，加入的願望會出現在第 3 份的願望清單。還在等第 4 份的兩個徽章 API（現在顯示示範資料並標示），做好後 App 會自動改用真資料，不用再改 App。

**畫面：** 27 規劃行程、34 徽章地圖、1 地圖首頁（「徽章」按鈕）、2 地點詳情（「加入願望」按鈕、「在地圖上看」）

**可以改的資料夾：** App 的 `map/`、`trip/`；後端的 `place/`、`trip/`

**API**（公開，不用登入）：`GET /api/places/{id}/elevation`

有沿途海拔的例子：

```json
{
  "placeId": 2, "source": "臺灣登山申請一站式服務網 hike.taiwan.gov.tw",
  "distanceKm": 10.9, "climbM": 1352, "averageGradePercent": 12,
  "steepest": { "fromKm": 8.5, "toKm": 10.9, "gradePercent": 23 },
  "points": [ { "km": 0.0, "elevationM": 2600, "name": "塔塔加登山口" }, { "km": 8.5, "elevationM": 3402, "name": "排雲山莊" }, { "km": 10.9, "elevationM": 3952, "name": "玉山主峰" } ]
}
```

- 有沿途海拔時回傳 `points` 和 `source`；沒有就回空的 `points`，`source` 和 `steepest` 是 `null`。
- 推估由 App 做（`trip/ElevationProfile`）：沒有沿途海拔、但有距離和爬升（資料裡的或使用者自己填的）時，畫一條推估的線，標「示意，非實測」。推估的線看不出哪裡最陡，所以不標最陡段。
- 連距離或爬升都沒有時不畫圖。

**資料表：** `place_profiles`：`id`、`place_id`、`seq`、`distance_km`、`elevationm`、`waypoint`、`source`。內容放在 `backend/src/main/resources/data/elevation-profiles.tsv`，後端啟動時自動匯入，**來源一定要寫下來**。目前**四條路線都先用推估**：玉山主峰的 3 個點已經寫在檔案裡，但還沒打開原網頁核對，所以先停用；核對後把那三行開頭的 `#` 刪掉，重開後端就會啟用（改錯一行時，後端會印出第幾行看不懂並先跳過那條路線）。合歡山主峰、雪山主峰、七星山還沒找到可靠的沿途海拔。

**App 要新增：** `trip/ElevationProfileView`（自己用 Canvas 畫，參考 `stats/LineChartView`，不加套件）和 `map/BadgeMapActivity`（重用 `TaiwanMapView`，多一種「還可以去」的空心圖釘；用 `EXTRA_CODE` 指定徽章）。

**規則**
- 剖面圖只有登山才顯示，畫上山單程。
- 每一段的時間用 `TripPlanActivity.walkingMinutes` 同一條公式，全部加起來要等於預估時間的上山部分。
- 徽章地圖的資料來自第 4 份的 `GET /api/achievements/{code}/places`，不要在 App 裡自己算條件。
- 「加入願望」呼叫第 3 份的 `POST /api/wishes`。

**順便補完：** 地點詳情的「造訪紀錄」和「可以得到的徽章」目前還是示範資料，改成真的。

**要先修的資料：** 39 個地點的座標只有小數 2 位，誤差最多 700 多公尺，但 GPS 打卡要在 200 公尺內，**真的到現場可能打不了卡**。要把座標補到小數 4 位以上，`DemoData` 也要一起改。`PlaceSeeder` 只補空欄位，不會改已經有的座標，所以大家現有的資料庫要另外更新。

**展示：** 規劃行程選合歡山 → 拖動剖面圖看時間 → 換成日月潭，剖面圖消失 → 回地圖按「徽章」→ 選北部制霸 → 點一個還沒去的地點。

---

## 第 3 份　願望清單

**畫面：** 31 願望清單、5 和 7（分頁多一個「願望」）

**可以改的資料夾：** 兩邊的 `wish/`（新）、`footprint/`、`checkin/`

**API**（都要登入，只看得到自己的）

| 方法 | 路徑 | 內容 |
|---|---|---|
| GET | `/api/wishes?year=2026` | 這一年的願望和達成率 |
| POST | `/api/wishes` | `{ "placeId": 2, "targetYear": 2027, "targetMonth": 1, "note": "想看日出" }`，`targetMonth` 可以是 `null`（還沒排月份） |
| PUT | `/api/wishes/{id}` | 改年、月、備註，例如把過期的移到明年 |
| DELETE | `/api/wishes/{id}` | 移除 |

```json
{
  "year": 2026, "total": 10, "fulfilled": 6, "ratePercent": 60, "lastYearRatePercent": 67,
  "wishes": [
    { "id": 5, "placeId": 1, "placeName": "合歡山主峰", "county": "南投縣", "sport": "HIKE",
      "targetYear": 2026, "targetMonth": 1, "note": "看雪", "fulfilledAt": "2026-01-18T09:30:00", "verified": true, "overdue": false }
  ]
}
```

**資料表：** `wishes`：`id`、`user_id`、`place_id`、`target_year`、`target_month`（可空）、`note`、`created_at`、`fulfilled_at`、`fulfilled_check_in_id`（`user_id` + `place_id` + `target_year` 唯一，重複加入回 409）。

**App 已經在用（地點詳情的「加入願望」，`map/WishApi`）：** `POST` 要回傳新增的那一筆，格式和上面 `wishes` 裡的一筆相同；`GET ?year=` 用來判斷這個地點是不是已經在清單裡。

**規則**
- 欄位**不能**叫 `year` 或 `month`：測試用的 H2 會建表失敗。
- 每次 `GET` 時檢查還沒實現的願望：同一個地點、在 `created_at` 之後的第一次打卡就算實現，並存起來。只看真的打卡（`checkin/CheckInRepository`），不要用示範歷史打卡，不然一加入就變成已實現。
- 補登也算實現，但要顯示「補登」標籤。
- 月份過了還沒去，標「這個月沒去成」，可以一鍵移到明年。

**App：** 新增 `wish/WishlistFragment`。`footprint/FootprintsFragment` 現在的 `Segment` 只能放 2 格，改用現成的 `common/ui/SegmentGroup`。

**展示：** 地點詳情按「加入願望」→ 足跡 → 願望，看到 1 月多一個點 → 去那個地點打卡 → 回來變成「已實現」，達成率上升。

---

## 第 4 份　徽章地圖的計算、別人的徽章

**畫面：** 34 徽章地圖（提供資料）、4 成就（「徽章地圖」按鈕）、3 打卡完成頁（顯示真的新徽章，和第 3 份協調由誰改）

**可以改的資料夾：** 兩邊的 `gamification/`、`stats/`

**API**

| 方法 | 路徑 | 登入 | 做什麼 |
|---|---|---|---|
| GET | `/api/achievements/{code}/places` | 要 | 這枚徽章和哪些地點有關、哪些已經算進去 |
| GET | `/api/achievements/for-place/{placeId}` | 要 | 在這個地點打卡能推進哪些徽章，回傳 `{ "badges": [ … ] }`，每一枚的格式和 `/api/achievements` 相同；任何地點都算的徽章不用列（地點詳情用） |
| GET | `/api/users/{username}/achievements` | 可不登入 | 別人的徽章，格式和 `/api/achievements` 相同 |

```json
{
  "code": "NORTH_MASTER", "name": "北部制霸", "description": "在北部點亮 10 個地點", "rarityLabel": "稀有",
  "current": 7, "target": 10, "unit": "個地點", "earned": false, "anyPlace": false,
  "places": [ { "placeId": 4, "lit": true }, { "placeId": 18, "lit": false } ]
}
```

**規則**
- `unit` 是進度的單位：`個地點`、`個縣市`、`次`、`km`、`m`，畫面用來寫「再去 3 個地點就能拿到」。
- `places` 用徽章條件裡和地點有關的部分篩選：`sport`、`region`、`minElevation`，以及 `BAIYUE` 只留百岳。只有時間或次數條件的徽章（例如夜行者），`anyPlace` 是 `true`。
- `lit` 是我在那裡有**符合全部條件**的打卡。稀有以上只算已驗證，和徽章進度用同一套規則，兩邊數字才會一致。`RuleEvaluator.matches` 目前只有同一個資料夾能用，正好在你的資料夾裡。
- **看別人的徽章一定要先檢查 `PrivacyService.canView(ownerId, viewerId, Section.BADGES)`**，不行就回 403。因為 `GET /api/users/**` 不用登入就能讀，漏掉就會洩漏隱私。只回傳已獲得的徽章，不回傳別人的進度。
- 主題包徽章：`achievements` 表加可空的 `pack_code`，有值就改問 `PackProgressSource`；`extraBadges` 照一般徽章匯入。

**已經改好的（2026-12-26，組長決定）**：有三個目標比現有地點還多，不可能拿到，已經在 `GamificationSeeder` 調低。你拉新版 `main` 就有，不用再改：徽章「環島騎士」12 → 10 個自行車地點、徽章「縣市旅人」22 → 19 個縣市、稱號「環島騎士」東西部各 6 → 3 個。集章冊仍然是 22 縣市。

新增徽章時，`ReachableGoalsTest` 會檢查用現有地點拿不拿得到，目標設太高測試就會失敗。加了 `pack_code` 之後，主題包徽章要另外檢查。

**展示：** 成就 → 徽章地圖 → 切換三枚徽章，地圖跟著變 → 打一次卡，北部制霸從 7 變 8，那個地點打勾。

---

## 第 5 份　朋友的獎章、加好友

**畫面：** 35 朋友的獎章、36 加好友、10 排行榜（點朋友）、13 發起揪團（主題包選項）、9／11／14（右上角加好友）

**可以改的資料夾：** 兩邊的 `social/`、`event/`

**API**（都要登入）

| 方法 | 路徑 | 做什麼 |
|---|---|---|
| GET | `/api/friends` | 我的好友 |
| GET | `/api/friends/search?q=` | 用使用者名稱找人，至少 2 個字；封鎖的人不出現 |
| GET | `/api/friends/requests` | 收到的和送出的邀請 |
| POST | `/api/friends/requests` | `{ "username": "rain_run" }`，送出邀請 |
| POST | `/api/friends/requests/{id}/accept`、`/decline` | 接受、拒絕 |
| DELETE | `/api/friends/requests/{id}` | 取消我送出的邀請 |

`GET /api/friends/search?q=ri` 回傳：

```json
[ { "username": "river_ogawa", "displayName": "河岸小川", "avatarUrl": null, "mutualFriends": 3, "canRequest": true, "status": "NONE" } ]
```

`status` 是 `NONE`、`SENT`、`RECEIVED` 或 `FRIEND`。

**資料表：** `friend_requests`：`id`、`requester_user_id`、`target_user_id`、`status`（`PENDING`、`ACCEPTED`、`DECLINED`）、`created_at`、`responded_at`。`group_ups` 加可空的 `pack_code`。接受後寫進現有的 `friendships`（要用 `CurrentMember` 把帳號對到 `members`）。

**規則**
- 送出邀請前檢查 `PrivacyService.canSendFriendRequest(targetId, requesterId)` 和 `isBlockedEitherWay`。
- 收到邀請、對方接受時，用 `NotificationService.notify(…, NotificationType.FRIEND_ACTIVITY, …)` 發通知。
- 「可能認識的人」只列**有共同好友**的人，不列完全的陌生人。
- 獎章牆的資料來自第 4 份；收到 403 就顯示「沒有公開徽章」。
- 實作第 1 份的 `GroupJoinCounter`。

**示範資料：** 小美、阿哲這些示範好友**沒有真的帳號**，所以查不到徽章。請建 2～3 個示範帳號、連到現有的 `members`，並補一些打卡；其中一個把徽章設成不公開，才能展示隱私效果。

**順便修正：** 排行榜的登山距離用單程，但統計頁用來回，同一個人兩邊數字不同。改成用 `stats/CheckinRecord.of` 的算法。

**展示：** 加好友 → 搜尋、送出邀請 → 用另一個帳號接受 → 排行榜點朋友 → 看「我還沒有」的徽章 → 點一枚跳到徽章地圖。

---

## 第 6 份　主題包管理、補完後台

**畫面：** 20 管理後台的「主題包管理」

**可以改的資料夾：** 後端的 `admin/`、`integration/`、`templates/admin/`、`static/admin/`；App 的 `integration/`

| 頁面 | 內容 |
|---|---|
| `/admin/packs` | 開始人數長條圖、每個任務幾人完成、完成率；上架、下架、改任務目標 |
| `/admin/checkins` | 打卡審核：列出可疑的打卡，可以標成正常或改成補登 |
| `/admin/users` | 使用者列表、停權與恢復 |
| `/admin/places` | 多一欄「累積打卡」 |
| `/admin/login` | 管理員登入 |

**規則**
- **現在 `/admin/**` 不用登入就能開**，加了使用者管理之後就會看到別人的資料，所以登入要排在 `/admin/users` 之前完成。
- 不刪除主題包，只有上架和下架（和地點相同）。已經開始的人，下架後還是可以做完。
- 改了目標，正在進行的人用新目標重算；已經拿到的徽章不收回。
- 每個操作寫進現有的 `admin_actions`。
- 選單在 `templates/admin/fragments.html` 加一項，key 用 `packs`。
- 長條圖用同一個綠色、從 0 開始，每條旁邊寫數字。
- 開始人數、完成人數從 `user_packs` 用 SQL 彙總；每個任務的完成人數用第 1 份的進度計算。

**展示：** 後台看到「體態鍛鍊」只有 14% 完成、大家卡在累積爬升 → 把目標調低 → App 裡的任務目標跟著變 → 數據總覽出現這次操作。這一段同時展示**資訊分析**和**資訊管理**。

---

## 貼給 AI 的開頭（每份都可以用）

先貼 `docs/AI_MANUAL.md` 全文，再貼下面這段，把【 】換成你的內容：

```
我負責第二輪的第【N】份。下面是我這一份的規格，請照著做：
【貼上本文你那一份的整段，加上「跨份的約定」】

請先不要寫程式，先告訴我：
1. 你打算新增和修改哪些檔案（只能在規格寫的資料夾裡）
2. 有沒有哪裡需要組長改共用檔案
3. 分成幾個小步驟，每一步我要怎麼在畫面上確認
我說可以之後，一次做一個步驟。程式註解要中英文都有。不要加任何套件。
後端每個 API 都要有測試；App 新畫面要在 ScreenSmokeTest 加測試。
```

## 完成前自己檢查

- [ ] 後端關掉時，App 顯示示範資料或提示，不會閃退
- [ ] 新的假資料都標了「示範資料」
- [ ] 別人的資料有檢查隱私；自己的資料用 `CurrentUser.id()`，不是寫死 1
- [ ] `./mvnw test` 和 `./gradlew testDebugUnitTest` 都通過
- [ ] 自己的主題包檔案能匯入，任務都做得到
- [ ] 能照「展示」那一行從頭點到尾

## 可以用的 39 個地點

| 運動 | 入門 | 中級 | 進階 |
|---|---|---|---|
| 登山 | 合歡山主峰、七星山、基隆山、拉拉山巨木步道、華山觀光步道、柴山、砂卡礑步道 | 五指山、火炎山、大坑頭嵙山、阿里山大塔山、抹茶山聖母步道 | 玉山主峰、雪山主峰、大霸尖山 |
| 水上 | 小琉球浮潛、墾丁南灣、和平島海水浴池、福隆海水浴場、通霄海水浴場、漁光島海灘、杉原灣浮潛 | 秀姑巒溪泛舟 | 龜山島海泳 |
| 路跑 | 大佳河濱路跑、蘭潭環湖路跑、愛河河畔路跑 | — | 台南古都馬拉松、田中馬拉松 |
| 自行車 | 淡水金色水岸自行車道、十七公里海岸線、東豐自行車綠廊、王功漁港自行車道、旗津海岸自行車道、冬山河自行車道 | 日月潭環湖、太魯閣峽谷、花東縱谷、石門水庫環湖 | — |

**各區數量：** 北部 14、中部 11、南部 9、東部 5（共 39 個地點、19 個縣市）；自行車 10 個，其中宜蘭、花蓮、台東共 3 個；離島沒有地點。
