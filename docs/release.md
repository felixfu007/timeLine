# Google Play 上架紀錄（歷史上的今天 / On This Day）

依 [google-play-publishing-playbook.md](google-play-publishing-playbook.md) 執行。本檔記錄決策、版號規則與每個上傳版本的指紋，日後發版、換機、重填 Console 表單都以此為準。

## 決策紀錄

| 日期 | 決策 | 值 | 決定者 |
| --- | --- | --- | --- |
| 2026-12-01 | 開發者帳號 | 個人帳號，2026-10-01 建立，已完成身分驗證，帳號下已有一款正式版 App。2023-11-13 後建立 → **Dashboard 確認（2026-12-01）：本 App 須先完成封閉測試（≥12 人連續 opt-in ≥14 天）再申請正式版**；帳號下已有正式版 App 不豁免 | 使用者 |
| 2026-12-01 | package name（applicationId，**上傳後永久不可改**） | `io.github.felixfu007.onthisday`（舊的 `com.timeline.onthisday` 使用非自有網域，僅保留為 Kotlin `namespace`） | 使用者（依 AI 建議） |
| 2026-12-01 | 封閉測試招募 | 使用者盡量找真人，目標 15 人以上（親友、同事） | 使用者 |
| 2026-12-01 | 聯絡 email（商店頁公開） | afuworkshop007@gmail.com | 使用者 |
| 2026-12-01 | 隱私權政策網址 | https://felixfu007.github.io/timeLine/privacy.html（GitHub Pages，main 分支 `/docs`） | AI 建議、使用者同意 |
| 2026-12-01 | 開發者網站 | https://felixfu007.github.io/timeLine/ | AI 建議 |
| 2026-12-01 | 商店語系 | zh-TW（預設）、zh-CN、en-US。App 介面僅繁中／英文，簡中商店頁已註明 | 使用者 |
| 2026-12-01 | 目標年齡 | 16–17、18 以上（不含兒童） | 使用者（依 AI 建議） |
| 2026-12-01 | 廣告 / 分析 SDK | 無 | 現況 |
| 2026-12-01 | 類別 | App → 教育（備選：書籍與參考資源） | AI 建議，待使用者確認 |
| 2026-12-01 | AI 連網 | 允許下載 Gradle / SDK 相依 | 使用者 |
| 2026-12-02 | 內容分級問卷（IARC） | 類別＝其他所有應用類型；已下載內容＝否；用戶內容共享＝否；線上內容＝**是**（維基百科條目）；暴力＝**是**（非主要目的、非直觀、文字提及）；色情＝否；冒犯性語言＝否；受管制物品＝**是**（非主要內容、非直觀、文字提及，如鴉片戰爭）；年齡限制商品＝否；共享位置＝否；數位購買＝否；現金獎勵／NFT＝否；瀏覽器／搜尋＝否；新聞或教育產品＝**是**。原則：App 只顯示文字（不顯示縮圖），依「能否包含」如實申報 | 使用者（依 AI 建議） |
| 2026-12-02 | AdMob | App ID `ca-app-pub-1488084326214338~4847721628`；橫幅 `banner_main` `ca-app-pub-1488084326214338/4624807456`；插頁式 `interstitial_detail_back` `ca-app-pub-1488084326214338/4619444733`（非機密，會隨 APK 公開）。格式＝方案 B：列表／詳情頁底部 adaptive banner＋詳情返回列表時插頁（≤1 次／3 分鐘、啟動 60 秒內不顯示、返回即離開 App 時不顯示） | 使用者 |
| 2026-12-01 | 商標 | 名稱、圖示不用 Wikipedia 字樣與標誌；商店文案末段保留來源與非官方聲明；圖示為原創沙漏 | AI 建議 |

## 版號規則

- 單一真相：`android/app/build.gradle.kts` 的 `versionCode` / `versionName`。
- `versionCode`：每個上傳 Play（任何軌道）的 bundle +1，只增不減、不重用。
- `versionName`：語意化版本；正式版不加後綴。
- git tag `v<versionName>` 指向實際建置的 commit。
- v0.8.0（versionCode 2）只以 GitHub APK 發布過，從未上傳 Play；Play 第一版從 versionCode 3 起。

## 簽章

- 上傳金鑰：沿用 `android/keystore/release.jks`（alias `timeline-release`，密碼在 gitignored 的 `android/keystore.properties`）。
- **Play App Signing：首次上傳時接受預設（由 Google 管理 App 簽署金鑰）**。
- 備份：使用者 2026-12-01 決定備份到 Google Drive（建議另存一份離線隨身碟）。
- Play 安裝版與 GitHub 側載 APK 簽章不同、package 也不同（v0.8.0 是 `com.timeline.onthisday`），兩者在同一手機會並存為兩個 App，不會互相覆蓋。

## 建置

```bash
export JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-17.0.19.10-hotspot"; export PATH="$JAVA_HOME/bin:$PATH"
cd android && ./gradlew testDebugUnitTest bundleRelease assembleRelease
```

- 產物：`app/build/outputs/bundle/release/app-release.aab`、`app/build/outputs/mapping/release/mapping.txt`。
- 建完立刻把 .aab + mapping.txt 複製到 `.local-builds/<versionName>-<versionCode>/`（gitignored，跨日保留）。
- R8 + 資源縮減已開；每次 release 候選版都要在模擬器／實機**冷啟動 release 版**冒煙測試。

## Data safety 申報

**2026-12-01 使用者決定：申報「不蒐集任何資料」（方案 A）。** 理由：App 本身不傳送任何使用者資料；唯一的網路請求是向 `zh.wikipedia.org` / `en.wikipedia.org` 取公開內容（請求只含日期與語言），開發者無伺服器；IP 僅為連線本身附帶、只有維基媒體可見，App 與開發者都不取得。若日後加入任何 SDK 或自有伺服器，必須重新評估。

## 版本紀錄

| versionName | versionCode | 基準 commit | .aab SHA-256 | 大小 | targetSdk | 權限 | 簽章 SHA-256 | 軌道 / 日期 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 0.9.0 | 3 | commit「release prep: Google Play 0.9.0」（見 git log） | `4874a244a8e0f5bd244d26c6cd2d03471dacb93d8e0700c74cfdd377e562a9d4` | 6,732,859 B | 36（compileSdk 36，minSdk 26） | INTERNET；WorkManager 合併：WAKE_LOCK、ACCESS_NETWORK_STATE、RECEIVE_BOOT_COMPLETED、FOREGROUND_SERVICE；DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION（AndroidX 自動產生） | `37:9A:5C:C3:C8:A5:C1:F6:99:F2:B0:E5:A9:DF:CE:18:55:5F:75:C4:89:DC:29:22:37:8B:BF:8B:A4:44:FD:6D` | 從未上傳（被 0.10.0-4 取代） |

| 0.10.0 | 4 | commit「AdMob: banner + interstitial + UMP consent; 0.10.0」（見 git log） | `67eb89804c6ea8b26d94414dd835e0c3e41a0ccdf7fe987948ea283f3a104152` | 10,770,160 B | 36（compileSdk 36，minSdk 26） | 0.9.0 全部 ＋ `com.google.android.gms.permission.AD_ID`、`ACCESS_ADSERVICES_AD_ID`、`ACCESS_ADSERVICES_ATTRIBUTION`、`ACCESS_ADSERVICES_TOPICS`（AdMob SDK 合併）；`RECEIVE_BOOT_COMPLETED` 改由 app manifest 明確宣告（AdMob SDK manifest 會移除 WorkManager 合併進來的那份） | 同上 | 封閉測試「測試群」2026-12-02 送審（國家：台灣、香港、澳門、中國；不含 EEA／英國／瑞士） |
| 0.10.1 | 5 | commit「Interstitial only for engaged sessions; widget tap reuses MainActivity; 0.10.1」（見 git log） | `f025d2b6efbf29e00587a8366e1b936af1cb9fabc9bf706e0b7d22cc0a6c5b04` | 10,774,364 B | 36（compileSdk 36，minSdk 26） | 同 0.10.0（12 項） | 同上 | 從未上傳（被 0.10.2-5 取代） |
| 0.10.2 | 5 | commit「0.10.2: fix BC years, unknown year and zh source link」（見 git log；工具鏈升級在其前一個 commit） | `36759b15e3da2a4002e04cfe2cb2f378ced83d89642732b473256668b5fdd754` | 11,213,517 B | 36（compileSdk 36，minSdk 26） | 同 0.10.0（12 項；新增非匯出的 `HsdpShimActivity` 與 `<queries>` com.android.vending，來自 ads 25.5.0 的 hsdp） | 同上 | 尚未上傳（待模擬器 QA，依 android/QA_PLAN_0.10.0.md 含 T 節） |

0.10.2-5（2026-12-02）：內容＝0.10.1 ＋ 工具鏈升級：Kotlin 2.3.21、KSP2 2.3.11、Hilt 2.58、Room 2.8.5、R8 8.13.19（以 buildscript classpath 釘住，AGP ≥8.13 後可移除）、play-services-ads 25.5.0、UMP 4.0.0、橫幅改用 `getLargeAnchoredAdaptiveBannerAdSize`。AGP 8.10.1／Gradle 8.11.1 不變；Kotlin 2.4 需先遷移 AGP 9（Hilt ≥2.59、KSP ≥2.3.12 皆需更新 AGP）。Room schema hash 與 0.10.1 相同（自 0.10.0 更新不清快取）。Data safety 已依 25.5.0 揭露頁（2026-12-01 更新）重新核對，類別不變，Console 不需修改；該頁將此 SDK 標為「Legacy／維護模式」、建議 GMA Next-Gen SDK，日後評估。versionCode 5 沿用（0.10.1-5 從未上傳）。另修正三個既有缺陷：西元前年份改顯示【前44】／西元前 44 年（en：44 BC），無年份（0＝UNKNOWN_YEAR）不顯示年份且排最後，zh 延伸閱讀略過年份／日期頁改連事件或人物條目（已快取資料待下次抓取才更新）。單元測試 117 項全過；**尚未實機驗證**（QA_PLAN D 節）。mapping.txt SHA-256 `57b414c2f8947cfc82d0ac15a71f033dea8e9d6a81923a296d47f0d4799757ba`。產物在 `.local-builds/0.10.2-5/`。

0.10.1-5（2026-12-02）：插頁改為「只給高度投入者」：同一次前景工作階段內第 3 次（含）以後的詳情→列表返回才可能顯示、每次工作階段最多 1 次、間隔 ≥3 分鐘（跨行程以 SharedPreferences 記錄）、安裝後 24 小時內不顯示（QA 可用 `-PinterstitialInstallGraceMinutes` 覆寫，release 僅限搭配 `-PallowTestAdIdsInRelease=true`）。Widget 點擊改用 NEW_TASK|CLEAR_TOP|SINGLE_TOP（修正插頁或其他畫面在上層時疊出第二個 MainActivity）。橫幅載入失敗後，於網路恢復或回到畫面時重試（間隔 ≥30 秒）。單元測試 94 項全過、R8 建置成功；**尚未實機驗證**。mapping.txt SHA-256 `9ae90946e5efffd13bf8d04dfdd0891fec80d183383fe94f260d75532ffd4f92`。產物在 `.local-builds/0.10.1-5/`。Console 的「原生程式碼未附偵錯符號檔」警告：原生庫是 AndroidX 預先 strip 的 `libandroidx.graphics.path.so`、`libdatastore_shared_counter.so`，`ndk.debugSymbolLevel` 產生不了符號（實測 bundle 位元組不變），**可忽略**。

0.10.0-4（2026-12-02）：第一個含 AdMob 的版本（play-services-ads 24.8.0、UMP 3.2.0；因專案 Kotlin 2.0.21 無法讀 25.x 的 metadata 而釘在 24.8.0，升 Kotlin ≥2.2 後再升 SDK）。0.9.0-3 從未上傳，Play 第一個上傳版本改為本版，因此 Console 的「含廣告」宣告與實際一致。單元測試全過、R8 建置成功、APK 內 APPLICATION_ID 為正式 ID；**模擬器當天被占用，release 冷啟動冒煙測試與廣告實機檢查清單（同意流程、橫幅、插頁頻率、重開機後 Widget）尚未執行**。mapping.txt SHA-256 `363a11ee55e65a193115ccb9d2af754b6e723e913d444d2f37150b6de60def5f`。產物在 `.local-builds/0.10.0-4/`。Data safety 依 25.5.0 揭露頁填寫，實際出貨 24.8.0（較舊版通常蒐集項目不多於新版，但未逐項核對）；SDK 升級時重查。

0.9.0-3 驗證（2026-12-01）：單元測試全過；release APK 在 API 34 模擬器冷啟動，列表／詳情／設定正常、crash buffer 為空（R8 + 資源縮減開啟）。mapping.txt SHA-256 `e2b5e6349eb8dc82122a27934bd4b3fd2d6ae7ee87425d44dd8c33a6650dba53`。產物在 `.local-builds/0.9.0-3/`。

## 廣告決策（2026-12-01，使用者決定）

- App **會加 Google AdMob 廣告**（使用者已有 AdMob 帳號）。廣告只放 App 內頁面，主畫面小工具不放（Widget 不能顯示廣告）。
- 時程採「方案 A」：0.9.0（無廣告 SDK）先進內部／封閉測試，讓 14 天起算；**封閉測試期間**推出含 AdMob 的版本，申請正式版存取權前，測試軌道上已是含廣告的版本。
- 使用者決定：**Console 各表單一開始就以「含廣告」的最終狀態填寫**（廣告宣告＝是、Data safety 依 AdMob 揭露、廣告 ID＝是），隱私權政策與商店文案同步改為含 AdMob 版本。上方「Data safety 申報：方案 A（不蒐集）」因此**作廢**。
  - 已知風險（已告知使用者）：0.9.0 實際不含廣告 SDK，屬「多報」；官方要求「準確宣告」但未明文處理預先宣告。廣告 ID 宣告＝是而 0.9.0 manifest 無 AD_ID 權限，Console 可能於上傳時報不一致 → 屆時於 manifest 先宣告 `com.google.android.gms.permission.AD_ID` 並重建（versionCode 3 尚未上傳，可沿用）。
- Data safety 依 https://developers.google.com/admob/android/privacy/play-data-disclosure （SDK 25.5.0，2026-12-01 讀）：IP 位址→大概位置、App 互動、診斷資訊（當機記錄／診斷）、裝置或其他 ID；皆「蒐集且分享」，用途：廣告或行銷、分析、詐欺防範／安全性與法規遵循；傳輸加密＝是。**SDK 升級時重查。**
  - 2026-12-02 重查（分支 `toolchain/kotlin-ads25`，實際升到 play-services-ads 25.5.0／UMP 4.0.0）：揭露頁標示 2026-12-01 更新，並明列適用 25.5.0。四類資料（IP 位址、使用者與產品互動、診斷資訊、裝置與帳戶 ID）及三項用途（廣告、分析、詐欺防範）**都沒有變化**，Console 不需要修改。這次 SDK 新增傳遞相依 `com.google.android.play:hsdp`（manifest 多一個 `HsdpShimActivity`，以及對 `com.android.vending` 的 `<queries>`），權限清單不變。另外，揭露頁現在把此 SDK 標為「Legacy／maintenance mode」，建議改用 GMA Next-Gen SDK（之後再評估，不在本次範圍）。
- 歐洲（EEA／英國／瑞士）：UMP 同意訊息發布並驗證前，正式版不開放這些國家。

## 封閉測試招募（2026-12-02 擬稿）

- 規定：≥12 人連續 opt-in ≥14 天；目標 15 人以上留緩衝。測試者須用 Android 手機、提供 Play 商店登入的 Gmail。
- 流程：蒐集 Gmail → Console「測試 → 封閉測試 → 測試人員」建立電子郵件清單 → 版本發布到封閉測試後取得「加入測試連結」→ 傳給測試者。
- 招募訊息：

> 嗨～我做了一個 Android 小工具 App「歷史上的今天」，會在手機桌面輪播今天在歷史上發生過的事 📜
> Google 規定新 App 上架前，要有至少 12 個人**連續 14 天**參與封閉測試，想請你幫個忙 🙏
> 你只需要：1. 給我你**手機 Play 商店登入的 Gmail**（限 Android 手機）；2. 收到我傳的測試連結後，點「成為測試人員」，再從 Play 商店安裝；3. **安裝後 14 天內不要移除**，有空打開看看、把小工具放到桌面就更好了。
> 有任何問題或建議都歡迎直接跟我說！謝謝 ❤️
