# 足跡明信片：規格、資料表與 API

**狀態：第 1 階段的後端和 App 畫面都已完成（2026-12-28，兩邊都在 `postcard/`）。** 還沒在真的手機上試過拍照和 GPS。負責人還沒決定，第 2、3 階段還沒開始。第 1 階段的原型畫面已經做好：https://claude.ai/artifact/FUzeiciqUViqRsN4oGYtzf （私人連結，原始檔在 `docs/ui/proposals/postcards/`）。要先決定的事在第一節。

一句話：在親自到達的地點寄出一張數位明信片，郵戳由通過驗證的打卡產生，代表「我真的在這裡」。

它要解決三個問題：
- **使用頻率低**：收到明信片、等待慢遞，都是不用出門也會打開 App 的理由。
- **打卡缺乏情感**：數據和徽章很冷，一段寫給人的話才會被記住。
- **山上資訊落差**：走過的人可以把路況留給後面的人。

本文標 **〔補〕** 的規則是對照現有程式後補上的建議值，原本的構想沒有寫，組長可以改。

---

## 一、先決定這些事

### 會擋住功能或 Demo 的問題

| # | 問題 | 建議 |
|---|---|---|
| 1 | **山上沒訊號時根本打不了卡。** GPS 打卡要即時連到後端，打卡時間是後端收到的時間。所以「2 小時內補寄」只能幫到「打完卡才斷線」的人，幫不到山頂沒訊號的人。 | **已決定（2026-12-28）：只開放 GPS 打卡。** 照片的 EXIF 可以造假，郵戳會失去公信力。沒訊號的地點就不能寄，App 要清楚說明原因 |
| 2 | **現有 39 個地點的座標只有小數 2 位**，誤差最多 700 多公尺，但 GPS 打卡要在 200 公尺內，人在現場也可能打不了卡。 | 先補準座標（`WORK_PACKAGES_2.md` 第 2 份已經列為要修的資料）。至少 Demo 要用的地點一定要修 |
| 3 | **在外面寄明信片，手機要連得到後端**，但後端現在跑在自己的電腦上。 | Demo 時帶筆電，手機開熱點讓筆電連，兩台在同一個網路。改過的 `BASE_URL` 不能上傳 |
| 4 | **沒有真的手機推播。** 現在的通知只會出現在 App 的通知中心，沒有接 FCM。 | 先用通知中心。簡報不要說成「手機會跳推播」 |
| 5 | **後端還不能存打卡照片**，只有上傳頭像的功能。而且 `/uploads/**` 不用登入就能打開。 | 照片上傳要新做，而且不能放在 `uploads/`（見第六節） |

### 要有人拍板的事

- [ ] **誰做？** 建議放進新的資料夾 `postcard/`（App 和後端各一個）。第 3 份的打卡、日誌和它最接近，但可以拆給兩個人，見第八節。
- [ ] **做到哪個階段？** 建議先做第 1 階段，見第八節。
- [ ] **組長看過原型畫面**再開工。第 1 階段的 37、38、39 已經做好；40、41 和後台頁面等第 2、3 階段再補。
- [x] **可以寄明信片的打卡**：只有 GPS 打卡（2026-12-28 決定）。照片打卡和手動補登都不能寄。

---

## 二、一張明信片

| 部分 | 內容 | 規則 |
|---|---|---|
| 正面 | 一張照片 | 現場用相機拍，不能從相簿選 |
| 背面文字 | 寫給收件人的話 | 1～100 字，可選手寫風字體 |
| 郵戳 | 地點、海拔、日期、天氣 | 後端產生，使用者不能改 |
| 郵票 | 該地點的插畫 | 第一次到該地點時解鎖 |
| 收件資訊 | 朋友、未來的自己，或留在現場 | 寄出後不能改 |

**郵戳範例：** `合歡山主峰・3417m・2026.12.28・晴 3°C`

（原稿用的嘉明湖不在現有的 39 個地點裡，要用的話先到 `/admin/places` 新增。）

**寄送流程：** GPS 打卡成功 → 完成畫面出現「寄明信片」→ 拍照 → 寫字 → 選寄法 → 蓋郵戳動畫、寄出。

### 寄出的規則（後端檢查）

- 打卡必須是**自己的、GPS、已驗證**。照片打卡和手動補登都不能寄，完成畫面也不顯示「寄明信片」。
- 從**打卡時間**起算 2 小時內。App 沒有持續定位，不知道使用者什麼時候離開，所以不能從「離開地點」起算。
- 照片的拍攝時間要在打卡前 30 分鐘到寄出之間，位置要在地點 200 公尺內〔補〕。
- 一次打卡可以寄很多張，例如同時寄給三個朋友〔補〕。
- 打完卡斷線時，App 把寫好的明信片存在手機，連上網再送出。超過 2 小時後端會拒絕，App 要顯示原因，並保留文字和照片。**目前 App 只做到一半：** 送出失敗時草稿留在畫面上，按「再送一次」重送（不會寄兩張）；離開這個畫面草稿就不見了，也不會自動重送。

### 郵戳

- 海拔：地點沒有海拔資料就不印，不要寫 0。
- 天氣：用現有的 `trip/weather/WeatherService`，取寄出當時那個時段。**回傳 `demo = true` 或查不到時不印天氣**，因為郵戳代表真實紀錄，不能印示範資料。天氣來自預報，不是現場測量。
- 郵戳內容**寄出時存進資料表**，之後地點改了名稱或海拔，舊郵戳不變。
- 季節圖案：3～5 月春、6～8 月夏、9～11 月秋、12～2 月冬。冬天而且海拔 3000 公尺以上用雪花，和現有的「雪季限定」徽章條件相同。

---

## 三、畫面（37～39 已有原型）

| 暫定編號 | 畫面 | 從哪裡進來 |
|---|---|---|
| 37 | 寫明信片（拍照、寫字、選寄法、蓋章動畫） | 3 打卡完成頁的「寄明信片」 |
| 38 | 收件匣（含「運送中」的信封） | 15 我的 → 明信片、17 通知中心 |
| 39 | 明信片正反面 | 收件匣、明信片冊、明信片架 |
| 40 | 明信片架與路況快報 | 2 地點詳情 |
| 41 | 明信片冊、郵票冊（含地圖檢視） | 收件匣上方分頁 |
| 20 | 管理後台多一頁「明信片檢舉」 | 後台選單 |

地圖檢視重用 `map/TaiwanMapView`，不加地圖套件。

---

## 四、三種寄法

### 1. 寄給朋友（`FRIEND`）

- 只能寄給好友（`profile/FriendshipChecker.areFriends`），互相封鎖的人不行（`PrivacyService.isBlockedEitherWay`）。
- 立即送達，通知寫「你收到一張來自 3417 公尺的明信片」。沒有海拔時改用地點名稱。
- 回信也是一張明信片，所以要等收件人自己在某個地點 GPS 打卡後才能寄。寄出時帶 `replyToId`，只能回自己收到的那張，而且只能回給原寄件人。

### 2. 寄給未來的自己（`SELF`）

- 送達時間：1 個月、半年、1 年，或「下次回到這裡時」。
- 運送中只回傳寄件地點和預計送達日。**API 不能回傳文字和照片**，不能只靠 App 隱藏。
- 「下次回到這裡」：同一地點、已驗證、而且是寄出**隔天以後**的打卡才算〔補〕，不然當天再打一次卡就送達了。
- 送達通知：「一年前的你，在玉山主峰寫了一張明信片給你」。

### 3. 留在山上（`SHELF`）

- 沒到過的人只看得到「這裡有 23 張明信片」。在那裡有過一次已驗證的打卡，就能一直翻閱〔補〕。
- 每人每天在同一地點最多 3 張，路況快報也算在內。
- 可以匿名。匿名時 API 不能回傳寄件人的 id、名稱和頭像，但後台查得到。

**路況快報**（只有 `SHELF` 可以勾）
- 類別：倒木、崩塌、缺水、積雪、封路。
- 置頂顯示，**不用到現場、不用登入也看得到**。
- 7 天後自動下架。按「仍然如此」會從當下重新算 7 天。
- 只有 7 天內在該地點有已驗證打卡的人能按〔補〕，沒到現場的人不知道是不是仍然如此。
- 畫面要寫「由使用者回報，非官方資訊，出發前請查詢主管機關公告」〔補〕。

---

## 五、資料表

欄位不要叫 `year`、`month`、`condition`、`read` 等保留字，`MySqlReservedWordsTest` 會檢查。

### `postcards`

| 欄位 | 型別 | 說明 |
|---|---|---|
| `id` | BIGINT | 主鍵 |
| `sender_user_id` | BIGINT | 寄件人 |
| `check_in_id` | BIGINT | 對應的打卡 |
| `place_id` | BIGINT | 地點 |
| `delivery_type` | VARCHAR(10) | `FRIEND`、`SELF`、`SHELF` |
| `recipient_user_id` | BIGINT，可空 | 收件人；`SELF` 是自己，`SHELF` 是空的 |
| `reply_to_id` | BIGINT，可空 | 回哪一張 |
| `message` | VARCHAR(100) | 背面文字 |
| `handwriting` | BOOLEAN | 是否用手寫風字體 |
| `photo_file` | VARCHAR(100) | 檔名，不是網址 |
| `photo_taken_at` | DATETIME | 拍攝時間 |
| `photo_latitude`、`photo_longitude` | DOUBLE | 拍攝位置，只用來檢查，**不回傳給別人** |
| `postmark_place` | VARCHAR(100) | 郵戳：地點名稱 |
| `postmark_elevation_m` | INT，可空 | 郵戳：海拔 |
| `postmark_weather` | VARCHAR(50)，可空 | 郵戳：天氣 |
| `postmark_temperature` | INT，可空 | 郵戳：溫度 |
| `postmark_design` | VARCHAR(10) | `SPRING`、`SUMMER`、`AUTUMN`、`WINTER`、`SNOW` |
| `anonymous` | BOOLEAN | 只有 `SHELF` 可以是 true |
| `sent_at` | DATETIME | 寄出時間，也是郵戳日期 |
| `deliver_at` | DATETIME，可空 | 預計送達；「下次回到這裡」是空的 |
| `delivered_at` | DATETIME，可空 | 實際送達；空的就是運送中 |
| `opened_at` | DATETIME，可空 | 收件人第一次打開 |
| `hidden_at` | DATETIME，可空 | 被後台下架的時間 |

第 1 階段實際的表：多一欄 `deliver_after`（選了哪種送達時間），`anonymous` 和 `hidden_at` 等第 2 階段再加。第 2 階段加 `anonymous` 時要能是空的，不然已經有資料的表加不上去。

### `road_reports`：路況快報

| 欄位 | 型別 | 說明 |
|---|---|---|
| `id` | BIGINT | 主鍵 |
| `postcard_id` | BIGINT，唯一 | 對應的明信片 |
| `category` | VARCHAR(12) | `FALLEN_TREE`、`LANDSLIDE`、`NO_WATER`、`SNOW`、`CLOSED` |
| `expires_at` | DATETIME | 到期時間 |

### `road_report_confirms`：按「仍然如此」的紀錄

`id`、`road_report_id`、`user_id`、`confirmed_at`。每人對同一則快報只留一筆，再按就更新時間（`road_report_id` + `user_id` 唯一）。

### `postcard_flags`：檢舉

| 欄位 | 型別 | 說明 |
|---|---|---|
| `id` | BIGINT | 主鍵 |
| `postcard_id` | BIGINT | 被檢舉的明信片 |
| `reporter_user_id` | BIGINT | 檢舉人（`postcard_id` + `reporter_user_id` 唯一） |
| `reason` | VARCHAR(200) | 原因 |
| `status` | VARCHAR(10) | `PENDING`、`KEPT`、`REMOVED` |
| `created_at`、`reviewed_at` | DATETIME | 檢舉、審核時間 |

### 不用開表的

**郵票**直接從打卡算：在該地點有已驗證的打卡就有郵票。稀有度沿用 `gamification/Rarity`，規則〔補〕：

| 稀有度 | 條件（由上往下，符合就停） | 現有的例子 |
|---|---|---|
| 傳說 | 百岳前 10 名 | 玉山主峰、雪山主峰 |
| 史詩 | 其他百岳 | 大霸尖山、合歡山主峰 |
| 稀有 | 離島，或難度「進階」 | 小琉球浮潛、龜山島海泳 |
| 普通 | 其他 | 七星山 |

`places` 沒有「離島」欄位，這條要另外列出地點名稱。插畫不用一次畫 39 張，先用四種運動各一個底圖加地點名稱，再慢慢補專屬圖。

---

## 六、API

**已完成（第 1 階段）：** `POST /api/postcards`、`/inbox`、`/sent`、`/{id}`、`/{id}/photo`，以及展示用的 `POST /api/demo/postcards/fast-forward?days=366`（只快轉自己的明信片，要帶 token）。其他列是第 2、3 階段，還沒做。

App 串接要注意：
- `data` 這一段的 Content-Type 要是 `application/json`；`photo` 只收 JPG、PNG。
- 照片要先轉正再上傳，後端會重新存檔（長邊最多 1600）並去掉 EXIF，方向資訊也會不見。
- 時間都是台灣時間、沒有時區。拍攝時間可以比後端快最多 5 分鐘，因為手機時鐘可能不準〔補〕。
- 斷線重送是安全的：打卡、寄法、收件人、拍攝時間和文字都一樣時，回傳原本那張，不會寄兩次〔補〕。
- 運送中的信封多了 `deliverAfter`；「下次回到這裡」的 `deliverAt` 是 null。
- 已送達的多了 `recipient` 和 `deliveredAt`，寄件匣可以用 `openedAt` 顯示「已讀」。

錯誤用 `common/ApiException`，格式是 `{code, message, details}`。

| 方法 | 路徑 | 登入 | 做什麼 |
|---|---|---|---|
| POST | `/api/postcards` | 要 | 寄出，`multipart/form-data`：`photo` 檔案＋`data` JSON |
| GET | `/api/postcards/inbox` | 要 | 收到的，含運送中的信封 |
| GET | `/api/postcards/sent` | 要 | 寄出的 |
| GET | `/api/postcards/{id}` | 要 | 一張明信片；收件人第一次打開時記錄 `opened_at` |
| GET | `/api/postcards/{id}/photo` | 要 | 照片，檢查的權限和上一列相同 |
| GET | `/api/postcards/shelf?placeId=` | 要 | 明信片架內容，沒到過回 403 `SHELF_LOCKED` |
| GET | `/api/postcards/stamps` | 要 | 我的郵票冊 |
| POST | `/api/postcards/{id}/flag` | 要 | 檢舉，`{ "reason": "…" }`，只能檢舉 `SHELF` |
| POST | `/api/road-reports/{id}/confirm` | 要 | 仍然如此 |
| GET | `/api/places/{id}/postcards/count` | 不用 | `{ "count": 23 }` |
| GET | `/api/places/{id}/road-reports` | 不用 | 還沒到期的路況快報，含文字和照片 |
| GET | `/api/places/{id}/road-reports/{reportId}/photo` | 不用 | 路況快報的照片，過期或被下架就回 404 |

### 寄出

`data` 的內容：

```json
{
  "checkInId": 128, "deliveryType": "FRIEND", "recipientUsername": "mei_sea", "replyToId": null,
  "message": "雲海在腳下，下次換你來。", "handwriting": true,
  "photoTakenAt": "2026-12-28T09:12:00", "photoLatitude": 24.1420, "photoLongitude": 121.2715,
  "deliverAfter": null, "anonymous": false, "roadReportCategory": null
}
```

- `deliverAfter` 只有 `SELF` 要填：`ONE_MONTH`、`HALF_YEAR`、`ONE_YEAR`、`NEXT_VISIT`。
- 不接受 App 傳郵戳欄位，全部由後端產生。

| 狀態碼 | `code` | 什麼時候 |
|---|---|---|
| 422 | `CHECKIN_NOT_ELIGIBLE` | 不是自己的打卡，或不是已驗證的 GPS 打卡 |
| 422 | `SEND_WINDOW_CLOSED` | 超過 2 小時 |
| 422 | `PHOTO_NOT_ON_SITE` | 照片時間或位置不對 |
| 403 | `NOT_FRIENDS` | 不是好友，或已封鎖（兩種回同一個訊息，不讓對方知道被封鎖） |
| 422 | `REPLY_NOT_ALLOWED` | 回的不是自己收到的，或收件人不是原寄件人 |
| 400 | `PHOTO_REQUIRED`、`PHOTO_INVALID` | 沒有照片，或讀不出來 |
| 400 | `RECIPIENT_REQUIRED`、`DELIVER_AFTER_REQUIRED`、`VALIDATION_FAILED` 等 | 欄位沒填或不能一起填 |
| 400 | `DELIVERY_TYPE_NOT_OPEN` | 選了還沒開放的 `SHELF` |
| 403 | `IN_TRANSIT` | 運送中就要看照片 |
| 409 | `SHELF_LIMIT` | 今天在這裡已經留了 3 張 |

### 收到

已送達：

```json
{
  "id": 57, "status": "DELIVERED", "deliveryType": "FRIEND",
  "sender": { "username": "trail_walker", "displayName": "山林小徑", "avatarUrl": null },
  "message": "雲海在腳下，下次換你來。", "handwriting": true, "photoUrl": "/api/postcards/57/photo",
  "postmark": { "place": "合歡山主峰", "elevationM": 3417, "date": "2026-12-28", "weather": "晴", "temperature": 3, "design": "SNOW" },
  "stamp": { "placeId": 1, "sport": "HIKE", "rarity": "EPIC", "rarityLabel": "史詩" },
  "sentAt": "2026-12-28T09:20:00", "openedAt": null, "replyToId": null, "canReply": true
}
```

運送中（只有這些欄位）：

```json
{ "id": 58, "status": "IN_TRANSIT", "deliveryType": "SELF", "fromPlace": "玉山主峰", "sentAt": "2026-12-28T06:10:00", "deliverAt": "2027-12-28T06:10:00" }
```

### 寫程式時容易出錯的地方

- **`/api/places/**` 整段不用登入就能讀**（`auth/SecurityConfig`）。所以明信片架的內容放在 `/api/postcards/shelf`，不要放在 places 底下。那裡沒登入時 `CurrentUser.id()` 會回傳示範使用者 1，也不能拿來判斷權限。
- **照片不能存進 `uploads/`**，那個資料夾不用登入就能下載。另開資料夾，只從上面的照片 API 讀，每次檢查權限，並把資料夾加進 `.gitignore`。
- App 上傳前縮圖並重新壓縮，同時**移除 EXIF**，不然照片檔裡會帶著精確位置。現在的上傳上限是 5 MB。
- 很多手機的相機預設不把位置寫進照片，所以拍照時由 App 自己記錄時間和 GPS 位置。這些數字是 App 回報的，和現在的照片打卡一樣，能擋一般使用者，擋不了刻意造假。
- 只用真的打卡（`checkin/CheckInRepository`），不要用 `CheckinSource`，它包含示範歷史打卡。

### 慢遞怎麼送達

- 排程定時檢查，讀收件匣時也檢查一次，做法像 `trip/TripSafetyScheduler`：`deliverDue(now)` 傳入時間，測試時指定時間，並可以關掉排程。
- 「下次回到這裡」也在同一個檢查裡查打卡，不用改 `CheckInService`。
- 每張只送達一次、只發一次通知。

---

## 七、隱私、管理與分析

- 寄給朋友和自己的明信片只有雙方看得到，**後台也不能列出內容**。
- 被檢舉的公開明信片先保留，等管理員審核；3 個不同的人檢舉就先隱藏〔補〕。
- 刪除帳號時（`AccountDeletionListener`）刪掉他寄出的明信片、照片、檢舉和確認紀錄〔補〕。匯出資料（`DataExportContributor`）包含收到和寄出的，但不含運送中的內容。

**後台 `/admin/postcards`**（資訊管理）：待審核的檢舉，可以「保留」或「下架」，每次操作寫進 `admin_actions`。**現在 `/admin/**` 不用登入就能打開**，這頁會看到匿名明信片的寄件人，所以要等後台登入做好才能上線。

**後台統計**（資訊分析）：
- 每月寄出張數，依三種寄法分開
- 回信率：收到明信片後 30 天內有回信的比例
- 明信片最多的 10 個地點
- 路況快報依類別和縣市的數量，看哪裡最常出狀況

---

## 八、分階段與分工

| 階段 | 內容 | 能單獨展示嗎 |
|---|---|---|
| 1 | 寫明信片、寄給朋友、寄給未來的自己、收件匣、郵戳 | 可以，這是最感人的部分 |
| 2 | 明信片架、路況快報、檢舉、後台審核與統計 | 可以，資訊管理和分析在這裡 |
| 3 | 明信片冊、郵票冊、地圖檢視、年度回顧 | 可以 |
| 未來 | 印成實體明信片、登山口的實體明信片架和 QR Code | 只在簡報放構想圖和營運模式 |

第 1 階段和第 2 階段可以給不同的人做，但資料表和照片 API 要由第 1 階段的人先做好。

**App 已經改到別人的檔案（2026-12-28），請負責人看過：** 第 3 份 `checkin/CheckInActivity`、`CheckInApi`、`activity_check_in.xml`（GPS 打卡完成頁的「寄明信片」）；第 1 份 `profile/ProfileFragment`（「明信片」入口）、`NotificationsActivity`（點通知打開明信片）；組長 `AndroidManifest.xml`（三個畫面和拍照用的 `FileProvider`）、`res/values/ids_postcard.xml`。

**還要別人配合的地方**（不要自己改別人的資料夾）

| 需要什麼 | 找誰 |
|---|---|
| 地點詳情加明信片架和路況快報的入口；補準座標 | 第 2 份 |
| `NotificationType` 加 `POSTCARD`（現在先用 `FRIEND_ACTIVITY` 和 `SYSTEM`）。**注意：** MySQL 把這欄建成 `ENUM`，加新類型後舊的資料表不會自動更新，存通知會失敗；每台電腦都要先執行 `ALTER TABLE notifications MODIFY type VARCHAR(20) NOT NULL`，`notification_preferences` 也要檢查。加了類型後，通知設定才能單獨開關明信片 | 第 1 份 |
| 後台選單與登入 | 第 6 份（登入要等第 1 份的 `users.role`） |
| 手寫風字體檔：確認授權和檔案大小後，放成 `res/font/postcard_handwriting`（.ttf），App 會自動改用；放之前用系統的襯線字體 | 組長 |
| 年度回顧加「今年寄出的明信片」（年度回顧現在還是示範資料） | 第 3 份 |

**和現有功能的關係**

| 現有功能 | 怎麼接 |
|---|---|
| #8 打卡 | 驗證通過才能寄，並產生郵戳 |
| #16 稀有度 | 郵票沿用同樣四級 |
| #17 集章冊 | 縣市集章看廣度，地點郵票看深度，互不影響 |
| #20 季節限定 | 雪花郵戳和「雪季限定」條件相同 |
| #22 安全分享逾時提醒 | 和路況快報一起組成安全主軸 |
| #28 管理後台 | 審核檢舉、看統計 |

分享圖卡（IG／Threads）現在沒有這個功能，要做的話是把明信片畫面存成圖片，再用系統的分享選單。

---

## 九、Demo

**事前準備**
1. 在 `/admin/places` 新增學校或附近的山，座標至少小數 4 位，並填好鄉鎮，郵戳才查得到天氣。
2. 後端設定 `CWA_API_KEY`，不然郵戳沒有天氣。
3. 建一個「評審老師」示範帳號，並和寄件帳號加好友。
4. 帶筆電和手機到現場，筆電連手機熱點，打卡並寄出。
5. **備份那台筆電的資料庫和照片資料夾**，報告時用同一份。
6. 把同一張明信片印成實體版，每位評審一張。

**當場展示**
1. 登入「評審老師」，打開收件匣，翻面看照片和郵戳，同時發實體版。
2. 用模擬器設定位置，現場打卡、寄一張給一年後的自己，收件匣出現「運送中」的信封。
3. 按「快轉一年」，信封送達。這需要一支展示用 API `POST /api/demo/postcards/fast-forward?days=366`，照 `DemoToolsController` 的方式，只有 `app.demo-tools=true` 時才有。現有的 `/api/demo/fast-forward` 只處理訂閱和刪除帳號，不要共用，快轉一年會真的刪掉到期的帳號。
4. 做完第 2 階段後，再加：留一則路況快報 → 換沒到過的帳號也看得到 → 後台處理一則檢舉。
