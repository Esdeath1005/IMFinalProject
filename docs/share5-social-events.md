# 第 5 份：社群與賽事（工作包 H＋J）說明

負責人：汪宥安。這份文件寫給組員、組長和 AI 助手：第 5 份做了什麼、資料表與 API 長什麼樣子、哪些是暫時的、之後要和誰對接。

## 做好了什麼

| 畫面 | 功能 | 後端 API | 可以操作的內容 |
|---|---|---|---|
| 9 社群動態 | #25 | `/api/feed` | 看好友動態、發動態、加油（按讚）、留言；最上面的團體挑戰卡是即時進度 |
| 10 好友排行榜 | #26 | `/api/leaderboard` | 點亮地點／本週距離／本月距離三種排名，**只算已驗證**；「示範：模擬一筆打卡」看排名變化 |
| 11 揪團列表 | #27 | `GET /api/groups?sport=` | 依運動篩選（後端篩）、看報名人數、額滿標示 |
| 12 揪團詳情 | #27 | `/api/groups/{id}` | 報名／取消報名（額滿時後端拒絕）、留言、用手機分享 |
| 13 發起揪團 | #27 | `POST /api/groups` | 填表送出後存進資料庫，揪團列表和好友動態都會出現；打卡地點選單來自地點 API |
| 14 團體挑戰 | #26 | `/api/challenges` | 合力進度、成員貢獻、**依目前速度預測達標日**、加入挑戰 |
| 29 賽事日曆 | #24 | `GET /api/events?month=&sport=` | 依月份與運動篩選、收藏 |
| 30 賽事詳情 | #24 | `/api/events/{id}` | 選組別、收藏與兩種提醒（存資料庫）、示範完賽點亮（會發一則完賽動態） |

每個畫面都是「先顯示示範資料，再換成後端資料」。後端沒開時跳出「連不到後端，先顯示示範資料」，畫面照樣能操作（只在手機上模擬，不會存檔）。

## 資訊分析與管理（課程要求）

- **排行榜**：後端彙總兩種已驗證的運動（`SocialActivities`）：第 3 份的真實打卡（`checkins`）加上社群運動紀錄（`activity_records`），只算 `verified = true`。打卡沒有距離，就用地點的路線長度。示範資料裡大熊有一筆「雪山主峰」補登 25 km，排行榜不會算進去。
- **團體挑戰**：每次都從運動紀錄即時算進度；「同一地點只算第一次，算在第一個去的人身上」；用「目前進度 ÷ 已經過天數」預測幾號達標（`ChallengeController.forecast`）。
- **排行榜提示**：「你排第 4 名，再 6.6 km 就能超越阿凱」由後端計算。

## 資料表（MySQL，啟動時自動建立）

| 資料表 | 用途 | 備註 |
|---|---|---|
| `members` | 社群會員 | `user_id` 連到第 1 份的 `users`；示範好友沒有帳號（null）。示範帳號 trail@example.com 就是「我」 |
| `friendships` | 好友關係 | |
| `activity_records` | 示範好友的運動紀錄與「示範打卡」 | 排行榜與挑戰會和第 3 份的 `checkins` 合併計算 |
| `posts`、`likes`、`comments` | 動態、加油、留言 | 留言可以掛在動態或揪團上 |
| `group_ups`、`group_members` | 揪團與報名 | 叫 `group_ups` 是因為 `groups` 是 MySQL 8 保留字 |
| `challenges`、`challenge_members` | 團體挑戰與成員 | 進度不存，每次即時算 |
| `sport_events`、`event_divisions` | 賽事與組別 | 都是虛構賽事，畫面標「示範資料」 |
| `event_bookmarks`、`event_finishes` | 收藏（含提醒設定）、完賽點亮 | |

示範資料由 `SocialSeeder`、`EventSeeder` 放入：會員、揪團、動態、挑戰、賽事**只在資料表是空的時候放一次**，所以在 App 上按的讚、報的名都會保留；`activity_records` 的示範紀錄**每次啟動重新產生**，日期跟著今天走，所以哪天展示「本週」「本月」都有資料。

想全部重來：刪掉這些資料表（或整個 `sportmap` 資料庫）再啟動後端。

## API 一覽

| 方法 | 路徑 | 說明 |
|---|---|---|
| GET | `/api/feed` | 動態列表（新的在上） |
| POST | `/api/feed` | 發動態 `{"body": "..."}` |
| POST / DELETE | `/api/feed/{id}/cheer` | 加油／取消加油 |
| GET / POST | `/api/feed/{id}/comments` | 留言列表／留言 `{"body": "..."}` |
| GET | `/api/leaderboard?metric=PLACES\|WEEK\|MONTH` | 好友排行榜（只算已驗證） |
| GET | `/api/groups?sport=HIKE` | 揪團列表 |
| GET | `/api/groups/{id}` | 揪團詳情 |
| POST | `/api/groups` | 發起揪團 |
| POST / DELETE | `/api/groups/{id}/join` | 報名／取消報名（額滿回 409） |
| POST | `/api/groups/{id}/comments` | 揪團留言 |
| GET | `/api/challenges` | 團體挑戰（主挑戰在第一個） |
| POST / DELETE | `/api/challenges/{id}/join` | 加入／退出挑戰 |
| GET | `/api/events?month=1&sport=RUN` | 賽事列表 |
| GET | `/api/events/{id}` | 賽事詳情 |
| PUT | `/api/events/{id}/bookmark` | 收藏與提醒 `{"bookmarked":true,"remindDeadline":true,"remindDayBefore":false}` |
| POST / DELETE | `/api/events/{id}/finish` | 完賽點亮 `{"divisionId": 1}`／取消（示範重來） |
| POST | `/api/demo/activity?verified=true\|false` | **示範用**：替「我」新增一筆 GPS 打卡或手動補登 |
| POST | `/api/demo/reset` | **示範用**：清掉示範時新增的紀錄 |

錯誤訊息格式是「中文 / English」，App 會把中文那段顯示成提示。

## 程式放在哪裡

- 後端：`backend/src/main/java/com/sportmap/social/`、`.../event/`；測試 `backend/src/test/java/com/sportmap/SocialApiTest.java`。
- App：`android/app/src/main/java/com/sportmap/app/social/`、`.../event/`。
  - Retrofit 介面與資料格式放在自己的 `social/api/`、`event/api/`，**沒有動到共用的 `common/`**。
  - `social/api/ApiCalls` 是共用的小工具：背景呼叫、失敗提示、畫面關掉就不更新。
  - 連不到後端時的示範資料：`social/SocialDemo`、`event/EventDemo`。
- 動到的共用檔案（請組長知悉）：
  - `res/layout/activity_group_create.xml`：只幫日期、集合時間、集合點、說明四個輸入框加上 `android:id`，排版沒變。
  - `ScreenSmokeTest.java`：新增第 5 份的畫面測試。
  - `docs/CLAIM.md`：填上負責人。

## 和其他工作包的整合

1. **第 1 份（登入）**：社群與賽事 API 都要登入（`/api/demo/**` 除外）。`CurrentMember` 依登入 token 找出會員；第一次使用的帳號會自動建立會員。`SocialFriendshipChecker` 實作了 `profile.FriendshipChecker`，隱私設定的「只有好友」會用 `friendships` 判斷。
2. **第 3 份（打卡）**：使用者在 App 上真的打卡（verified）後，排行榜和團體挑戰就會算進去，不用另外串接。`DemoActivityController` 和排行榜下面的示範卡片只是為了在會議上不到現場也能示範，可以保留或拿掉。
3. **第 6 份（管理後台）**：可以直接查 `posts`、`comments` 做檢舉處理，`group_ups` 做揪團管理。
