# Google Play 上架紀錄（歷史上的今天 / On This Day）

依 [google-play-publishing-playbook.md](google-play-publishing-playbook.md) 執行。本檔記錄決策、版號規則與每個上傳版本的指紋，日後發版、換機、重填 Console 表單都以此為準。

## 決策紀錄

| 日期 | 決策 | 值 | 決定者 |
| --- | --- | --- | --- |
| 2026-12-01 | 開發者帳號 | 個人帳號，2026-10-01 建立，已完成身分驗證，帳號下已有一款正式版 App。2023-11-13 後建立 → 預期適用「≥12 人連續 opt-in ≥14 天」，**以 Dashboard 顯示為準** | 使用者 |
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
| 0.9.0 | 3 | commit「release prep: Google Play 0.9.0」（見 git log） | `4874a244a8e0f5bd244d26c6cd2d03471dacb93d8e0700c74cfdd377e562a9d4` | 6,732,859 B | 36（compileSdk 36，minSdk 26） | INTERNET；WorkManager 合併：WAKE_LOCK、ACCESS_NETWORK_STATE、RECEIVE_BOOT_COMPLETED、FOREGROUND_SERVICE；DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION（AndroidX 自動產生） | `37:9A:5C:C3:C8:A5:C1:F6:99:F2:B0:E5:A9:DF:CE:18:55:5F:75:C4:89:DC:29:22:37:8B:BF:8B:A4:44:FD:6D` | 尚未上傳 |

0.9.0-3 驗證（2026-12-01）：單元測試全過；release APK 在 API 34 模擬器冷啟動，列表／詳情／設定正常、crash buffer 為空（R8 + 資源縮減開啟）。mapping.txt SHA-256 `e2b5e6349eb8dc82122a27934bd4b3fd2d6ae7ee87425d44dd8c33a6650dba53`。產物在 `.local-builds/0.9.0-3/`。
