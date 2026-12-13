# 會員帳號與設定系統規格（第 1 份：工作包 A＋B）

> 狀態：v1 草案（2026-12-14，第 1 階段對齊完成）。改規格先改這份文件，再改程式。
> 這份是**唯一的規格來源**。逐支 API 的 request／response 範例在 `docs/AUTH_SETTINGS_API.md`，展示順序的範例請求在 `backend/http/auth.http`。
> 原始版本來自 `docs/prompts/part1-1-規格與後端認證核心.md`；`feature/account` 分支在原始規格之前已經做了更多功能，第 1 階段決定「**保留既有做法、只補缺的**」，差異逐條記在第 8 節「變更紀錄」。

## 1. 範圍

包含：註冊＋Email 驗證碼、登入（Email 或 @使用者名稱＋密碼）、登入 Token 與裝置 session、密碼錯誤鎖定、忘記密碼（驗證碼）、新手設定、訪客模式、個人資料與頭像、修改密碼、登出所有裝置、刪除帳號（7 天冷靜期）、通知中心與通知設定、隱私與同步設定、外觀（深色模式）、語言、距離單位、USER／ADMIN 角色、後台登入、帳號稽核紀錄（auth_events）、`/api/auth/**` 頻率限制。

**加分功能（分支已經做好，保留）：** Google 登入、兩步驟驗證（驗證器 App／模擬簡訊／備用碼）、敏感操作前重新輸入密碼（reauth）、登入裝置清單與遠端登出、登入紀錄、異常登入通知、修改 Email／手機、封鎖名單、隱私區域、個人頁預覽、下載我的資料、暫時停用帳號、訂閱與付款（模擬金流）、回報問題。詳細說明見 `docs/AUTH_SETTINGS_API.md`。

不包含（之後或其他份負責）：Apple／Facebook 真正串接（只模擬）、GPX 匯出（第 6 份）、管理後台的會員管理頁面（第 6 份，本份只提供 ADMIN 角色、後台登入與 auth_events）、稱號與精選徽章的資料（第 4 份）、個人頁上的點亮地點／縣市／徽章／好友數字（第 3、4、5 份）、住家座標與模糊演算法（「模糊住家位置」只存開關）、推播（FCM）。

## 2. 已定決策

| 項目 | 決定 |
|---|---|
| 登入方式 | Email 或 @使用者名稱＋密碼；另有 Google 登入（加分） |
| Email 寄送 | 有設環境變數 `MAIL_USERNAME`／`MAIL_PASSWORD` 時用 Gmail SMTP 應用程式密碼真的寄出；沒設時驗證碼印在後端 log（只在開發用），測試從 `auth/DevOutbox` 讀。寄信失敗回 503 `MAIL_FAILED`，不會變成 500 |
| Token | 登入成功發一組 JWT（HS256），預設 30 天（`app.auth.token-days`）。每個 Token 綁一筆 `user_sessions`（裝置），每次請求都檢查 session 是否還有效，所以**登出、遠端登出、改密碼會立即生效**。不使用 Refresh Token（見第 8 節） |
| JWT 內容 | `sub`＝userId、`sid`＝session id、`typ`（access／2fa／reauth，不能互相冒用）、`iat`、`exp`、`jti`；金鑰從環境變數 `JWT_SECRET` 讀（至少 32 bytes），沒設時用開發預設值 |
| 讓 Token 立即失效 | 修改密碼（保留目前這台）、重設密碼、登出所有裝置、刪除帳號、暫時停用：作廢該使用者的 session |
| App 存 Token | `common/network/Session`（第 3 階段確認是否改用 EncryptedSharedPreferences） |
| 密碼規則 | 8～64 字，至少一個英文字母和一個數字；BCrypt 雜湊 |
| Email 正規化 | 去頭尾空白、轉小寫後再存與比對 |
| 驗證碼 | 6 位數字；10 分鐘有效；同一 Email（或手機）同一用途 60 秒內不能重寄、**每小時最多寄 5 次**；輸錯 5 次作廢；資料庫只存 SHA-256 雜湊；新寄的碼會讓同用途舊碼作廢（只認最新一筆） |
| 忘記密碼 | 用 6 位數驗證碼在 App 內重設（不用網頁連結）；不論 Email 是否存在都回一樣的成功訊息 |
| 密碼錯誤鎖定 | 以帳號計算：連續錯 5 次鎖 15 分鐘；登入成功歸零；錯誤回應帶 `details.attemptsLeft` 讓 App 顯示「還可以再試 N 次」；Email 不存在時一樣回 `INVALID_CREDENTIALS` 但不帶次數 |
| 未驗證帳號 | 可以重新註冊同一 Email（覆蓋密碼並重寄碼）；用未驗證帳號登入回 `EMAIL_NOT_VERIFIED` 並自動重寄驗證碼 |
| 驗證成功 | 直接發 Token（自動登入），App 進新手設定 |
| 頻率限制 | `/api/auth/**` 每個 IP 每分鐘 20 次（`app.auth.rate-limit-per-minute`），超過回 429 `RATE_LIMITED`＋`Retry-After` 標頭（記憶體實作，不加套件） |
| 刪除帳號 | 先 reauth，再輸入自己的 @使用者名稱二次確認；狀態改 `PENDING_DELETION`、立即登出所有裝置；**7 天**內用原帳密登入（或呼叫 `cancel-deletion`）就自動取消；7 天後排程匿名化／刪除個人資料 |
| 角色 | `USER`、`ADMIN`（`users.role`，舊資料 null 視為 USER）；啟動時若環境變數 `ADMIN_EMAIL`／`ADMIN_PASSWORD` 都有設，建立或更新一個 ADMIN 帳號（在所有示範資料建立之後，示範帳號維持 id 1） |
| 後台登入 | `/admin/**` 用另一條 Spring Security 設定：表單登入（session）、只限 ADMIN、開 CSRF；登入頁 `/admin/login`（Thymeleaf），登出 `POST /admin/logout`。一般 USER 帳密正確也只會得到 403 |
| 稽核紀錄 | 關鍵動作寫一筆 `auth_events`（含 IP、User-Agent），刪除帳號時保留紀錄、Email 匿名化 |
| 錯誤格式 | 全站統一 `{ "code": "...", "message": "中文訊息", "fieldErrors": [{"field": "...", "message": "..."}], "details": {...} }`；`fieldErrors` 沒有時是空陣列；欄位驗證錯誤的 `details` 同時保留「欄位 → 原因」舊格式。App 依 `code` 對應自己的多語字串，`message` 只是備用 |
| 時間 | 資料庫與 API 一律用 `Instant`（ISO-8601 UTC），App 依時區顯示 |
| 頭像 | 上傳照片（JPG／PNG／WebP、最大 5 MB）或使用預設頭像顏色；細節第 2 階段對齊 |
| 深色模式 | 跟隨系統（預設）／淺色／深色 |
| 語言 | 繁體中文（預設，`zh-TW`）／English（`en`） |
| 距離單位 | 公里（預設）／英里；海拔同步切換公尺／英尺 |
| 設定儲存 | 外觀、語言、單位先存在手機（立即生效），登入狀態下同步到後端；換手機登入後從後端還原 |

## 3. 資料表（MySQL，JPA `ddl-auto: update` 建立）

**users**：id、email（unique，小寫）、email_verified、phone、phone_verified、password_hash（Google 註冊時 null）、username（unique）、display_name、avatar_url、bio、region、birthday、gender、onboarding_completed、status（`ACTIVE`／`DEACTIVATED`／`PENDING_DELETION`／`DELETED`）、**role（`USER`／`ADMIN`）**、deactivated_at、deletion_scheduled_at、failed_login_count、locked_until、two_factor_method 與相關欄位、pending_email、pending_phone、created_at、updated_at

**user_sports**：user_id＋sport（沿用 `place.SportType`）

**verification_codes**：id、purpose（`REGISTER`／`RESET_PASSWORD`／`CHANGE_EMAIL`／`LOGIN_SMS` 等）、target（Email 或手機）、user_id、code_hash、expires_at、attempts、consumed_at、created_at

**user_sessions**（取代原規格的 refresh_tokens）：id、user_id、device_name、platform、ip、created_at、last_active_at、revoked_at、revoke_reason

**login_history**：給使用者自己看的登入紀錄（成功／失敗、裝置、是否新裝置）

**auth_events**（稽核紀錄，給第 6 份後台用）：id、user_id（可 null）、email、event_type（`REGISTER`／`VERIFY`／`LOGIN_SUCCESS`／`LOGIN_FAIL`／`LOCKED`／`LOGOUT`／`LOGOUT_ALL`／`PASSWORD_CHANGE`／`PASSWORD_RESET`／`DELETE_REQUEST`／`DELETE_CANCEL`／`DELETED`／`DEACTIVATE`）、ip、user_agent、created_at

**privacy_settings**、**notification_preferences**、**notifications**、**user_preferences**（外觀、語言、單位等，取代原規格的 user_settings）：欄位第 2 階段對齊時補上。

加分功能的資料表：linked_accounts、blocked_users、privacy_zones、subscriptions、payments、feedback。

## 4. API

公開（不用 Token）：`GET /api/health`、`/api/places/**`、`GET /api/weather`、`/api/auth/**`（logout、reauth 除外）、`GET /api/users/**`、`/api/plans`、`/api/app/info`、`/api/demo/**`（只在 `app.demo-tools=true`）、`/uploads/**`、`/legal/**`。其他 `/api/**` 都要 `Authorization: Bearer <token>`。

### 認證（第 1 階段）
| 方法 | 路徑 | 內容 | 回傳 |
|---|---|---|---|
| POST | /api/auth/register | email、password、displayName、username（選填） | 200 `{email, username, codeExpiresInSeconds, resendAfterSeconds}` |
| POST | /api/auth/resend-code | email、purpose（`REGISTER`／`RESET_PASSWORD`） | 200（找不到也回成功） |
| POST | /api/auth/verify | email、code、deviceName、platform | 200 LoginResponse |
| POST | /api/auth/login | account（Email 或 @使用者名稱）、password、deviceName、platform | 200 LoginResponse（開兩步驟時回 challenge） |
| POST | /api/auth/login/2fa | challengeToken、code | 200 LoginResponse（加分） |
| POST | /api/auth/google | idToken | 200 LoginResponse（加分） |
| POST | /api/auth/forgot-password | email | 200（一律成功） |
| POST | /api/auth/reset-password | email、code、newPassword | 200 |
| POST | /api/auth/logout | （要登入）作廢這台裝置的 session | 2xx |
| POST | /api/auth/reauth | （要登入）password 或 code | 200 `{reauthToken}`，5 分鐘有效 |
| POST | /api/auth/cancel-deletion | 同 login | 200 LoginResponse，冷靜期中的帳號恢復成 ACTIVE |

LoginResponse：`{twoFactorRequired, challengeToken, twoFactorMethod, maskedPhone, token, expiresInSeconds, sessionId, user, newUser, accountRestored}`

### 後台（第 1 階段）
| 方法 | 路徑 | 說明 |
|---|---|---|
| GET | /admin/login | 登入頁 |
| POST | /admin/login | 表單欄位 `email`、`password`、`_csrf`；成功導到 `/admin`，失敗導到 `/admin/login?error` |
| POST | /admin/logout | 登出，導到 `/admin/login?logout` |

### 帳號與設定（第 2 階段對齊時更新本節）
目前的實際 API 見 `docs/AUTH_SETTINGS_API.md`（`/api/me`、`/api/me/password`、`/api/me/sessions/logout-all`、`/api/me/delete`、`/api/me/privacy`、`/api/me/notification-settings`、`/api/me/preferences`、`/api/notifications` 等）。

### 錯誤碼
保留分支既有的名稱（見第 8 節）。主要的：

| HTTP | code | 說明 |
|---|---|---|
| 400 | VALIDATION_FAILED | 欄位錯誤，看 fieldErrors |
| 400 | BAD_REQUEST_BODY | JSON 格式錯誤 |
| 400 | PASSWORD_TOO_WEAK | 不符合密碼規則（fieldErrors 指向 password） |
| 400 | USERNAME_INVALID | 使用者名稱格式錯誤 |
| 400 | CODE_INVALID | 驗證碼錯誤，details.attemptsLeft |
| 400 | CODE_EXPIRED | 驗證碼過期 |
| 400 | CONFIRMATION_MISMATCH | 刪除帳號時 @使用者名稱輸入錯誤 |
| 400 | PASSWORD_SAME | 新密碼和舊的一樣 |
| 401 | UNAUTHENTICATED | 沒帶 Token 或 Token 無效／已登出 |
| 401 | TOKEN_INVALID | Token 錯誤（reauth、challenge 等） |
| 401 | INVALID_CREDENTIALS | 帳密錯誤，details.attemptsLeft（帳號存在時） |
| 401 | PASSWORD_NOT_SET | 用 Google 註冊的帳號沒有密碼 |
| 401 | REAUTH_FAILED | 重新驗證的密碼錯誤 |
| 403 | EMAIL_NOT_VERIFIED | 帳號未驗證，details.email |
| 403 | REAUTH_REQUIRED | 敏感操作需要 X-Reauth-Token |
| 403 | FORBIDDEN | 權限不足 |
| 404 | NOT_FOUND／USER_NOT_FOUND／NOTIFICATION_NOT_FOUND／SESSION_NOT_FOUND | 找不到資源（別人的資源也回 404） |
| 409 | EMAIL_TAKEN | Email 已被註冊並驗證 |
| 409 | USERNAME_TAKEN | 使用者名稱已被使用 |
| 409 | ALREADY_VERIFIED | 已經驗證過 |
| 413 | FILE_TOO_LARGE | 檔案超過 5 MB |
| 423 | ACCOUNT_LOCKED | 鎖定中，details.retryAfterSeconds |
| 429 | CODE_COOLDOWN | 60 秒內重寄或一小時超過 5 次，details.retryAfterSeconds |
| 429 | CODE_TOO_MANY_ATTEMPTS | 驗證碼輸錯 5 次 |
| 429 | RATE_LIMITED | `/api/auth/**` 請求太頻繁，details.retryAfterSeconds |
| 500 | INTERNAL_ERROR | 不洩漏堆疊資訊 |
| 503 | MAIL_FAILED | 寄信失敗 |

其他功能專用的錯誤碼（兩步驟、訂閱、隱私區域等）見 `docs/AUTH_SETTINGS_API.md`。

## 5. 給其他組員的介面

- **後端取得目前使用者**：Controller 參數加 `@AuthenticationPrincipal AuthPrincipal me`，用 `me.userId()`；或在任何地方用 `common.CurrentUser.id()`（後台頁面登入的管理員也適用）。
- **App 呼叫 API**：照常用 `ApiClient.create(XxxApi.class)`，Token 會自動帶上；收到 401 會清掉登入狀態並回歡迎頁。
- **發通知給使用者**：注入 `NotificationService`，呼叫 `notify(...)`；會自動遵守使用者的通知開關。
- **讀隱私設定**：注入 `PrivacyService`（排行榜、動態請用它判斷）；好友關係由第 5 份實作 `FriendshipChecker`。
- **刪除帳號時清自己的資料**：實作 `AccountDeletionListener`。
- **後台稽核紀錄**：讀 `auth.AuthEventRepository`（例如 `findAllByOrderByIdDesc(PageRequest.of(0, 50))`）。
- **距離顯示**：App 用 `common/ui/Units.distance(context, km)`、`Units.elevation(context, m)`（第 4 階段提供）。
- **多語字串**：新增文字請寫進 `res/values/strings.xml`（繁中）和 `res/values-en/strings.xml`（英文）。

## 6. Android 規則

- Token 只存在 `common/network/Session`，其他地方不准另外存。
- `ApiClient` 幫每個請求加 `Authorization`；收到 401 時清掉登入狀態、回歡迎頁。
- App 啟動時 `WelcomeActivity` 檢查登入狀態：已登入且完成新手設定 → 直接進 `MainActivity`；已登入但未完成新手設定 → 新手設定。
- 錯誤訊息依錯誤碼對應字串資源，不直接顯示後端的 `message`（第 3、4 階段對齊）。
- 不改既有畫面的排版與顏色；新畫面照 `SimplePageActivity`＋`Rows` 的樣式做，並提給組長補進原型。

## 7. 時程（4 個月，16 週）

| 週次 | 階段 | 可展示的成果 |
|---|---|---|
| 1～3 | 1 規格＋後端認證核心 | 用 HTTP 請求完成註冊 → log 看到驗證碼 → 驗證 → 登入 → 錯 5 次被鎖；ADMIN 登入後台 |
| 4～7 | 2 後端帳號與設定 API | 個人資料、頭像、改密碼、登出所有裝置、刪除帳號、隱私、通知、設定 API 全部可用並有測試 |
| 8～12 | 3 Android 串接 | App 上完整走過註冊 → 驗證碼 → 新手設定 → 編輯資料 → 登出再登入資料還在 |
| 13～16 | 4 外觀語言單位＋整體測試與展示 | 深色模式、英文介面、英里切換；全部測試通過；展示腳本彩排 |

## 8. 變更紀錄

### 2026-12-14　第 1 階段對齊（保留既有做法、只補缺的）

和原始規格不同、決定**保留分支做法**的地方：

| 項目 | 原始規格 | 現在的做法 | 原因 |
|---|---|---|---|
| Token | Access 15 分鐘＋Refresh 30 天、rotation、token_version | 一組 30 天 JWT＋`user_sessions`，每次請求檢查 session | 已實作且 App 已串接；session 一樣能立即讓 Token 失效，也支援裝置清單 |
| API `/api/auth/refresh` | 有 | 沒有 | 同上 |
| 錯誤碼名稱 | WEAK_PASSWORD、RESEND_TOO_SOON、remainingAttempts、UNAUTHORIZED、TOKEN_EXPIRED | PASSWORD_TOO_WEAK、CODE_COOLDOWN、attemptsLeft、UNAUTHENTICATED（不區分過期） | App 已依現有名稱對應字串 |
| 鎖定回應 | details.lockedUntil | details.retryAfterSeconds | 同上 |
| 註冊回應 | 201 | 200，另含 username 與 codeExpiresInSeconds | 同上 |
| 刪除帳號 | 輸入密碼 | reauth（重新輸入密碼）＋輸入 @使用者名稱 | 更安全，已實作 |
| 冷靜期內登入 | 回 `ACCOUNT_DELETION_PENDING`，App 再呼叫取消 | 登入直接取消刪除（回應 `accountRestored=true`）；另提供 `cancel-deletion` 讓 App 意圖清楚 | 已實作 |
| 設定表 | user_settings | user_preferences（多了時區、地圖、圖層等） | 已實作 |
| 範圍 | 不含 Google、兩步驟、裝置清單等 | 保留為加分功能 | 已實作 |

本次**新增或修正**：

- 刪除帳號冷靜期由 30 天改為 **7 天**（後端、App 文字、服務條款、隱私權政策一起改）。
- 新增 `users.role`（USER／ADMIN）、ADMIN 帳號種子（`ADMIN_EMAIL`／`ADMIN_PASSWORD`）。
- `/admin/**` 原本是公開的，改成表單登入＋只限 ADMIN＋CSRF；新增 `/admin/login` 頁面。
- 新增 `auth_events` 稽核紀錄。
- 新增 `/api/auth/**` 每 IP 每分鐘 20 次的頻率限制。
- 驗證碼新增「每小時最多寄 5 次」。
- 錯誤格式新增 `fieldErrors` 陣列；401／403 也輸出統一格式；新增最後一道錯誤處理（沒預期到的例外回 500 `INTERNAL_ERROR`，Spring 的 404／400 等保留原狀態碼並改成統一格式）。
- 新增 `POST /api/auth/cancel-deletion`。
- 新增本規格文件、`backend/http/auth.http`、`docs/DEVELOPMENT.md`「登入與 Token（第 1 份提供）」一節。
