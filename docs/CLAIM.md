# 工作認領表（六人六份）

> **第二輪（2026-12-26 起）**：老師的新點子，沿用原本的份，內容在 `docs/WORK_PACKAGES_2.md`。每人另外要認領一個主題包。

看完互動原型後，在「負責人」欄填上自己的名字，**一人認領一份**。每一份都包含：該畫面的**後端 API＋MySQL 資料表＋把 App 畫面的示範資料換成真的功能**，由同一個人從頭做到尾，比較不會互相卡住。App 畫面的排版已經由組長先做好（見 `docs/DEVELOPMENT.md`「畫面已經先做好了」），只換資料，不改排版和顏色。

每一份由原本的工作包 A～K 組成，程式碼資料夾仍用原本的套件名稱（見 `docs/DEVELOPMENT.md` 的對照表）。

| 份 | 名稱 | 包含工作包 | 畫面（見 `docs/ui/SCREENS.md`） | 功能 | 要先等誰 | 負責人 |
|---|---|---|---|---|---|---|
| 1 | 會員帳號與設定 | A＋B | 15、16、17、19、21～25 | #1 #2 #3 #4 #13 | 無（**最先做**） | |
| 2 | 地圖地點與行程安全 | C＋I | 1、2、26、27、28 | #5 #6 #21 #22 #23 | 無（**最先做**） | |
| 3 | 打卡防作弊與足跡日誌 | D＋E | 3、5、6、8 | #7 #8 #9 #10 #12 | 1、2 | |
| 4 | 統計分析與遊戲化 | F＋G | 4、7（＋#19 待設計） | #14 #15 #16 #17 #18 #19 #20 | 3 | |
| 5 | 社群與賽事 | H＋J | 9～14、29、30 | #24 #25 #26 #27 | 1、3 | 汪宥安 |
| 6 | 外部串接與管理後台 | K | 18、20（＋GPX 上傳待設計） | #11 #28 | 2、3 | |

---

## 第 1 份　會員帳號與設定（A＋B）

- **App：** `auth/`（歡迎、註冊＋Email 驗證碼、登入、新手設定、訪客模式）、`profile/`（我的、編輯個人資料、通知中心、隱私與雲端同步）。
- **後端：** `POST /api/auth/register`、`POST /api/auth/verify`、`POST /api/auth/login`（回傳 token）、`GET/PUT /api/me`、`GET /api/notifications`、`GET/PUT /api/me/privacy`。
- **資料表：** `users`（密碼要雜湊，不能存明碼）、`user_sports`（偏好運動）、`notifications`、`privacy_settings`。
- **要換掉的示範資料：** `LoginActivity` 寫死的 trail@example.com、`ProfileFragment` 的名字與數字、通知清單。
- **交給別人：** 登入後的 token 怎麼帶進 `ApiClient`（其他五份都要用），**請最早定好並寫進 `docs/DEVELOPMENT.md`**。
- **可展示：** 註冊新帳號 → 收驗證碼 → 新手設定 → 登出再登入，資料還在。

## 第 2 份　地圖地點與行程安全（C＋I）

- **App：** `map/`（地圖首頁、地點詳情）、`trip/`（我的行程、規劃行程、行進中）。
- **後端：** 已有 `GET /api/places?sport=`（參考範例）；新增 `GET /api/places/{id}`、`GET/POST /api/trips`、`PUT /api/trips/{id}/status`（出發／回報平安／逾時）、緊急聯絡人。
- **資料表：** `places`（已有，補欄位與更多真實地點）、`trips`、`trip_members`、`emergency_contacts`。
- **真實功能：** 地點篩選與搜尋、天氣（可接中央氣象署開放資料）、行程逾時通知緊急聯絡人（`TripLiveActivity` 的狀態機已經做好，換成後端狀態）。步行時間公式在 `TripPlanActivity.walkingMinutes`，不要另外寫一套。
- **交給別人：** 地點 API 與地點 id（第 3、5、6 份都會用）。
- **可展示：** 地圖篩選運動 → 點地點看詳情 → 規劃行程 → 行進中逾時 → 聯絡人收到通知。

## 第 3 份　打卡防作弊與足跡日誌（D＋E）

- **App：** `checkin/`（打卡流程：GPS、照片 EXIF、手動補登）、`footprint/`（足跡時間軸、日誌詳情、年度回顧）。
- **後端：** `POST /api/checkins`（伺服器端驗證：GPS 距離、EXIF 時間地點、速度合理性）、`GET /api/checkins?year=`、`GET/PUT /api/checkins/{id}/journal`、照片上傳。
- **資料表：** `checkins`（含 `verified` / 補登狀態）、`checkin_photos`、`journals`。
- **重點規則：** 只有驗證通過的打卡算「已驗證」，補登要標示；排行榜只算已驗證（第 5 份會用）。
- **交給別人：** 打卡資料是第 4、5、6 份的來源，**請盡早給出 `checkins` 的欄位與 API**。
- **可展示：** 現場 GPS 打卡成功、離太遠被擋下、用照片補登顯示「補登」標籤，打卡後出現在足跡與日誌。

## 第 4 份　統計分析與遊戲化（F＋G）

- **App：** `stats/`（統計儀表板，圖表已做好：`StackedBarChartView`、`LineChartView`）、`gamification/`（成就、集章冊、稱號）。
- **後端：** `GET /api/stats?range=`（依月份、運動彙總距離／爬升／次數）、`GET /api/achievements`、`GET /api/stamps`、`PUT /api/me/title`；打卡後自動判斷是否解鎖成就。
- **資料表：** `achievements`（成就定義）、`user_achievements`、`stamps`、`titles`。
- **課程要求：** 這份是「資訊分析」的主角，統計要從打卡資料算出來，不能寫死。
- **可以直接用：** 台灣百岳 100 座的參考資料已經在資料庫（`GET /api/places/baiyue`，編號、山名、高度、行政區、國家公園、群組），地點也有 `baiyueRank`，可以拿來做百岳集章冊、「百岳初登」徽章。
- **待設計：** #19 自然探索任務沒有畫面，請先提需求給組長補設計。
- **可展示：** 打一次卡 → 統計圖表數字改變 → 解鎖成就、蓋到章、換稱號。

## 第 5 份　社群與賽事（H＋J）

- **App：** `social/`（動態、排行榜、揪團列表／詳情／建立、團體挑戰）、`event/`（賽事日曆、賽事詳情）。
- **後端：** `GET /api/feed`、按讚留言、`GET /api/leaderboard?sport=&range=`（**只算已驗證打卡**）、`GET/POST /api/groups`、加入揪團、`GET /api/challenges`、`GET /api/events?month=&sport=`、收藏賽事、完賽點亮。
- **資料表：** `friendships`、`posts`、`likes`、`comments`、`groups`、`group_members`、`challenges`、`events`、`event_bookmarks`。
- **要換掉的示範資料：** `DemoData.FRIENDS`、`EventsFragment.EVENTS`（目前是虛構賽事）。
- **可展示：** 發動態、朋友按讚、排行榜排名變化、建立揪團並有人加入、收藏賽事。

## 第 6 份　外部串接與管理後台（K）

- **App：** `integration/`（Strava／Garmin 串接）。
- **後端：** Strava／Garmin OAuth 與活動匯入、GPX 匯入／匯出、`admin/` 管理後台網頁（Thymeleaf，已有首頁骨架）：會員管理、地點審核、檢舉處理、打卡異常清單、全站統計。
- **資料表：** `integrations`（存 token，不可放進程式碼或 GitHub）、`imported_activities`、`reports`。
- **課程要求：** 這份是「資訊管理」的主角，後台要能在瀏覽器操作給教授看。
- **待設計：** #11 手動上傳 GPX 沒有畫面，請先提需求給組長補設計。
- **可展示：** 連結 Strava 匯入一筆活動變成打卡；後台查到這筆、下架一個地點、處理一則檢舉。

---

## 相依關係怎麼看

「要先等誰」代表需要對方的資料或 API 才能完整串起來。**等待期間先用示範資料開發，不用乾等**，對方的 API 好了再換成真的。例如第 3 份可以先用 `DemoData` 的地點清單開發打卡，等第 2 份的地點 API 好了再換。

**開工順序建議：**
1. 第 1、2 份先開始：登入 token 與地點 API 是大家的基礎。
2. 第 3 份緊接著開始：打卡資料是統計、成就、排行榜、後台的來源。
3. 第 4、5、6 份先用示範資料做後端與畫面，等第 3 份的打卡 API 好了再串。

**大家共同遵守：** 不改別人資料夾的程式；要改共用的 `common/`、顏色或版面，先在群組講，由組長改（見 `docs/DEVELOPMENT.md`）。
