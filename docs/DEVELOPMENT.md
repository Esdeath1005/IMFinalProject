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
   - Windows：`mvnw.cmd spring-boot:run`
   - macOS：`./mvnw spring-boot:run`
4. 看到 `Started SportMapApplication` 就成功了。第一次會自動建立 `sportmap` 資料庫和 39 個示範地點。
5. 用瀏覽器確認：
   - http://localhost:8080/api/health → 顯示 `{"status":"ok"}`
   - http://localhost:8080/api/places → 顯示 39 個地點（本島 19 縣市）
   - http://localhost:8080/admin → 管理後台首頁

**跑測試**（不用裝 MySQL，會用記憶體資料庫）：`./mvnw test`（Windows：`mvnw.cmd test`）

### 登入相關的環境變數（選填）

| 變數 | 用途 |
|---|---|
| `MAIL_USERNAME`、`MAIL_PASSWORD` | Gmail 帳號與「應用程式密碼」，設了才會真的寄驗證信；沒設時驗證碼印在後端畫面 |
| `GOOGLE_CLIENT_ID` | Google 登入用的「網頁應用程式」用戶端 ID |
| `JWT_SECRET` | 登入 token 的簽章金鑰（至少 32 字），正式展示前設定 |

詳細設定步驟見 [AUTH_SETTINGS_API.md](AUTH_SETTINGS_API.md)。

### 登入 token（每一份都要看）

加了登入系統後，除了地點、健康檢查、登入註冊、公開個人頁等少數 API，**其他 `/api/**` 都要帶 token**，沒帶會回 401：

```
Authorization: Bearer <登入時拿到的 token>
```

- 後端拿目前使用者：Controller 參數加 `@AuthenticationPrincipal AuthPrincipal me`，用 `me.userId()`。
- 新的 API 想公開（不用登入），請第 1 份負責人加進 `auth/SecurityConfig`。
- App 端的 `ApiClient` 已經會自動帶 token；呼叫後端用 `common/network/Api.call(...)`，判斷登入用 `Session.isSignedIn()`。見 [AUTH_SETTINGS_API.md](AUTH_SETTINGS_API.md) 第三節。
- 沒開後端時，用示範帳號登入會進入「離線示範模式」，照樣能看所有畫面。
- 用示範帳號 `trail@example.com`／`hiking2026` 登入就能拿到 token 測試。

## 2. 執行 App

1. 用 Android Studio 選 **Open**，選 `android` 資料夾（不是整個專案資料夾）。
2. 第一次打開會下載套件，等右下角進度條跑完。
3. 上方選一台模擬器，按綠色 ▶ 執行。
4. 打開 App 會先到**歡迎頁**。要直接進地圖：最後一頁按「我已經有帳號，登入」→「填入示範帳號」（`trail@example.com`／`hiking2026`）→ 登入 → 進入地圖。
5. 地圖分頁是手繪台灣地圖，有 39 個地點 pin（點 pin 會跳出地點卡片）：
   - 後端有啟動 → 地點從後端載入，代表前後端連通了。
   - 後端沒啟動 → 跳出「連不到後端，先顯示示範資料」，地圖照樣能操作。

**畫面自動測試**（不用開模擬器，會自動打開每個畫面點一遍，確認不會閃退）：在 `android` 資料夾執行 `gradlew.bat testDebugUnitTest`（macOS：`./gradlew testDebugUnitTest`）。第一次會下載約 200 MB。新增畫面時，請在 `app/src/test/java/com/sportmap/app/ScreenSmokeTest.java` 加一段測試。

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
