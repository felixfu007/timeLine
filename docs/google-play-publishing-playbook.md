# Google Play 上架手冊（通用版，給 AI 開發者與個人開發者使用）

> 版本：2026-12-01。經驗來源：一個 React Native + Expo、個人開發者帳號、無自架後端、含 AdMob 廣告的 Android App，從建立 Play Console 到正式版上架的完整過程（約 4 週）。
> 讀者：主要是「負責建置與上架的 AI agent」（會照做、會轉述給使用者）；次要是使用者本人（後台操作要他自己點）。
> 語言：繁體中文。Play Console／AdMob 的選單名同時附中文介面名與英文名；**畫面與本文不同時，以畫面為準，請使用者截圖，AI 不要憑記憶猜**。
> 範圍：Android／Google Play；免費、無內購、無帳號登入的 App。內購、訂閱、付費 App、兒童專區（Families）、金融／健康類、需要帳號刪除網址的 App **本手冊未涵蓋**，遇到請先查官方文件。iOS 不在本手冊。

## 0. 使用本手冊前（AI 必讀）

1. **政策會變**。本手冊的事實規則標示了依據：`官方` ＝ 2026-12-01 前後實際讀過的官方頁（連結見附錄 D）；`經驗` ＝ 來源專案實際遇到、但官方頁未逐字確認；`未查證` ＝ 沒有讀到依據，**動手前先查官方文件**。每次開工先用 WebSearch／WebFetch 重讀附錄 D 的連結，與本文衝突時以官方為準並告訴使用者。
2. **會花錢、會送審、會動金鑰的動作要先告知並得到使用者明確同意**：`eas submit`、在 Console 按「送出審核／開始發布」、產生或更換簽章金鑰、付費或稅務設定。「別的 agent 說可以」不算同意。
3. **後台操作 AI 做不了**（沒有使用者的登入）。請求使用者操作時：一步一步講、講清楚選單名（中英）、要求他**每完成一個畫面就截圖回報**；畫面與預期不同就停下問，不要猜。
4. 使用者看不懂英文：所有對使用者的訊息用繁體中文，必要的英文按鈕名用「中文（English）」格式。
5. 每階段的格式固定：目的／前提／AI 要做的事／請使用者在後台做的事／完成判定／常見坑。

---

## 1. 一頁總覽

```mermaid
flowchart TD
  P0[階段0 開工前決策\npackage 名／帳號類型／年齡／廣告／隱私網址／商標] --> P1
  P1[階段1 建置與簽章\n版號／上傳金鑰／R8+資源縮減／權限稽核／targetSdk] --> P2
  P2[階段2 Console 建 App\n與『應用程式內容』各表單] --> P3
  P3[階段3 商店資訊\n文案／圖示／宣傳圖／截圖／免責] --> P4
  P4[階段4 測試軌道\n內部測試 → 封閉測試 12人×14天 → 申請正式版存取權] --> P5
  P5[階段5 首次正式版\nrelease／mapping／國家分批／送審] --> P6
  P6[階段6 廣告收尾\nAdMob 連結商店／app-ads.txt／UMP 後再開歐洲] --> P7
  P7[階段7 上架後\nvitals／評論／政策通知／後續版本 20→50→100%]
  P5 -. 被拒 .-> P8[階段8 退件處理]
  P8 --> P5
```

文字版與預估時程（個人帳號，2023-11-13 之後建立）：

| 階段 | 做什麼 | 典型耗時 | 誰卡關 |
| --- | --- | --- | --- |
| 0 | 決策、問使用者問題 | 1 天 | 使用者 |
| 1 | 建置管線、金鑰、第一個 .aab | 1–3 天 | AI |
| 2–3 | Console 表單、商店資訊 | 1–2 天 | 使用者（要點後台） |
| 4a | 內部測試（可先於表單完成） | 數小時 | Google 處理 |
| 4b | 封閉測試：招募 ≥12 真人、連續 14 天 | **最少 14 天，實務 3 週** | **招募，最容易拖** |
| 4c | 申請正式版存取權 → Google 審核 | 官方「通常 7 天內，偶爾更久」 | Google |
| 5 | 建正式版 release → 審核 | 數小時到數天（經驗；新 App 官方說可能 >7 天，未逐字確認） | Google |
| 6–7 | 廣告收尾、上架後觀察 | 上架後 1–3 天起 | 商店資料同步 |

**排程建議**：封閉測試的 14 天是最長的一段，內部測試一通過、表單填完就盡早開，不要等 App「完美」。

---

## 2. 最容易犯的 10 個錯（先看這個）

1. **package name 在第一次上傳 .aab 時就永久綁定，不能改、不能刪除重用**（`官方`：建 App 頁與政策）。開工前要定案；改名＝在 Console 新建另一個 App，舊的留著。
2. **以為自己不受「12 人 × 14 天」限制**。個人帳號只要是 2023-11-13 之後建立就適用（`官方`）；來源專案曾憑「帳號大概很早建立」的印象判斷為不適用，結果 Dashboard 顯示「申請正式版存取權」才更正，白白損失規劃時間。**一律以 Dashboard 實際顯示為準，不要憑印象**。
3. **用分身帳號湊測試者人數**，或在問卷裡把分身算進去。有被視為操弄審核的風險（`官方`：Deceptive Behavior 政策，連結見附錄 D），後果可能是帳號終止。只算真人，分身不提；真人要留緩衝（目標 15–20 人以上）。
4. **versionCode 重用或倒退**。Play 不接受用過的 versionCode（`官方`），而且 Expo／prebuild 重建時若 `app.json` 缺這個欄位會悄悄寫回 1（`經驗`）。版號只在「單一真相檔」改，建完用 `aapt2` 核對。
5. **金鑰與密碼的處理**：把 `.jks`／密碼放進 git、貼進對話、只備份在一台電腦。啟用 Play App Signing 後，上傳金鑰遺失可申請重設（耗時），但自管的 App 簽署金鑰遺失**無法重設**（`官方`）。
6. **含廣告 SDK 卻填「不蒐集資料」**。SDK 一打包進 .aab（即使廣告開關關著）就要以「含 SDK」申報；Data safety、隱私權政策、商店文案都不能再寫「不蒐集任何資料」（`經驗`＋`官方`：第三方程式碼蒐集的資料也要申報）。
7. **用不同的產物測試與上傳**。測試的 APK 與實際上傳的 .aab 若建置兩次、中間又改了程式，等於上傳了沒測過的東西。要用雜湊比對 JS／程式碼指紋（見 §9 守則 6）。
8. **在 AdMob 為上架後的 App 另建一個新 App**（產生新的 App ID，與程式內寫死的 ID 不同，收益與設定分裂）。正確做法是「新增至現有 AdMob 應用程式」（見階段 6）。
9. **沒設 `app-ads.txt` 的位置概念**：爬蟲只看開發者網站的**主機名稱（hostname）**，檔案必須在主機根目錄 `https://<host>/app-ads.txt`，放在專案子路徑（例如 GitHub 專案頁 `/repo/app-ads.txt`）找不到（`官方`）。
10. **商店文案與 App 實況不一致**：說「不含規則書文字」但 App 內有、說「離線」但有廣告、說「不蒐集」但有 SDK、用商標當 App 名。這些是被檢舉或審核時**最先被檢視**的地方。寧可改文案或刪功能，不要為過審做不實描述。

---

## 3. 階段 0：開工前決策

**目的**：把「事後改不了或改了很痛」的事先定案。

**前提**：使用者想上架某個 App；你已讀過專案現況（技術棧、功能、是否連網、是否有第三方 SDK）。

### AI 要做的事

1. 用附錄 C 的問題清單訪談使用者，答案寫進專案的 `docs/release.md`（或等價文件）的「決策紀錄」，**每條標日期與誰決定**。
2. 逐項核對下列決策點。

| 決策 | 說明與依據 | 不可逆？ |
| --- | --- | --- |
| **package name（applicationId）** | 反向網域格式，全小寫。第一次上傳 bundle 時永久綁定，不能改、不能刪除重用（`官方`）。**不要含商標字樣**、不要用別人的網域。曾在 Console 建過草稿 App 但從未上傳：舊 package 可能可刪或可保留，**未查證**，不要依賴回頭使用 | **是** |
| **帳號類型與建立日期** | 個人帳號且 2023-11-13 之後建立：正式版預設鎖住，須先封閉測試「≥12 位真人連續 opt-in ≥14 天」再申請（`官方`）。組織帳號是否適用：官方頁只寫「個人帳號」，其餘**未查證**，請以 Dashboard 為準 | 否（影響時程） |
| **目標年齡** | 在「目標對象和內容」勾選。**含 12 歲以下一律視為含兒童**，須遵守 Families 政策並只用 Families 自我認證廣告 SDK，一般 AdMob 設定不符（`官方`）。官方提醒 13–15、16–17 在某些地區仍可能被視為含兒童。無特殊理由建議只勾 16–17 與 18+，並與隱私政策、AdMob 設定、商店素材（不用卡通／年輕化元素）一致 | 可改但要重審 |
| **是否含廣告** | 含廣告 → 要填「廣告」宣告、Data safety、廣告 ID 宣告、隱私政策要改寫、要做 UMP 同意（歐洲）；詳見階段 6。**決策時就要想清楚**：第一版先上不含廣告、之後加，會讓表單與政策再走一輪 | 否 |
| **隱私權政策網址** | **即使不蒐集任何資料也要提供**（`官方`）。公開、全球可存取、非 PDF、非編輯頁。無自架後端 → 用 GitHub Pages／Google Sites 等靜態頁。**網址要長期穩定**（Play、AdMob、UMP 訊息、App 內連結四處都會填，改一處要全改） | 否 |
| **開發者網站網域** | 若有 AdMob，要有網站放 `app-ads.txt`（見階段 6）。GitHub 使用者站 repo（`<帳號>.github.io`）可以放根目錄檔案；**GitHub 官方規則本手冊未查證**，AdMob 是否接受共用網域也要上架後用驗證狀態確認 | 否 |
| **聯絡 email** | Play 商店頁會**公開**。建議專用信箱，並與隱私政策一致 | 否 |
| **商標／智財** | 見下方「非官方同人／工具類 App」 | 視情況 |
| **簽章與金鑰方案** | 見階段 1 §4.2，**上傳前定案** | **是（遺失）** |
| **App 類別** | 「App」或「遊戲」；輔助工具類通常選 App。選遊戲會牽涉 loot box 等額外規範（`經驗`） | 否 |

### 非官方同人／工具類 App 的商標與免責（主動提醒，不要等問題發生）

來源專案做的是桌遊的玩家輔助工具。若使用者的 App 涉及他人的遊戲、動漫、品牌，**必須處理**，發現違反要明確指出：

- **名稱與圖示不得讓人誤認為官方出品**。名稱避開商標（例如不要在 App 名塞入遊戲商標字樣以追搜尋量），或明確標示「非官方」。圖示用原創設計。
- **商店描述末段放免責聲明**：非官方工具、與權利人無關、商標與著作屬各自權利人所有、僅用於說明適用對象、不含官方美術。**不得因字數而刪免責段**。
- **不得使用官方美術、卡圖、角色／機體圖、規則書掃描圖**，截圖裡的範例資料也不要做成像官方卡牌。
- **不要整本轉載規則書原文**。若 App 內有引用官方詞彙／規則文字，**商店文案要與實況一致**（例如寫「不含規則書全文」而非「完全不含規則書文字」）。引用量是否可接受是使用者自己的法律風險，AI 要列出風險並請使用者裁決，記錄在決策紀錄。
- 遊戲名稱在文案中僅作「適用對象」說明、一律照官方大小寫、**不點名特定公司為權利人**（避免說錯）。
- 使用者若裁決「風險已知、暫不處理」，記錄下來，但低成本措施（名稱、圖示、免責段）仍建議照做。

### 完成判定

附錄 C 的問題都有答案並寫入決策紀錄；package name 已與使用者**書面確認**（對話中他回覆「確認」）。

### 常見坑

- 先寫程式、最後才想 package name；之後被迫改名，整個簽章與 AdMob 設定重來。
- 隱私政策網址之後換網域，結果四個地方不一致。
- 用 AI 自己覺得「應該沒關係」放過商標問題。

---

## 4. 階段 1：建置、簽章與合規稽核

**目的**：產出一份「可上傳、可追溯、權限乾淨、簽章正確」的 .aab 與 mapping.txt。

**前提**：階段 0 完成；專案能產出 release 建置。

### 4.1 版本號策略（先訂規則寫進文件，不要每次臨時決定）

| 欄位 | 規則 | 依據 |
| --- | --- | --- |
| `versionName`（給人看） | 語意化版本 `主.次.修`；測試階段可用 `0.x.y-alpha.N`，正式版去掉後綴 | 慣例 |
| `versionCode`（給系統） | 正整數、**每個上傳到 Play 的 bundle 都 +1，只增不減、不可重用**；上限 2100000000 | `官方`（developer.android.com 版本頁） |
| 發出去 vs 沒發出去 | 沒上傳／沒交給任何人的重建可沿用同一號碼；**一旦某號碼發出去，之後任何不同的建置都要 +1** | `經驗` |
| 單一真相 | 版號只在一個檔改，其他是鏡像或產物；版號變更**單獨一個 commit**，訊息寫明新 versionName／versionCode | `經驗` |
| git tag | `v<versionName>`，指向**實際建置的那個 commit**，不是發佈當下的 HEAD | `經驗` |

- 若 Console 提示「版本代碼已使用」：**不要自己改號重傳了事**，先查是不是某個軌道已佔用（內部分享也可能佔用，以 Console 提示為準，`經驗`），回報使用者再決定。
- **若專案是 Expo/RN**：`app.json` 的 `expo.version`、`expo.android.versionCode` 是真相；`android/` 是 prebuild 產物，**prebuild 會把手改的 `build.gradle` 版號蓋回 `app.json` 的值，`versionCode` 缺欄位則寫回 1**（`經驗`，來自實讀 `@expo/config-plugins` 的 Version 實作）。不要同時設 `expo.android.version`（會蓋過 `expo.version`，真相變兩處）。若用 EAS Build，可用 EAS 的遠端版號與 autoIncrement 機制管理 versionCode，**細節未查證，請讀 EAS 官方文件**，並注意「單一真相」不要變兩個。
- **原生 Android**：Gradle `defaultConfig { versionCode / versionName }`。**Flutter**：`pubspec.yaml` 的 `version: 1.2.3+4`（`+` 後為 versionCode；請以官方文件為準，未查證）。

### 4.2 簽章：上傳金鑰 ＋ Play App Signing

觀念（`官方` answer/9842756）：
- **上傳金鑰（upload key）**：你保管，用來簽 .aab、向 Google 證明「這是你傳的」。遺失或外洩可向 Google 申請重設（Console「應用程式簽署」頁的「申請重設上傳金鑰」〔Request upload key reset〕，要新金鑰的 PEM 憑證與理由）。官方頁**未說明要等多久**，來源專案經驗是「要預期耗時、期間發不了新版」。
- **App 簽署金鑰（app signing key）**：啟用 Play App Signing 後由 Google 保管、簽使用者實際安裝的 APK。**若自己管理簽署金鑰而遺失，無法重設**（`官方`）。
- 結論：**新 App 一律啟用 Play App Signing，首次上傳時接受預設**，不要選自己管簽署金鑰。

⛔ **動金鑰前先對使用者說明後果並取得同意**：「上傳金鑰檔與密碼要備份兩處；弄丟要走 Google 重設流程，期間無法發新版」。

**產生金鑰（由使用者自己在終端機做，AI 不代產、不代存密碼、不讀密碼）**：

1. 確認 `keytool -help` 有輸出（JDK 內建）。
2. 選一個**專案外**的資料夾（例如 `D:\keys\<app>\`），執行：
   `keytool -genkeypair -v -storetype PKCS12 -keystore upload-keystore.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000`
   互動輸入密碼與識別資料。預期輸出 `Generating 2,048 bit RSA key pair and self-signed certificate ...` 並產生 `.jks`。官方要求上傳金鑰至少 RSA 2048（`經驗`，來自 Console 說明頁）。
3. **立即備份 `.jks` 與密碼到兩處以上版控之外**（密碼管理員＋離線隨身碟／另一台機器的加密資料夾）。
4. `keytool -list -v -keystore upload-keystore.jks`（使用者輸入密碼）確認可讀，記下 SHA-256 指紋（指紋是公開資訊，可貼給 AI）。
5. 預先匯出 PEM 憑證備用：`keytool -export -rfc -keystore upload-keystore.jks -alias upload -file upload_certificate.pem`（`官方` 重設流程要用）。PEM 是公開憑證，也一起備份。
6. 使用者告訴 AI「已產生、已備份、資料夾路徑」與**指紋**。**不要傳密碼與 `.jks`**。

**把金鑰接進建置（本機 Gradle 方案）**：
- 秘密放**版控之外**：使用者層級 `~/.gradle/gradle.properties`（路徑用正斜線；密碼由使用者自己編輯進去），或當次終端機的環境變數 `ORG_GRADLE_PROJECT_<屬性名>`。
- `build.gradle` 只讀屬性名（`project.findProperty(...)`），**缺屬性就退回 debug 簽章**（讓測試 APK 不需金鑰），但**出 `bundleRelease` 而缺屬性時要直接讓建置失敗並指出缺哪項**，避免誤用 debug 簽章產出 .aab（Play 會拒絕）。
- `.gitignore` 要含 `*.jks`、`*.keystore`、`*.p12`、`*.pem`、`*.aab`。
- **若用 EAS Build（Expo）**：EAS 可代管 keystore（細節與備份方式**未查證**，請讀 EAS credentials 官方文件）。即使代管，也要把金鑰另存備份；`eas submit` 會實際上傳到 Play，**先告知使用者並取得同意**。

**測試用 APK 與上傳用 .aab 的簽章差異**（`經驗`，很常搞混）：
- 模擬器／實機測試的 APK 用 **debug 簽章**；若本機已設上傳金鑰，gradle 會自動改用上傳金鑰簽，結果**簽章不同、無法覆蓋安裝已有的測試版**。建置測試 APK 時**明確把金鑰屬性設為空**（例如對 gradlew 加 `-P<密碼屬性>=`）讓它退回 debug 簽章；建 .aab 時**不加任何 `-P`**。
- Play 安裝的版本與側載（GitHub／直接給 APK）的版本**簽章不同，同一支手機不能並存**，要在給測試者的說明寫清楚。
- Play 內部應用程式分享（Internal app sharing）會用 Play 的分享專用金鑰重簽，簽章又與其他來源不同，安裝前要先移除既有版本（**會清本機資料**）。

**驗簽章**：`keytool -J-Duser.language=en -J-Duser.country=US -printcert -jarfile app-release.aab`，SHA-256 必須等於使用者記下的指紋。（zh-TW 地區設定下省略 `-J` 參數會因 JDK 格式化 bug 出錯，`經驗`。）不一致 ⇒ 被 debug 簽章或用錯金鑰，停止。

### 4.3 R8、資源縮減與 mapping.txt（**一開始就開**）

- R8 程式碼縮減／混淆／最佳化：release 建置**預設開**（`minifyEnabled true`）。**資源縮減（`shrinkResources true`）也請從第一版就開**：來源專案第一個正式版沒開，結果上架後 Play Console 的 Android vitals 出現「透過 R8 最佳化提升記憶體效率和效能」建議，唯一原因就是「未啟用資源縮減功能」（`經驗`；非阻擋、不影響上架）。想補開要多一輪完整 QA（資源可能被誤刪，如以字串動態取用的資源），**第一版就開，成本最低**。
- 官方建議配置（`官方` developer.android.com enable-app-optimization）：`minifyEnabled true` ＋ `shrinkResources true` ＋ `proguard-android-optimize.txt`；不要用 `-dontoptimize`／`-dontshrink`／`-dontobfuscate`；避免套件層級的寬 keep 規則（`-keep class foo.** { *; }`）。
- Play vitals「DEX 程式碼最佳化」：DEX ≥ 10 MB 才會判定；最佳化／混淆／縮減三項比例各需 ≥ 25%；資料來自 .aab 內的 `BUNDLE-METADATA/com.android.tools/r8.json`（`官方` developer.android.com vitals 頁）。可用 `unzip -p app.aab BUNDLE-METADATA/com.android.tools/r8.json` 自查（未處理比例要 ≤ 75%）。
- **只在 release 才出現的當機**（`經驗`）：R8 會移除函式庫沒寫齊 keep 規則的建構子或類別，debug 建置看不出來。實例：廣告 SDK 帶入的 WorkManager／Room 舊版，R8 移除了資料庫實作類的無參數建構子，release 版**每次啟動即當機**（`Failed to create an instance of androidx.work.impl.WorkDatabase`），補一條窄 keep 規則解決。⇒ **每次出 release 候選版，一定要在真機／模擬器冷啟動 release 建置做冒煙測試**，不能只測 debug；新增含原生程式碼的套件（尤其廣告、分析）後尤其要測。
- **mapping.txt**：每次出 .aab 都要保留並上傳（路徑通常 `app/build/outputs/mapping/release/mapping.txt`；Expo 專案在 `android/app/build/...`，該目錄不進版控、重建會洗掉，**建完立刻複製到安全處**）。必須與該 .aab **同一次建置**，換版本就換檔。上傳位置：建 release 時 .aab 區塊的「去混淆檔案」（Deobfuscation file），或 Console「App 套件探索工具」（App bundle explorer）→ 該版本 → 下載／上傳頁；入口以畫面為準。沒上傳 mapping：當機與 ANR 堆疊是亂碼，Console 的警告來源也看不出是哪個套件。
- **若專案是 Expo/RN**：`android/` 由 prebuild 生成，Gradle 屬性（`android.enableMinifyInReleaseBuilds`、`android.enableShrinkResourcesInReleaseBuilds`）要用「config plugin（例如 `expo-build-properties`）」或一個**冪等的同步腳本**寫入，不要手改後被下次 prebuild 洗掉。`expo-build-properties` 的確切選項名**未查證**，請讀 Expo 官方文件。**原生 Android**：`build.gradle` 的 `buildTypes.release`。**Flutter**：release 預設啟用 R8；資源縮減設定請以 Flutter／AGP 官方文件為準（未查證）。

### 4.4 權限稽核（只宣告真正用到的）

原則：多宣告一個權限，就多一個被審核員問、被使用者質疑、要寫進 Data safety 的理由。離線工具類 App 的**預期權限清單通常很短**。

- **每次出版必做**：對 APK（或 .aab 轉出的 APK）跑 `aapt2 dump permissions <apk>`，把完整清單存檔，**與上一版 diff；任何新增項都要說明來源**。對禁用清單做 grep 計數，必須為 0。
- **要看「合併後」的 manifest**：函式庫的 manifest 會被合併進來。實例（`經驗`）：Expo 範本寫入 `SYSTEM_ALERT_WINDOW`（App 根本不畫浮層）；`expo-file-system` 這類相依套件自帶 `READ/WRITE_EXTERNAL_STORAGE`；音訊套件可能帶 `RECORD_AUDIO`。**光刪主 manifest 的行不夠，會被函式庫再合併回來**，要在主 manifest 用 `<uses-permission android:name="..." tools:node="remove"/>`（根節點要有 `xmlns:tools`），Expo 專案另可用 `expo.android.blockedPermissions` 讓重跑 prebuild 時不再產生。
- **廣告 SDK 會帶入的權限屬正常**（`經驗`，實測）：`com.google.android.gms.permission.AD_ID`、`ACCESS_ADSERVICES_AD_ID`／`_ATTRIBUTION`／`_TOPICS`、`ACCESS_NETWORK_STATE`、`WAKE_LOCK`、`FOREGROUND_SERVICE`，`INTERNET` 亦必需。**不要手動多宣告**；Play Console 的「廣告 ID」宣告與 Data safety 要對應（階段 2）。
- `debug` 專用 manifest 可以保留 `SYSTEM_ALERT_WINDOW`（給開發選單用），只審 `release` 合併結果。

### 4.5 targetSdk 與 Android 15/16 的 edge-to-edge、大螢幕警告

- **targetSdk 門檻**（`官方` answer/11926878，2026-12-01 讀）：新 App 與更新須 target **Android 16（API 36）以上**，期限 2026-08-31（延期上限 2026-11-01，已過）；既有 App 至少 target Android 15（API 35）才會對新 Android 版本的新使用者保持可探索。**這個數字每年變，開工前務必重讀該頁**。驗證：`aapt2 dump badging <apk> | grep targetSdkVersion`。Expo SDK 版本決定預設 target，不足要升 SDK，不要手改 manifest 硬湊。
- **Play Console「下次發布前應處理」警告（非阻擋，`經驗`）**——審核通過後常見兩則：
  1. **「使用已淘汰的無邊框（edge-to-edge）API 或參數」**：列出 `Window.setStatusBarColor`、`setNavigationBarColor`、`LAYOUT_IN_DISPLAY_CUTOUT_MODE_*`。React Native 核心（`WindowUtil.enableEdgeToEdge`）自己就會呼叫，**不是 App 的錯**，只能等 RN／Expo 升級消失；另可能來自廣告 SDK、AndroidX。沒上傳 mapping 時，混淆名（如 `qa1.j`）無法反查。處置：記錄、不改核心（patch RN 風險高）、關注升級。
  2. **「移除大小調整和螢幕方向限制」**：targetSdk 36 在最小寬度 ≥ 600dp（平板、摺疊機展開）會**忽略** `screenOrientation`、`resizeableActivity=false`、長寬比限制（`官方` behavior-changes-16）。manifest 裡 `screenOrientation="portrait"` 就會被列出。暫時 opt-out 屬性（`android.window.PROPERTY_COMPAT_ALLOW_RESTRICTED_RESIZABILITY`）在 targetSdk 37 起失效。處置：先實測（平板模擬器，直向／橫向／分割視窗），內容限寬置中的 App 多半可接受；嚴重才考慮 opt-out；根本解是真正做大螢幕版面。**不要為了讓警告消失而盲改**。
- 兩則都不阻擋上架。**不要因為它們延遲首次上架**。

### AI 要做的事（階段 1 總結）

1. 訂版號規則、建立單一真相、寫入 `docs/release.md`。
2. 與使用者一起完成金鑰（§4.2），備份確認後才能建 .aab。
3. 設定 R8＋資源縮減、保留 mapping 的步驟寫進建置清單。
4. 建出：測試用 APK（debug 簽章）→ 交 QA 冒煙 → 建 .aab（上傳金鑰）。
5. 完成稽核：版號三方一致（`app.json`／`aapt2 dump badging`／`output-metadata.json`）、權限 diff、targetSdk、簽章指紋、廣告測試旗標 0、R8 比例、產物雜湊。
6. 在 `docs/release.md` 記錄一筆版本紀錄：基準 commit、版號、檔案大小、SHA-256、JS／程式指紋、權限清單、簽章指紋。

### 完成判定

- `.aab` 的 SHA-256、大小、versionCode／versionName、targetSdk、簽章指紋、權限清單**都已記錄**，且 .aab 與通過 QA 的 APK 指紋相符（§9）。
- `mapping.txt` 已複製到版控之外並與該 .aab 配對命名。

### 常見坑

- 把 `android/`（prebuild 產物）當版控內容手改，下次 prebuild 全洗掉。
- 建 .aab 時忘了建置環境殘留「廣告測試旗標」或開發用假廣告模組：**建置前檢查環境變數與 `.env*`，建完 grep bundle 確認為 0**（見階段 6）。
- 只在 debug 測過，release 一開機就當機（R8）。

---

## 5. 階段 2：Play Console 建 App 與「應用程式內容」表單

**目的**：建立 App 並完成所有宣告，讓封閉測試與正式版不被擋。

**前提**：階段 0 決策完成；開發者帳號已完成身分驗證；階段 1 的 .aab 已備妥或即將備妥。

### AI 要做的事

- 為使用者準備「逐步操作稿」與**每一欄要填的答案**（依本文表格與專案實況），使用者每完成一頁就截圖，AI 核對答案與畫面一致。
- 與 App 實況交叉核對：廣告、權限清單、隱私政策頁面內容、目標年齡一致。
- 把所有最終答案與日期記入 `docs/release.md`（日後重填、換 App 都要用）。

### 請使用者做的事（逐步，每步截圖）

**步驟 A：建立 App**
1. 開 https://play.google.com/console → 首頁「建立應用程式」（Create app）。
2. 填：App 名稱（上限 30 字元，全形半形都以字元計）；預設語言；類型選「應用程式」（App）或「遊戲」（Game）；「免費」（Free）；聯絡 email（公開）；勾選開發人員計畫政策、美國出口法規聲明、**Play App Signing 條款**。
3. 按「建立應用程式」。截圖 Dashboard。
- 註：**2026-12-01 實測：「建立應用程式」頁面已有必填的「套件名稱」欄位（含「檢查是否可用」按鈕），按下建立即綁定**。請 AI 在使用者按「建立」前先核對截圖中的套件名稱與 `aapt2 dump badging` 結果一致。

**步驟 B：應用程式內容（App content）**
位置：左側「監控與改善」→「政策與計畫」→「應用程式內容」（Monitor and improve → Policy and programs → App content；`官方` answer/9859455，名稱以畫面為準）。**官方規定：「目標對象和內容」之前，要先完成「廣告」、「App 存取權」、「隱私權政策」三項**（`官方`）。

| 表單（中／英） | 怎麼填 | 依據／備註 |
| --- | --- | --- |
| 隱私權政策（Privacy policy） | 貼階段 0 定的網址 | 必填，即使不蒐集資料（`官方`）。送審前請使用者**開頁逐字過目**一次 |
| 廣告（Ads） | 有任何廣告 SDK／橫幅／插頁／原生廣告 → 選「是，含廣告」 | `官方`：SDK、橫幅、插頁都要宣告。商店頁會自動顯示「含廣告」標籤，文案不可寫「無廣告」 |
| App 存取權（App access，Sign-in details） | 無登入、無帳號、無受限功能 → 選「所有功能無需特殊存取權」那一項；可附一句說明讓審核員知道如何測試（例如：「無登入、無帳號，開啟即可使用所有功能；在歐洲經濟區首次啟動會出現廣告同意訊息，選任一項即可繼續」） | 若有登入功能：須提供有效測試帳密，且 Console 會要求帳號刪除說明（**本手冊未涵蓋，請查官方**） |
| 內容分級（Content rating，IARC） | 位置同上；類別選工具／參考類或遊戲（依實際）；**逐題照實答，AI 不要替使用者預設答案**；題目不確定（例如擲骰算不算「模擬賭博」）就截圖問 AI，由 AI 查官方定義後讓使用者決定。完成後 IARC 寄分級證明信，請保留 | `官方`：分級**不含廣告**，但廣告內容須與 App 的分級相稱（Ads and their offers must suit your app's content rating） |
| 目標對象和內容（Target audience and content） | 依階段 0 決定。若問「是否吸引兒童」答「否」，並確保圖示／截圖／文案無卡通或年輕化元素 | `官方`：送出後 Google 會審核正確性，最長可能 7 天以上；選含兒童會牽涉 Families 政策 |
| 資料安全（Data safety） | 見下方獨立說明 | 內部測試軌道**豁免**；進封閉／開放／正式軌道前必填（`官方` answer/10787469） |
| 廣告 ID（Advertising ID） | 有廣告 SDK（或程式讀廣告 ID）→「是，使用廣告 ID」，用途勾「廣告或行銷」（有「分析」「詐欺防範」選項也只在實際用到時勾）。target Android 13（API 33）以上的 App 須在 manifest 有 `com.google.android.gms.permission.AD_ID`，廣告 SDK 通常已自帶並合併，**用 aapt2 核對，不手動多宣告**（`官方` answer/6048248）。**無廣告 SDK** → 選「否」，並確認合併 manifest 沒有 AD_ID（若有，查是哪個函式庫帶的） | Console 該頁選項細節官方頁未描述，**以畫面為準**（未查證） |
| 政府 App／金融功能／健康／新聞／COVID 等聲明（名稱以畫面為準） | 逐項看畫面，不適用就如實選「否」／「不適用」。不要略過未讀 | `經驗`；項目會隨政策新增，**以 Console「待處理」清單為準** |

**Data safety 填法（含廣告 SDK 的離線／無帳號 App；`經驗`＋`官方`）**
- 問「是否蒐集或分享任何必要的使用者資料類型？」→ **是**（只要有第三方 SDK 蒐集就要申報；官方：You must reflect data collection or sharing carried out by such third-party code，Google 不驗證，誤報責任在你）。
- 資料類型**以 SDK 官方揭露頁為準**（例如 AdMob：Google Mobile Ads SDK 的 Play 資料揭露指引頁，連結見附錄 D）。AdMob 的典型清單（版本 25.5.0 時）：IP 位址、應用程式內操作（啟動、點擊、影片觀看）、診斷資訊、裝置或其他 ID（含廣告 ID，**可選**）。**SDK 版本升級後要重查該頁**，Google 會改。
- 每一類：蒐集且分享給第三方（廣告 SDK 屬於不能豁免的類型）；用途只勾 SDK 官方列出的（通常「廣告或行銷、分析、詐欺防範／安全」），**不要多勾「App 功能」「個人化」**；傳輸中加密：是（SDK 官方說明用 TLS）；「提供使用者要求刪除資料的方式」：無帳號、無伺服器 → 依畫面誠實選。
- **你自己的資料（戰局、設定、使用者建立內容）若只存裝置、不離開裝置，就不要因為「有 SDK」而多填**，也不得漏填 SDK 的項目。
- 送出前預覽頁會顯示商店會怎麼呈現，截圖。
- 加新 SDK 或改 SDK 版本：重看來源頁、重新核對表單。
- 官方 Play In-App Updates 函式庫的資料屬 Play 商店本身處理，「不新增 Data safety 項目」是來源專案的判斷，**申報責任仍在開發者，請使用者自己複核**（`官方` developer.android.com in-app-updates 頁；結論屬 `經驗`）。

### 完成判定

Console「應用程式內容」頁所有項目顯示「已完成」；Dashboard 沒有紅色「需處理」項目（黃色警告另行判讀）。

### 常見坑

- Data safety 與隱私政策不一致（政策寫「不蒐集任何資料」，表單申報了 SDK 資料）。
- 目標年齡勾了 13–15，卻使用一般 AdMob 設定。
- 直接把舊 App 的表單答案照抄（舊內容可能是加廣告前的版本）。
- 內容分級「廣告不在範圍」被誤解成「廣告內容不用管」——AdMob 後台的「封鎖控制項」要把廣告內容分級調成與 App 相稱。
- 想靠「複製其他 App 的設定」省事：Console 可能支援部分複製，**未查證**，不要依賴。

---

## 6. 階段 3：商店資訊（Store listing）

**目的**：完成可發布的商店頁。

**前提**：階段 2 的「應用程式內容」大致完成；App 名稱與商標檢查已過。

### 字數與素材規格

| 項目 | 規格 | 依據 |
| --- | --- | --- |
| App 名稱 | ≤ 30 字元 | `官方` answer/9859152 |
| 簡短說明（Short description） | ≤ 80 字元 | `官方`（來源專案貼上時仍以 Console 字數為準） |
| 完整說明（Full description） | ≤ 4000 字元 | `官方` |
| App 圖示 | 512×512 px、32 位元 PNG（含 alpha）、≤ 1024 KB | `官方` answer/9866151 |
| 主要圖片（Feature graphic） | 1024×500 px、JPEG 或 24 位元 PNG、**無 alpha**；**發布商店頁必備** | `官方` |
| 手機螢幕截圖 | **至少 2 張才能發布**；官方建議至少 4 張、9:16；JPEG 或 24 位元 PNG、無 alpha；每種裝置類型最多 8 張；**長邊不超過短邊 2.3 倍**（舊資料寫 2 倍，已過時，以官方頁為準） | `官方` answer/9866151；最小解析度請讀該頁，本手冊不寫死 |
| 7／10 吋平板截圖 | 若要在平板商店頁好看才需要；是否強制**未查證** | 未查證 |
| 版本資訊（Release notes） | **每個語系 ≤ 500 字元** | `經驗`（Console 實測），官方頁未逐字確認 |
| 問卷（正式版存取權）每欄 | **300 字元**（官方文件無逐字題目，以 Console 畫面為準） | `經驗` |
| 標籤／類別 | 最多 5 個標籤；不要選暗示官方的名稱或標籤 | `官方` |

### AI 要做的事

1. 撰寫文案（繁體中文為預設語言，另備英文）：**說清楚這是非官方玩家輔助工具**（若適用），**不寫「不蒐集資料」「離線」「無廣告」**（廣告上線後會變成不實）。完整說明末段放免責段（階段 0 §非官方同人）。
2. 若有英文介面，增加英文（en-US）商店語系；**英文版名稱不另取**，不要為英文搜尋塞商標。
3. 用腳本離線產生圖示 512 與主要圖片 1024×500（原創設計；無文字亦可），驗證尺寸與色彩模式（無 alpha 檢查：PNG color type 2）。
4. 截圖：由 QA 在模擬器／實機實拍（**不得含官方美術，範例資料不要用官方卡名**）。

### 截圖實拍的坑（`經驗`）

- 模擬器狀態列常出現**多個 Wi-Fi 圖示**、Wi-Fi 帶驚嘆號、通知圖示、奇怪的時間與電量。使用者明確表示不能接受。處理：用系統 UI 示範模式（demo mode）固定狀態列：
  - 啟用與指令（`adb shell settings put global sysui_demo_allowed 1`，再用 `adb shell am broadcast -a com.android.systemui.demo -e command enter` 等，`clock`／`battery`／`network`／`notifications` 子指令）屬 Android SystemUI 的示範模式，**指令細節本手冊未查證，請以官方文件為準**。
  - 來源專案經驗：先 `exit` 再 `enter`，**只設時間、電池、通知**，不去動 network，Wi-Fi 圖示就只剩一個；實拍後仍發現有的圖有雙 Wi-Fi 時，用實拍狀態列像素列**替換**（其餘像素逐點相同）也可行，但不得修改 App 畫面內容。
- 每張圖拍完用腳本檢查：尺寸、比例（≤ 2.3 倍）、無 alpha、檔案大小。
- 為了這件事反覆重拍很耗時：**第一次拍之前就先固定狀態列**。

### 請使用者做的事

位置：左側「成長」→「商店呈現」→「主要商店資訊」（Grow users → Store presence → Main store listing；以畫面為準）。貼名稱、簡短說明、完整說明；上傳圖示、主要圖片、截圖；填開發者網站（若有）、聯絡 email。**多語系**：同頁右上語言切換新增語系（例如 English (United States)），貼對應文案與（可選）在地化截圖。每頁截圖回報。

### 完成判定

主要商店資訊頁沒有紅色必填缺漏；商店預覽（若有）看起來正常；免責段在、無官方素材。

### 常見坑

- 簡短說明超過 80 字元，貼上被截斷，免責被切掉。
- 免責段因字數被刪。
- 圖示用 JPEG 或沒有 alpha（圖示要 32 位元含 alpha，主要圖片要**無** alpha，兩者相反）。
- **審核期間不要大改商店頁**（`經驗`：來源專案的說法是可能重新計時；官方頁未逐字確認），要改先確認審核結果。多語系商店頁的新增會與版本一起進入「合併審核」。

---

## 7. 階段 4：測試軌道

**目的**：讓真人先在實機試用，並滿足個人新帳號「封閉測試」門檻以取得正式版存取權。

### 4a. 內部測試（Internal testing）

**前提**：已有 .aab；官方說明可在 App 設定完成之前就開始內部測試（`官方` answer/9845334）。

**AI 要做的事**：核對 .aab 的 versionCode、簽章、權限；準備版本說明文字；確認廣告 ID 已是**正式值**而非占位／官方測試 ID（見階段 6，否則上線後是測試廣告、沒有收益）。

**請使用者做的事**：
1. 左側「測試與發布」→「測試」→「內部測試」（Test and release → Testing → Internal testing）→「測試人員」（Testers）分頁。
2. 建立電子郵件名單（自己與要邀請的人，最多 100 人）、填意見回饋 email 或網址、複製 opt-in 連結 →「儲存變更」。
3. 「建立新版本」（Create new release）→ 上傳 .aab → **首次會問 Play App Signing，選使用（預設）** → 寫版本說明 → 儲存 →「檢查版本」→ 開始推出到內部測試。
4. 手機點 opt-in 連結加入，從 Play 商店安裝。

**完成判定**：使用者手機從 Play 安裝成功、冒煙測試通過（冷啟動、主要流程、廣告、離線）。

**坑**：opt-in 連結只在 App 狀態已發布後出現；首次上傳可能最多 48 小時顯示暫時名稱（`官方`）；**同一測試者不能同時收到內部與封閉／開放測試的版本**，要先退出內部測試——所以封閉測試的測試者**不要同時是內部測試者**（`官方`）。

### 4b. 封閉測試（Closed testing）與「12 人 × 14 天」

**依據**（`官方` answer/14151465，2026-12-01 讀）：個人帳號且 2023-11-13 之後建立者，須先跑封閉測試，申請正式版存取權時要有「至少 12 位連續 opt-in 至少 14 天」的測試者；opt-out 後再 opt-in，14 天要**連續**；申請在 Dashboard 按「申請正式版存取權」（Apply for production），表單有三段：關於封閉測試、關於 App、正式版準備度；審核「通常 7 天內，偶爾更久」。

**前提**：階段 2 全部完成（尤其 Data safety：**一進封閉軌就要**）、商店資訊至少填到可發布的程度。

**AI 要做的事**：
1. 幫使用者規劃招募：來源專案管道是論壇（社群貼文）＋親友＋Google 群組；實際結果「論壇回應有限，多半是認識的人」，標為「困難」。**招 15–20 位以上真人留緩衝**，因為有人不會真的安裝或會退出。
2. 準備給測試者的說明：怎麼加入（opt-in 連結＋要用哪個 Google 帳號）、**「請保持加入、14 天內不要退出、不要退出再加入」**、怎麼回報意見。
3. 每 3–4 天請使用者看一次資訊主頁的 opt-in 人數與狀態；最後 3 天每天看。
4. 測試期間建議**持續更新版本**（建 release 推到封閉測試）：這同時成為問卷 C1「依測試做了哪些修改」的真實內容。
5. 整理測試回饋（誰說了什麼、如何收集）、版本改動紀錄、自動化測試與冒煙結果，準備問卷。

**請使用者做的事**：
1. 左側「測試與發布」→「測試」→「封閉測試」（Closed testing）→ 管理版本軌道（Manage track）→「測試人員」。建立電子郵件名單或 **Google 群組**（官方限制：名單每帳號最多 200 個、每軌最多 50 個、每名單最多 2000 人，`官方` answer/9845334）。群組比名單更好管理。
2. 國家／地區：測試軌道也要選；選你的測試者所在國家。
3. 上傳 .aab（可直接沿用內部測試的版本，或「提升版本」，以畫面為準）。
4. 把 opt-in 連結發給測試者，請他們加入並安裝。
5. 資訊主頁看「申請正式版存取權」何時可按。

**完成判定**：Dashboard 顯示條件已達成並可按「申請」。

**誠信規則（`官方`＋`經驗`）**：
- **只算真人**。自己的分身帳號可以留著（退出會影響連續天數），但**不要計入、不要在任何答案中提及或描述為外部測試者**。官方 Deceptive Behavior 政策禁止誤導審核；Google 通用濫用政策把多帳號規避行為列為例子；Play 對多帳號的確切條文**未查到**，以政策與開發者散布協議原文為準；重複或嚴重違規可能導致開發者帳號（含相關帳號）終止。
- 官方說測試人員退出再加入須重新連續滿 14 天；社群說法較寬鬆但**不屬官方政策**，不要賭。
- 審核期間（開出申請後到結果出來前）**測試者不要退出**，opt-in 人數維持 ≥ 12。

### 4c. 申請正式版存取權（問卷）

**由使用者在 Console 親自貼上並送出，AI 不登入、不代按**。AI 負責準備答案。

官方文件只描述三個區段，**沒有逐字題目**；題目文字以 Console 畫面為準。畫面有字數上限（來源專案實測**每欄 300 字元**），超過時從每段最後一句往前刪。送出前檢查：(1) 最新版本已上傳封閉測試；(2) Android vitals 當機／ANR 狀況（若有當機先處理再申請）；(3) 真人 opt-in 仍 ≥ 12。

| 區段 | 題目語意 | 答題要點 |
| --- | --- | --- |
| A 關於封閉測試 | A1 招募測試者有多容易（單選）；A2 測試者的參與情形（有沒有用到所有功能、使用方式是否符合預期的正式版使用者、有何差異）；A3 收到的回饋摘要與收集方式 | **誠實**。招募困難就選困難；參與度低就直說，並解釋原因（例如這是實體桌遊輔助工具，使用集中在遊戲日）。**真人回饋要有**：使用者、親友當面回饋都算，寫「誰（人數）、說了什麼、怎麼收集」；Play 沒收到書面回饋也照實寫。**不要編造** |
| B 關於 App | B1 目標對象（越具體越好）；B2 App 如何提供價值；B3 第一年預估安裝量（區間） | B1 與「目標對象」宣告一致；B2 講功能價值，並可加一句「非官方」；B3 小眾工具選最低一檔較合理 |
| C 正式版準備度 | C1 依封閉測試做了哪些修改；C2 如何判斷已可上正式版 | C1 列實際出過的版本與改動、以及「尚在規劃」的改進（誠實區分已做與計畫）；C2 列自動化測試數量、型別／靜態檢查、實機冒煙、上傳的 bundle 與測過的一致、vitals 狀況、各政策表單已完成 |

寫法提示：先寫完整英文版（審核員讀英文），再為每欄壓縮成 300 字元版；每欄開寫前先確認字數上限。

**審核時程**：官方「通常 7 天內」。審核期間**不要改商店頁大項**、不要重複送審、測試者不要退出。審核結果寄到開發者 email：通過 → Dashboard 的正式版可用；要求繼續測試 → 可能因 opt-in 不足 12 人或參與度不足（`官方`）。

### 常見坑

- 招募不足，14 天到了卻不到 12 人，等於重來。
- 測試者在 Play 有登入多個帳號，opt-in 的帳號與安裝的不是同一個。
- 問卷寫得很漂亮卻與事實不符；Google 看的是參與度與回饋是否真實。
- 把問卷的「改善計畫」寫成已完成。

---

## 8. 階段 5：首次正式版

**目的**：把第一個正式版安全地交到使用者手上。

**前提**：已取得正式版存取權；.aab（新 versionCode）與同一次建置的 mapping.txt 已備妥；版本資訊（每語系 ≤ 500 字元）已寫好。

### AI 要做的事

1. **上傳前再核一次**：versionCode > 任何已上傳版本；權限清單與上一版 diff（新增項要先問使用者）；Data safety／廣告宣告是否因這一版新增 SDK 或資料而需更新（沒有新增就明確寫「不需更新」並附依據，例如 `git diff` 對 `package.json`、`app.json`、原生設定的比對）；.aab 簽章指紋、JS 指紋比對（§9）。
2. 準備版本資訊（用 `<zh-TW>…</zh-TW>`、`<en-US>…</en-US>` 語系標籤，內容貼進 Console；字數檢查）。
3. **規劃國家分批**（見下）。
4. 寫「使用者待辦清單」並在送審前請他確認。

### 請使用者做的事

1. 左側「測試與發布」→「正式版」（Production）→ 右上「建立新版本」（Create new release）。
2. 「應用程式簽署」：沿用 Play App Signing，**不要改**。
3. 上傳 .aab，等待處理出現版本。
4. 「版本名稱」（Release name）保持預設即可；「版本資訊」貼上語系內容。
5. 上傳 **mapping.txt**：.aab 區塊的「去混淆檔案」；找不到就發布後到「App 套件探索工具」處理（位置以畫面為準，截圖給 AI 確認）。
6. 「下一步」→ 檢查頁：**紅色錯誤必須處理；黃色警告截圖給 AI 判斷**。常見黃色：沒有原生偵錯符號（來源專案忽略、不影響上架，`經驗`，需使用者確認字樣）。
7. 左側「發布總覽」（Publishing overview）檢查沒有未完成項目 → 送出審核。**這一步會真的送審，AI 不代按，要使用者明確確認**。
8. （可選）若 Console 有「控管型發布」（Managed publishing）：開啟後審核通過**不會自動上線**，要使用者在發布總覽手動按「發布」。適合要精準控制上線時間；位置與行為以畫面為準（`未查證`）。

### 分階段發布與「首次發布不能分階段」

- **官方**（answer/6346149，2026-12-01 讀）：**分階段發布只適用於「App 更新」，不適用於第一次發布**。所以首次正式版 Console 可能**看不到**分階段欄位，只能 100%。
- 緩衝做法：**用國家／地區分批**。第一輪選你最了解的市場與語言（來源專案：先開主要市場與少數相鄰地區），觀察 2–3 天的 Android vitals 與評論，再追加國家。
- 國家增減規則：官方頁寫「分階段發布開始後不能移除國家」（`官方`）；一般情況下「已開放的國家能否移除」本手冊**未查證**，請把「國家一旦開了就當作拿不回」當保守原則，並以 Console 畫面提示為準；新增國家時 Console 會提示額外需求（例如部分地區有廣告／年齡規定），**不要為了衝覆蓋率硬開**。
- 有廣告時，**歐洲（EEA）、英國、瑞士要等 UMP 同意訊息已在 AdMob 後台發布並用模擬器除錯地區驗證過，再開**（階段 6）。三者不是 EEA 的同義詞：英國與瑞士不在 EEA，Console 要逐國勾選。
- 每次新增國家可能觸發審核；**不要自行送審，先告知使用者**。

### 送審後與審核期間

- 「發布總覽」狀態會顯示審核中；**一般數小時到數天，新 App 可能更久**（來源專案實務、官方頁未逐字確認）。**不要因為等得久重複送審**。
- 結果寄到開發者 email：
  - **通過**：Console 狀態變為已發布／有效（Active）。Play 商店搜尋不一定馬上出現，直接用 `https://play.google.com/store/apps/details?id=<package>` 驗證。
  - **被拒／政策警告**：見階段 8。
- 審核期間**不要改商店頁大項**，也不要再送新版（會打亂審核）；要出新版，等結果。

### 完成判定

Console 顯示正式版「已發布／有效」、最新版本號正確、國家清單與預期相符；使用者用正式連結從 Play 安裝一次（**先移除測試版**）冷啟動確認：歡迎／主流程正常、廣告是正式廣告（**自己不要點自己的廣告**）。

### 常見坑

- 上傳了與測試不同的 .aab（見 §9）。
- mapping.txt 用錯版本。
- 把歐洲加進第一輪國家卻沒驗證 UMP。
- 審核等太久焦慮而重複送審或大改商店頁。

---

## 9. 階段 6：廣告（若有；以 AdMob 為例）

**目的**：廣告上線合規、收益正確歸屬、不被停權。

**前提**：階段 0 已決定含廣告；Data safety、隱私政策、廣告宣告已按階段 2 完成。

### 6.1 AdMob 後台準備（使用者操作，逐步截圖）

AdMob 後台 https://admob.google.com。選單名以畫面為準（官方頁沒有逐步畫面描述的地方標「畫面為準」）。

1. **新增應用程式**：左側「應用程式」→「新增應用程式」（Apps → Add app）→ 平台 Android →「是否已在支援的商店上架？」尚未上架就選「否」（`官方` answer/2773509：可新增未上架 App，名稱自填）。取得 **App ID**（格式 `ca-app-pub-數字~數字`，**波浪號**）。App ID 不是秘密，可貼給 AI。
2. **建立廣告單元**：App 底下建廣告單元（插頁 Interstitial／橫幅等），取得 **廣告單元 ID**（格式 `ca-app-pub-數字/數字`，**斜線**）與發布商 ID（`pub-數字`，`app-ads.txt` 要用）。
3. **登記測試裝置**：「設定」→「測試裝置」（Settings → Test devices）→ 新增：裝置名稱、平台 Android、**廣告 ID**（手機「設定」→「Google」→「廣告」可查，UUID 格式）。生效時間官方兩頁說法不同（15 分鐘內／最久一小時、偶爾 24 小時，`官方` answer/9691433 與 developers.google.com test-ads），**不要當天才登記**。⚠️ 這個「廣告 ID（UUID）」與程式碼用的「測試裝置 ID（32 位英數，來自 logcat）」是**兩個不同的東西**，別搞混。
4. **隱私權與訊息（Privacy & messaging）**：歐洲法規（European regulations）訊息卡片→建立並**發布** GDPR 同意訊息（步驟見 6.3）。
5. **封鎖控制項（Blocking controls）**：把廣告內容分級調成與 App 的內容分級相稱（廣告不得明顯比 App 更成熟）。位置以畫面為準。
6. 美國州法規訊息：可選；未開美國就可延後（`經驗`）。

### 6.2 程式與建置端（AI 做）

- 開發期與內部測試**只用官方測試廣告單元 ID**（官方提供，查 developers.google.com/admob/android/test-ads；**不憑記憶寫 ID**）。`__DEV__`／debug 建置一律強制測試 ID；**正式 ID 還是占位字串時，建置要回退測試 ID 並用自動檢查擋下**（占位字串永不送進 SDK）。
- **點自己的正式廣告會被停權**。測試期間務必用測試廣告或已登記的測試裝置。
- 換正式 ID 時：改設定檔 → 同步原生 manifest 的 `com.google.android.gms.ads.APPLICATION_ID`（缺這條 meta-data，SDK 初始化會直接崩潰 "Missing application ID"）→ 跑檢查腳本確認不是範例 ID／占位／格式錯／發布商段不一致 → 全量測試 → 建置後用 `aapt2 dump xmltree` 確認 meta-data 是新值。
- **建置旗標防線**：任何「廣告測試建置」或「假廣告」旗標，要有**四重防線**：環境變數／`.env*` 檢查為空；bundle 內 grep 標記字串為 0；測試模組只經 `__DEV__` 死分支載入；.aab 內再 grep 一次。上架版本殘留測試旗標＝無收益或更糟。
- 廣告流程要「寧可不出也不擋人」：沒網路／沒載入／SDK 出錯一律直接略過，不阻擋、不重試；頻率限制（開局保護期、兩則間隔）集中一個常數檔；**不要在使用者正在處理重要資訊的時刻出廣告**；不要誘導點擊。
- **若專案是 Expo/RN**：常見套件為 `react-native-google-mobile-ads`（App ID 寫在 `app.json` 的 plugin 設定，鍵名請查套件官方文件，**不憑記憶**）；安裝要連網，先取得使用者同意（見 §9）。SDK 引入後的 R8 keep 規則、權限變化、manifest 同步都要重做 §4.3、§4.4 的檢查。

### 6.3 UMP／GDPR 訊息（EEA、英國、瑞士）

- **依據**：Google EU User Consent Policy 要求對 EEA、英國、瑞士使用者揭露並在法律要求時取得同意；AdMob 要求使用 Google 認證的 CMP（AdMob 內建的 UMP 即是）（`官方`；2024-01-16 起的說法來自搜尋摘要，**整頁原文未讀**）。
- App 端需做：啟動時呼叫 UMP 同意流程；設定頁提供「隱私選項」入口，**只在 UMP 回報需要（`REQUIRED`）時顯示**，離線點擊失敗只出提示、不阻擋；設定頁放「隱私權政策」連結（Play 要求 App 內也要有）。
- 後台建立訊息（使用者做；`官方` answer/10113207，畫面會變）：「隱私權與訊息」→ 歐洲法規卡片「建立」→「選擇應用程式」選你的 App → 語言（預設語言；後台常沒有繁中可選，英文為主）→ 使用者選項（「不同意」按鈕維持畫面預設，**不要為了提高同意率隱藏選項，那是政策風險**）→ 目標選「受 GDPR 約束的國家」（EEA、英國、瑞士；不要選所有地區）→ 訊息名稱（內部用）→ 文字預設 → 隱私權政策網址 → 「發布」（Publish，不是儲存草稿）。**廣告夥伴**：預設即可；日後加中介再補。
- **沒發布訊息時歐洲會怎樣**：官方頁**沒有明說**（只寫沒有需要同意的表單時 callback 會立即呼叫）。可能結果是看不到表單、只得到有限廣告、廣告填充差，且合規缺一環。**不要賭，沒驗證前先不開歐洲國家**。
- **驗證（模擬器；AI／QA 做）**：測試建置帶除錯地區（EEA）旗標，確認：首次啟動出現英文同意表單；同意／不同意都能正常使用 App；同意後重開不會每次都跳；設定頁「隱私選項」可開關、連按只開一個；飛航模式下不卡死；非歐洲建置沒有表單與入口。**測試用的除錯旗標只存在測試建置，不得上架**。
- 通過後才請使用者在 Play Console 加歐洲國家（階段 5 的規則）。

### 6.4 上架後：連結商店與 app-ads.txt

**app-ads.txt**（`官方` AdMob answer/9363762）：
- 前提：App 已在 Google Play 上架，**商店頁要有開發者網站**（Play 商店頁聯絡資訊的網站欄位；改完最久 24 小時被偵測）。
- 檔名 `app-ads.txt`，純文字；內容以 AdMob「應用程式」→「app-ads.txt」→「如何設定 app-ads.txt」給的那一行為準（形如 `google.com, pub-數字, DIRECT, f08c47fec0942fa0` 的格式；**以後台給的為準，不要抄別人的**）。
- **必須在開發者網站的主機根目錄**，例如 `https://<網域>/app-ads.txt`。爬蟲**只取主機名稱（hostname），不取路徑**；檢查 `https` 與 `http`；最多往上找一層子網域；`www.` 與 `m.` 會被略過；允許轉址。放在專案子頁（`/repo/app-ads.txt`）是找不到的。
- 無自架後端時的做法：GitHub 使用者站 repo（名稱 `<帳號>.github.io`）放根目錄檔案，Pages 從主分支根目錄發布，加 `.nojekyll`；Play 商店頁的開發者網站欄位填 `https://<帳號>.github.io/`。**GitHub 官方規則未查證；`github.io` 共用網域是否被 AdMob 接受要上架後用驗證狀態確認，退路是自有網域**。
- 驗證：先用瀏覽器開網址確認看得到內容；最多等 24 小時；AdMob 該 App 那列按「檢查更新」（Check for updates，至少 24 小時後）。

**連結商店頁（「要確認的應用程式」）**（`經驗`）：
1. App 一上架、開始有廣告請求，AdMob 後台會出現「要確認的應用程式」（Apps requiring review／verification，名稱以畫面為準），列出「偵測到某 package 有廣告請求、設定未完成」。
2. 點「完成設定」→ **選「新增至現有 AdMob 應用程式」→ 選你在 6.1 建立的那個 App**。⛔ **不要選建立新 App**：那會產生**新的 App ID**，與程式裡寫死的 App ID 不同，收益與設定分裂（此原因為推論，但選項本身是官方流程）。
3. 「連結至 Google Play」可能顯示**「找不到相符的 Google Play 應用程式」**，「繼續」按鈕灰色。原因：**剛上架、商店資料還沒同步**。處理：返回，**1–3 天後重做**（來源專案實測；官方沒有保證時間）。不要因此新建 App。
4. 連結後才做 `app-ads.txt` 驗證；未連結前廣告投放受限（`官方` answer/2773509 稱 limited ad serving）。

### 完成判定

AdMob App 已連結商店頁；`app-ads.txt` 驗證狀態從「未找到」變為已驗證（數小時到數天）；測試裝置上能看到廣告（**不點**）；歐洲已開則 UMP 驗證記錄在文件。

### 常見坑

- 把測試 ID 帶上正式版（沒收益）；或把正式 ID 帶進開發版（點到被停權）。
- 隱私政策沒更新就上廣告。
- 年齡設定含兒童卻使用一般 AdMob。
- UMP 未發布就開歐洲。

---

## 10. 階段 7：上架後

**目的**：持續維運且不踩政策。

### 7.1 要看的地方（使用者定期看，AI 協助判讀）

- **Android vitals**（左側「品質」→「Android vitals」，Quality → Android vitals）：當機率、ANR 率。Google 的「不良行為門檻」數字（來源專案文件寫使用者層級當機約 1.09%、ANR 約 0.47%）**未查證，以 Console 顯示為準**。有上傳 mapping 才看得懂堆疊。
- **評分與評論**：重複出現的同一種抱怨要處理；可回覆評論（語氣禮貌、不爭辯）。
- **Console「建議採取的行動」／「下次發布前應處理」**：非阻擋的建議（如階段 1 的兩則警告與 R8 建議）。AI 做法：讀 Console 詳細頁（請使用者點進去截圖）、查官方文件、判定「根因在我們還是在框架」、給 A（不處理）／B（再確認）／C（改）選項與風險，**由使用者裁決**，記錄。**不要為了讓警告消失而盲改核心程式碼或規則**。
- **政策通知信**（例如 Play Age Signals API、各國年齡驗證法規）：收到後 AI 的做法——重讀官方頁（日期要寫）、判斷「是否為強制義務、是否適用本 App」、評估對廣告與 Data safety 的影響、寫書面評估與選項，**不要為了整合而整合**。來源專案案例（`經驗`＋`官方`）：Age Signals 官方明寫「Play 不強制使用」；API 資料**不得用於廣告、行銷、剖析、分析**，且不整合就不必改 Data safety；結論是「無強制義務，留書面評估」。法規適用性是法律問題，AI 只提供資料，不給法律意見。
- **AdMob 後台**：填充率、收益有無異常；若年齡設定被後台提示需調整，照提示處理。

### 7.2 後續版本流程

1. 新功能／修正 → 版號 +1（階段 1 規則）→ QA → 建 .aab → **權限 diff 與 Data safety 影響評估**（新增 SDK／權限必須先更新表單）→ 保留 mapping.txt。
2. 推送路徑：「封閉測試 → 正式版」兩步，或直接「正式版分階段」。**封閉測試軌道建議保留**，作為不影響正式版的前置試用場（它對正式版穩定性沒有壞處；結束它也不會加快任何事）。
3. **分階段發布**（更新才可用，`官方` answer/6346149）：建議 20% → 50% → 100%，每階段停留至少 2–3 天且要有足夠安裝數（只有數十人時統計沒有意義，多等）。調整：「正式版」→「版本」分頁→「管理發布」→「更新發布」→ 輸入新百分比 →「確認更新」。**不會自動上升，要手動調**。
4. **暫停發布**：同處「管理發布」→「暫停發布」（Halt rollout）：尚未收到的人停止收到，**已更新的人維持新版**；之後可「繼續發布」並設定百分比。**不能撤回已發出的版本**，修正要發一個更高 versionCode 的新版。
5. 嚴重問題要下架：入口名稱以畫面為準（未查證），下架前先告知使用者。
6. 每個版本：記錄上線日期、版號、基準 commit、雜湊到 `docs/release.md`。

### 7.3 通過後狀態判讀

- Console 顯示「已發布／有效」＝審核通過、正在提供；商店搜尋、AdMob 偵測、`app-ads.txt` 都有同步延遲（數小時到數天）。
- 「審核中」＝等；「需要處理的問題」＝讀信、截原文；「已拒絕」＝階段 8。
- Dashboard 黃色「待處理建議」≠ 阻擋。

---

## 11. 階段 8：被退件時

1. **完整貼出（或請使用者完整截圖）審核意見原文**，不要摘要。
2. AI 說明：被踩到哪一條政策（附官方政策頁連結，AI 要去查，不憑記憶）、為什麼、屬於內容／中繼資料／技術／隱私哪一類。
3. 給修正方案與重送流程：改什麼（文案、表單、程式、版本）、要不要新版本（versionCode +1）、重送入口（Console 通常在「發布總覽」或政策狀態頁，以畫面為準）。
4. **不得為了通過而做不實描述**；若是商標／智財被指，優先改名／換圖示／改文案，不要辯解。
5. 若認為誤判，由使用者透過 Console 的申訴入口提出，AI 協助草擬（誠實、具體、附證據），但不代送。
6. 記錄事件於 `docs/release.md`（日期、原文、結論、修正）。

---

## 12. 附錄 A：AI 協作守則（來源專案的血淚教訓）

給所有參與上架工作的 AI。每一條都對應過真實事故或險些事故。

### A.1 機密與金鑰

1. **不得讀取或印出金鑰密碼、`gradle.properties` 中的值、`.env` 內容、`.jks` 內容**。要確認屬性是否齊全，讓建置去報錯（缺哪項會指出屬性名），不要自己 cat。
2. 不把憑證、金鑰、API token、密碼寫進 git、文件、對話、`eas.json`、commit 訊息。
3. 動到金鑰、簽章、憑證的操作，**先說明後果、取得使用者明確同意再做**；產生金鑰與輸入密碼由使用者自己做。
4. 備份狀態要在文件寫明（備份了幾處、放哪類位置，**不寫路徑以外的秘密**）。

### A.2 網路、安裝與環境（建置盡量離線）

5. **不要亂 `npm install`／`npx <套件>`／下載安裝**。`npx` 找不到本機套件會**自動上網下載並執行**（來源專案真的發生過）。只允許明確授權的指令（例如 jest、tsc、eslint 這類本機已安裝的）；要安裝新相依（例如廣告 SDK），**先取得使用者授權並說明來源與版本**。
6. 建置用 Gradle 時使用離線模式（`--offline`），第一次下載相依需要連網時先請示。
7. 不要為了查資料而存取非官方來源；查政策只用官方網域（support.google.com、developer.android.com、developers.google.com、admob 說明頁）。
8. 不得在專案目錄與自己 scratchpad 子資料夾之外建檔；**禁用 `/tmp` 與 `$TEMP`**（Windows Git Bash 的 `/tmp` 會落在使用者暫存區）；scratchpad 各用子資料夾，**不要用通用檔名**（同名腳本被別的 agent 覆蓋過）。
9. **不碰主機剪貼簿**（`Set-Clipboard`／`Get-Clipboard` 等）：曾有 QA 為了在模擬器輸入中文覆蓋了使用者剪貼簿，無法救回。模擬器輸入改用 adb 廣播輸入法或預建測試資料。

### A.3 Git 規則（共用工作區）

10. **禁止 `git stash`、`git reset`、`git checkout --`、`git commit --amend`、git 底層指令**（`update-index`、`hash-object`、`read-tree` 等）。多個 agent 共用工作區，這些會誤併或覆蓋他人未提交的變更（`--amend` 曾誤併他人 commit）。提交一律 `git commit -- <明確路徑>`，**只提交自己的檔案**。
11. 不得 `git push`、建立 tag、`gh release` 等對外動作，除非使用者明確同意。
12. 不用 prettier 之類會**整檔改格式**的工具（曾整檔重寫造成大 diff）。
13. 在 worktree 工作時，第一步 `git merge --ff-only main`（worktree 常建在落後很多的 origin 基準上）；合併後主對話重跑型別檢查。

### A.4 出版前驗證（這是核心）

14. **最後一筆程式 commit 之後，必須重跑一次全量測試**（單元、型別、靜態檢查）。曾因漏跑，出版前才發現舊斷言失敗。
15. **.aab 內的程式與 QA 驗過的 APK 必須一致**：
    - **Expo/RN**：`unzip -p app.aab base/assets/index.android.bundle | sha256sum` 要等於 QA 通過的 APK 的 `assets/index.android.bundle` 雜湊。**完整 64 位十六進位字串記錄在文件**，不要只寫縮寫。RN 的 JS bundle 在同一份程式碼下可重現（bundle 位元組相同，但 APK 整體雜湊會因 zip 時間戳與簽章而不同，這是正常的）。
    - **原生 Android／Flutter**：可比對的產物指紋（例如 dex 或 `libapp.so`）怎麼取，**請以官方文件為準／未查證**；至少要保證「同一個 commit、同一組設定建兩次」，並記錄基準 commit。
16. 建置基準 commit、versionCode／versionName、檔案大小、SHA-256、簽章指紋、權限清單、targetSdk，一律寫進 `docs/release.md` 版本紀錄。
17. **產物保留 .aab＋mapping.txt**，放**版控之外且跨日保留**的資料夾（例如專案內被 gitignore 的 `.local-builds/<版本>/`），**不要只放在 scratchpad 或暫存區**（會被系統清掉，曾因此重建過一次）。
18. 建置期間若有人進場改版號，建置結果作廢重做（曾發生版號 commit 在建置途中進場）。
19. 測試 APK 建置前清掉殘留的建置目錄；建完保留指紋即可。

### A.5 後台與使用者互動

20. **所有後台操作（Play Console、AdMob、GitHub 設定）一律請使用者做，要求每完成一個畫面就截圖回報**；AI 不憑記憶猜介面、不編造選單名；畫面與文件不符，以畫面為準，並把差異回寫文件。
21. 會產生費用、實際送審、發佈到商店的指令（`eas submit`、「送出審核」「開始發布」）**不在未告知並取得明確同意時執行**。
22. 給使用者的訊息：繁體中文、一步一步、附完成判定；需要使用者決策時，給 2–3 個選項並標明建議與風險，不要丟一大段背景讓他自己猜。
23. 事實性規則都附依據（官方連結或「未查證」）；**不確定就說不確定**，不要把「應該是這樣」寫成規定。

### A.6 文案與智財

24. 發現商標、官方素材、規則書轉載、不實描述（包括「不蒐集資料」「離線」「無廣告」在有 SDK 時）→ **明確指出**，不要因為「應該沒關係」放過；使用者裁決接受風險時，記錄裁決並仍建議低成本措施。
25. 商店文案、App 內「關於」頁、隱私政策三處的免責與資料聲明**必須一致**，改一處同步另兩處。

---

## 13. 附錄 B：可複製的總檢查表

把下列清單貼進專案文件，逐項打勾並記日期。

```text
## 0 開工前
[ ] package name 已書面確認：______（不可改）
[ ] 帳號類型／建立日期：______；是否適用 12人×14天：______（以 Dashboard 為準）
[ ] 目標年齡：______；是否含廣告：______；類別 App/Game：______
[ ] 隱私政策網址已決定且長期穩定：______
[ ] 開發者網站（app-ads.txt 用）：______；聯絡 email（公開）：______
[ ] 商標／智財檢查：名稱、圖示、文案、截圖、規則轉載；使用者裁決已記錄
[ ] 版號規則、金鑰方案、產物保存位置已寫入 docs/release.md

## 1 建置與簽章
[ ] 版號單一真相；三方一致（設定檔／aapt2 badging／output-metadata）；versionCode > 上次
[ ] 上傳金鑰已由使用者產生並備份兩處；PEM 已匯出；指紋已記錄；.gitignore 含 jks/keystore/p12/pem/aab
[ ] R8 開、資源縮減開；release 冷啟動冒煙通過
[ ] aapt2 權限清單已存檔並與上一版 diff；禁用權限 grep=0；新增項已說明來源
[ ] targetSdk 達當期官方門檻（重讀 answer/11926878）
[ ] .aab 簽章指紋＝上傳金鑰指紋（keytool -printcert -jarfile）
[ ] 廣告測試旗標／假廣告殘留 grep=0；環境變數與 .env* 乾淨
[ ] 最後一筆程式 commit 後全量測試已重跑且全綠
[ ] .aab 內程式指紋＝QA 驗過 APK 的指紋（完整雜湊已記錄）
[ ] .aab＋mapping.txt 已放入跨日保留且版控之外的資料夾，並與版本配對命名
[ ] docs/release.md 已寫版本紀錄（基準 commit、大小、SHA-256、指紋、權限）

## 2 Console 建 App 與應用程式內容
[ ] App 已建立（名稱 ≤30、語言、App/Game、免費、Play App Signing 條款）
[ ] 隱私權政策已填（使用者已逐字看過政策頁）
[ ] 廣告宣告（含廣告？）  [ ] App 存取權  [ ] 內容分級（IARC 證明信已留）
[ ] 目標對象和內容（與政策、AdMob、素材一致）
[ ] 資料安全（含 SDK 揭露；預覽已截圖）  [ ] 廣告 ID 宣告
[ ] 政府／金融／健康／新聞等聲明逐項看過
[ ] Dashboard 無紅色待處理項

## 3 商店資訊
[ ] 簡短說明 ≤80；完整說明 ≤4000；名稱 ≤30；免責段在末段且未被截斷
[ ] 圖示 512×512 32位元PNG；主要圖片 1024×500 無alpha；手機截圖 ≥2（建議 ≥4），長邊≤短邊×2.3，無alpha
[ ] 截圖無官方美術；狀態列已用 demo mode 固定；只有一個 Wi-Fi
[ ] 多語系商店頁（如英文）；文案不寫「不蒐集／離線／無廣告」（有 SDK 時）

## 4 測試軌道
[ ] 內部測試：測試者名單、.aab 上傳、Play 安裝成功、冒煙通過
[ ] 封閉測試：Google 群組／名單；opt-in 連結；真人 ≥15（目標）；日期起算：______
[ ] 每 3–4 天確認人數；最後 3 天每天確認；測試者已被告知「不要退出」
[ ] 14 天滿、真人 opt-in ≥12；vitals 無當機
[ ] 問卷答案（每欄 ≤300 字元，誠實，真人回饋）由使用者親自貼上送出
[ ] 審核期間：不改商店頁、測試者不退出、不重複送審

## 5 首次正式版
[ ] 新 .aab（versionCode 新）＋同次建置 mapping.txt
[ ] 版本資訊每語系 ≤500 字元；語系標籤正確
[ ] 發布總覽無未完成項目；紅色錯誤 0；黃色警告已判讀
[ ] 國家第一輪清單已決定（歐洲未驗證 UMP 前不開）
[ ] 使用者明確同意後送審（AI 不代按）
[ ] 上線後：用正式連結安裝實測；記錄上線日期、版號、雜湊

## 6 廣告（若有）
[ ] AdMob App／廣告單元已建；App ID（~）與廣告單元 ID（/）不混用；發布商 ID 已取得
[ ] 測試裝置已登記（提前至少 1 天）；開發期只用測試廣告
[ ] 正式 ID 已換入設定與 manifest；檢查腳本通過；建置後 aapt2 核對
[ ] UMP 訊息已 Published；模擬器除錯地區驗證通過；「隱私選項」入口與政策連結
[ ] Play 商店頁開發者網站已填；app-ads.txt 在主機根目錄且可開
[ ] 上架後 1–3 天：AdMob「要確認的應用程式」→ 新增至現有 App（不新建）→ 連結商店
[ ] app-ads.txt 驗證狀態已確認

## 7 上架後
[ ] Android vitals／評論定期檢查；Console 建議已判讀並裁決
[ ] 政策通知信已評估並留書面紀錄
[ ] 後續版本：版號+1、權限 diff、Data safety 影響、分階段 20→50→100、mapping 上傳
```

---

## 14. 附錄 C：開工前要問使用者的問題清單

AI 開工前**一次問完**（分組、用繁體中文、每題附「為什麼要問」，使用者不確定的標記待查）。

**身分與帳號**
1. Google Play 開發者帳號是「個人」還是「組織」？建立日期大約何時（2023-11-13 之前或之後）？身分驗證是否已完成？（影響能不能直接上正式版；以 Dashboard 為準）
2. 你手上有多少「真人」可以當測試者（親友、社群）？能撐到 12–15 人以上、連續 14 天嗎？打算在哪裡招募？
3. 是否有 AdMob 帳號？付款與稅務資料是否已填？

**App 本身**
4. App 的名稱想叫什麼？有沒有用到別人的商標、遊戲名、角色名？是官方還是非官方（同人／玩家工具）？
5. package name 想用什麼？（反向網域；**上傳後不能改**）你擁有這個網域嗎？
6. 這個 App 是「App」還是「遊戲」？有沒有登入／帳號、內購、訂閱、付費、使用者上傳內容、位置、相機、麥克風、聯絡人？（有就超出本手冊，先查官方）
7. 會不會連網？目前或之後要不要加廣告、分析、當機回報 SDK？
8. 目標年齡？（建議 16 歲以上；若含 12 歲以下會牽涉 Families 政策）
9. 要上哪些語言的商店頁？App 內有哪些介面語言？

**網站與聯絡**
10. 隱私權政策放哪？（沒有自架後端 → GitHub Pages／Google Sites 等靜態頁）誰負責維護？
11. 有沒有開發者網站網域（AdMob 的 app-ads.txt 用）？沒有的話要用 GitHub 使用者站 repo 或自買網域嗎？
12. 公開的聯絡 email 要用哪一個？（Play 商店頁會公開；建議專用信箱）

**簽章與金鑰**
13. 上傳金鑰要存在哪裡？（版控之外）有哪兩處備份？願意自己在終端機輸入密碼嗎？
14. 要用本機建置還是 EAS Build？（若 EAS：金鑰是否由 EAS 代管、`eas submit` 是否同意由 AI 執行〔會真的上傳〕）

**發布策略**
15. 第一輪要開放哪些國家？要不要含歐盟／英國／瑞士？（有廣告時需先做 UMP 並驗證）
16. 是否接受第一版就上正式版（沒有分階段，用國家分批當緩衝）？
17. 版號想怎麼編？（預設：versionName 語意化、versionCode 每次上傳 +1）
18. 商標與規則書文字：若有引用，你接受的風險範圍與要採取的措施？（記錄裁決）

**協作與權限**
19. 允許 AI 連網下載的範圍（npm install、Gradle 相依下載）？預設是**不允許**，需要時 AI 會先請示。
20. 誰負責哪一段：AI 只做建置、文件、素材與檢查；**Play Console 與 AdMob 後台都由你點**，每個畫面請截圖回報。這樣可以嗎？
21. 預計的上架時程？（封閉測試 14 天＋審核，保守估計 3–4 週）

---

## 15. 附錄 D：來源與未查證清單

### D.1 已查證的官方來源（2026-12-01 前後讀取；實際內容以你開啟的頁面為準，連結失效請回報）

| 主題 | 網址 | 狀態 |
| --- | --- | --- |
| 新個人帳號 12 人 × 14 天 | https://support.google.com/googleplay/android-developer/answer/14151465 | 已讀（2026-12-01） |
| 目標 API 等級 | https://support.google.com/googleplay/android-developer/answer/11926878 | 已讀（2026-12-01） |
| 分階段發布、暫停、國家 | https://support.google.com/googleplay/android-developer/answer/6346149 | 已讀（2026-12-01） |
| Play App Signing、重設上傳金鑰 | https://support.google.com/googleplay/android-developer/answer/9842756 | 已讀（2026-12-01） |
| versionCode 規則與上限 2100000000 | https://developer.android.com/studio/publish/versioning | 已讀（2026-12-01） |
| 內部／封閉／開放測試、名單上限 | https://support.google.com/googleplay/android-developer/answer/9845334 | 來源專案 2026-11-05 已讀 |
| 建立 App、商店文字上限 | https://support.google.com/googleplay/android-developer/answer/9859152 | 來源專案 2026-11-05 已讀 |
| 應用程式內容各項宣告與位置 | https://support.google.com/googleplay/android-developer/answer/9859455 | 來源專案 2026-11-05 已讀 |
| 目標對象與內容、兒童 | https://support.google.com/googleplay/android-developer/answer/9867159 | 來源專案 2026-11-05 已讀 |
| 內容分級概述 | https://support.google.com/googleplay/android-developer/answer/9898843 | 來源專案 2026-11-05 已讀（逐題文字未讀） |
| Data safety | https://support.google.com/googleplay/android-developer/answer/10787469 | 來源專案 2026-11-03 已讀 |
| 商店圖片規格 | https://support.google.com/googleplay/android-developer/answer/9866151 | 來源專案 2026-11-25 更新讀取 |
| 廣告 ID | https://support.google.com/googleplay/android-developer/answer/6048248 | 來源專案已讀（Console 選項細節頁面未涵蓋） |
| Deceptive Behavior 政策 | https://support.google.com/googleplay/android-developer/answer/17006354 | 來源專案 2026-11-25 已讀 |
| 使用者資料政策（App 內隱私連結） | https://support.google.com/googleplay/android-developer/answer/10144311 | 僅由他人提供，未另讀 |
| 啟用 R8 與資源縮減 | https://developer.android.com/topic/performance/app-optimization/enable-app-optimization | 來源專案 2026-12-01 已讀 |
| Android vitals：DEX 程式碼最佳化門檻 | https://developer.android.com/topic/performance/vitals/code-optimization 與 https://developer.android.com/google/play/vitals | 來源專案 2026-12-01 已讀 |
| Android 15／16 行為變更（edge-to-edge、大螢幕） | https://developer.android.com/about/versions/15/behavior-changes-15 、 https://developer.android.com/about/versions/16/behavior-changes-16 | 來源專案 2026-11-23 已讀 |
| Play In-App Updates（Data safety 註記） | https://developer.android.com/guide/playcore/in-app-updates | 來源專案 2026-11-11 已讀 |
| Play Age Signals API 與區域法規 | https://developer.android.com/google/play/age-signals/overview 、 https://developer.android.com/distribute/age-appropriate-experiences/regional-protections 、 https://support.google.com/googleplay/android-developer/answer/16585319 | 來源專案 2026-11-26 已讀 |
| AdMob：新增 App／未上架 App | https://support.google.com/admob/answer/2773509 | 來源專案已讀 |
| AdMob：測試裝置 | https://support.google.com/admob/answer/9691433 與 https://developers.google.com/admob/android/test-ads | 來源專案已讀 |
| AdMob：app-ads.txt | https://support.google.com/admob/answer/9363762 | 來源專案已讀 |
| AdMob：GDPR 訊息建立 | https://support.google.com/admob/answer/10113207 | 來源專案已讀 |
| AdMob：廣告夥伴 | https://support.google.com/admob/answer/10113004 | 來源專案已讀（未回答無訊息時的歐洲廣告行為） |
| UMP（Android） | https://developers.google.com/admob/android/privacy | 來源專案已讀 |
| AdMob SDK 的 Play 資料揭露指引 | https://developers.google.com/admob/android/privacy/play-data-disclosure | 來源專案已讀（SDK 25.5.0 版本；升級要重查） |
| AdMob 定向與年齡處理 | https://developers.google.com/admob/android/targeting | 來源專案 2026-11-26 已讀 |

### D.2 標「未查證」的項目彙整（動手前請先查官方）

1. 曾建過草稿 App 但從未上傳：舊 package 是否可刪、是否仍被占用。
2. 組織帳號是否適用「12 人 × 14 天」；其他帳號類型的測試要求。
3. EAS：`autoIncrement`／`appVersionSource` 細節、keystore 代管與備份、`eas submit` 的實際行為與費用。
4. `expo-build-properties` 等 Expo 設定選項的確切鍵名（資源縮減、minify）；`react-native-google-mobile-ads` 的 plugin 鍵名。
5. Flutter 的版號欄位、R8／資源縮減設定細節；原生 Android／Flutter 可比對的產物指紋取法。
6. 模擬器 demo mode 的 adb 指令細節。
7. 版本資訊每語系 500 字元、正式版存取權問卷每欄 300 字元：來自 Console 實測，官方頁無逐字說明。
8. 新 App 的正式版審核時長（官方只寫了正式版存取權審核「通常 7 天內」）。
9. 審核期間改商店頁是否重新計時（經驗說法）。
10. 「控管型發布」（Managed publishing）的確切位置與行為。
11. Android vitals 的「不良行為門檻」確切數字、下架入口名稱。
12. 7／10 吋平板截圖是否強制。
13. 「已開放的國家能否移除」的一般規則（官方只明寫分階段發布開始後不能移除）。
14. 重設上傳金鑰需要多久（官方頁未寫）。
15. GitHub 使用者站 repo 的官方規則；`github.io` 共用網域是否被 AdMob 接受。
16. 未發布 UMP 訊息時歐洲廣告的實際行為；2024-01-16 認證 CMP 要求的整頁原文（只見搜尋摘要）。
17. Play 對「多帳號」的確切政策條文。
18. 開發者帳號註冊費用與組織帳號需求（本手冊未涵蓋）。
19. 內購、訂閱、Families、金融／健康類、帳號刪除網址等一切本手冊範圍外的議題。

### D.3 本手冊的維護

- 每次完成一個新 App 的上架，AI 要回頭更新：被證實過時的規則、Console 畫面變動、新的坑；並把更新日期寫在檔頭。
- 修改本手冊時，不要加入任何特定專案的名稱、package、AdMob ID、發布商 ID、金鑰指紋、使用者 email 或網址。
