# 第 1 份：會員帳號與設定 — 後端說明

> 工作包 A（`auth/`）＋B（`profile/`）的後端與 App 畫面。App 畫面已接後端（第九節）。
> 更新：2026-12-13

## 一、功能分三級

畢業專題時間有限，依「展示價值」和「難度」分級。後端三級**都已經寫好**，分級是決定 **App 畫面先接哪些**、**展示時先講哪些**。

| 級別 | 意思 | 功能 |
|---|---|---|
| **必做** | 一定要接上 App、一定要展示 | 註冊＋Email 驗證碼（真的寄信）、Email／@ID 登入、登出、忘記密碼、密碼錯 5 次鎖 15 分鐘；編輯個人資料（頭像、暱稱、@ID 不重複、自我介紹、地區、生日、性別）；修改密碼、修改 Email（寄驗證碼到新信箱）；**敏感操作要重新輸入密碼**；登入裝置管理（遠端登出、登出所有裝置）、登入紀錄；隱私公開範圍（公開／僅好友／私人）＋各項分開設定；封鎖名單；通知開關（推播／Email 分開、依類型）＋勿擾時段；偏好設定（語言、單位、時區、深色模式、地圖、圖層）；刪除帳號（二次確認＋30 天反悔期） |
| **加分** | 有時間就接，展示時很亮眼 | 兩步驟驗證（驗證器 App 真的能用＋簡訊模擬＋備用碼）、Google 登入（真的串）、異常登入通知（新裝置）、隱私區域（像 Strava）、個人頁預覽、下載我的資料（zip）、訂閱與付款（模擬金流）、暫時停用帳號、回報問題 |
| **只做畫面** | App 畫面有就好，後端不用或只存資料 | Apple／Facebook 連結（模擬，不真的連）、快取清除與離線地圖管理（App 本機處理）、設定頁搜尋（App 本機）、幫助中心／服務條款／隱私權政策（後端有靜態頁 `/legal/*.html`）、開源授權（`/api/app/info`）、App 版本號（App 讀 `BuildConfig.VERSION_NAME`） |

### 真的串 vs. 模擬

| 功能 | 做法 |
|---|---|
| Email 驗證碼 | **真的寄**（Gmail SMTP）。沒設定時改成印在後端畫面 |
| 簡訊驗證碼 | **模擬**：印在後端畫面，也能在 http://localhost:8080/api/demo/outbox 看 |
| 驗證器 App（TOTP） | **真的**：Google Authenticator、Microsoft Authenticator 都能掃 |
| Google 登入 | **真的**：後端用 Google 公開金鑰驗證 ID Token |
| Apple、Facebook | **模擬**：只記錄「已連結」，不呼叫對方 |
| 付款 | **模擬金流**：不連銀行，用測試卡號決定成功或失敗 |
| 推播 | 還沒接 FCM：通知存在通知中心，`pushAllowed=true` 的 App 可以跳本機通知 |

## 二、第一次設定

### 1. 寄信（Gmail）

1. 用一個 Gmail 帳號（建議專題專用），到「Google 帳戶 → 安全性」開啟**兩步驟驗證**。
2. 同一頁找「**應用程式密碼**」，產生一組 16 碼密碼。
3. 啟動後端前設環境變數：
   - Windows（PowerShell）：`$env:MAIL_USERNAME="你的gmail@gmail.com"; $env:MAIL_PASSWORD="16碼應用程式密碼"`
   - macOS：`export MAIL_USERNAME=你的gmail@gmail.com MAIL_PASSWORD=16碼應用程式密碼`
4. **密碼不要寫進程式碼或上傳 GitHub。** 沒設的組員一樣能開發，驗證碼會印在後端畫面。

### 2. Google 登入

1. 到 [Google Cloud Console](https://console.cloud.google.com/) 建立專案 →「API 和服務 → 憑證」。
2. 先設定「OAuth 同意畫面」（外部、測試模式，把組員 Gmail 加成測試使用者）。
3. 建立兩個 OAuth 用戶端 ID：
   - **網頁應用程式**：複製它的用戶端 ID，設成後端環境變數 `GOOGLE_CLIENT_ID`，App 端也用這個當 `serverClientId`。
   - **Android**：套件名稱 `com.sportmap.app`，SHA-1 用 `gradlew signingReport` 查（每台電腦的 debug 金鑰不同，組員都要加）。
4. App 用 Credential Manager 拿到 ID Token，送到 `POST /api/auth/google`。

### 3. 其他環境變數

| 變數 | 預設 | 說明 |
|---|---|---|
| `JWT_SECRET` | 開發用預設值 | 登入 token 的簽章金鑰，至少 32 字。正式展示前換掉 |
| `UPLOAD_DIR` | `uploads` | 頭像存放資料夾（在 `backend/` 底下，已加入 .gitignore） |
| `DEMO_TOOLS` | `true` | 開啟 `/api/demo/**` 展示工具，正式上線設 `false` |

### 4. 示範帳號

| Email | 密碼 | @ID | 用途 |
|---|---|---|---|
| trail@example.com | hiking2026 | @trail_walker | 主角「山林小徑」，和 App 登入頁的「填入示範帳號」一樣 |
| friend@example.com | hiking2026 | @mountain_lin | 「林小山」，展示封鎖、別人看到的個人頁 |

## 三、App 怎麼帶 token（**其他五份都要看**）

登入成功的回應有 `token`，之後每個 API 都要帶這個標頭：

```
Authorization: Bearer <token>
```

`common/network/ApiClient` 已經會自動帶上 token（從 `common/network/Session` 讀），**其他份不用自己加**。各畫面呼叫後端建議用 `common/network/Api.call(...)`，失敗時拿到的 `ApiError` 有後端的 `code` 和中文 `message`：

```java
Api.call(ApiClient.create(CheckInApi.class).mine(), this,
        list -> show(list),
        e -> Toast.makeText(this, e.message, Toast.LENGTH_SHORT).show());
```

- 判斷有沒有登入：`Session.isSignedIn()`；沒登入（訪客、離線示範模式）時請顯示示範資料。
- 收到 **401** → token 失效（被登出、改密碼、過期 30 天）→ `ApiClient` 會自動清掉 token、回歡迎頁。
- 收到 **403 `REAUTH_REQUIRED`** → 跳「請輸入密碼」→ `POST /api/auth/reauth` 拿 `reauthToken` → 原請求加 `X-Reauth-Token` 重送。App 端已包成 `profile/Reauth.call(...)`。

後端 Controller 拿目前使用者：

```java
@GetMapping("/api/checkins")
public List<CheckIn> mine(@AuthenticationPrincipal AuthPrincipal me) {
    return repo.findByUserId(me.userId());
}
```

## 四、API 一覽

錯誤一律回 `{"code":"英文代碼","message":"中文訊息","details":{}}`，App 依 `code` 判斷，`message` 可以直接顯示。

### 登入註冊 `/api/auth`（公開）

| 方法 | 路徑 | 說明 |
|---|---|---|
| POST | `/register` | `{email, password, displayName, username?}` → 寄驗證碼。密碼 8～64 字，要有英文和數字 |
| POST | `/verify` | `{email, code, deviceName, platform}` → 完成註冊並登入，回 `token` |
| POST | `/resend-code` | `{email, purpose: REGISTER｜RESET_PASSWORD}`，60 秒內不能重寄 |
| POST | `/login` | `{account: Email 或 @ID, password, deviceName, platform}` |
| POST | `/login/2fa` | `{challengeToken, code}`：code 可以是驗證器碼、簡訊碼或備用碼 `xxxx-xxxx` |
| POST | `/google` | `{idToken, deviceName, platform}`，`newUser=true` 時進新手設定 |
| POST | `/forgot-password` | `{email}`，不論帳號存不存在都回成功（避免被試出有哪些帳號） |
| POST | `/reset-password` | `{email, code, newPassword}`，所有裝置都會被登出 |
| POST | `/logout` | 要登入。登出這台裝置 |
| POST | `/reauth` | 要登入。`{password}` 或 `{code}`（驗證器）或 `{googleIdToken}` → `reauthToken`（5 分鐘） |

登入回應：
```json
{"twoFactorRequired":false,"token":"eyJ...","expiresInSeconds":2592000,"sessionId":12,
 "user":{"id":1,"email":"trail@example.com","username":"trail_walker","displayName":"山林小徑",
         "avatarUrl":null,"emailVerified":true,"onboardingCompleted":true},
 "newUser":false,"accountRestored":false}
```
有開兩步驟時：`{"twoFactorRequired":true,"challengeToken":"...","twoFactorMethod":"TOTP","expiresInSeconds":300}`

### 個人資料（要登入）

| 方法 | 路徑 | 說明 |
|---|---|---|
| GET / PUT | `/api/me` | PUT 只送有改的欄位：`displayName, bio, region, birthday, clearBirthday, gender, favoriteSports, onboardingCompleted` |
| PUT | `/api/me/username` | `{username}` |
| POST / DELETE | `/api/me/avatar` | multipart，欄位名 `file`，JPG／PNG／WebP，5 MB 內 |
| GET | `/api/me/preview?as=PUBLIC｜FRIEND` | 個人頁預覽 |
| GET | `/api/users/username-available?username=` | 公開，輸入時即時檢查 |
| GET | `/api/users/{username}` | 公開，別人的個人頁（套用隱私與封鎖） |

### 帳號與登入、安全性（要登入，🔒＝要 `X-Reauth-Token`）

| 方法 | 路徑 | 說明 |
|---|---|---|
| GET | `/api/me/security` | 有沒有密碼、Email／手機驗證狀態、兩步驟方式、備用碼剩幾組、登入裝置數 |
| PUT 🔒 | `/api/me/password` | `{newPassword, logoutOtherDevices=true}`；Google 帳號第一次設定密碼也用這個 |
| POST 🔒 → POST | `/api/me/email` → `/api/me/email/confirm` | 寄驗證碼到新信箱 → 輸入驗證碼，舊信箱會收到通知 |
| POST 🔒 → POST | `/api/me/phone` → `/api/me/phone/confirm` | 模擬簡訊；台灣手機 09xxxxxxxx |
| DELETE 🔒 | `/api/me/phone` | 開著簡訊兩步驟時不能刪 |
| GET | `/api/me/linked-accounts` | Google／Apple／Facebook 狀態 |
| POST | `/api/me/linked-accounts/google` | `{idToken}` |
| POST | `/api/me/linked-accounts/apple`、`/facebook` | 模擬連結 |
| DELETE 🔒 | `/api/me/linked-accounts/{provider}` | 只有 Google 沒有密碼的帳號不能解除 |
| POST 🔒 → POST | `/api/me/2fa/totp/setup` → `/api/me/2fa/totp/enable` | 回 `secret` 和 `otpauthUri`（App 轉成 QR Code）→ `{code}` → 回 10 組備用碼 |
| POST 🔒 → POST | `/api/me/2fa/sms/setup` → `/api/me/2fa/sms/enable` | 要先驗證手機 |
| DELETE 🔒 | `/api/me/2fa` | 關閉 |
| POST 🔒 | `/api/me/2fa/recovery-codes` | 重新產生備用碼（舊的作廢） |
| GET | `/api/me/sessions` | 登入中的裝置，`current=true` 是這台 |
| DELETE | `/api/me/sessions/{id}` | 遠端登出 |
| POST | `/api/me/sessions/logout-all?includeCurrent=true` | 登出所有裝置 |
| GET | `/api/me/login-history?limit=20` | 成功與失敗都有，`newDevice=true` 會標示 |

### 隱私、通知、偏好（要登入）

| 方法 | 路徑 | 說明 |
|---|---|---|
| GET / PUT | `/api/me/privacy` | `profileVisibility, footprintVisibility, photosVisibility, statsVisibility, badgesVisibility`：`PUBLIC｜FRIENDS｜PRIVATE`；`friendRequestPolicy`：`EVERYONE｜FRIENDS_OF_FRIENDS｜NOBODY`；`leaderboardAudience`：`EVERYONE｜FRIENDS｜NOBODY`；`searchable`、`shareLiveLocationInGroups`。回應的 `effective` 是套用個人頁上限後的實際範圍 |
| GET / POST | `/api/me/privacy-zones` | `{label, latitude, longitude, radiusM=500}`，半徑 200～1600 公尺。免費 1 個、Pro 5 個 |
| DELETE | `/api/me/privacy-zones/{id}` | |
| GET / POST | `/api/me/blocks` | `{username}` |
| DELETE | `/api/me/blocks/{userId}` | |
| GET / PUT | `/api/me/notification-settings` | `{channels:[{type, push, email}], quietHours:{enabled, start:"22:00", end:"07:00"}}`。類型：`FRIEND_ACTIVITY` `LIKE_COMMENT` `BADGE_UNLOCK` `EVENT_REMINDER` `SYSTEM` `SECURITY`（帳號安全不能關） |
| GET / PUT | `/api/me/preferences` | `language`：`zh-TW｜en`；`distanceUnit`：`KM｜MI`；`timeZone`；`theme`：`SYSTEM｜LIGHT｜DARK`；`mapStyle`：`STANDARD｜TERRAIN｜MINIMAL`；`defaultLayers`：`PLACES CHECKINS FRIENDS EVENTS HEATMAP`；`photoQuality`：`COMPRESSED｜ORIGINAL`（Pro）；`autoBackup`、`wifiOnlyUpload` |
| GET | `/api/notifications?unreadOnly=&page=&size=` | 通知中心＋未讀數 |
| POST | `/api/notifications/{id}/read`、`/read-all` | |

### 資料、訂閱、帳號管理

| 方法 | 路徑 | 說明 |
|---|---|---|
| GET 🔒 | `/api/me/export` | 下載 zip：個人資料、設定、登入紀錄、付款紀錄… |
| GET | `/api/plans` | 公開 |
| GET | `/api/me/subscription` | 目前方案、續訂日、`entitlements`（能用的功能） |
| POST | `/api/me/subscription/checkout` | `{plan: PRO_MONTHLY｜PRO_YEARLY, cardNumber, expMonth, expYear, cvc}` |
| POST | `/api/me/subscription/cancel`、`/resume` | 取消後到期前仍是 Pro |
| GET | `/api/me/payments` | 付款紀錄（成功與失敗） |
| POST 🔒 | `/api/me/deactivate` | 暫時停用，再登入就恢復 |
| POST 🔒 | `/api/me/delete` | `{confirmUsername}` 要輸入自己的 @ID。30 天內登入會自動取消 |
| GET | `/api/app/info` | 公開：條款、隱私權政策、幫助中心連結、開源授權 |
| POST | `/api/feedback` | `{category: BUG｜SUGGESTION｜OTHER, message, appVersion, deviceModel}` |

### 運動清單（主題包，第二輪，要登入）

| 方法 | 路徑 | 說明 |
|---|---|---|
| GET | `/api/packs` | 上架中的主題包，加上我已經開始的（就算後來下架）。`nextStep` 還沒開始或已完成時是 `null` |
| GET | `/api/packs/{code}` | 任務、進度、專屬徽章。找不到或已下架回 404 `PACK_NOT_FOUND` |
| POST | `/api/packs/{code}/start` | 開始，回傳和詳情相同的內容。重複按不會重新計算 |

- `completedAt` 有值代表任務全部完成（補登也算）；`badge.earned` 只看已驗證的打卡。兩個可能不同，畫面要說明原因。
- 回傳範例和檔案格式見 `docs/WORK_PACKAGES_2.md`，程式在 `goal/`。

### 方案（模擬金流）

| 方案 | 價格 | 內容 |
|---|---|---|
| 免費 | 0 | 打卡、足跡、徽章、排行榜全部免費；1 個隱私區域；照片壓縮；離線地圖 1 縣市 |
| Pro 月方案 | NT$90／月 | 原圖上傳、5 個隱私區域、離線地圖全台、進階統計、年度回顧高解析匯出、Pro 徽章框 |
| Pro 年方案 | NT$890／年 | 同上，約 8 折 |

測試卡號：`4242 4242 4242 4242` 成功、`4000 0000 0000 0002` 被拒、`4000 0000 0000 9995` 餘額不足。到期日填未來任一月份，安全碼任意 3 碼。

## 五、給其他工作包的介面

| 你是 | 要用的 | 做什麼 |
|---|---|---|
| 全部 | `@AuthenticationPrincipal AuthPrincipal me` | 拿目前使用者 id |
| 全部 | `NotificationService.notify(userId, type, title, body, link)` | 發通知（會自動套用使用者的開關與勿擾時段） |
| 全部 | 實作 `AccountDeletionListener` | 帳號真正刪除時刪掉自己的資料 |
| 全部 | 實作 `DataExportContributor` | 把自己的資料加進「下載我的資料」 |
| 第 3 份（打卡） | `PrivacyService.shouldHideLocation(ownerId, viewerId, lat, lng)` | 隱私區域內的打卡不給別人精確座標 |
| 第 3、5 份 | `PrivacyService.canView(ownerId, viewerId, Section.FOOTPRINTS / PHOTOS / STATS / BADGES)` | 看別人的足跡、照片、統計、徽章前檢查 |
| 第 5 份（社群） | 實作 `FriendshipChecker` | 好友判斷，隱私的「僅好友」才會生效 |
| 第 5 份 | `PrivacyService.showOnLeaderboard`、`canSendFriendRequest`、`isBlockedEitherWay` | 排行榜、加好友、動態過濾封鎖 |
| 第 5 份 | 實作 `goal/GroupJoinCounter` | 主題包的揪團任務才會有次數，還沒實作時是 0 |
| 第 4 份 | `goal/PackFiles.load()` | 讀主題包檔案裡的徽章 |
| 第 4 份（統計） | `SubscriptionService.entitlements(userId).advancedStats()` | 進階統計只給 Pro |

## 六、展示腳本（給教授看，約 8 分鐘）

1. **註冊**：App 註冊新帳號 → 手機收 Email 驗證碼 → 新手設定。
2. **安全**：故意輸錯密碼 5 次 → 顯示鎖定 15 分鐘。
3. **兩步驟**：開啟驗證器 App → 用 Google Authenticator 掃 QR Code → 登出再登入要輸入 6 位數。
4. **裝置管理**：模擬器和實體手機各登入一次 → 在手機上把模擬器遠端登出 → 模擬器立刻回到登入頁；同時通知中心出現「新裝置登入通知」，信箱也收到信。
5. **隱私**：個人頁設「僅好友」、照片設「公開」→ 個人頁預覽切「陌生人」看到照片被隱藏；加一個隱私區域。
6. **訂閱**：免費版加第二個隱私區域被擋 → 用 4242 測試卡升級 Pro → 可以加了 → 付款紀錄有一筆。
7. **刪除帳號**：輸入 @ID 二次確認 → 顯示 30 天後刪除 → 瀏覽器呼叫 `POST /api/demo/fast-forward?days=31` 快轉 → 帳號真的刪除、@ID 釋出。

## 七、資料表

`users`、`user_sports`、`user_sessions`、`login_history`、`linked_accounts`、`verification_codes`、`privacy_settings`、`privacy_zones`、`blocked_users`、`notifications`、`notification_preferences`、`user_preferences`、`subscriptions`、`payments`、`feedback`；主題包：`theme_packs`、`theme_pack_tasks`、`user_packs`。由 JPA 自動建立（`ddl-auto: update`）。

## 八、改了哪些共用檔案（請在群組說一聲）

- `backend/pom.xml`：加 `spring-boot-starter-security`、`spring-security-oauth2-jose`、`spring-boot-starter-mail`。
- `backend/src/main/resources/application.yml`：寄信、上傳大小、`app.*` 設定。
- `backend/src/test/resources/application.yml`：測試用設定。
- `backend/src/main/java/com/sportmap/common/`：新增 `ApiException`、`ApiErrorHandler`（統一錯誤格式，其他份也可以用）。
- 加了 Spring Security 後，**新的 API 預設要登入**。要公開的 API 請告訴第 1 份負責人加進 `auth/SecurityConfig`。

## 九、App 畫面（Android）

| 畫面 | 檔案 | 說明 |
|---|---|---|
| 歡迎 | `auth/WelcomeActivity` | 手機裡有 token 就直接進地圖 |
| 登入 | `auth/LoginActivity` | Email 或 @ID 登入、兩步驟驗證碼、Google 登入、忘記密碼（驗證碼＋新密碼）。**連不到後端時，示範帳號會進入「離線示範模式」**，沒開後端的組員照樣能進 App |
| 註冊 | `auth/RegisterActivity` | 真的寄驗證碼，60 秒後可重寄 |
| 新手設定 | `auth/OnboardingActivity` | 暱稱、常玩運動存到後端 |
| 我的 | `profile/ProfileFragment` | 名字、@ID、自我介紹、頭像、未讀數來自後端；多了「設定」入口；登出會通知後端 |
| 設定總覽 | `profile/SettingsActivity` | 所有設定分區列出，上方可搜尋 |
| 編輯個人資料 | `profile/ProfileEditActivity` | 頭像上傳、暱稱、@ID（即時檢查）、自我介紹、地區、生日、性別、運動 |
| 個人頁預覽 | `profile/ProfilePreviewActivity` | 切換陌生人／好友 |
| 帳號與登入 | `profile/AccountActivity` | 改 Email、手機、密碼，連結 Google／Apple／Facebook |
| 安全性 | `profile/SecurityActivity` | 兩步驟驗證（QR Code）、備用碼、登入裝置、登入紀錄、登出所有裝置 |
| 隱私 | `profile/PrivacyActivity`、`PrivacyZonesActivity`、`BlockedUsersActivity` | 公開範圍、各項分開設定、排行榜、加好友、隱私區域、封鎖 |
| 通知 | `profile/NotificationsActivity` | 通知中心＋推播／Email 開關、勿擾時段 |
| 偏好設定 | `profile/PreferencesActivity` | 語言、單位、時區、深色模式、地圖、圖層 |
| 資料與儲存 | `profile/DataStorageActivity` | 下載我的資料（存到手機「下載」）、照片品質、快取、離線地圖（示範） |
| 訂閱與付款 | `profile/SubscriptionActivity` | 方案、模擬付款、取消／恢復、付款紀錄 |
| 帳號管理 | `profile/AccountManageActivity` | 暫時停用、刪除帳號（輸入 @ID 二次確認） |
| 支援與法律 | `profile/SupportActivity` | 幫助中心、回報問題、條款、開源授權、版本 |

共用小工具：`profile/Pages`（設定列、對話框、「已更新」提示）、`profile/Reauth`（敏感操作前重新輸入密碼）、`profile/Avatars`（頭像）。

**還沒做到的地方（老實說明）**
- 深色模式、英文介面：設定會存，但 App 目前只有淺色、中文資源，要組長補。
- 推播：目前是通知中心，沒有接 Firebase 推播。
- 稱號、紀念牆徽章、點亮數、好友數：屬於第 4、5 份，仍是示範資料。
- Google 登入：要在 `android/app/src/main/res/values/google_sign_in.xml` 填 `google_web_client_id`，並在 Google Cloud 建 Android 用戶端（每台電腦的 SHA-1 都要加）。
