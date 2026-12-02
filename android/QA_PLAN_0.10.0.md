# 0.10.0（versionCode 4，commit ff11afc）裝置測試計畫：AdMob 上線前

- 撰寫：QA 測試員，2026-12-02（只是準備文件，撰寫時沒有啟動模擬器，也沒有執行 adb）
- 受測範圍：0.10.0 新增的 AdMob（列表／詳情頁 adaptive banner、詳情→列表的插頁、UMP 同意流程、設定頁「隱私」區塊）、明確宣告的 `RECEIVE_BOOT_COMPLETED`，以及 M7 核心流程迴歸
- 預估時間：約 75–90 分鐘（Phase 0：10 分、A：20 分、B：45 分、C：15 分）。插頁的 3 分鐘間隔等待時間，已排進其他檢查項目一起做（2026-12-02 更新：插頁規則改為「只給高度投入者看插頁」，見第 5 節）
- 依據：`docs/release.md`（0.10.0-4 紀錄、廣告決策）、`android/QA_REPORT_M7.md`（缺陷 #2、#6：背景 App 點 Widget 的路徑）、`ads/*.kt`、`MainActivity.kt`、`AndroidManifest.xml`、`app/build.gradle.kts`

---

## T. 工具鏈升級追加項（branch `toolchain/kotlin-ads25`，2026-12-02）

此分支：Kotlin 2.0.21→2.3.21、KSP 2.0.21-1.0.28→2.3.11（KSP2）、Hilt 2.52→2.58、Room 2.6.1→2.8.5、R8 改用 8.13.19（AGP 8.10.1 不變）、play-services-ads 24.8.0→25.5.0、UMP 3.2.0→4.0.0、banner 改用 `getLargeAnchoredAdaptiveBannerAdSize`。版號仍是 5／0.10.1。上面 0.4 的 B 建置改從這個分支建（`git rev-parse --short HEAD` 對到分支頂端），其餘 Phase A／B／C 全部照做；下列是**額外**要看的地方。撰寫時沒有執行 adb，以下皆未驗證。

靜態結果（建置時已確認，裝置上不用重做）：release APK 權限與 0.10.1 完全相同（9 個 uses-permission 加上 DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION 的 permission 與 uses-permission），含 `RECEIVE_BOOT_COMPLETED`。合併後的 manifest 只多兩項，都來自 ads 25.5.0 新的傳遞相依 `com.google.android.play:hsdp:2.0.1`：`<queries><package android:name="com.android.vending"/>` 與 `com.google.android.play.core.hsdp.service.HsdpShimActivity`（exported=false、透明主題）。Room 的 identity hash 與 schema 版本（2）在新舊版的 dex 中完全相同。

| 步驟 | 操作 | 通過條件 |
|---|---|---|
| T.1 從 0.10.1 原地更新（**不 uninstall**）| 先用 312a06e 建出的 B 版（同一把簽章）安裝，同意 UMP、讓列表快取、放好 Widget、觸發一次插頁；再 `"$ADB" install -r` 本分支的 B 版。之後開飛航模式並冷啟動 | 沒有 crash（特別是 Room `cannot verify the data integrity`／`IllegalStateException`）；離線時列表**直接顯示舊快取**（代表 DB 沒被清掉，不是靠 destructive fallback 重建）；Widget 持續輪播、`jobs` 仍有兩個 job；UMP 不會重新跳表單；距上次插頁的 3 分鐘間隔仍然有效（SharedPreferences 保留）|
| T.2 KSP2 產生的程式碼經 R8 8.13 後仍可用 | Phase B 1.1–1.3 與第 8 節照做；另外 `pm clear` 後在有網路時冷啟動（強制重新抓取與解析 JSON）→ 進入詳情 | `crash` 沒有輸出（尤其是 Hilt／Moshi／Room 產生的類別出現 ClassNotFound、NoSuchMethod）；詳情頁有摘要，也有「延伸閱讀」連結（`content_urls` 有解析到）；兩個 Worker 都是 `SUCCESS`，沒有 `Could not create Worker` |
| T.3 Large anchored banner 的高度 | 4.1–4.3、4.5、4.6 照做，另外記錄列表頁 banner 的高度：`"$ADB" shell dumpsys activity top \| grep -A3 AdView`（bounds）；和 0.10.1 對照 | 高度可能比 0.10.1 高（新版 API 由 SDK 決定高度），這是預期行為。最後一筆列表項目與詳情頁的「資料來源」那一行仍然完整可見，不被遮住；橫向時沒有占掉過多畫面（記錄高度占螢幕的比例）；收合（第 3 節離線）時高度仍是 0；H3 重試仍然有效 |
| T.4 UMP 4.0.0 | Phase A 第 2 節照做（EEA）；再各建一次 `-PumpDebugGeography=REGULATED_US_STATE`、`-PumpDebugGeography=OTHER` 的 debug 版，`pm clear` 後冷啟動 | EEA：結果與 2.1–2.5 相同。REGULATED_US_STATE：出現美國州法的表單，或直接 `canRequestAds=true`（依 AdMob 後台是否已發布美國州的訊息），兩種都記錄下來；設定頁的「隱私選項」依 UMP 回報顯示。OTHER：沒有表單、沒有「隱私選項」，banner 正常出現 |
| T.5 HSDP shim 與返回堆疊 | 全程 `acts` 留意 `HsdpShimActivity`；重做 5.9（插頁顯示中按 Home → 點 Widget）與 C.3 | 平常使用不應看到 `HsdpShimActivity`（如果點廣告時出現，記錄何時出現、是否自行關閉）；Widget 的 CLEAR_TOP 仍然只留下一個 MainActivity，不會殘留 `HsdpShimActivity` 或 `AdActivity`；返回兩次就離開 App |
| T.6 正式 ID 的 bundle | 在主要工作目錄（有 `keystore.properties`）合併本分支後執行 `./gradlew bundleRelease`（不帶旗標）| 建置成功；`.aab` 大約是 11.2 MB（0.10.1 是 10,774,364 B，測試 ID 未簽章版增加 436,562 B）；APK 內 `APPLICATION_ID` 是正式 ID |

---

## D. 資料品質修正追加項（2026-12-02，`main` 之後未 commit 的修正）

來源：docs/feature-backlog.md 的 #3b 與〈出乎意料的發現〉第 1、3 點。三項修正：(1) 西元前年份不再顯示成「【-44】」；(2) 沒有年份的事件（DB 中存成 0）不再顯示「【0】」；(3) zh「延伸閱讀」略過「1988年」「前44年」這類年份條目。版號仍是 5／0.10.2。Room schema 沒有變（`year` 仍是 `INTEGER NOT NULL`，0 當作「年份不詳」的哨兵值），identity hash 與修正前相同（`548357e197b8a48c170818ff190aaab2`），所以從 0.10.2 原地更新會保留快取。撰寫時沒有執行 adb，以下皆未驗證。

預期格式（單元測試 `YearFormattingTest` 直接讀 `values/`、`values-en/` 的字串資源驗證過）：

| 年份（feed 值）| 繁中 列表／4×1 Widget | 繁中 4×2 年份列 | 繁中 詳情 | 英文 列表／4×1 | 英文 4×2 年份列 | 英文 詳情 |
|---|---|---|---|---|---|---|
| 1969 | 【1969】… | 1969 | 西元 1969 年 | 【1969】… | 1969 | Year 1969 |
| -44 | 【前44】… | 前44 | 西元前 44 年 | 【44 BC】… | 44 BC | 44 BC |
| -1 | 【前1】… | 前1 | 西元前 1 年 | 【1 BC】… | 1 BC | 1 BC |
| 0（年份不詳）| 只有內文，沒有【】 | 不顯示年份列 | 不顯示年份列 | 只有內文 | 不顯示年份列 | 不顯示年份列 |

日期 03/15 的 feed 有西元前事件（zh、en 都有 `-44` 凱撒遇刺；en 另有 `-200`、`-474`）。App 只抓「今天」的日期，所以要把模擬器的日期改成 3 月 15 日：`"$ADB" shell settings put global auto_time 0`，再到「設定 → 系統 → 日期和時間」手動設為 3/15（或 root 的模擬器用 `"$ADB" root && "$ADB" shell date 031512002027.00`）。改日期後要 `pm clear $PKG` 或等每日抓取，讓 App 抓 03/15 的資料；測完把 `auto_time` 改回 1。

| 步驟 | 操作 | 通過條件 |
|---|---|---|
| D.1 列表的西元前年份 | 日期 3/15、繁體中文 → 冷啟動 → 排序「年代：舊到新」→ `shot D1-zh`；設定改 English → 回列表 → `shot D1-en` | 最上面幾筆是西元前事件，格式為「【前44】…」／「【44 BC】…」，**畫面上任何地方都沒有負號年份**；數字「44」是 Cinzel 字體（和西元年份一樣），「前」「BC」是一般字體；西元前全部排在西元 1 年之前，西元前之間依序由遠到近（例如 en：474 BC → 200 BC → 44 BC） |
| D.2 排序反轉 | 排序改「年代：新到舊」| 西元前事件移到最後（年份不詳的事件除外，見 D.5），由近到遠（44 BC → 200 BC → 474 BC）|
| D.3 詳情頁 | 點凱撒那一筆 → `shot D3-zh`；英文模式重做 → `shot D3-en` | 年份列為「西元前 44 年」／「44 BC」；不是「西元 -44 年」、「Year -44」|
| D.4 Widget | 4×1、4×2 各放一個；用 9.2 的方式強制輪播，直到輪到西元前事件（03/15 的 zh 清單依年份升冪輪播，西元前事件在最前面，通常幾次內就會出現）；中英文各看一次（改語言後強制執行一次輪播 job）| 4×1：「【前44】…」／「【44 BC】…」；4×2 第一行：「前44」／「44 BC」；沒有負號 |
| D.5 年份不詳（0）| 真實 feed 很少出現沒有年份的 `events`，要自己做一筆。只能用 **A（debug，可 `run-as`）**，而且模擬器映像要有 `sqlite3`（`"$ADB" shell which sqlite3`）：先讓列表載入今天的資料 → `"$ADB" shell am force-stop $PKG` → `"$ADB" shell run-as $PKG sqlite3 databases/on_this_day.db "UPDATE history_event SET year = 0 WHERE id = (SELECT MIN(id) FROM history_event WHERE language = 'ZH_HANT'); SELECT id, year, substr(text,1,20) FROM history_event WHERE year = 0;"` → 飛航模式（避免重新抓取覆蓋）→ 冷啟動 | 那一筆在列表只顯示內文，**沒有「【0】」也沒有空的「【】」**；「舊到新」與「新到舊」兩種排序下它都排在**最後**；點進詳情，年份列整列不見（內文直接在最上方），不是「西元 0 年」；Widget 輪到它時，4×1 只有內文，4×2 只有內文那一行。測完關掉飛航模式，`pm clear $PKG` 或等下次抓取把資料換回來 |
| D.6 zh「延伸閱讀」| 繁體中文、有網路，`pm clear $PKG` 後冷啟動（**必須重新抓取**：0.10.2 已快取的資料仍保留舊的年份頁連結，要等該日期下次重新抓取才會換掉，這是預期行為）→ 隨機點 5 筆以上進詳情，包括 03/15 的凱撒 | 「延伸閱讀」的標題是事件或人物條目（例如「尤利烏斯·凱撒」「刺殺尤利烏斯·凱撒」），**不是**「前44年」「1988年」這種年份條目、也不是「3月15日」日期條目；點連結開啟的是同一個條目。如果某一筆的 pages 全部都是年份／日期頁，會退回第一頁（仍然有連結，不會消失）——遇到請記錄事件內容 |
| D.7 en「延伸閱讀」迴歸 | English 模式重做 D.6 | 和修正前一樣是事件主體條目（en feed 本來就把主體條目放在前面）；沒有任何一筆的「Read more」消失 |
| D.8 從 0.10.2 原地更新 | 先裝 0.10.2（7e79cb5）的 B 版，載入列表、放好 Widget；再 `"$ADB" install -r` 本修正的 B 版 → 飛航模式 → 冷啟動 | 沒有 crash（尤其是 Room `cannot verify the data integrity`）；離線時直接顯示舊快取（代表 schema 沒變、DB 沒被重建）；舊快取中的西元前事件已經用新格式顯示（格式化是在顯示時做的，不需要重新抓取）|

---

## 0. 規則與前置作業（Phase 0，約 10 分）

### 0.1 絕對規則

1. **不要用真實廣告 ID 的建置反覆觀看或點擊廣告。** `.local-builds/0.10.0-4/app-release.aab` 是真實 ID，本計畫**不安裝它**。R8 冒煙測試一律用 `-PallowTestAdIdsInRelease=true` 建出的 release APK（與正式版同樣經過 R8／資源縮減，只差廣告 ID）。如果真的要在裝置上跑真實 ID 的成品，見 C.4（需要先在 AdMob 後台登錄測試裝置，並看到「Test mode」標示）。
2. 用測試 ID 建出的 APK**絕不上傳**、**不放進** `.local-builds/0.10.0-4/`。測完後，可上傳的成品仍是 `.local-builds/0.10.0-4/app-release.aab`（SHA-256 `67eb8980…4152`）。
3. debug 與 release 的 applicationId 都是 `io.github.felixfu007.onthisday`，但簽章不同：**切換建置類型前必須先 `uninstall`**，這也會一併清掉主畫面 Widget、Room 快取與 UMP 同意狀態。所以本計畫的順序是：先 debug（Phase A），再 release（Phase B），Widget 只在 Phase B 放一次。
4. 依 M7 教訓：**`am force-stop` 不是一般使用者路徑**（它會取消 App 的所有 JobScheduler job，而且讓 App 進入 stopped state，開機後收不到 BOOT_COMPLETED）。只有標明「冷啟動」的步驟才用 `force-stop`；背景路徑一律用 Home 鍵，或在 App 已在背景時用 `am kill`。
5. 能人工點擊的地方（放 Widget、點 Widget、預測返回手勢），**由使用者親手操作**。adb 只負責觀察（`dumpsys`／`logcat`／截圖）。

### 0.2 環境變數（Git Bash）

```bash
export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-17.0.19.10-hotspot"; export PATH="$JAVA_HOME/bin:$PATH"
export MSYS_NO_PATHCONV=1            # 否則 Git Bash 會把 /sdcard/... 改寫成 C:/Program Files/Git/sdcard/...
export SDK="$LOCALAPPDATA/Android/Sdk"
export ADB="$SDK/platform-tools/adb"  # adb 不在 PATH 上
export PKG=io.github.felixfu007.onthisday
export ACT=$PKG/com.timeline.onthisday.MainActivity   # 注意：applicationId ≠ namespace，M7 的 com.timeline.onthisday/.MainActivity 已不適用
export QA=/c/Users/felixfu007/Documents/timeLine/android/app/build/qa   # 測試用 APK、截圖放這裡（build/ 已被 gitignore）
mkdir -p $QA
# 另一個專案也在用模擬器：一律指定序號
"$ADB" devices; export ANDROID_SERIAL=emulator-5554   # 依 devices 輸出調整

# 觀察用小工具
acts()  { "$ADB" shell dumpsys activity activities | grep -E "topResumedActivity|Hist #|numActivities" | grep -iE "onthisday|AdActivity|topResumed|numActivities"; }
ui()    { "$ADB" shell uiautomator dump /sdcard/ui.xml >/dev/null && "$ADB" shell cat /sdcard/ui.xml; }
shot()  { "$ADB" exec-out screencap -p > "$QA/$1.png"; echo "$QA/$1.png"; }
crash() { "$ADB" logcat -d -b crash; "$ADB" logcat -d | grep -E "FATAL EXCEPTION|ClassNotFoundException|NoSuchMethodError|NoSuchFieldError|AbstractMethodError|IncompatibleClassChangeError|VerifyError|ExceptionInInitializerError|Could not create Worker|Could not instantiate"; }
adlog() { "$ADB" logcat -d -s Ads:* AdsConsent:* BannerAds:* InterstitialAds:* UserMessagingPlatform:*; }
jobs()  { "$ADB" shell dumpsys jobscheduler $PKG | grep -E "JOB #|Required constraints|Minimum latency|Run time|Period|SystemJobService"; }
age()   { "$ADB" shell ps -A -o PID,ETIME,NAME | grep onthisday; }   # 行程存活時間（插頁規則已不看行程存活時間；用來確認 5.10／5.11 行程是否被殺掉／被 Worker 拉起）
iad()   { adlog | grep -E "Interstitial (decision|failed)|Host resumed"; }   # 每次「詳情→列表」返回都會印一行 decision：returns、shouldPreload、canShow、loaded
```

### 0.3 模擬器是否能載入廣告（需要有 Google Play 服務）

本機 AVD 現況（讀 `~/.android/avd/*/config.ini`）：`timeline_test` 是 `system-images\android-34\google_apis\x86_64`，`tag.id = google_apis`，`PlayStore.enabled = no`。**Google APIs 映像有 GMS，可以載入廣告**；AOSP／`default` 映像不行。（M7 報告寫的「Google Play Store image」有誤，實際是 Google APIs。）

```bash
grep -E "tag.id|image.sysdir|PlayStore" ~/.android/avd/timeline_test.avd/config.ini
"$ADB" shell pm list packages com.google.android.gms            # 必須有 package:com.google.android.gms
"$ADB" shell dumpsys package com.google.android.gms | grep -m1 versionName
"$ADB" shell pm list packages | grep -iE "webview|chrome"      # 廣告需要 WebView；隱私權政策連結需要瀏覽器（沒有瀏覽器也不能 crash）
"$ADB" shell getprop ro.build.version.sdk                       # 34 → 預測返回只能在實機測（C.2）
```

通過條件：有 `com.google.android.gms`；有 WebView。只要有一項不符，就換一個 `google_apis` 或 `google_apis_playstore` 映像的 AVD。

啟動模擬器（只在確認沒有被占用後才做）：
```bash
"$SDK/emulator/emulator" -avd timeline_test -no-snapshot-save &
"$ADB" wait-for-device; until [ "$("$ADB" shell getprop sys.boot_completed | tr -d '\r')" = "1" ]; do sleep 2; done
"$ADB" shell pm list packages | grep -E "onthisday"   # 舊的 com.timeline.onthisday（v0.8.0）可能還在。它是另一個 App，不要誤把它的 Widget 當成本版
```

### 0.4 建置兩顆測試 APK

```bash
cd /c/Users/felixfu007/Documents/timeLine && git status --porcelain && git rev-parse --short HEAD   # 預期：沒有輸出／ff11afc
cd android
# A：debug + 模擬 EEA 地區（UMP 表單）
./gradlew assembleDebug -PumpDebugGeography=EEA
cp app/build/outputs/apk/debug/app-debug.apk $QA/debug-EEA.apk
# B：release、R8 開啟、測試廣告 ID（輸出必須出現「WARNING: -PallowTestAdIdsInRelease=true ...」）
#    -PinterstitialInstallGraceMinutes=0：關掉「安裝後 24 小時內不顯示插頁」，否則新安裝的 B 整整一天都測不到插頁。
#    只在 debug 或搭配 allowTestAdIdsInRelease=true 時有效（正式 release 帶這個參數會直接建置失敗）。
#    A（debug）不帶這個參數，保留 24 小時寬限，給 5.0 驗證用。
./gradlew assembleRelease -PallowTestAdIdsInRelease=true -PinterstitialInstallGraceMinutes=0
cp app/build/outputs/apk/release/app-release.apk $QA/release-R8-TESTIDS-NOT-FOR-UPLOAD.apk
cp app/build/outputs/mapping/release/mapping.txt $QA/mapping-testids.txt   # retrace 用這份，不是 .local-builds 那份
# 靜態確認：B 確實是測試 ID、版號、權限
"$SDK/cmdline-tools/latest/bin/apkanalyzer.bat" manifest print $QA/release-R8-TESTIDS-NOT-FOR-UPLOAD.apk | grep -A1 "ads.APPLICATION_ID"   # 預期 ca-app-pub-3940256099942544~3347511713
"$SDK/cmdline-tools/latest/bin/apkanalyzer.bat" manifest version-code $QA/release-R8-TESTIDS-NOT-FOR-UPLOAD.apk                    # 4
"$SDK/cmdline-tools/latest/bin/apkanalyzer.bat" manifest permissions $QA/release-R8-TESTIDS-NOT-FOR-UPLOAD.apk                     # 必須含 RECEIVE_BOOT_COMPLETED、AD_ID、ACCESS_ADSERVICES_*
"$SDK/build-tools/36.0.0/apksigner.bat" verify $QA/release-R8-TESTIDS-NOT-FOR-UPLOAD.apk && echo SIGNED
```
注意：B 會覆寫 `app/build/outputs/{apk,mapping}/release/`。可上傳的成品與 mapping 已封存在 `.local-builds/0.10.0-4/`，不受影響。

---

## 裝置分配一覽

| # | 項目 | 模擬器 | 使用者實機 | 理由 |
|---|---|---|---|---|
| 1 | Release 冷啟動（R8） | ✔ 主要 | 選做 | |
| 2 | UMP／EEA 同意流程 | ✔ 主要（模擬器自動視為測試裝置） | 選做（需要 hashed id） | |
| 3 | 回訪使用者離線啟動 | ✔ | | |
| 4 | Banner 版位、insets、收合、旋轉 | ✔（三鍵與手勢導覽都測） | ✔ 目測一次 | OEM 導覽列、瀏海 |
| 5 | 插頁時機（←、系統返回、Widget、背景） | ✔ 大部分 | **✔ 必做：C.2 預測返回、C.3 背景路徑（5.7、5.9、5.10）** | API 34 模擬器測不了預測返回（C.2）；使用者過去都在背景路徑抓到 bug |
| 6 | 廣告顯示中切換語言 | ✔ | | |
| 7 | 放好 Widget 後重開機 | ✔ 主要 | 選做 | |
| 8 | WorkManager 與廣告 SDK 共存 | ✔ | | |
| 9 | M7 核心迴歸 | ✔（放 Widget 需人工拖曳） | ✔ 目測 Widget | adb 無法拖放 Widget（M7 九-2） |

---

## Phase A：debug + EEA 模擬地區（約 20 分）

```bash
"$ADB" uninstall $PKG; "$ADB" install $QA/debug-EEA.apk
```

### 2. UMP 同意流程

| 步驟 | 指令／操作 | 通過條件 |
|---|---|---|
| 2.1 首次啟動 | `"$ADB" logcat -c; "$ADB" shell am start -W -n $ACT` → 等 5 秒 → `shot ump-form` | 列表頁上方出現 UMP 同意表單（Consent／Do not consent／Manage options）。`adlog` 有 `AdsConsent` 或 `UserMessagingPlatform`，但**沒有** `BannerAds`／`InterstitialAds`／`Ads` 的載入行 |
| 2.2 同意前沒有任何廣告請求 | 表單還在時執行：`"$ADB" shell dumpsys activity top \| grep -cE "AdView\|AdActivity"`；`adlog \| grep -iE "load\|request"` | 計數 = 0；沒有載入或請求紀錄（banner 只在 `canRequestAds && isReady` 時才會 compose；插頁 `preload()` 也同樣受這兩個條件限制） |
| 2.2b 表單沒出現時 | `adlog \| grep -i "addTestDeviceHashedId"` | 如果有 hashed id，就用 `./gradlew assembleDebug -PumpDebugGeography=EEA -PumpTestDeviceHashedId=<id>` 重建後重測。如果 log 是 publisher misconfiguration（測試 App ID 沒有設定訊息），就記為**環境限制**，而不是缺陷 |
| 2.3 按 Consent | 手動點「Consent」→ 等 5 秒 → `shot after-consent`；`"$ADB" shell dumpsys activity top \| grep -c AdView` | 列表底部出現 Test Ad banner；AdView 計數 ≥ 1；`crash` 沒有輸出 |
| 2.4 隱私選項入口 | 進入設定 → `ui \| grep -oE 'text="(隱私\|隱私選項\|隱私權政策\|查看或變更廣告相關的同意設定)"'` | 4 個字串都出現 |
| 2.5 隱私選項表單 | 點「隱私選項」→ `shot privacy-form` → 在表單內改選「Do not consent」或撤回 → 關閉 | 出現 UMP 表單；關閉後回到設定頁，沒有 crash。撤回後回到列表，banner 可能變成非個人化或不再出現，兩種都算 Pass，記錄實際行為 |
| 2.6 隱私權政策連結 | 點「隱私權政策」→ `acts` | 開啟瀏覽器，網址是 `https://felixfu007.github.io/timeLine/privacy.html`；沒有瀏覽器時什麼都不發生，但**不 crash** |
| 2.7 拒絕路徑 | `"$ADB" shell pm clear $PKG` → 重新啟動 → 點「Do not consent」 | 沒有 crash；`canRequestAds` 依 UMP 判定（「拒絕」通常仍是 OBTAINED，可能出現有限廣告）。記錄實際行為 |
| 2.8 表單顯示中按返回 | `pm clear` → 啟動 → 表單出現時 `"$ADB" shell input keyevent 4` | 不 crash。表單沒有被關掉，或 App 退出，兩種都可接受；重新啟動後表單會再出現 |

不使用模擬地區時「沒有隱私選項入口」，這一項在 Phase B 的 B.2 檢查（release 建置強制不帶模擬地區，台灣 IP 的狀態是 NOT_REQUIRED）。

### 3. 回訪使用者離線啟動（接續 2.3 已同意的狀態；如果做過 2.7，就重新點一次 Consent）

```bash
"$ADB" shell am start -n $ACT; sleep 8          # 先連網讓今天的資料進快取
"$ADB" shell input keyevent 3; "$ADB" shell am force-stop $PKG   # 冷啟動測試（此處允許 force-stop）
"$ADB" shell cmd connectivity airplane-mode enable
"$ADB" logcat -c; "$ADB" shell am start -W -n $ACT; sleep 8; shot offline-cold
adlog | grep -E "Consent info update failed|Banner failed"; crash
"$ADB" shell dumpsys activity top | grep -A2 AdView      # 檢查 AdView 的 bounds 高度
```
通過條件：列表顯示快取資料，沒有白畫面；`AdsConsent` 有 `Consent info update failed`（離線預期），App 仍依已存的同意狀態運作；banner 的高度是 0，**底部沒有空白**；`crash` 沒有輸出；詳情→返回列表**不出現插頁**（未載入就直接 return）。
接著執行 `"$ADB" shell cmd connectivity airplane-mode disable`，等 10 秒，然後從列表點進任一詳情：詳情頁 banner 會重新載入並出現。**H3（已修正，2026-12-02）**：留在列表頁不動，恢復網路後列表頁的 banner 也要在約 30 秒內自己出現（`adlog` 出現 `Retrying banner load`；網路回來時觸發，距上次嘗試不足 30 秒就延到滿 30 秒再試一次）。另驗：離線時 Home → 開網路 → 從最近使用切回，banner 也會重試（onResume 觸發）。全程 `adlog` 不可出現持續重複的 `Retrying banner load`（不是輪詢）。

---

## Phase B：release R8 + 測試 ID（約 45 分）

```bash
"$ADB" uninstall $PKG; "$ADB" install $QA/release-R8-TESTIDS-NOT-FOR-UPLOAD.apk
"$ADB" shell dumpsys package $PKG | grep -E "versionCode|versionName|flags=" | head -3        # versionCode=4、0.10.0、flags 不含 DEBUGGABLE
"$ADB" shell dumpsys package $PKG | grep -E "RECEIVE_BOOT_COMPLETED|AD_ID|ADSERVICES"          # granted=true
```

### 1. Release 冷啟動（R8）

| 步驟 | 指令 | 通過條件 |
|---|---|---|
| 1.1 | `"$ADB" logcat -c; "$ADB" shell am start -W -n $ACT` | `Status: ok`，記錄 `TotalTime`（參考值，0.9.0 沒有基準）|
| 1.2 | 等 10 秒 → `shot r8-list`；`crash`；`adlog` | 列表有資料，底部有 Test Ad banner；**`crash` 完全沒有輸出**（特別是 Ads／UMP／Hilt／Moshi 類別的 ClassNotFound／NoSuchMethod）|
| 1.3 | 點一筆 → 詳情（有 banner）→ ← → 設定（沒有 banner）→ 返回 | 每頁都正常；`crash` 沒有輸出 |
| 1.4（如果有 crash）| `"$ADB" logcat -d -b crash > $QA/crash.txt; "$SDK/cmdline-tools/latest/bin/retrace.bat" $QA/mapping-testids.txt $QA/crash.txt` | 用解混淆後的堆疊開立缺陷，嚴重度 Blocker |

### B.2 不使用模擬地區：沒有隱私選項入口
設定頁 → `ui | grep -oE 'text="隱私[^"]*"'` → 預期**只有**「隱私」與「隱私權政策」，**沒有**「隱私選項」。點「隱私權政策」的行為與 2.6 相同。

### 4. Banner 版位、insets、收合、旋轉（在等待插頁 3 分鐘間隔的空檔做，見 5.3／5.4）

| 步驟 | 指令／操作 | 通過條件 |
|---|---|---|
| 4.1 位置 | 列表頁 `shot banner-list`；`"$ADB" shell dumpsys activity top \| grep -E "AdView\|AndroidViewHolder"` | banner 緊貼在導覽列**上方**，沒有被手勢條或三鍵列蓋住，也沒有蓋住它們 |
| 4.2 內容不被遮 | 捲到底：`for i in 1 2 3 4 5; do "$ADB" shell input swipe 540 1800 540 400 200; done; shot list-bottom` | 最後一筆完整可見，沒有被 banner 蓋住 |
| 4.3 詳情頁 | 進入詳情，捲到最底，`shot detail-bottom` | 「資料來源：Wikipedia（CC BY-SA）」與延伸閱讀連結完整可見、可以點擊 |
| 4.4 設定頁沒有 banner | 設定頁 `"$ADB" shell dumpsys activity top \| grep -c AdView` | 0 |
| 4.5 三鍵導覽 | `"$ADB" shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.threebutton` → 重做 4.1、4.2 → 改回 `...navbar.gestural` | 兩種導覽模式都通過 4.1、4.2 |
| 4.6 旋轉 | `"$ADB" shell settings put system accelerometer_rotation 0; "$ADB" shell settings put system user_rotation 1; sleep 5; shot land; "$ADB" shell settings put system user_rotation 0` | 橫向時 banner 依新寬度重新載入，左右不被瀏海或導覽列切掉；轉回直向也正常；沒有持續閃爍（AdView 不會不斷重建，`adlog` 沒有重複刷出的訊息）；`crash` 沒有輸出 |
| 4.7 中途斷網 | 列表有 banner 時 `airplane-mode enable`，等 70 秒（banner 自動刷新週期） | banner 保留或收合到高度 0 都算 Pass；**不可**留下空白或錯誤 UI；沒有 crash。測完 `airplane-mode disable` |

### 5. 插頁時機（核心；全程用 `acts` 判斷：出現 `com.google.android.gms.ads.AdActivity` 就表示插頁有顯示）

插頁規則（2026-12-02 使用者決定「只給高度投入者看插頁」，取代原本的「行程啟動 60 秒內不顯示、每 3 分鐘最多 1 次」）：
- 只在 App 內「詳情→列表」的返回時判斷（←、系統返回、預測返回手勢都算）。
- **session** ＝ App 的一次前景期間：App 從背景／未啟動變成可見（桌面圖示、點 Widget、從最近使用切回）就開始新 session，返回次數歸零。語言切換、旋轉造成的 Activity 重建不算新 session；插頁本身（AdActivity）也不會結束 session。Widget／WorkManager 在背景拉起行程**不算** session。
- 同一個 session 內累積 **≥ 3 次**「詳情→列表」返回才可能顯示（最早在第 3 次返回時）；每個 session **最多 1 次**。
- 兩次插頁之間至少 **3 分鐘**（跨 session；也跨行程——上次顯示時間會存到 SharedPreferences）。
- **安裝後 24 小時內**不顯示（B 建置用 `-PinterstitialInstallGraceMinutes=0` 關掉，見 0.4；A（debug）保留）。
- 既有保護不變：返回會離開 App、同意表單顯示中、`canRequestAds` 為 false、Activity 不是 RESUMED、廣告還沒載入時都不顯示；導覽從不等廣告。
- 預載：session 內第 2 次返回時才開始載入（`iad` 看得到 `shouldPreload=true`），之前不發插頁請求。載入超過 55 分鐘未使用的廣告會丟棄重載。
- 每次返回 `iad` 都會印一行 `Interstitial decision: returns=… shouldPreload=… canShow=… loaded=…`，判斷不符預期時先看這行。

| 步驟 | 操作 | 通過條件 |
|---|---|---|
| 5.0 安裝後 24 小時寬限（**在 Phase A 做**，debug 建置，寬限有效）| 同意後：詳情→← 重複 4 次 → `acts; iad` | 4 次都沒有 AdActivity；`iad` 第 3、4 次為 `returns=3/4 shouldPreload=false canShow=false`（寬限期內連預載都不做）|
| 5.1 少於 3 次不顯示 | （B 建置）`"$ADB" shell am force-stop $PKG; "$ADB" shell am start -n $ACT` → 點一筆 → 畫面上的 ← → 再點一筆 → `"$ADB" shell input keyevent 4`（系統返回）→ `acts; iad` | 兩次都沒有 AdActivity；`iad` 為 `returns=1 shouldPreload=false`、`returns=2 shouldPreload=true`（第 2 次才開始預載）。行程剛啟動也沒關係，規則不再看行程存活時間 |
| 5.2 第一次顯示（第 3 次返回）| 接續 5.1，等 5 秒讓預載完成 → 點第三筆 → ← → 2 秒內 `acts; shot interstitial` | **出現 AdActivity（Test Ad 插頁）**，蓋住的是列表。點 X 關閉，記下 T1。沒出現時看 `iad` 的 `loaded`（false＝還沒載完；`adlog \| grep Interstitial` 有 failed to load code 2＝網路／公司 proxy，屬環境問題，再做第 4 次返回應該會出現）|
| 5.3 每個 session 最多 1 次 | 同一個 session（不要離開 App）：再做 3 次詳情→返回；然後做第 4 節（banner）直到超過 T1+3:05，再做一次詳情→返回。中間做 4.6 旋轉 | 全部沒有 AdActivity（本 session 已顯示過；旋轉造成的 Activity 重建不是新 session）。`iad` 的 `canShow=false`、`shouldPreload=false`（不浪費請求）|
| 5.4 跨 session 的 3 分鐘間隔 | 新的插頁：Home → 點桌面圖示（新 session）→ 3 次詳情→返回 → 出現插頁，關閉，記下 T2。立刻 Home → 點桌面圖示（新 session）→ 3 次詳情→返回 | 第二個 session 的第 3 次返回**沒有** AdActivity（`canShow=false`，距 T2 不到 3 分鐘）。等到 T2+3:05 後在**同一個 session** 再做一次詳情→返回 → 出現 AdActivity（本 session 還沒顯示過、返回數已 ≥ 3）→ 關閉，記下 T3 |
| 5.5 返回離開 App | 在列表頁 `"$ADB" shell input keyevent 4; sleep 2; acts` | 回到桌面；**沒有** AdActivity；`Hist #` 裡沒有 onthisday |
| 5.6 Widget 冷啟動路徑（典型使用者）| （需要 Widget，見 9.1）`am force-stop` → **手動點 Widget** → 詳情（`acts`：一個 MainActivity）→ ← → 列表 → 再按一次返回 | 第一次返回到列表，沒有 AdActivity（`returns=1`）；第二次返回離開 App，沒有 AdActivity。「點 Widget→看詳情→離開」永遠不會看到插頁 |
| 5.7 背景時從 Widget 進入詳情 A→B（H4）| T3+3 分之後：本 session 先做 2 次詳情→返回，再停在**詳情 A** → Home → **手動點 Widget**（不同事件）→ `acts; iad` → ← → `iad` | 切到詳情 B 的過程中**不出現**插頁，`iad` 沒有新增 decision 行（`navigate(B){popUpTo(List)}` 只派送 B，不算「詳情→列表」）；只有一個 MainActivity（M7 #6 迴歸）。Home→點 Widget 是新 session，所以之後按 ← 的 `iad` 是 `returns=1`，不出現插頁 |
| 5.8 返回與 Home 搶時間 | 讓 session 達到可顯示狀態（距上次插頁 > 3 分；先做 2 次詳情→返回並等 5 秒預載）→ 第 3 筆詳情頁執行 `"$ADB" shell "input keyevent 4; input keyevent 3"`；等 3 秒 `acts` | topResumed 是桌面；**插頁不可在 App 外（桌面上）跳出**，也不可把 App 拉回前景 |
| 5.9 **插頁顯示中按 Home，再點 Widget（H1，已修正待驗）** | 讓插頁出現 → 不關閉，直接按 Home → **手動點 Widget** → `"$ADB" shell dumpsys activity activities \| grep -E "Hist #\|numActivities"`；之後返回兩次 | 同一個 Task 裡**只有一個** MainActivity、**沒有** AdActivity（Widget 的 Intent 帶 `NEW_TASK\|CLEAR_TOP\|SINGLE_TOP`：清掉 MainActivity 上面的 AdActivity，再以 onNewIntent 交給原本那個 MainActivity）；畫面是 Widget 的事件詳情；返回兩次就離開 App，中途不會跳出殘留的插頁。接著 `iad` 可能出現 `Host resumed while an interstitial was marked showing`（SDK 沒回報關閉時的保護，屬正常）。**再確認沒有卡住**：3 分鐘後新 session 做 3 次詳情→返回，插頁要能再出現。對照組：同樣情境改點桌面圖示，預期回到仍在顯示的插頁（launcher Intent 不帶 CLEAR_TOP，這是預期行為）|
| 5.10 行程被系統回收 | (a) 詳情頁 → Home → `"$ADB" shell am kill $PKG` → `age`（應為空）→ 從最近使用切回（還原到詳情）→ 按返回。(b) 讓插頁顯示並關閉，記下 T4 → Home → `am kill` → 1 分鐘內點桌面圖示 → 3 次詳情→返回 → 等到 T4+3:05 → 再一次詳情→返回 | (a) 還原到詳情頁；返回到列表沒有插頁（新 session，`returns=1`）；沒有 crash。(b) T4+3 分內的第 3 次返回**沒有**插頁（間隔跨行程保留，靠持久化的上次顯示時間）；T4+3:05 後那次返回出現插頁 |
| 5.11 行程由背景工作啟動（H2，已修正待驗）| App 在背景時執行 `am kill` → `jobs` 找出輪播 job id → `"$ADB" shell cmd jobscheduler run -f $PKG <rotationJobId>` → `age` 確認行程已被 Worker 拉起 → 等 70 秒 → 點桌面圖示 → 詳情 → 立刻返回 | **不出現**插頁（`returns=1`）。背景拉起行程不開始 session，也不再有「行程啟動 60 秒」這條規則 |

**預測返回手勢只能在實機上測（見 C.2）。** API 34 模擬器在 manifest 沒有 `android:enableOnBackInvokedCallback` 的情況下不會啟用；Android 16 搭配 targetSdk 36 時預設啟用。

### 6. 廣告顯示中切換語言

| 步驟 | 操作 | 通過條件 |
|---|---|---|
| 6.1 | 列表有 banner → 設定 → English → 返回 → `shot en-list` | UI 與事件內容都是英文；banner 重新出現（Activity 重建後 AdView 重建），底部沒有空白；**不出現插頁**（設定→列表不是觸發條件）|
| 6.2 | 英文 → 中文 → 英文 → 中文，連續切 4 次，再執行 `"$ADB" shell dumpsys meminfo $PKG \| grep -E "Activities\|WebViews\|AppContexts"` | `crash` 沒有輸出；Activities 數量不會隨切換次數線性增加（≤ 2 算可接受，記錄數值），以排除 AdView 讓 Activity 洩漏 |
| 6.3 | 英文模式下（間隔允許時，且用新 session）：詳情→返回 3 次；切語言前已累積的返回次數會保留（Activity 重建不是新 session）| 插頁正常顯示並能關閉（重建後的 `this` 仍是有效的 Activity），沒有 crash |
| 6.4 | Widget 的語言 | 切換語言後，下一次輪播（或 9.2 的強制執行）時 Widget 顯示對應語言 |

### 8. WorkManager 與廣告 SDK 共存

```bash
jobs                                   # 應有 2 個本 App 的 job：輪播（沒有 CONNECTIVITY，週期 = 設定的間隔）、每日抓取（CONNECTIVITY，Minimum latency ≈ 到下一個本地 00:05）
"$ADB" shell input keyevent 3; sleep 2; "$ADB" shell am kill $PKG       # 讓行程處於「只有 Worker」的狀態（不要用 force-stop，它會取消 job）
"$ADB" logcat -c
"$ADB" shell cmd jobscheduler run -f $PKG <rotationJobId>; sleep 10
"$ADB" shell cmd jobscheduler run -f $PKG <dailyFetchJobId>; sleep 15
"$ADB" logcat -d | grep -E "WM-WorkerWrapper|WM-WorkerFactory|WM-" | grep -iE "result|SUCCESS|FAILURE|RETRY|Could not"
adlog; crash
"$ADB" shell am broadcast -a androidx.work.diagnostics.REQUEST_DIAGNOSTICS -p $PKG; sleep 3; "$ADB" logcat -d -s WM-DiagnosticsWrkr:*
```
通過條件：兩個 Worker 都是 `Worker result SUCCESS`（每日抓取在有網路時）；**沒有** `Could not create Worker`（HiltWorkerFactory 經 R8 後仍可用）；Worker 單獨拉起的行程**沒有任何 `Ads` 載入紀錄**（MobileAds 只在 MainActivity 初始化）；Widget 內容換到下一筆（`shot` 前後比對）。執行後 `jobs` 仍然列出兩個 job（週期性工作重新排程）。

### 7. 放好 Widget 後重開機（必須在 9.1 放好 Widget 之後做；**重開機前不要 force-stop**）

```bash
"$ADB" shell am start -n $ACT; sleep 5; "$ADB" shell input keyevent 3     # 正常使用後退到背景
jobs > $QA/jobs-before-reboot.txt; cat $QA/jobs-before-reboot.txt
"$ADB" shell dumpsys package $PKG | grep -iE "RescheduleReceiver|enabledComponents" -A3
"$ADB" reboot; "$ADB" wait-for-device; until [ "$("$ADB" shell getprop sys.boot_completed | tr -d '\r')" = "1" ]; do sleep 2; done; sleep 60
# 重開機後「完全不要開啟 App」
age                                     # 可能已被 BOOT_COMPLETED 拉起（RescheduleReceiver）
jobs > $QA/jobs-after-reboot.txt; cat $QA/jobs-after-reboot.txt
"$ADB" logcat -d | grep -E "RescheduleReceiver|ForceStopRunnable|Rescheduling|WM-" | head -20
```
通過條件：重開機後**沒開 App 的情況下**，`jobs` 就已列出輪播與每日抓取兩個 job（WorkManager 的 job 是 `setPersisted(false)`，只能靠 RECEIVE_BOOT_COMPLETED → RescheduleReceiver 重排）；每日抓取有 CONNECTIVITY，Minimum latency 對應到下一個 00:05。接著 `cmd jobscheduler run -f` 強制執行輪播 job，Widget 會換一筆（`shot` 比對）。
不通過時：如果 job 列表是空的，再開一次 App，確認 job 有出現（App 啟動時的 `KEEP` 重排），然後以 **Major** 開單（「重開機後到下次開 App 前 Widget 停止輪播」），附上 `dumpsys package` 的 permission／receiver 區段。

### 9. M7 核心流程迴歸

| 步驟 | 操作 | 通過條件 |
|---|---|---|
| 9.1 放 Widget（**人工**）| 長按桌面 → 小工具 → On This Day，拖出 4×1，再拉大成 4×2；`"$ADB" shell dumpsys appwidget \| grep -E "provider=\|id="` | 有 `io.github.felixfu007.onthisday/com.timeline.onthisday.widget.HistoryWidgetReceiver` 的實例；4×1 與 4×2 都不裁切；格式為【年份】事件；**Widget 上沒有任何廣告** |
| 9.2 輪播 | `jobs` 取得輪播 job id → `cmd jobscheduler run -f $PKG <id>` → 前後 `shot` | 內容換成下一筆；連續做 3 次都不重複前一筆 |
| 9.3 點 Widget → 詳情 | 手動點 → `shot`、`acts` | 詳情頁與 Widget 顯示的事件一致；一個 MainActivity；← 回列表 |
| 9.4 排序 | 列表右上排序 → 年代：舊到新／新到舊 | 列表順序隨選項反轉；切換時 banner 不消失、不重新閃爍 |
| 9.5 顏色 | 設定 → 背景色、文字色、框線色各換一個（例如深藍＋白色＋柔金）→ Home | Widget 套用新顏色（必要時強制執行一次輪播 job）；文字可讀 |
| 9.6 輪播間隔 | 設定 → 30 分鐘 → `jobs` | 輪播 job 週期改為 30 分（UPDATE 策略）|
| 9.7 繁體／英文內容 | 中文模式看內容 | 事件內容是繁體字（M7 #3 的迴歸）|
| 9.8 收尾 | `crash`；`"$ADB" shell cmd connectivity airplane-mode disable`；`"$ADB" shell settings put system accelerometer_rotation 1`；導覽改回手勢 | 沒有 crash；環境已還原 |

---

## Phase C：使用者實機（約 15 分）

先確認系統版本：`"$ADB" -s <phone> shell getprop ro.build.version.release`。手機上如果有 v0.8.0（`com.timeline.onthisday`），它是另一個 App，可以並存，不用移除。

1. **C.1 安裝**：`"$ADB" -s <phone> install $QA/release-R8-TESTIDS-NOT-FOR-UPLOAD.apk`（測試 ID，安全）→ 冷啟動，Test Ad banner 正常、`crash` 沒有輸出 → 放好 Widget（OEM 桌面）。
2. **C.2 預測返回（Android 15 以上，最好是 16）**：開發人員選項開啟「預測返回動畫」（或 `adb shell settings put global enable_back_animation 1`）。
   - 詳情頁從左緣滑動，**拖到一半後放回去取消**：不導航、不出現插頁。
   - 完整滑完一次返回：回到列表；若這是本 session 第 3 次以上的返回且規則允許，出現插頁（行為與 ←、系統返回一致，計入返回次數）。
   - 在列表頁做返回手勢：預覽回桌面、離開 App，沒有插頁。
3. **C.3 背景路徑（使用者最常抓到 bug 的地方）**：在手機上重做 5.7、5.9（插頁顯示中按 Home 再點 Widget）、5.10（切到別的 App 玩一陣子再從最近使用切回），以及「App 在背景、停在設定頁時點 Widget」。每次都用 `adb shell dumpsys activity activities | grep -E "Hist #|numActivities"` 確認只有一個 MainActivity，並且返回兩次就離開 App。
4. **C.4（選做）真實 ID 成品**：只有在 AdMob 後台 → 設定 → 測試裝置**已登錄這支手機**時才做。用 bundletool 從 `.local-builds/0.10.0-4/app-release.aab` 產生 APK 並安裝（本機目前**沒有 bundletool**，要另外下載）。打開後 banner **必須帶有「Test mode」標示**；沒有標示就立刻關閉 App 並解除安裝，**不要點**。只看一眼「真實 App ID 能啟動、不 crash」即可。
5. **C.5 debug + EEA（選做）**：`./gradlew assembleDebug -PumpDebugGeography=EEA`，先裝一次並從 logcat 取得 `addTestDeviceHashedId("…")`，再帶 `-PumpTestDeviceHashedId=<id>` 重建，重做 2.1–2.5。實機與 release 建置的簽章不同，要先 uninstall。

---

## 缺陷回報範本

```
#N（Blocker/Major/Minor/Low）— 標題
- 建置：release-R8-TESTIDS / debug-EEA，commit ff11afc；裝置：emulator-5554 API 34 google_apis / 實機型號 Android X
- 前置狀態：（本 session 的返回次數與 `iad` 最後一行、上次插頁時間、是否為新安裝（24 小時寬限）、語言、導覽模式）
- 重現步驟：1… 2… 3…
- 預期結果：（引用本計畫的步驟編號與通過條件）
- 實際結果：（附 dumpsys activity activities 的 Hist 段落、截圖路徑、logcat；若 crash，附 retrace 結果）
- 重現率：x/y
```
嚴重度原則：release 冷啟動 crash、同意前就有廣告請求、插頁出現在 App 外＝Blocker（違反 Play／AdMob 政策）。返回堆疊錯亂、重開機後 Widget 停止更新、banner 遮住內容＝Major。版面瑕疵＝Minor。

## 程式碼審查時預先標記的風險（測試時優先確認）

- **H1（5.9／C.3）— 已修正（2026-12-02），待裝置驗證**：插頁的 `AdActivity` 在 Task 頂端時 `singleTop` 不生效，從 Widget 點入會疊出第二個 MainActivity。修正：Widget 改用 Glance `actionStartActivity(Intent)`，Intent 帶 `NEW_TASK|CLEAR_TOP|SINGLE_TOP`，清掉 AdActivity 並以 onNewIntent 交給原本的 MainActivity（`widget/HistoryWidget.kt`）。`InterstitialAdManager` 另在 MainActivity onResume 時清除殘留的「顯示中」旗標，避免 SDK 沒回報關閉而永遠不再顯示。這也一併補上 M7 #6 記錄的「MainActivity 存在但不在 Task 頂端」缺口。
- **H2（5.11）— 規格已改（2026-12-02）**：「行程啟動 60 秒寬限」整條移除。改為以前景 session 計算返回次數（`ProcessLifecycleOwner` ON_START），背景拉起行程不影響；另加安裝後 24 小時寬限。
- **H3（3）— 已修正（2026-12-02），待裝置驗證**：banner 載入失敗後，在網路恢復（ConnectivityManager 預設網路回呼，只在畫面 STARTED 時註冊）或畫面 onResume 時重試；兩次嘗試至少間隔 30 秒，不輪詢。
- **H4（5.7）— 邏輯已有單元測試**：Widget 在詳情 A 時點入詳情 B 不算「詳情→列表」（`DetailToListReturnDetectorTest`、`InterstitialFrequencyPolicyTest.widgetTapIntoAnotherDetailIsNotCountedAsAReturn`）。NavController 只派送 popUpTo 後最終目的地這點仍需裝置驗證（5.7）。另外，要點 Widget 必須先回桌面，回來就是新 session，返回次數歸零，所以這條路徑實務上更不可能觸發插頁。
- 首次安裝就離線時：`canRequestAds` 為 false，整個 session 都沒有廣告，直到下次 Activity 建立。這是預期行為（安全的失敗模式），不算缺陷。
