# 操作手冊（給組員和組員的 AI 看）

這份手冊有兩個用途：
1. **給人看**：模擬器怎麼開、GitHub Desktop 怎麼同步、出錯怎麼辦。
2. **給 AI 看**：用 ChatGPT、Claude、Gemini、Copilot 寫程式時，**先把這份檔案整份貼給 AI**（或上傳檔案），再提問。AI 才會照我們的規定寫，不會亂改別人的程式或自己發明顏色。

> 用 Claude Code 的話不用貼：它會自動讀專案根目錄的 `CLAUDE.md`。

---

## 第一部分：給 AI 的專案說明

> 這一段是寫給 AI 的。組員貼給 AI 時請整份貼上。

### 專案是什麼
- 專案名稱「運動地圖」：台灣戶外運動成就地圖 App。六人的大學畢業專題。
- 登山、水上、路跑、自行車四種運動放在同一張台灣地圖上。重點是打卡收藏與回顧，**不是導航**。
- 技術：
  - Android App：Java（**不是 Kotlin**），minSdk 26，targetSdk 35，Material3。
  - 後端：Spring Boot 3（Java 17）＋ JPA ＋ MySQL。
  - 管理後台：同一個後端裡的 Thymeleaf 網頁。
- 教授不看程式碼，每個功能都要能在畫面上操作給他看。

### 你（AI）寫程式時必須遵守
1. **註解中英雙語**，例如：`// 計算兩點距離（公尺）/ Distance between two points in meters`。
2. **只改使用者負責的資料夾**。資料夾對照表在 `docs/DEVELOPMENT.md`「程式放哪裡」。下面這些是共用的，不要改；需要改的話，請告訴使用者「這要請組長改」：
   - `common/`、`MainActivity.java`、`res/values/`
   - `build.gradle.kts`、`pom.xml`、`application.yml`
3. **畫面的排版和顏色已經做好，不要改。** 工作是：
   - 把示範資料（`common/demo/DemoData.java`，以及程式裡標「示範資料 / Demo data」的地方）換成呼叫後端 API；
   - 補上真正的功能。
4. 顏色和尺寸只能用 `res/values/colors.xml`、`dimens.xml` 裡已有的名稱，不要寫 `#xxxxxx` 色碼。
5. 四種運動的顏色與順序固定：登山 `#2E8540` → 水上 `#2F6DA8` → 路跑 `#D07A34` → 自行車 `#8E5BB5`。
   - 程式中用 `common/ui/Sports` 取得，不要自己寫。
6. 狀態顏色只用在對應狀態，而且一定搭配文字：
   - 已驗證：綠
   - 補登：土褐色
   - 緊急：紅
   - 用 `common/ui/Ui` 的標籤方法。
7. 排行榜只計算**已驗證**的打卡，補登不算。
8. 新增函式庫要先問使用者（版本只寫在 `android/app/build.gradle.kts` 或 `backend/pom.xml`，由組長統一加）。
   - 不要用地圖 SDK。地圖是自己畫的 `map/TaiwanMapView`。
   - 不要用圖表函式庫。圖表是自己畫的 `stats/` 下的 View。

### 照著範例寫：地點（Place）已經從資料庫串到 App
新功能請照同樣結構寫：

| 步驟 | 後端（`backend/src/main/java/com/sportmap/`） | App（`android/app/src/main/java/com/sportmap/app/`） |
|---|---|---|
| 資料表 | `place/Place.java`（JPA Entity） | — |
| 查資料 | `place/PlaceRepository.java` | — |
| API | `place/PlaceController.java`（`GET /api/places?sport=`） | `common/network/PlaceApi.java`（Retrofit 介面） |
| 資料格式 | — | `common/model/Place.java`（欄位名稱要和 JSON 一樣） |
| 顯示在畫面 | — | `map/MapFragment.java` |
| 測試 | `src/test/java/com/sportmap/ApiSmokeTest.java` | `app/src/test/java/com/sportmap/app/ScreenSmokeTest.java` |

其他寫法規定：
- API 路徑一律 `/api/...`，回傳 JSON。
- App 連線一律透過 `common/network/ApiClient`。網址 `http://10.0.2.2:8080/` 代表「模擬器所在的電腦」。
- 網路請求要在背景執行（Retrofit `enqueue`），失敗時顯示提示並退回示範資料，App 不能閃退。
- 子畫面是 Activity，繼承 `common/ui/BaseActivity`；設定類頁面繼承 `common/ui/SimplePageActivity`。
- 新畫面要註冊在 `AndroidManifest.xml`（這是共用檔，請使用者告知組長）。
- 每個新畫面要在 `ScreenSmokeTest.java` 加一段測試：打開畫面、點一遍各狀態。

### 回答使用者時
- 寫明要改**哪個檔案的哪裡**，並給完整可貼上的程式碼，不要只給片段。
- 改到共用檔案或別人的資料夾時，要先提醒使用者。
- 使用者是大學生，請用中文、一步一步說明。

---

## 第二部分：給人看的操作步驟

### 一、第一次下載專案（GitHub Desktop）
1. GitHub Desktop → **File → Clone repository** → 選 `yangxun95/IMFinalProject` → 選電腦上的資料夾 → **Clone**。
2. 下載完會在 `main` 分支。

### 二、開自己的分支（只做一次）
1. 上方 **Current branch → New branch**。
2. 名稱用 `feature/你的份名`，例如 `feature/checkin`。
3. 建立時選 **based on main** → **Create branch** → **Publish branch**。

**之後都在自己的分支上寫，不要在 `main` 上改。**

### 三、每天開工前：把大家的新進度拉進來
1. 先按 **Fetch origin**；出現 **Pull** 就按。這是拿自己分支的最新版。
2. 再拿 main 上別人已合併的程式：**Branch → Update from main**（舊版叫 Merge into current branch → 選 main）。
3. 拉完後在 Android Studio 按 **File → Sync Project with Gradle Files**，再重新 ▶ 執行。

### 四、寫完一小段：上傳
1. GitHub Desktop 左邊會列出改過的檔案。**確認只有你負責的檔案**。
   - 不該上傳的檔案打勾取消。
   - 想復原的檔案：按右鍵 → Discard changes。
2. 左下 Summary 寫這次做了什麼，例如「打卡：串接 GPS 打卡 API」→ **Commit to feature/xxx**。
3. 按 **Push origin**。

**不要上傳：**
- `local.properties`（已設定忽略）
- 改成自己電腦 IP 的 `ApiClient.java`
- 資料庫密碼

### 五、合併進 main（發 Pull Request）
1. 功能告一段落、能在模擬器操作後，按 **Create Pull Request**（或 Branch → Create pull request）。瀏覽器會打開 GitHub。
2. 標題寫做了什麼，內文寫「怎麼操作看到這個功能」→ **Create pull request**。
3. 請組長看過後按 **Merge**。**每週至少合併一次**，不要拖到開會前。

### 六、遇到衝突（Conflict）
GitHub Desktop 顯示 conflict，代表你和別人改到同一個檔案的同一段。
1. 點 **Open in Visual Studio Code**（或用 Android Studio 打開那個檔案）。
2. 檔案裡會出現 `<<<<<<<`、`=======`、`>>>>>>>`。
   - 上面那段是你的，下面那段是別人的。
   - 留下正確的內容，把三種符號整行刪掉。
3. 存檔 → 回 GitHub Desktop → **Continue merge**。
4. 不確定怎麼留的話，**不要亂刪**，先在群組問改那個檔案的人。

### 七、模擬器（虛擬機）
**第一次建立模擬器：**
1. Android Studio 右側 **Device Manager → ＋ → Create Virtual Device**。
2. 選 **Pixel 8**（或任一支 Pixel）→ 系統映像選 **API 35**（沒下載就按旁邊的下載）→ Finish。

**執行 App：**
1. 用 Android Studio **Open** 專案裡的 `android` 資料夾。不是整個專案資料夾。
2. 上方選模擬器 → 按綠色 ▶。
3. App 會從歡迎頁開始。直接進地圖的路徑：
   - 滑到最後一頁 →「我已經有帳號，登入」
   - →「填入示範帳號」（`trail@example.com`／`hiking2026`）
   - → 登入

**常用操作：**

| 想做的事 | 怎麼做 |
|---|---|
| 改了程式要看結果 | 再按一次 ▶（或 Apply Changes ⚡） |
| 看錯誤訊息／閃退原因 | 下方 **Logcat**，搜尋 `AndroidRuntime` 或 `com.sportmap` |
| 模擬 GPS 位置（打卡用） | 模擬器右邊 **⋯ → Location**，輸入經緯度 → **Set location** |
| 模擬器卡住、畫面怪怪的 | Device Manager → 該模擬器 ⋮ → **Cold Boot Now** |
| 硬碟不夠 | Device Manager → ⋮ → **Wipe Data**，或刪掉不用的模擬器 |
| 電腦跑不動 | 關掉其他程式，模擬器記憶體設 2 GB；或改用實體手機（見 `docs/DEVELOPMENT.md`） |

### 八、後端（要串 API 時才需要）
完整步驟在 `docs/DEVELOPMENT.md`。重點：
1. MySQL 要先開著。
2. 在 `backend` 資料夾執行 `.\mvnw.cmd spring-boot:run`（PowerShell 前面要加 `.\`；cmd 用 `mvnw.cmd spring-boot:run`；macOS：`./mvnw spring-boot:run`）。
3. 看到 `Started SportMapApplication` 後，瀏覽器開 http://localhost:8080/api/health 確認。
4. 後端開著時，模擬器裡的 App 就會連到你電腦的後端。地圖上方顯示「已點亮 … / 39 個地點」，而且沒有跳出「連不到後端」提示，就代表連通了。

---

## 第三部分：常見錯誤

| 看到的錯誤 | 原因與解法 |
|---|---|
| PowerShell 說 `mvnw.cmd` is not recognized | PowerShell 執行目前資料夾的程式要加 `.\`：`.\mvnw.cmd spring-boot:run` |
| cmd 裡 `$env:DB_PASSWORD` 無效 | 那是 PowerShell 的寫法。cmd 要用 `set DB_PASSWORD=你的密碼`，或改開 PowerShell |
| `Access denied for user 'root'` | MySQL 密碼沒設對：先設 `DB_PASSWORD` 再啟動 |
| `Communications link failure` | MySQL 沒開：到「服務」把 MySQL80 啟動 |
| 地圖跳出「連不到後端，先顯示示範資料」 | 後端沒開或還沒啟動完。只做畫面可以不理它 |
| 拉了新程式後一片紅字 | File → **Sync Project with Gradle Files**；還不行就 **Build → Clean Project** 再執行 |
| `SDK location not found` | Android Studio 開錯資料夾，要開 `android/` |
| 模擬器打開的是舊畫面 | 確認 GitHub Desktop 在對的分支、有 Pull，然後重新 ▶ |
| 跑測試時 Maven Central 回 429 | 下載太頻繁被擋，等一下重跑即可 |
| GitHub Desktop 無法 Push（rejected） | 別人先推了，先按 **Pull** 再 Push |
