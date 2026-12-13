# ============================================================
# 運動地圖 一鍵啟動 / One-click demo launcher
# 依序：啟動後端 → 開模擬器 → 建置 App → 安裝並打開 App
# Order: start the backend, boot the emulator, build, install and open the app
#
# 用法：雙擊 start-demo.bat，照畫面選 1 或 2
# Usage: double-click start-demo.bat and choose 1 or 2
#   start-demo.bat mysql    直接用 MySQL / use MySQL without asking
#   start-demo.bat memory   直接用記憶體資料庫 / use the in-memory database without asking
# ============================================================
param([string]$Mode = "", [switch]$NoPause)

$Host.UI.RawUI.WindowTitle = "運動地圖 一鍵啟動"
$root = $PSScriptRoot
$healthUrl = "http://localhost:8080/api/health"

function Stop-Launcher([string]$message) {
    Write-Host ""
    Write-Host $message -ForegroundColor Red
    if (-not $NoPause) { Read-Host "按 Enter 關閉這個視窗" | Out-Null }
    exit 1
}

function Test-Backend {
    try {
        return (Invoke-RestMethod $healthUrl -TimeoutSec 2).status -eq "ok"
    } catch {
        return $false
    }
}

# ---------- 找 Android SDK / Find the Android SDK ----------
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA "Android\Sdk" }
$adb = Join-Path $sdk "platform-tools\adb.exe"
$emu = Join-Path $sdk "emulator\emulator.exe"
if (-not (Test-Path $adb)) {
    Stop-Launcher "[錯誤] 找不到 Android SDK：$sdk`n請先安裝 Android Studio，並在 SDK Manager 裝好 Android SDK。"
}
$apk = Join-Path $root "android\app\build\outputs\apk\debug\app-debug.apk"

# ---------- 路徑有中文就不能建置 / A non-ASCII path cannot build ----------
$noBuild = $false
if ($root -match '[^\x00-\x7F]') {
    Write-Host "[注意] 專案路徑有中文：$root" -ForegroundColor Yellow
    Write-Host "       Android 建置會失敗，這次略過建置，改用上次建好的 App。" -ForegroundColor Yellow
    Write-Host "       請把專案搬到英文路徑，例如 D:\IMFinalProject" -ForegroundColor Yellow
    $noBuild = $true
}

# ---------- 選資料庫 / Choose the database ----------
if ($Mode -ne "mysql" -and $Mode -ne "memory") {
    Write-Host ""
    Write-Host "後端要用哪一種資料庫？"
    Write-Host "  1 = MySQL：資料會保留，給教授展示用這個"
    Write-Host "  2 = 記憶體資料庫：不用裝 MySQL，關掉後端資料就消失"
    do { $choice = Read-Host "請輸入 1 或 2" } while ($choice -ne "1" -and $choice -ne "2")
    $Mode = if ($choice -eq "1") { "mysql" } else { "memory" }
}
if ($Mode -eq "mysql" -and -not $env:DB_PASSWORD -and -not (Test-Backend)) {
    # 密碼不會顯示在畫面上，只傳給這次啟動的後端 / Hidden while typing; only passed to this backend
    $secure = Read-Host "MySQL 的 root 密碼（沒有密碼就直接按 Enter）" -AsSecureString
    $env:DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR(
        [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
}

# ---------- 1. 啟動後端 / Start the backend ----------
Write-Host ""
Write-Host "[1/4] 啟動後端…"
if (Test-Backend) {
    Write-Host "      後端已經在執行，不再重開。"
} else {
    $goal = if ($Mode -eq "memory") {
        "spring-boot:test-run -Dspring-boot.run.main-class=com.sportmap.SportMapApplication"
    } else {
        "spring-boot:run"
    }
    Start-Process cmd.exe -WorkingDirectory (Join-Path $root "backend") `
        -ArgumentList "/k", "title 運動地圖 後端（關掉這個視窗就會停止後端）& .\mvnw.cmd $goal"
    Write-Host "      後端在另一個視窗啟動中（$Mode）。"
}

# ---------- 2. 開模擬器 / Boot the emulator ----------
Write-Host ""
Write-Host "[2/4] 準備模擬器…"
& $adb start-server 2>$null | Out-Null
if (& $adb devices | Select-String 'emulator-\d+\s+device$') {
    Write-Host "      模擬器已經開著。"
} else {
    $avds = @(& $emu -list-avds 2>$null | Where-Object { $_ -match '^[\w.-]+$' })
    if ($avds.Count -eq 0) {
        Stop-Launcher "[錯誤] 沒有任何模擬器。請在 Android Studio 的 Device Manager 建立一台，例如 Pixel 7。"
    }
    $avd = if ($avds -contains "Pixel_7") { "Pixel_7" } else { $avds[0] }
    Write-Host "      開啟模擬器 $avd（冷開機，約 1～2 分鐘）…"
    # 冷開機：避開卡住的舊快照 / Cold boot avoids a stuck old snapshot
    Start-Process $emu -WindowStyle Minimized `
        -ArgumentList "-avd", $avd, "-no-snapshot", "-no-boot-anim", "-no-audio", "-memory", "2048"
}

# ---------- 3. 建置 App / Build the app ----------
Write-Host ""
Write-Host "[3/4] 建置 App…"
if (-not $noBuild) {
    # Gradle 8.11 要用 JDK 17 或 21，而且要有 jlink / Gradle 8.11 needs JDK 17 or 21 with jlink
    $places = @("$env:USERPROFILE\.jdks", "$env:ProgramFiles\Eclipse Adoptium", "$env:ProgramFiles\Java",
                "$env:ProgramFiles\Microsoft", "$env:ProgramFiles\Zulu", "$env:ProgramFiles\Amazon Corretto")
    $jdk = Get-ChildItem $places -Directory -ErrorAction SilentlyContinue | Where-Object {
        (Test-Path (Join-Path $_.FullName "bin\jlink.exe")) -and
        (Select-String -Path (Join-Path $_.FullName "release") -Pattern 'JAVA_VERSION="(17|21)' -Quiet -ErrorAction SilentlyContinue)
    } | Select-Object -First 1
    if (-not $jdk) {
        Write-Host "[注意] 找不到 JDK 17 或 21，這次略過建置，改用上次建好的 App。" -ForegroundColor Yellow
        Write-Host "       在 Android Studio 把 Gradle JDK 設成 17 後，這裡就會自動找到。" -ForegroundColor Yellow
    } else {
        Write-Host "      使用 JDK：$($jdk.FullName)（第一次會下載套件，比較久）"
        $env:JAVA_HOME = $jdk.FullName
        $env:ANDROID_HOME = $sdk
        Push-Location (Join-Path $root "android")
        & .\gradlew.bat assembleDebug --console=plain -q
        $built = $LASTEXITCODE -eq 0
        Pop-Location
        if (-not $built) {
            Write-Host "[注意] 建置失敗，往上捲可以看到錯誤訊息。改用上次建好的 App。" -ForegroundColor Yellow
        }
    }
}
if (-not (Test-Path $apk)) {
    Stop-Launcher "[錯誤] 找不到建好的 App：$apk`n請先在 Android Studio 按一次 Build → Build App Bundle(s) / APK(s) → Build APK(s)。"
}

# ---------- 等模擬器開好 / Wait for the emulator ----------
Write-Host "      等模擬器開機…"
$deadline = (Get-Date).AddMinutes(5)
while ((& $adb shell getprop sys.boot_completed 2>$null) -ne "1") {
    if ((Get-Date) -gt $deadline) {
        Stop-Launcher "[錯誤] 模擬器 5 分鐘還沒開好。請關掉模擬器視窗再執行一次，`n或在 Android Studio 的 Device Manager 按 Cold Boot Now。"
    }
    Start-Sleep -Seconds 5
}
Write-Host "      模擬器開好了。"

# ---------- 等後端開好 / Wait for the backend ----------
Write-Host "      等後端啟動（第一次會下載套件，比較久）…"
$deadline = (Get-Date).AddMinutes(5)
while (-not (Test-Backend)) {
    if ((Get-Date) -gt $deadline) {
        Write-Host "[注意] 後端 5 分鐘還沒好，請看後端視窗的錯誤訊息。App 會先顯示示範資料。" -ForegroundColor Yellow
        break
    }
    Start-Sleep -Seconds 3
}
if (Test-Backend) { Write-Host "      後端開好了：$healthUrl" }

# ---------- 4. 安裝並打開 App / Install and open the app ----------
Write-Host ""
Write-Host "[4/4] 安裝並打開 App…"
& $adb install -r $apk | Out-Null
if ($LASTEXITCODE -ne 0) { Stop-Launcher "[錯誤] App 安裝失敗。" }
# 模擬器位置設在合歡山主峰旁，GPS 打卡會通過 / Put the emulator next to 合歡山主峰 so GPS check-in passes
& $adb emu geo fix 121.2702 24.1403 | Out-Null
& $adb shell am start -n com.sportmap.app/.auth.WelcomeActivity | Out-Null

Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host " 完成！App 已在模擬器上打開。" -ForegroundColor Green
Write-Host ""
Write-Host " 登入：略過 → 我已經有帳號，登入 → 填入示範帳號 → 登入"
Write-Host " GPS 位置已設在合歡山主峰旁。想示範「太遠被擋下」："
Write-Host "   模擬器右邊 ⋯ → Location，改成 24.15, 121.27 → Set Location"
Write-Host ""
Write-Host " 結束時：關掉「後端」視窗和模擬器視窗。"
Write-Host "============================================================" -ForegroundColor Green
if (-not $NoPause) { Read-Host "按 Enter 關閉這個視窗" | Out-Null }
