# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project status

Graduation project (6-person team): **運動地圖** — a Taiwan outdoor-sports achievement map app (hiking, running, water sports, cycling on one map; focus is collecting and reviewing visits, not navigation). Stack (decided 2026-12-05): Android app in Java, Spring Boot backend, MySQL, admin back office as Thymeleaf pages in the same backend — see `docs/TECH_STACK.md`. Code comments must be bilingual (Chinese + English). The repo holds a runnable skeleton; feature work is split into work packages A–K, grouped into six per-person shares (1: A+B, 2: C+I, 3: D+E, 4: F+G, 5: H+J, 6: K) claimed in `docs/CLAIM.md`.

## Team rules for code changes

These come from `docs/AI_MANUAL.md` (the brief teammates paste into other AI tools); follow them here too.
- Edit only the work-package folders the user owns (table in `docs/DEVELOPMENT.md`). Shared files belong to the team lead: `common/` (both sides), `MainActivity.java`, `AndroidManifest.xml`, `res/values/`, `build.gradle.kts`, `pom.xml`, `application.yml`. If a change needs one of them (e.g. registering a new Activity in the manifest), tell the user it needs the team lead rather than silently editing it.
- Don't change existing screen layouts or colors; the job is replacing demo data with API calls and adding real behavior. New on-screen fake data must be labeled 示範資料.
- Ask before adding any library. No map SDK (the map is `map/TaiwanMapView`) and no chart library (charts are the custom Views in `stats/`).
- Backend endpoints live under `/api/...` and return JSON. App requests use Retrofit `enqueue` (never on the main thread); on failure show a message and fall back to demo data — the app must not crash when the backend is down.
- Work on `feature/<name>` branches, not `main`. Never commit an `ApiClient.BASE_URL` changed to a personal LAN IP (used for testing on a real phone), `local.properties`, or DB passwords.

## Commands

The team develops on Windows: use `mvnw.cmd` / `gradlew.bat` there (PowerShell env vars: `$env:DB_PASSWORD="..."`).

Backend (`backend/`, Maven wrapper, Java 17+):
- Run: `./mvnw spring-boot:run` — needs a local MySQL; DB credentials from `DB_USER` / `DB_PASSWORD` (default `root` / empty); the `sportmap` database is created automatically.
- Test: `./mvnw test` — uses in-memory H2 in MySQL mode (`src/test/resources/application.yml`), no MySQL needed.
- Single test: `./mvnw test -Dtest=ApiSmokeTest#placesAreSeeded`

Android (`android/`, Gradle wrapper 8.11.1, AGP 8.7.3, compileSdk 35, minSdk 26, Java 17): open the `android/` folder in Android Studio. CLI: `./gradlew assembleDebug` to build, `./gradlew lintDebug` for lint (report in `app/build/reports/`), `./gradlew testDebugUnitTest` for the Robolectric screen smoke tests in `app/src/test/java/com/sportmap/app/ScreenSmokeTest.java` (single test: `--tests '*ScreenSmokeTest.checkInAllMethods'`). Every new screen gets a case there that opens it and taps through its states. Robolectric runs in LEGACY sqlite/graphics mode (`app/src/test/resources/robolectric.properties`) with `nativeruntime-dist-compat` excluded; the first run downloads a ~200 MB android-all jar, and Maven Central may answer 429 — just rerun. Both need an Android SDK with `sdk.dir` in `android/local.properties` (gitignored); a cloud container has none unless one is installed.

## Architecture

- One package per work package, mirrored on both sides: `android/app/src/main/java/com/sportmap/app/<pkg>/` and `backend/src/main/java/com/sportmap/<pkg>/` (map↔place, integration+admin for K). Each has a `package-info.java` naming its package and screens. `docs/DEVELOPMENT.md` has the full table. Shared code lives in `common/` on both sides.
- The Place feature is the end-to-end reference pattern other packages copy: `Place` entity → `PlaceRepository` → `PlaceController` (`GET /api/places?sport=`) on the backend; `common/network/PlaceApi` + `common/model/Place` (field names must match the JSON) → `map/MapFragment` in the app. `PlaceSeeder` inserts the 12 demo places from the prototype when the table is empty.
- App networking goes through `common/network/ApiClient` (Retrofit, `BASE_URL` `http://10.0.2.2:8080/` = host machine from the emulator; cleartext http is allowed by `res/xml/network_security_config.xml` for local demos).
- UI-shell-first approach: the team lead has the prototype screens implemented as real Android screens filled with demo data (`common/demo/DemoData`, plus inline values marked 示範資料 / Demo data); work-package owners then swap demo data for their API calls without changing layout or colors. Sub-screens are Activities extending `common/ui/BaseActivity` (system-bar insets, auto-wires `@id/btn_back`); `common/ui/Ui` (tinting, verified/補登 tags) and `common/ui/Sports` (labels, fixed colors and order) are shared helpers; filter chips inflate `res/layout/item_chip.xml`. The map tab draws Taiwan itself with `map/TaiwanMapView` (prototype outline and pins placed by lat/lon, no tiles, no zoom — chosen over OpenStreetMap on 2026-12-06; osmdroid was removed from the dependencies) and falls back to demo places when the backend is down.
- The launcher is `auth/WelcomeActivity` (MainActivity is not exported). Sign-in flow (package A): Welcome → Register (+ email code) → Onboarding → MainActivity, or Welcome → Login → MainActivity, or Welcome → Guest; `LoginActivity.goToMain` opens MainActivity with a cleared task, and 我的 → 登出 returns to Welcome the same way. The demo account is hard-coded in `LoginActivity` (`trail@example.com` / `hiking2026`). The theme sets `colorError` to the 補登 warning brown so field errors match the style guide.
- Trips and events (packages I and J) open from the map tab's 行程 button: `trip/TripsActivity` hosts `trip/TripListFragment` and `event/EventsFragment` behind a TabLayout; `trip/TripPlanActivity` owns the walking-time formula (`walkingMinutes`: 2 km/h on the flat plus 30 min per 300 m climb) that the trip list and `trip/TripLiveActivity` reuse, so planned and shown return times always agree. `TripLiveActivity` is a state machine (ACTIVE → OVERDUE with a 30-minute countdown → NOTIFIED → SAFE) with 示範 buttons to jump states during demos.
- `MainActivity` hosts the five bottom-nav tabs (地圖/足跡/成就/社群/我的), all built; `common/PlaceholderFragment` is currently unused. The 足跡 tab (`footprint/FootprintsFragment`) is a host with a 日誌/統計 `common/ui/Segment` switch that swaps child fragments: `footprint/TimelineFragment` (package E) and `stats/StatsFragment` (package F). The 社群 tab (`social/SocialFragment`) hosts four child fragments behind a TabLayout (Feed, Leaderboard, Groups, Challenge), which mostly build their views in code on the shared `res/layout/fragment_list.xml`; ids for code-built views that tests use live in `res/values/ids.xml`. `common/ui/SegmentGroup` is the N-option switch and `Ui.avatar` the round initial avatar; friend names and avatar colors are in `DemoData.FRIENDS` / `DemoData.avatarColor`. Settings-style sub-screens (profile edit, notifications, privacy, integrations) extend `common/ui/SimplePageActivity` (header + scrolling `page_content` + `page_bottom` bar from `activity_simple_page.xml`) and use `common/ui/Rows` for white cards, dividers and MaterialSwitch rows. In code-built vertical LinearLayouts, child TextViews default to MATCH_PARENT width, so set `Gravity.CENTER_HORIZONTAL` on them when a column should be centered. targetSdk 35 forces edge-to-edge, so `MainActivity` pads `@id/main_root` by the system-bar insets; new activities need the same handling or their content slides under the status/navigation bars.
- Style resources (`res/values/colors.xml`, `dimens.xml`, `themes.xml`, theme `Theme.SportMap`) are the single source for colors and sizes; layouts reference them instead of hex values. Library versions are pinned only in `android/app/build.gradle.kts` and `backend/pom.xml`. Charts are custom Views (`stats/StackedBarChartView`, `stats/LineChartView`) drawn to the dataviz rules in `docs/ui/STYLE_GUIDE.md`; no chart library is used.
- `.github/CODEOWNERS` is a commented template to fill in once work packages are claimed.

## UI (finalized prototype)

- Interactive prototype: https://claude.ai/artifact/8UubJRkMxCZjnqx566JhLs — 30 app screens plus a web admin page. Each screen can be opened directly at `…#play-<ScreenName>` (e.g. `#play-CheckIn`).
- `docs/ui/SCREENS.md` maps every screen to its module and feature numbers (#1–#28) and lists features that still lack a screen (#19 自然探索任務, manual GPX upload for #11).
- `docs/ui/STYLE_GUIDE.md` documents colors, type sizes, spacing and components; the Android resources in `android/app/src/main/res/values/` implement it.
- Fixed rules that are easy to break: the four sport colors and their order (登山 `#2E8540` → 水上 `#2F6DA8` → 路跑 `#D07A34` → 自行車 `#8E5BB5`) are used everywhere, including charts; status colors (verified green / 補登 clay / emergency red) are only used for those states and always paired with a text label; leaderboards count only verified check-ins.
- `docs/ui/prototype/` is a backup of the prototype source (`.dc.html` files). It only runs inside the prototype link, not when opened directly; use it to look up exact copy, spacing and demo data. The prototype link is always current, the backup is not: whenever the prototype changes, re-export the backup and add an entry to `docs/ui/CHANGELOG.md` naming the screens and affected work packages.

## Function map (功能架構圖)

- Source: `docs/function-map/function-map.html`. The tree is plain data in the `MODULES` array at the top of the script; layout and connector lines are computed from it, so edit the array, not the positions.
- `docs/function-map/function-map.png` is rendered from the HTML. After editing the HTML, regenerate it with Playwright: open the file, screenshot the `#chart` element at `deviceScaleFactor: 2`.
- Structure: root 運動地圖 → 7 modules (會員基礎, 地圖地點, 打卡足跡, 遊戲化, 行程賽事, 社群, 整合管理) → 28 features. Feature #28 (Strava/Garmin integration and admin back office) is drawn as two boxes.

## Course requirements that shape the work

- The project must include information analysis and management features.
- At every meeting with the professor, each feature is demonstrated through an interactive screen; the professor does not read code. API or console output alone is not enough.
