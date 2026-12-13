# 怎麼執行專案 / Development Guide

專案分成兩個資料夾：

```
backend/   Spring Boot 後端＋管理後台網頁（用 IntelliJ IDEA 或 VS Code 打開）
android/   Android App（用 Android Studio 打開）
```

## 第一次要裝的軟體

| 軟體 | 用途 |
|---|---|
| JDK 17 以上 | 執行後端（Android Studio 已內建自己的 JDK） |
| MySQL 8 | 資料庫 |
| Android Studio | 開發 App |
| Git | 下載與上傳程式碼 |

## 1. 啟動後端

1. 確認 MySQL 有在執行。
2. 設定資料庫帳號密碼。預設是 `root`、空密碼，不一樣的話先設環境變數：
   - Windows（PowerShell）：`$env:DB_USER="root"; $env:DB_PASSWORD="你的密碼"`
   - macOS：`export DB_USER=root DB_PASSWORD=你的密碼`
3. 進到 `backend` 資料夾執行：
   - Windows PowerShell：`.\mvnw.cmd spring-boot:run`（前面要加 `.\`；用 cmd 的話是 `mvnw.cmd spring-boot:run`）
   - macOS：`./mvnw spring-boot:run`
4. 看到 `Started SportMapApplication` 就成功了。第一次會自動建立 `sportmap` 資料庫和 39 個示範地點。
5. 用瀏覽器確認：
   - http://localhost:8080/api/health → 顯示 `{"status":"ok"}`
   - http://localhost:8080/api/places → 顯示 39 個地點（本島 19 縣市）
   - http://localhost:8080/admin → 管理後台首頁（數據總覽）
   - http://localhost:8080/admin/places → 地點管理（搜尋、新增、編輯、上架／下架）

**天氣（中央氣象署授權碼，選用）：** 沒設定也能跑，天氣會顯示「示範資料」。要真的天氣：到 https://opendata.cwa.gov.tw 註冊會員 → 登入後「取得授權碼」，再把它設成**環境變數** `CWA_API_KEY`（Windows：搜尋「編輯您帳戶的環境變數」→ 使用者變數 → 新增；設完要重開命令列視窗）。**授權碼不要寫進任何檔案、不要上傳 GitHub、不要貼在群組。** 確認：http://localhost:8080/api/weather?placeId=1 顯示 `"demo": false`。

**跑測試**（不用裝 MySQL，會用記憶體資料庫）：`./mvnw test`（Windows PowerShell：`.\mvnw.cmd test`）

### 登入相關的環境變數（選填）

| 變數 | 用途 |
|---|---|
| `MAIL_USERNAME`、`MAIL_PASSWORD` | Gmail 帳號與「應用程式密碼」，設了才會真的寄驗證信；沒設時驗證碼印在後端畫面 |
| `GOOGLE_CLIENT_ID` | Google 登入用的「網頁應用程式」用戶端 ID |
| `JWT_SECRET` | 登入 token 的簽章金鑰（至少 32 字），正式展示前設定 |
| `ADMIN_EMAIL`、`ADMIN_PASSWORD` | 兩個都設，啟動時會建立（或更新）一個 ADMIN 帳號，用來登入後台 `/admin` |

詳細設定步驟見 [AUTH_SETTINGS_API.md](AUTH_SETTINGS_API.md)。

### 登入與 Token（第 1 份提供，每一份都要看）

規格在 [specs/account-system.md](specs/account-system.md)，完整 API 在 [AUTH_SETTINGS_API.md](AUTH_SETTINGS_API.md)。

除了地點、天氣、健康檢查、登入註冊、公開個人頁等少數 API，**其他 `/api/**` 都要帶 token**，沒帶會回 401：

```
Authorization: Bearer <登入時拿到的 token>
```

- **後端拿目前使用者**：`CurrentUser.id()`（讀登入 token；後台登入的管理員也可以），或在 Controller 參數加 `@AuthenticationPrincipal AuthPrincipal me`，用 `me.userId()`。
- **後端測試呼叫要登入的 API**：用 `DemoSignIn.mockMvc(context)` 拿到以示範帳號登入的 MockMvc，例子見 `TripApiTest`。
- **後端測試打後台頁面**：`.with(user("admin@example.com").roles("ADMIN"))`，POST 還要加 `.with(csrf())`（`spring-security-test`），例子見 `AdminPlacesTest`。
- **新的 API 想公開**（不用登入）：請第 1 份負責人加進 `auth/SecurityConfig`。
- **App 端**：`ApiClient` 已經會自動帶 token，收到 401 會清掉登入狀態回歡迎頁；呼叫後端用 `common/network/Api.call(...)`，判斷登入用 `Session.isSignedIn()`。見 [AUTH_SETTINGS_API.md](AUTH_SETTINGS_API.md) 第三節。
- 沒開後端時，用示範帳號登入會進入「離線示範模式」，照樣能看所有畫面。

**怎麼拿 token 測試**：用 IntelliJ 開 [`backend/http/auth.http`](../backend/http/auth.http) 依序按執行（登入後 token 自動存成變數），或用 curl：

```
curl -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
     -d "{\"account\":\"trail@example.com\",\"password\":\"hiking2026\"}"
```

回應的 `token` 就是要放進 `Authorization: Bearer` 的值（預設 30 天有效，登出或改密碼後立即失效）。

**錯誤格式**（全站統一）：

```json
{ "code": "VALIDATION_FAILED", "message": "輸入的資料有誤",
  "fieldErrors": [{ "field": "email", "message": "Email 格式不正確" }], "details": {} }
```

App 依 `code` 判斷要顯示什麼，`message` 只是備用。自己的 API 要回錯誤時丟 `common.ApiException`。

**後台登入**：`/admin` 現在要用 ADMIN 帳號登入（設 `ADMIN_EMAIL`／`ADMIN_PASSWORD` 後重開後端），登入頁在 `http://localhost:8080/admin/login`。後台表單會自動帶 CSRF（Thymeleaf 的 `th:action`）；新做的表單請用 `th:action`，不要用純 `action`，否則送出會 403。

**頻率限制**：`/api/auth/**` 每個 IP 每分鐘最多 20 次，超過回 429 `RATE_LIMITED`。測試設定已經放寬，不影響其他份的測試。

**第 1 份提供給其他份的服務**（帳號與設定的 API 範例見 [`backend/http/me.http`](../backend/http/me.http)）：

```java
// 發通知（第 3、4、5 份）：通知一定會出現在通知中心，使用者的開關只決定要不要推播／寄信
// Send a notification: it always lands in the notification centre; the user's switches only control push/email
@Autowired NotificationService notifications;
notifications.notify(ownerId, NotificationType.LIKE_COMMENT, "日誌加油",
        "阿哲 為你的日誌「合歡山主峰」加油", null);

// 看別人的足跡前檢查隱私（第 3、5 份）/ Check privacy before showing someone's footprints
@Autowired PrivacyService privacy;
if (!privacy.canView(ownerId, me.userId(), PrivacySettings.Section.FOOTPRINTS)) {
    throw ApiException.notFound("NOT_FOUND", "找不到");
}

// 排行榜只放願意出現的人（第 5 份）/ Leaderboards only list people who allow it
boolean show = privacy.showOnLeaderboard(ownerId, viewerId);

// 刪除帳號時清掉自己的資料：實作這個介面並加 @Component / Clean up your own tables when an account is deleted
@Component
class CheckinCleanup implements AccountDeletionListener {
    public void onAccountDeleted(long userId) { checkins.deleteByUserId(userId); }
}
```

好友關係由第 5 份的 `social/SocialFriendshipChecker` 提供（已完成）。

## 2. 執行 App

1. 用 Android Studio 選 **Open**，選 `android` 資料夾（不是整個專案資料夾）。
2. 第一次打開會下載套件，等右下角進度條跑完。
3. 上方選一台模擬器，按綠色 ▶ 執行。
4. 打開 App 會先到**歡迎頁**。要直接進地圖：最後一頁按「我已經有帳號，登入」→「填入示範帳號」（`trail@example.com`／`hiking2026`）→ 登入 → 進入地圖。
5. 地圖分頁是手繪台灣地圖，有 39 個地點 pin（點 pin 會跳出地點卡片）：
   - 後端有啟動 → 地點從後端載入，代表前後端連通了。
   - 後端沒啟動 → 跳出「連不到後端，先顯示示範資料」，地圖照樣能操作。

**畫面自動測試**（不用開模擬器，會自動打開每個畫面點一遍，確認不會閃退）：在 `android` 資料夾執行 `.\gradlew.bat testDebugUnitTest`（PowerShell 要加 `.\`；macOS：`./gradlew testDebugUnitTest`）。第一次會下載約 200 MB。新增畫面時，請在 `app/src/test/java/com/sportmap/app/ScreenSmokeTest.java` 加一段測試。

**用實體手機測試：** 手機和電腦要連同一個 Wi‑Fi，並把 `android/app/src/main/java/com/sportmap/app/common/network/ApiClient.java` 裡的 `BASE_URL` 改成電腦的區網 IP（例如 `http://192.168.1.23:8080/`）。**這個改動不要上傳**，每個人的 IP 不一樣。

## 程式放哪裡

每個工作包在前後端都有自己的資料夾，**只改自己的**：

| 工作包 | Android（`android/app/src/main/java/com/sportmap/app/`） | 後端（`backend/src/main/java/com/sportmap/`） |
|---|---|---|
| A 會員與登入 | `auth/` | `auth/` |
| B 個人資料與設定 | `profile/` | `profile/` |
| C 地圖與地點 | `map/` | `place/` |
| D 打卡與防作弊 | `checkin/` | `checkin/` |
| E 足跡與日誌 | `footprint/` | `footprint/` |
| F 統計儀表板 | `stats/` | `stats/` |
| G 遊戲化 | `gamification/` | `gamification/` |
| H 社群 | `social/` | `social/` |
| I 行程與安全 | `trip/` | `trip/` |
| J 賽事日曆 | `event/` | `event/` |
| K 串接與管理後台 | `integration/` | `integration/`、`admin/` |

**共用的部分**（改之前先在群組說）：
- Android：`common/`（網路連線、資料模型）、`MainActivity.java`、`res/values/`（顏色、尺寸、主題只有組長能改）
- 後端：`common/`、`pom.xml`、`application.yml`

**地點有上架狀態**（2026-12-13 起，第 2 份已同意由第 6 份加）：`places` 表的 `status` 是上架中（`LISTED`）、待審核（`PENDING`）或已下架（`HIDDEN`），空值當成上架中。管理員在後台下架的地點，`GET /api/places` 和縣市統計就不會回傳，所以 App 地圖上看不到；用 id 查單一地點（`GET /api/places/{id}`）還查得到，舊行程和打卡不受影響。地點不會被刪除。要查地點的人：只想要 App 上看得到的，就用 `PlaceRepository.search`。

**資料表、欄位不能用 MySQL 保留字命名**（例如 `rank`、`group`、`order`、`key`）。測試用的 H2 不會擋，但大家電腦上的 MySQL 會建表失敗。`MySqlReservedWordsTest` 會自動檢查；遇到時在 Java 欄位加 `@Column(name = "別的名字")`，例如百岳表的 `peak_rank`。

**「目前是誰登入」一律用 `CurrentUser.id()`**（後端 `common/CurrentUser.java`）。它回傳登入 token 的主人；不在 HTTP 請求中（例如排程、啟動時建示範資料）則是示範使用者 `1`。資料表要記錄「是誰的」時，存一個 `userId` 欄位，例如行程的 `trip/Trip.java`。
- 新增套件（library）一律寫在 `android/app/build.gradle.kts` 或 `backend/pom.xml`，並在群組說明，避免同一個套件出現兩種版本。

## 畫面已經先做好了

UI 原型的畫面已經由組長先做成 Android 畫面，裡面放的是**示範資料**（`common/demo/DemoData.java` 和各畫面程式裡標註「示範資料 / Demo data」的地方）。認領後你要做的是：

1. 做出自己工作包的後端 API。
2. 把畫面裡的示範資料換成呼叫你的 API。
3. 補上真正的功能（例如 GPS 定位、拍照、存檔）。

**不要改畫面的排版和顏色**；要改 UI 請在原型留言給組長。共用的畫面工具在 `common/ui/`：`BaseActivity`（子畫面都繼承它）、`Ui`（上色、驗證標籤）、`Sports`（運動名稱與配色）。

## 照著範例寫

工作包 C 的「地點」已經從資料庫到 App 完整串好一次，其他人可以照著寫：

| 步驟 | 後端 | App |
|---|---|---|
| 資料表 | `place/Place.java` | — |
| 查資料 | `place/PlaceRepository.java` | — |
| API | `place/PlaceController.java`（`GET /api/places?sport=&county=&q=`、`GET /api/places/{id}`、`GET /api/places/counties`） | `common/network/PlaceApi.java` |
| 資料格式 | — | `common/model/Place.java` |
| 顯示在畫面 | — | `map/MapFragment.java` |
| 測試 | `src/test/java/com/sportmap/ApiSmokeTest.java` | — |
