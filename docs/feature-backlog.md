# 功能 Backlog 評估（歷史上的今天 / On This Day）

> 撰寫：系統分析（AI）｜查證日期：2026-12-02｜適用基準：0.10.2-5（`main` @ 60d7bfa）
> 本檔是新功能點子的單一追蹤來源。每項的「狀態」欄日後由開發者更新（未開始 → 規格中 → 開發中 → QA → 已上線 / 擱置）。
> 相關文件：[ANALYSIS.md](../ANALYSIS.md)（技術決策）、[release.md](release.md)（上架決策、Data safety、IARC）。

## 摘要

1. **資料來源仍然可用，近期沒有棄用時程。** 目前使用的 `https://{zh,en}.wikipedia.org/api/rest_v1/feed/onthisday/{type}/{MM}/{DD}`，2026-12-02 實測 `events`、`births`、`deaths`、`holidays`、`selected`、`all` 六種 type 在 zh、en 兩個語系都正常回傳資料。真正進入淘汰程序的是 **api.wikimedia.org**：其 Feed／Core API 自 2026-07 起逐步淘汰，官方對照表把 `feed/v1/.../onthisday` 的「等價端點」直接指向我們正在用的 `rest_v1` 路徑。RESTBase 底層技術本身從 2019 年起就在淘汰中，各端點分批搬遷或移除（例如 `/page/related` 在 2025-02 移除；onthisday 已在 2023-06 搬到 wikifeeds 服務，對外網址不變，比對結果「No diffs」）。風險等級：中低，持續追蹤即可。
2. **2026 年起 Wikimedia 開始強制 API 速率限制。** 帶合規 User-Agent 的未登入請求為 **200 次／分鐘**；沒有可識別資訊（只有 IP）的請求僅 **10 次／分鐘**。App 目前的 `UserAgentInterceptor` 已經合規。新功能如果要額外呼叫 API（摘要、Wikidata、Commons），一律採「按需呼叫、在 App 端快取、併發 ≤3、遵守 `Retry-After`」。
3. **API 能直接支撐的點子**（不需新增端點，或只需本來就有的欄位）：分類（3a）、N 年前（3b）、猜年份 Widget（1）、分享卡（2）、收藏（8）、世紀分布（9）、延伸閱讀摘要（13 的替代方案）。**需要額外 API 才能做的**：生日那天（4，需年份條目）、溫和模式／主題頻道（5、6，需 Wikidata）、配圖（10，需 Commons 授權資訊）、地圖（11，需 Wikidata P625）。
4. **查證時發現的現有資料品質問題**（與新功能無關，但建議優先處理，詳見〈出乎意料的發現〉）：
   - zh 版 feed 的 `pages[0]` 幾乎都是「年份條目」（例如 `1988年`），目前 App 的「來源」連結因此指向年份頁，而不是事件本身的條目。
   - zh 版 feed 的 `text` 有時會漏掉文字（例如「·布托正式就任巴基斯坦總理」漏了「貝娜齊爾」，節日「：国庆节」漏了「老撾」）。
   - 西元前的年份 API 以負數表示（例如 `-44`），Widget 目前會顯示成「【-44】」。
5. **建議路線圖**：正式版後第 1 次更新做「資料品質修正＋N 年前／西元前＋分享卡＋收藏＋延伸閱讀」；第 2 次做「分類＋猜年份 Widget＋每日推播＋朗讀」；第 3 次做「生日那天＋溫和模式 v1＋世紀分布」。配圖、地圖、主題頻道、Gemini Nano、Wear OS 列為 P3 長期觀察。雲端 LLM、「那年今日」相簿不做。

---

## 各項結論一覽

工時單位為「人天」，以一位熟悉本專案的 Android 工程師估算，含單元測試與模擬器 QA，不含 Play 審查等待時間。

| # | 功能 | API 支援 | 額外 API 呼叫 | Play Console 影響 | 工時 | 優先 | 狀態 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | 歷史猜年份 Widget | 完全支援 | 無 | 無 | 4–6 | P2 | 未開始 |
| 2 | 精美分享卡片（純文字版） | 完全支援 | 無（可選用 Attribution API） | 無（不需權限） | 2–3 | P1 | 未開始 |
| 3a | 出生／逝世／節日／精選分類 | 完全支援（zh 節日與精選每天約 5 則） | 每天每語系多 4 個 type | 無 | 3–5 | P2 | 未開始 |
| 3b | 「N 年前」＋西元前顯示 | 完全支援 | 無 | 無 | 1–1.5 | P1 | 未開始 |
| 4 | 你出生那天的歷史 | 部分支援（feed 只有月日；需加查年份條目） | `action=parse` 年份條目 1 次／查詢 | 可能影響 Data safety（見該節） | 4–6 | P2 | 未開始 |
| 5 | 溫和模式 | 部分支援（API 沒有分類標籤） | v1 不需要；v2 需 Wikidata P31 | 無 | v1：2–3；v2：+4 | P2（v1） | 未開始 |
| 6 | 主題頻道 | 部分支援（有 `description`、`wikibase_item`，沒有類別） | Wikidata P31／P106 | 無 | 6–10 | P3 | 未開始 |
| 7 | 每日一則推播 | 不需 API | 無 | 新增 `POST_NOTIFICATIONS` 權限；不需申報表單 | 2–3 | P2 | 未開始 |
| 8 | 收藏與歷史筆記本 | 完全支援 | 無 | 無（只存在本機） | 3–4 | P1 | 未開始 |
| 9 | 世紀分布圖／時間軸 | 完全支援 | 無 | 無 | 2–3 | P3 | 未開始 |
| 10 | 配圖 Widget | 部分支援（en 覆蓋率高；zh 要略過年份頁） | 下載圖片＋Commons 授權資訊 | **IARC 需重填**（現行「只有文字」原則失效） | 6–9 | P3 | 未開始 |
| 11 | 事件地圖 | 部分支援（座標常是國家中心點） | Wikidata P625＋地圖圖磚 | 地圖 SDK 可能影響 Data safety | 8–12 | P3／暫不做 | 未開始 |
| 12 | 語音朗讀 | 不需 API | 無 | 無 | 1–2 | P2 | 未開始 |
| 13 | AI 白話解說 | 替代方案（摘要）完全支援 | 摘要：大多不需（feed 已含 `extract`） | 雲端 LLM 會影響 Data safety＋需自建後端 | 延伸閱讀：1–2；Nano：5–8 | 延伸閱讀 P1；Nano P3；雲端不做 | 未開始 |
| 14 | Wear OS 動態磚 | 完全支援（同一個 feed） | 無（或由手機同步） | 新增 Wear 外型、截圖、審查 | 6–10 | P3 | 未開始 |
| — | 「那年今日」相簿回顧 | 與 API 無關 | — | 相片權限政策 | — | 不做 | — |

---

## 共通前提與查證基準

### A. 端點與實際回傳結構（2026-12-02 實測）

- 單一 type：`GET https://{zh|en}.wikipedia.org/api/rest_v1/feed/onthisday/{type}/{MM}/{DD}`，type ∈ `events`、`births`、`deaths`、`holidays`、`selected`、`all`。
- 每個 entry 包含 `text`、`pages[]`，以及 `year`（**`holidays` 沒有 `year`**）。
- `pages[]` 的每個 page 物件實際含有的鍵（en `selected/12/02` 第一筆，原樣列出）：
  `type, title, displaytitle, namespace, wikibase_item, titles, pageid, thumbnail, originalimage, lang, dir, revision, tid, timestamp, description, description_source, coordinates, content_urls, extract, extract_html, normalizedtitle`
  - `thumbnail`、`originalimage`、`coordinates` 只在條目有圖或有座標時出現。
  - 範例：`"coordinates":{"lat":37.7777,"lon":-122.2271}`（Ghost Ship warehouse fire）。
  - 範例：`"thumbnail": { "source": "https://thumb.wikimedia.org/wikipedia/commons/thumb/7/79/2025_Belgrade_stampede_CCTV_4.webm/330px-…", "width": 330, "height": 154 }`。注意縮圖主機目前是 `thumb.wikimedia.org`，而且來源可能是影片檔（`.webm`）的截圖。
- 西元前的年份以**負整數**表示：en `events/03/15` 實測 `"year": -44`（凱撒遇刺）、`-200`、`-474`；zh `events/03/15` 實測 `"year": -44`，`pages` 連到 `前44年`。不存在西元 0 年。
- zh 版 `pages[0]` 幾乎都是年份條目：`events/03/15` 看得到的 16 則全部如此；`selected/12/02` 的 5 則也是（`1988年`、`1942年`…）。en 版的 `pages[0]` 則是事件主體條目。
- 回應很大。下列是 WebFetch 轉換後的字元數，可當作未壓縮 JSON 大小的粗估：

  | 端點 | 字元數（約） |
  | --- | --- |
  | en `all/12/02` | 1,693,000 |
  | en `events/12/02` | 521,000 |
  | en `events/03/15` | 427,000 |
  | zh `births/12/02` | 490,000 |
  | zh `events/12/02` | 332,000 |
  | zh `deaths/12/02` | 260,000 |
  | zh `events/03/15` | 193,000 |

  傳輸時有 gzip，實際流量大約是上表的 1/4～1/6。但 Moshi 解析時的記憶體用量與 Worker 執行時間都和原始大小成正比。
- 各 type 筆數抽樣（12/02）：zh `holidays` 5 則、en `holidays` 17 則；zh `selected` 5 則。`events`、`births`、`deaths` 每天在 zh 約數十則，en 約 100 則以上（回應太大，WebFetch 被截斷，沒有取得完整筆數）。

### B. 棄用與遷移狀態

| 項目 | 狀態（2026-12-02） | 對本 App 的意義 |
| --- | --- | --- |
| `{wiki}/api/rest_v1/feed/onthisday/...` | 可用；沒有公告移除日。Wikitech 的 API Portal 淘汰頁把它列為 api.wikimedia.org feed 的「Equivalent endpoint」 | 維持現狀 |
| `api.wikimedia.org/feed/v1/wikipedia/{lang}/onthisday/...` | 今天仍回傳資料，但 api.wikimedia.org 的端點自 2026-07 起「gradual deprecation」，2027-06 前陸續停用 | **不要**改用這個網址 |
| RESTBase（rest_v1 的底層技術） | 2019 年決定淘汰，各端點分批搬遷或移除（2025-02 移除 `/page/related`；Parsoid HTML 改走 `/w/rest.php/v1/page/{title}/html`） | onthisday 已在 2023-06 搬到 wikifeeds（Phabricator T336761 已 Resolved；比對「No diffs」），對外路徑沒變。長期仍可能改走 `rest.php`，需追蹤 |
| `rest_v1/page/summary/{title}` | 可用；官方把它列為 Core API「page description」的對應端點 | 可以用於 #13 延伸閱讀 |
| 速率限制 | 2026-03 起分階段強制。合規 User-Agent 的未登入請求 200 次／分；只有 IP 的請求 10 次／分；超過回 429＋`Retry-After`；建議併發 ≤3 | 現有 UA 已合規；新功能必須遵守 |
| Attribution API | `/w/rest.php/attribution/v0-beta/pages/{title}/signals`，2026-04 進入 beta，原預計 2026-09 推出 v1；beta 期間「隨時可能變更」 | #2、#10 姓名標示可參考，但**不可當必要相依** |

**因應**：(1) base URL 集中在 `NetworkModule`（已經是這樣）；(2) 每次發版前用 `curl` 冒煙測試 6 種 type 與 `page/summary`；(3) 訂閱 wikitech-l 與 Tech News；(4) 快取窗口（35 天）本身就能撐過短暫中斷。

### C. 共通的 Wikimedia 規範

- User-Agent：`OnThisDayWidget/{ver} (https://github.com/felixfu007/timeLine; contact: felixfu007@gmail.com) OkHttp` 符合 `<client>/<version> (<contact>) <library>` 格式。release.md 的公開聯絡信箱是 `afuworkshop007@gmail.com`，可考慮統一（不在本次範圍）。
- 所有新增的外部呼叫（Wikidata、Commons、`page/summary`、年份條目）都要經過同一個 OkHttpClient，才會帶到同一個 UA。
- 文字授權：維基百科文字為 CC BY-SA 4.0。Attribution API 實測回傳 `"CC BY-SA 4.0"`，網址為 `https://creativecommons.org/licenses/by-sa/4.0/deed.zh`。重複使用時必須：標示來源條目（標題＋連結）、標示授權並附連結、標示是否修改過。衍生作品（例如分享卡圖片）要以相同授權釋出。
- 商標：不要使用 Wikipedia 拼圖標誌或字樣當作品牌（release.md 已有決策）。分享卡上可以用文字寫「資料來源：維基百科」。

---

## 1. 歷史猜年份 Widget

狀態：未開始｜優先：**P2**｜工時：4–6 人天

- **API 支援：完全支援。** `events`／`selected` 的每個 entry 都有 `year`（整數，西元前為負）。4 個選項中的 3 個干擾項可以在本機產生（例如 ±10～±150 年，並且依世紀調整間距），不需要額外 API。
- **限制與資料清洗**：
  - 題目文字不能洩漏答案。zh 版的 `pages[0]` 是 `NNNN年`，**絕對不能顯示**；`text` 內如果含有和答案相同的 4 位數年份，要排除這一題（births／deaths 的 text 常帶「（1968年出生）」，所以只從 `events`／`selected` 出題）。
  - `holidays` 沒有年份，不能用來出題。
  - 西元前的題目，選項也要用「前 44 年／44 BC」格式（與 #3b 共用格式化函式）。
- **技術做法**：Glance 的 `actionRunCallback` 處理點按 → 以 per-widget 狀態（DataStore 或 `widget_state` 表擴欄）記錄題目、作答結果與連勝天數 → `update()` 重繪。每天 1 題，在既有的每日排程中換題，**不能**依賴輪播 Worker 的高頻更新。
- **快取**：直接用 Room 現有的事件。不另外呼叫網路。
- **速率限制／UA**：沒有影響。
- **Play Console**：沒有新權限，Data safety 不變（連勝紀錄只存在本機）。IARC：屬於益智互動，不涉及賭博或獎勵，原本的答案不變。
- **風險**：(1) Glance 互動 callback 在部分廠商的 launcher 上反應延遲，需要實機測試，而且要測 App 在背景時的情況（參考既往的實機測試經驗）；(2) 4×2 的空間放 4 個按鈕＋題目很擠，可能需要 4×3 版面；(3) 連勝跨日計算要處理時區與裝置時間被調整的情況。

## 2. 精美分享卡片

狀態：未開始｜優先：**P1**（純文字版）｜工時：2–3 人天（含圖片版另 +2，依 #10 決策）

- **API 支援：完全支援。** 卡片需要的 `year`、`text`、來源條目 `title`、`content_urls.desktop.page` 都已經在 feed 裡。
- **CC BY-SA 姓名標示規格**（卡片底部固定區塊，不可被使用者關閉）：
  - 「資料來源：維基百科〈{條目標題}〉」＋短網址或完整網址。
  - 「文字依 CC BY-SA 4.0 授權」。
  - 若有改寫或截斷文字，加註「已節錄」。
  - 分享的 `Intent.EXTRA_TEXT` 也附上條目網址。
  - 卡片圖片本身屬於衍生作品，同樣是 CC BY-SA 4.0，這點不影響使用者分享。
  - 條目必須選**事件主體條目**，不能用 zh 版的年份條目（見〈出乎意料的發現〉第 1 點）。
  - 可選做法：呼叫 Attribution API 取得正式的授權字串。但它還在 beta，所以要寫死備援字串。
- **技術做法**：Compose 畫面離屏繪製成 Bitmap，存到 `cacheDir`，再用 `FileProvider` 的 content URI 加上 `ACTION_SEND` 交給 Android Sharesheet。
- **快取**：不需要。
- **速率限制／UA**：沒有影響（除非採用 Attribution API，則每次分享多 1 次呼叫，且要快取 30 天）。
- **Play Console**：不需要任何權限（不需要儲存權限）。使用者主動透過系統分享表單分享，不算開發者蒐集資料，Data safety 不變。純文字卡片不影響 IARC。若卡片含縮圖，則適用 #10 的分析。
- **風險**：文字很長時的排版（需要定義字數上限與自動縮字規則）；zh 文字漏字的問題會被放大到圖片上。

## 3a. 出生／逝世／節日／精選分類

狀態：未開始｜優先：**P2**｜工時：3–5 人天

- **API 支援：完全支援，但 zh 資料量不對稱。**
  - zh `holidays/12/02` 只有 5 則：`廢除奴隸制國際日`、`阿联酋：国庆节`、`：国庆节`、`古巴：军人节`、`中国：全國交通安全日`，而且第 3 則漏掉了「老撾」。
  - en `holidays/12/02` 有 17 則，其中 12 則是 `Christian feast day: …`。
  - zh `selected` 每天約 5 則。
  - births／deaths 每天各數十則。
  - holidays **沒有 `year`**，因此不能參與「N 年前」、猜年份、世紀分布。
- **額外呼叫**：每個（日期、語系）從 1 個 type 增加到 5 個（不建議用 `all`：en 一天約 1.7 MB，而且官方紀錄提到 wikifeeds 實作的 `all` 需要等多個子請求，延遲較高）。
  - **快取策略要改**：目前首次啟動會預載整月（31 天 × 2 語系 = 62 次請求）。如果 5 個 type 都整月預載，會變成 310 次請求，未壓縮資料可能超過 100 MB，違反「低電耗」原則。
  - 建議：`events` 維持整月預載；其他 type **只預載今天起 7 天**，再加上使用者切換分類時才按需抓取。Worker 要序列化請求或把併發控制在 ≤3，遇到 429 時依 `Retry-After` 退避。
- **Schema**：`history_event` 已經有閒置的 `categoryTag` 欄位，可以直接放 type（`events`／`births`／`deaths`／`holidays`／`selected`）。節日的 `year` 欄位目前是 `Int` 非空，`year ?: 0` 會把節日存成「0 年」，需要改成 nullable 或另開旗標，屬於 Room migration。
- **速率限制**：請求數最多變 5 倍，但每台裝置每天仍遠低於 200 次／分的上限。
- **Play Console**：沒有影響。births／deaths 只是人名與職業，不影響 IARC 的暴力或受管制物品答案（原本就已申報文字提及）。
- **風險**：zh 節日資料稀少，UI 必須能處理空清單；en 節日以宗教紀念日為主，在地化價值有限，可考慮在 en 隱藏 `Christian feast day` 或折疊顯示。

## 3b. 「N 年前」標示（含西元前）

狀態：未開始｜優先：**P1**｜工時：1–1.5 人天

- **API 支援：完全支援。** `year` 是帶正負號的整數，西元前為負（實測 `-44`、`-200`、`-474`）。
- **規格**：
  - 顯示格式：正數 → 「1969 年」／「1969」；負數 → zh「前 44 年」（或「公元前 44 年」，擇一並寫入字串資源），en「44 BC」。
  - N 年前：`year > 0` 時 N = 今年 − year；`year < 0` 時 N = 今年 − year − 1（因為沒有西元 0 年；以 2026 年為例，-44 對應 2069 年前）。N = 0 顯示「今年」。
  - 同時修正現況：Widget 目前顯示「【-44】」（`HistoryWidget.kt` 的 `"【${event.year}】..."`），列表與詳情頁也是直接輸出整數。`YearTypography` 用 `year.toString()` 找數字的位置，改用新格式後要同步調整。
  - `holidays`（以及 `year == 0` 的資料）不顯示 N 年前。
- **額外 API**：無。**Play Console**：無。
- **風險**：極低。需要單元測試覆蓋負數、0、今年、未來年份（資料錯誤時）。

## 4. 你出生那天的歷史

狀態：未開始｜優先：**P2**｜工時：4–6 人天

- **API 支援：部分支援。**
  - On This Day feed **只接受月／日**，所以「生日那天」有兩種意思：
    - **(a)「你生日（月日）在歷史上」**：任何年份的 12/02 → 現有 API 完全支援，只要能查任意月日（目前的資料層已經是 `{MM}/{DD}` 參數）。
    - **(b)「你出生那一天（年＋月＋日）世界上發生什麼」**：feed 沒有年份參數；用 `year == 出生年` 過濾 feed 通常是 0 筆。
  - (b) 的可行替代：**年份條目**。
    - zh `1990年`：`大事记` 底下有 `1月`～`12月` 子節，每行以 `[[12月2日]]——…` 開頭（實測 12 月共 8 則，12/2 有「第一次全德选举…」）；`出生` 有分月子節；`逝世` **沒有**分月子節。
    - en `1990`：`Events` 有分月子節，每行以 `[[December 2]]` 開頭（12 月共 24 則，分布在 16 天，12/2 有德國聯邦選舉、貝南人民共和國解散）；`Births and deaths` 沒有拆節。
    - 取得方式：`GET https://{zh|en}.wikipedia.org/w/api.php?action=parse&page={年份條目}&prop=wikitext&section={月份節編號}&format=json&formatversion=2`。節編號需要先用 `prop=sections` 查（zh 和 en 的編號不同，而且「1月」在 zh 出現兩次，anchor 分別是 `1月`、`1月_2`）。
    - 需要自己解析 wikitext（連結 `[[A|B]]`、模板、巢狀清單 `**`），比 feed 脆弱很多。只有一部分年份條目逐日寫得完整，早期年份或 zh 冷門年份可能是空的。
  - Wikidata SPARQL（以 P585 日期查詢）**不建議**用在 App 端：WDQS 是給研究與工具用的，查詢慢，用在大量使用者的用戶端會很快撞到限制。
- **規格建議**：v1 只做 (a)（日期選擇器 → 任意月日查詢，結果快取 35 天）；v2 再加 (b)，以「該年 {月} 的大事」呈現，當天沒有資料時退回顯示整個月。
- **快取**：年份條目一年只會小幅變動，解析結果以（語系、年、月）為 key 快取 30 天。
- **速率限制**：每次查詢 1～2 次呼叫（sections＋wikitext），沒有影響。
- **Play Console／隱私**：
  - (a) 只送出月日，和現行行為一樣，不影響 Data safety。
  - (b) 會把「1990年」條目名送給 Wikimedia。請求本身不包含「這是生日」的語意，開發者也拿不到資料，我判斷不構成開發者的「資料蒐集」。但為了保守，建議：生日只存在本機 DataStore、不寫入記錄檔、隱私權政策加一句「查詢特定年份時，會向維基媒體請求該年份的公開條目」。
  - 不需要權限。目標年齡 16+，不涉及兒童資料。
- **風險**：wikitext 格式不一致（zh 用全形破折號「——」、en 用「–」或巢狀清單）；年份條目可能被編輯者改版。

## 5. 溫和模式（過濾戰爭、屠殺等）

狀態：未開始｜優先：**P2**（v1 關鍵字版）｜工時：v1 2–3 人天；v2（Wikidata）再 +4 人天

- **API 支援：部分支援。** feed **沒有任何分類、標籤或敏感度欄位**。可以利用的訊號：
  1. `text` 關鍵字。
  2. 各 page 的 `description`（例如 en `"Psychoactive drug from the cannabis plant"`、zh `"巴基斯坦（第11任）总理 女政治家"`）。
  3. 各 page 的 `wikibase_item`（QID，en／zh 都有）→ Wikidata `P31`（instance of）。
- **抽樣（12/02 首頁區段）**：
  - en：10 則中 2 則含暴力字詞（San Bernardino `attack`、Escobar `killed`），若把 `die` 算進去則有 3 則。
  - zh：15 則中 1 則（`槍戰`），另 1 則含「喪生」但不在字表裡。
  - 也就是說，關鍵字法**少抓（false negative）明顯**，例如 Ghost Ship 火災 36 人死亡，文字是「Thirty-six people die in a fire」。
- **Wikidata P31 驗證（SPARQL，10 個 QID）**：暴力事件的分類很清楚，例如 `Christchurch mosque shootings` → `mass murder; terrorist attack; livestreamed crime`、`assassination of Julius Caesar` → `conspiracy; political murder; assassination; stabbing attack`、`Battle of Austerlitz` → `battle`。但人物是 `human`，需要看文意，例如「布托遇刺」的事件文字掛在人物條目上，P31 抓不到。
- **方案**：
  - v1：zh／en 各一份關鍵字表（戰、戰役、屠殺、襲擊、恐攻、爆炸、遇刺、槍擊、空難、罹難、喪生…；war、battle、massacre、attack、bombing、explosion、assassinat*、shooting、killed、die(s)…），在本機過濾，加上「反向白名單」避免誤判（例如「冷戰結束」「星際大戰上映」「戰隊」）。
  - v2：抓取時對**非年份頁**的 QID 做批次查詢（`https://www.wikidata.org/w/api.php?action=wbgetentities&ids=Q1|Q2|…&props=claims`，每次最多 50 個），比對 P31 黑名單。**注意**：`props=claims` 的回應很大（單一人物 Q34413 約 31 萬字元），所以只能挑非人物 QID，或改用 `action=wbgetclaims&entity=Q…&property=P31` 逐筆查詢。結果依 QID 快取 90 天（P31 很少變動）。
- **UI 文案**：必須寫「減少」而不是「保證不出現」。設定頁註明「依關鍵字自動判斷，可能有遺漏或誤判」。
- **速率限制**：v1 沒有影響；v2 每天每語系約數十次 Wikidata 呼叫，需要節流與快取。
- **Play Console**：Data safety 不變。IARC **不能**因此改答案，因為預設仍可能顯示暴力文字。
- **風險**：zh 的簡繁混用（API 回傳文字有簡有繁）導致關鍵字要兩套字形；誤刪合理的歷史教育內容；使用者期待落差。

## 6. 主題頻道（科學、太空、藝術、體育）

狀態：未開始｜優先：**P3**｜工時：6–10 人天

- **API 支援：部分支援。** page 有 `description`（短描述，en 約 1 句、zh 有時只是名詞組）與 `wikibase_item`，**沒有**維基分類（category）。分類（`action=query&prop=categories`）雜訊太多，不建議使用。
- **可行的分類訊號**：
  - 人物：Wikidata `P106`（occupation，例如 astronaut、painter、athlete）。
  - 事件／物件：Wikidata `P31`（例如 `human spaceflight`（Apollo 11）、`atomic pile`（Chicago Pile-1））。
  - `description` 關鍵字當作補充。
  - 需要維護一份「QID → 頻道」對照表，至少需要依 `P279` 往上一層到兩層，否則覆蓋不到子類別。
- **額外呼叫與成本**：每天每語系約 50～150 個非年份 QID → 以 `wbgetclaims` 查詢 P31／P106，每天約 100～300 次呼叫。必須在每日 Worker 內節流（例如每秒 2 次以下），依 QID 快取 90 天。也可以把對照結果做成 App 內建的靜態表，定期隨版本更新。
- **速率限制**：會讓 App 的 API 呼叫量從每天約 2 次提升到數百次，是所有點子中最重的一項。
- **Play Console**：沒有影響。
- **風險**：分類準確度沒有現成基準，需要人工標註抽樣（建議至少 200 則）驗收；zh 和 en 的事件集合不同，頻道內容量可能很少。
- **替代方案**：先用 #3a 的「精選」加上 #5 的過濾，覆蓋大部分「想看比較輕鬆的內容」的需求。

## 7. 每日一則推播

狀態：未開始｜優先：**P2**｜工時：2–3 人天

- **API**：無關，直接用 Room 的當日事件（可以優先選 `selected`）。
- **權限**：targetSdk 36 → Android 13 以上的新安裝**預設關閉通知**，需要宣告並在執行期請求 `android.permission.POST_NOTIFICATIONS`。官方建議在使用者主動開啟「每日推播」開關時才請求，不要一啟動就請求。發送前用 `areNotificationsEnabled()` 檢查。
- **排程**：使用 WorkManager 的 `PeriodicWorkRequest`（24h＋flex）或 `OneTimeWorkRequest` 鏈，允許時間有誤差（與 F-05 的 ±15 分鐘原則一致）。**不要**用 `SCHEDULE_EXACT_ALARM`／`USE_EXACT_ALARM`，因為後者是受限權限，Console 需要申報，而且一般用途不會通過審查。
- **Play Console**：`POST_NOTIFICATIONS` 不屬於需要填寫權限聲明表單的敏感權限。Data safety 不變（本機產生、本機顯示）。商店頁可以加上「每日推播」說明。release.md 的權限欄要更新。
- **風險**：通知被廠商系統殺掉或延遲；使用者覺得被打擾而解除安裝 → 預設關閉、可以調整時段。

## 8. 收藏與歷史筆記本

狀態：未開始｜優先：**P1**｜工時：3–4 人天

- **API 支援：完全支援。** 不需要新的呼叫。
- **Schema**：新增 `favorite` 表，內容為事件的**完整複本**（`year`、`text`、`language`、`month`、`day`、`sourceTitle`、`sourceUrl`、`note`、`createdAt`），**不能**只存 `history_event.id`，因為 35 天滾動窗口會刪掉舊事件，id 也是自動產生的。
- **長期離線保存**：可以。文字是 CC BY-SA 4.0，在使用者裝置上保存複本沒有授權問題；顯示時保留來源條目與授權標示即可（沿用詳情頁的「來源」區塊）。不需要同步回維基。
- **筆記**：使用者自己寫的內容只存在本機。如果日後做匯出（JSON／分享），使用 Sharesheet。
- **備份**：確認 `android:allowBackup`／`dataExtractionRules` 的設定。讓 Android 自動備份到使用者自己的 Google 雲端硬碟，不算開發者蒐集。
- **Play Console**：Data safety 不變（沒有傳出裝置）。
- **風險**：Room migration（新增資料表，風險低）；收藏內容和來源條目後來的修訂不同步（屬可接受，需標示「收藏於 {日期}」）。

## 9. 世紀分布圖／時間軸視覺化

狀態：未開始｜優先：**P3**｜工時：2–3 人天（只做 App 內）

- **API 支援：完全支援。** 只需要 `year`。實測同一天的年份範圍很廣（en 03/15 從 -474 到 2026；zh 03/15 從 -44 到 2019），適合做成依世紀分組的長條圖。
- **規格**：只做 App 內畫面（Compose Canvas），以當日事件（可選擇包含 births／deaths）依世紀分組；西元前合併為「西元前」一組或依世紀分組。點長條就篩選列表。**不做 Widget 版**（Glance 不支援自繪圖表，只能把 Bitmap 傳給 RemoteViews，有記憶體上限與更新節流的問題）。
- **額外 API／Play Console**：沒有影響。
- **風險**：資料偏向近代（zh 尤其集中在 20 世紀），圖表看起來會單調 → 改用對數刻度或「時間軸點狀圖」。

## 10. 配圖 Widget

狀態：未開始｜優先：**P3**｜工時：6–9 人天

- **API 支援：部分支援。**
  - 覆蓋率抽樣（2026-12-02）：

    | 樣本 | 有縮圖的比例 |
    | --- | --- |
    | en `events/03/15` 第 1 段，`pages[0]` | 13/15 |
    | en `events/03/15` 末段，`pages[0]` | 8/8 |
    | en `selected/12/02`，`pages[0]` | 10/10 |
    | en `events/12/02`，任一 page | 10/10 |
    | zh `events/03/15`，`pages[0]`（年份頁） | **0/16** |
    | zh `events/03/15` 末段，任一非年份頁 | 15/17 |
    | zh `events/12/02`，任一非年份頁 | 13/15 |
    | zh `births/12/02`，任一 page | 17/21 |

  - **相關性問題**：很多縮圖來自「國家」或「學科」這類泛用條目（例如 `美国`、`肯尼亚`、`花样滑冰`），顯示的是國旗或地圖，不代表事件本身。需要選圖規則：優先用事件主體條目 → 人物 → 排除國家、年份、學科。這個規則本身就需要 #6 的 P31 訊號。
- **授權與姓名標示**：
  - feed 和 `page/summary` 的 JSON **不含**圖片授權（實測 `page/summary` 沒有任何 license 欄位）。
  - 每張圖要另外查 Commons：`https://commons.wikimedia.org/w/api.php?action=query&titles=File:{檔名}&prop=imageinfo&iiprop=extmetadata&format=json&formatversion=2`。實測布托照片回傳 `LicenseShortName: "CC BY-SA 4.0"`、`AttributionRequired: "true"`、`Credit` 欄位是 HTML 片段（需要去標籤）。
  - Widget 上要能看到（或點一下可以看到）作者與授權。
  - 只使用 URL 路徑含 `/wikipedia/commons/` 的檔案。en 維基的本地檔案（`/wikipedia/en/`）可能是**非自由的合理使用圖片**（海報、標誌），不能在 App 中重複使用。
  - 公有領域的圖片仍建議標示來源。
- **IARC 影響（重要）**：release.md 的內容分級問卷以「App 只顯示文字（不顯示縮圖）」為前提，申報「暴力＝是（非直觀、文字提及）」。加入圖片後，戰爭、災難、槍擊事件條目的配圖可能是**寫實的暴力或傷亡畫面**（例如本次抽樣的 Belgrade stampede CCTV 截圖），原答案的「非直觀、文字提及」可能不再成立，**必須重填問卷**，分級可能提高。緩解方式：與 #5 的過濾連動（暴力事件不配圖），並把配圖設為預設關閉的選項。
- **額外呼叫與快取**：每則事件 1 張圖（330px 縮圖，數十 KB）＋1 次 Commons 呼叫。只在 Wi-Fi 下預抓當天的圖，圖片存到磁碟快取（例如 Coil），授權資訊存到 Room 並以檔名為 key 快取 30 天。Widget 端的 Bitmap 要先縮小（RemoteViews 有 Bitmap 記憶體上限）。
- **速率限制**：圖片走 `thumb.wikimedia.org`／`upload.wikimedia.org`，同樣受 UA 與速率規範約束；每天每語系增加約 20～50 次請求。
- **Data safety**：不變（仍然只向維基媒體請求公開內容）。
- **風險**：分級提升、授權標示錯誤（屬於法律風險）、流量與電量增加、圖片與事件不相關造成誤解。

## 11. 事件地圖

狀態：未開始｜優先：**P3／暫不做**｜工時：8–12 人天

- **API 支援：部分支援。**
  - feed 的 page 物件只在條目有座標時才帶 `coordinates`。抽樣：

    | 樣本 | 任一 page 有座標的比例 |
    | --- | --- |
    | en `events/03/15` | 7/15 |
    | en `events/12/02` | 6/10 |
    | en `selected/12/02` | 7/10 |
    | zh `events/03/15` | 2/16 |
    | zh `events/12/02` | 3/15 |
    | zh `births/12/02` | 2 個 page（都是國家） |

  - **但其中很多是國家條目的中心點**（例如 en 的 `Germany`、`Ukraine`、`Somalia`，zh 的 `肯尼亚`、`大韩民国`），不是事件發生的地點，直接打點會誤導使用者。
  - Wikidata `P625`（事件主體 QID，SPARQL 抽樣 10 個）：5/10 有座標（Austerlitz、Chicago Pile-1、凱撒遇刺、Oakland 倉庫大火、Christchurch 槍擊）。人物、條約、法案沒有座標，這是合理的。
  - en `action=query&prop=coordinates`（同一批 10 個條目）只有 4/10，Christchurch 在 en 的 prop=coordinates 中沒有座標，但 Wikidata 有。
  - 結論：**只對「事件型」主體條目使用 Wikidata P625**，估計 en 事件可以打點的比例約 30～50%，zh 更低。
- **額外呼叫**：Wikidata 查 P625（`wbgetclaims&property=P625`，依 QID 快取）＋地圖圖磚。
- **地圖 SDK 與 Play Console**：
  - Google Maps SDK 需要 API key 與計費帳戶，Data safety 要依 Maps SDK 的揭露重新評估。
  - osmdroid 搭配 OSM 官方圖磚：OSM 的 tile usage policy 不允許大量用戶端 App 直接使用官方圖磚，需要第三方圖磚服務。
  - 兩者都增加成本或合規工作。
- **風險**：資料稀疏、國家中心點誤導、SDK 成本。**建議暫不做**。日後若要做，可以先做「在 Google 地圖中開啟」的外部連結（`geo:` Intent），不用內嵌地圖，工時約 1–2 天。

## 12. 語音朗讀

狀態：未開始｜優先：**P2**｜工時：1–2 人天

- **API**：無關，朗讀 `text`。
- **技術**：Android `TextToSpeech`。初始化後用 `isLanguageAvailable(Locale.TRADITIONAL_CHINESE / Locale.TAIWAN / Locale.US)` 判斷；語音不可用時隱藏按鈕或引導使用者到系統 TTS 設定下載語音資料。zh-TW 的語音可用性取決於裝置的 TTS 引擎（Google 語音服務、三星等），**本次沒有實機查證，需要列入 QA**。西元前年份要先轉成「公元前四十四年」這類可讀字串（與 #3b 共用）。
- **Play Console**：不需要權限（Android 11 以上需要在 manifest 加 `<queries>` 宣告 `android.intent.action.TTS_SERVICE`，這不是權限），Data safety 不變（系統 TTS 引擎在裝置端運作；若使用者的引擎是雲端語音，屬於引擎提供者的範疇）。
- **風險**：zh 簡繁混用的文字可能被以不同口音或讀音朗讀；年份數字的讀法（「一九六九年」或「一千九百六十九年」）。

## 13. AI 白話解說

狀態：未開始｜優先：**延伸閱讀 P1；Gemini Nano P3；雲端 LLM 不做**｜工時：延伸閱讀 1–2；Nano 5–8

- **替代方案「延伸閱讀摘要」：完全支援，而且大多不需要額外呼叫。**
  - feed 的每個 page **已經帶有 `extract`／`extract_html`**，現有的 `PageDto` 也已經解析 `extract`。只要選對條目（略過 zh 年份頁、選事件主體條目），詳情頁就可以顯示 1～2 段摘要。
  - 需要更新或補抓時才呼叫 `GET https://{zh|en}.wikipedia.org/api/rest_v1/page/summary/{title}`。實測 zh `貝娜齊爾·布托` 回傳 `title`、`description: "巴基斯坦（第11任）总理 女政治家"`、`wikibase_item: "Q34413"`、`extract`、`thumbnail`、`content_urls`。這個端點是官方指定的 Core API 對應端點，短期穩定。
  - zh 需要帶 `Accept-Language: zh-Hant`，與現行做法相同，否則會出現簡體。
  - 快取：存進 Room，與事件同生命週期。
  - Play Console：沒有影響。
- **裝置端 Gemini Nano（ML Kit GenAI／AICore）**：
  - 官方頁面（2026-12-02 讀取）列出 Prompt API 與 Summarization／Rewriting 支援 Pixel、Samsung Galaxy、Xiaomi、OPPO、vivo、Honor、Motorola 等**特定機型**。
  - **推論只能在前景執行**（背景呼叫回傳 `BACKGROUND_USE_BLOCKED`），所以**不能用在 Widget 或 Worker**，只能在詳情頁按下按鈕時執行。
  - 有每個 App 的配額（`BUSY`、`PER_APP_BATTERY_USE_QUOTA_EXCEEDED`）。
  - 頁面沒有明確列出中文支援（只寫「依裝置設定與已下載模型而定」）。Prompt API 在 2025-10 以 alpha 發布，目前是否已 GA，官方頁面沒有標示。
  - 判斷：機型覆蓋有限、中文品質未知、API 仍在變動 → P3，等 API 穩定後再評估。
  - Data safety：裝置端處理，不傳出裝置，不受影響。
- **雲端 LLM**：
  - 必須自建後端代理來保護 API key（違反目前「開發者沒有伺服器」的架構）。
  - 每次呼叫都有成本（依 token 計價；以每日活躍使用者 × 每人每日數次估算，免費 App 加上廣告收入難以支應，未取得報價前不列數字）。
  - Data safety 要重新申報：至少「App 互動」與 IP 會送到開發者的後端與 LLM 供應商，隱私權政策也要大幅修改。
  - 生成內容可能產生幻覺或錯誤史實，對「教育」類 App 是信譽風險；Play 對 AI 生成內容另有政策要求（例如使用者回報機制）。
  - **不做**。

## 14. Wear OS 動態磚

狀態：未開始｜優先：**P3**｜工時：6–10 人天

- **API 支援：完全支援**（同一個 feed）。手錶可以獨立連網抓取（同樣需要 UA），或由手機透過 Data Layer 同步當日 1～3 則（比較省電，建議採用這個做法）。
- **技術**：`androidx.wear.tiles`（官方 release 頁顯示 1.6.x，2026 年新增 `Material3TileService`）＋ProtoLayout。磚的更新頻率受系統節流，「每日一則＋點擊開啟手錶 App 或手機詳情」最合適。
- **Play Console**：要在同一個 App 新增 Wear OS 外型（另外上傳 Wear 用的 bundle 或使用多 APK 軌道），提供 Wear 截圖，通過 Wear 品質審查；Data safety 不變；IARC 沿用。
- **風險**：測試需要 Wear 模擬器或實機；使用者基數小，投資報酬率低；廣告不能放在磚上。

## 不建議項：「那年今日」相簿回顧

**不做。** 理由：
1. 與維基百科資料無關，偏離 App 的定位。
2. 需要讀取使用者相片（`READ_MEDIA_IMAGES`／`READ_MEDIA_VISUAL_USER_SELECTED`）。Google Play 的「相片與影片權限」政策要求這類權限只能用於核心功能並填寫聲明，非核心用途應使用 Photo Picker；而 Photo Picker 無法做到「自動找出某月某日的相片」。
3. 會碰到私人影像，與目前「App 不蒐集個人資料」的定位衝突，Data safety 與隱私權政策都要大改。
4. Google 相簿與各家相簿已經內建同樣的功能。

---

## 出乎意料的發現（建議優先處理）

1. **zh 版 `pages[0]` 是年份條目。** `EventMapper.toEntity()` 用 `pages?.firstOrNull()` 當作「來源」，因此 zh 事件的來源連結大多指向「1988年」這類年份頁，而不是事件或人物條目。en 沒有這個問題。修正方式：略過標題符合 `^前?\d+年$` 的 page，取第一個非年份 page；如果沒有，再退回年份頁。這也是 #2、#10、#13 的前置條件。工時約 0.5 天，**建議在第 1 次更新處理**。
2. **zh feed 的 `text` 會漏字。** 實測 zh `selected/12/02`：
   - `"·布托正式就任巴基斯坦總理…"`：pages 中有 `贝娜齐尔·布托`，但文字漏掉名字。
   - `"美國物理學家恩里科·費米在芝加哥大學建造計劃中的首座（圖）。"`：漏掉「曼哈頓計劃」與「芝加哥一號堆」之類的詞（pages 中有 `曼哈顿计划`）。
   - `"美國總統於國情咨文提出「門羅主義」"`：漏掉「詹姆斯·門羅」（pages 中有 `詹姆斯·门罗`）。
   - holidays `"：国庆节"`：漏掉「老撾」（pages 中有 `老挝`）。

   推測是 zh 維基特定模板的連結文字在 feed 擷取時被丟掉，這是上游問題。App 端只能做緩解（例如文字以「·」或「：」開頭時，嘗試用 pages 的 title 補字，但這有誤補風險），或回報 Phabricator（wikifeeds）。**現有的 events 很可能也有同樣問題**，建議抽查 zh `events` 一個月的資料，評估比例。
3. **西元前年份目前顯示成「【-44】」**（`HistoryWidget.kt` 第 289 行，以及列表、詳情頁）。#3b 會一起修正。另外 `year ?: 0` 會把沒有年份的資料存成 0 年。
4. **api.wikimedia.org 正在淘汰，但 rest_v1 是官方指定的去處**，不需要遷移。不過 RESTBase 長期要拆除，onthisday 雖然已搬到 wikifeeds，未來對外路徑仍可能改走 `/w/rest.php/...`，需要追蹤。
5. **2026 年開始強制速率限制。** 只有 IP、沒有合規 UA 的請求只有 10 次／分鐘。App 的 UA 合規（200 次／分鐘）。官方頁面沒有說明「同一個 UA 的大量使用者」是以 IP＋UA 還是只以 UA 計算配額；目前 App 每台裝置每天只有個位數請求，影響不大。但 #6、#10 這類大量呼叫的功能要留意，必要時可以向 WMF 申請豁免或改用 OAuth 2 client credentials。
6. **zh 回應簡繁混用**：WebFetch 沒有帶 `Accept-Language` 時，同一份回應中有繁體也有簡體（例如 `美国`、`华盛顿`，與 `國`、`電影` 並存）。App 現行帶 `zh-Hant` 的做法要保留；新增的端點（`page/summary`、`action=parse`）也都要帶這個標頭。`action=parse` 改用 `variant=zh-tw` 參數。
7. **縮圖主機是 `thumb.wikimedia.org`**（不是常見的 `upload.wikimedia.org`），而且縮圖可能來自影片檔。不要把主機寫死在白名單中。
8. **Wikimedia Attribution API（beta）** 在 2026-04 推出，實測 zh 條目可以回傳 `essential.license.short = "CC BY-SA 4.0"` 與條目連結。可以用來產生分享卡的授權字串，但它還在 `v0-beta`，不能當必要相依。

---

## 建議版本路線圖（正式版之後）

| 更新 | 主題 | 內容 | 合計工時 | Console 影響 |
| --- | --- | --- | --- | --- |
| 第 1 次（v1.1） | 資料品質＋留住使用者 | 〈出乎意料的發現〉第 1、3 點的修正（來源略過年份頁、西元前格式）；#3b N 年前；#13 延伸閱讀摘要（用 feed 的 `extract`）；#2 分享卡（純文字）；#8 收藏與筆記 | 約 8–11 人天 | 無（權限、Data safety、IARC 都不變） |
| 第 2 次（v1.2） | 內容擴充＋互動 | #3a 分類（events 整月預載，其他 type 只預載 7 天＋按需抓取，含 Room migration）；#1 猜年份 Widget；#7 每日推播（新增 `POST_NOTIFICATIONS`）；#12 朗讀 | 約 10–16 人天 | 新增 1 個權限；更新 release.md 權限欄與商店說明 |
| 第 3 次（v1.3） | 個人化 | #4 生日那天（v1 任意月日；v2 年份條目）；#5 溫和模式 v1（關鍵字）；#9 世紀分布圖 | 約 9–14 人天 | 隱私權政策加一句「查詢年份條目」；其他不變 |
| 長期觀察（P3） | — | #6 主題頻道、#10 配圖（需重填 IARC）、#11 地圖（先做外部地圖連結）、#13 Gemini Nano、#14 Wear OS | — | 視項目而定 |
| 不做 | — | 雲端 LLM 解說、「那年今日」相簿 | — | — |

排序理由：第 1 次更新全部「不需要新 API、不改變申報內容」，風險最低，而且會修掉 zh 來源連結與西元前顯示這兩個使用者看得到的瑕疵。第 2 次才動快取策略與權限。第 3 次的項目需要處理自然語言（wikitext 解析、關鍵字表），需要較多 QA 樣本。

---

## 查證紀錄（2026-12-02）

### Wikimedia On This Day feed（rest_v1）

| 網址 | 結果摘要 |
| --- | --- |
| https://zh.wikipedia.org/api/rest_v1/feed/onthisday/births/12/02 | 有資料；page 鍵含 `wikibase_item`、`description`、`extract`，部分有 `thumbnail`、`originalimage`、`coordinates`；可完整檢視的 21 則中 17 則至少有一張縮圖；有座標的只有 `肯尼亚`、`大韩民国`；簡繁混用；沒有負數年份 |
| https://zh.wikipedia.org/api/rest_v1/feed/onthisday/deaths/12/02 | 有資料；text 格式為「…（1968年出生）」 |
| https://zh.wikipedia.org/api/rest_v1/feed/onthisday/holidays/12/02 | 5 則；沒有 `year`；第 3 則 `"：国庆节"` 漏掉「老挝」 |
| https://zh.wikipedia.org/api/rest_v1/feed/onthisday/selected/12/02 | 5 則；`pages[0]` 都是年份頁；文字漏字（布托、門羅、芝加哥一號堆） |
| https://zh.wikipedia.org/api/rest_v1/feed/onthisday/events/12/02 | 首段 15 則：13 則有非年份頁縮圖；3 則有座標；1 則命中暴力字詞 |
| https://zh.wikipedia.org/api/rest_v1/feed/onthisday/events/03/15 （含 offset 100000） | `"year": -44`（凱撒）；首段 `pages[0]` 16/16 是年份頁；末段 17 則中 15 則有縮圖 |
| https://en.wikipedia.org/api/rest_v1/feed/onthisday/all/12/02 | 約 1.69M 字元；`selected` 的 page 鍵完整列表（見〈共通前提 A〉）；首段 `pages[0]` 10/10 有縮圖，7/10 有座標 |
| https://en.wikipedia.org/api/rest_v1/feed/onthisday/holidays/12/02 | 17 則；沒有 `year`；12 則是 `Christian feast day` |
| https://en.wikipedia.org/api/rest_v1/feed/onthisday/events/12/02 | 首段 10 則：10/10 有縮圖；6/10 有座標；2～3 則命中暴力字詞；`description` 範例 |
| https://en.wikipedia.org/api/rest_v1/feed/onthisday/events/03/15 （含 offset 330000） | `"year": -44`、`-200`、`-474`；首段 `pages[0]` 13/15 有縮圖，7/15 有座標；末段 8/8 有縮圖 |

### 其他 Wikimedia 端點

| 網址 | 結果摘要 |
| --- | --- |
| https://api.wikimedia.org/feed/v1/wikipedia/zh/onthisday/selected/12/02 | 仍回傳資料（5 則，與 rest_v1 相同），回應中沒有棄用提示 |
| https://zh.wikipedia.org/api/rest_v1/page/summary/%E8%B2%9D%E5%A8%9C%E9%BD%8A%E7%88%BE%C2%B7%E5%B8%83%E6%89%98 | 鍵含 `description`、`wikibase_item: Q34413`、`thumbnail`、`extract`；**沒有授權欄位** |
| https://zh.wikipedia.org/w/rest.php/attribution/v0-beta/pages/%E8%B2%9D%E5%A8%9C%E9%BD%8A%E7%88%BE%C2%B7%E5%B8%83%E6%89%98/signals | `essential.license`：CC BY-SA 4.0；`source_wiki`：中文维基百科 |
| https://commons.wikimedia.org/w/api.php?action=query&titles=File:Oliver_Mark_-_Benazir_Bhutto,_Dubai_2006_(cropped).jpg&prop=imageinfo&iiprop=extmetadata&format=json&formatversion=2 | `LicenseShortName: CC BY-SA 4.0`、`AttributionRequired: true`、`Credit` 為 HTML |
| https://en.wikipedia.org/w/api.php?action=query&prop=coordinates\|pageprops\|pageimages&ppprop=wikibase_item&titles=Battle_of_Austerlitz\|Monroe_Doctrine\|Chicago_Pile-1\|Puyi\|Benazir_Bhutto\|Assassination_of_Julius_Caesar\|Christchurch_mosque_shootings\|Voting_Rights_Act_of_1965\|Ghost_Ship_warehouse_fire\|Apollo_11&format=json&formatversion=2 | 座標 4/10；QID 10/10；頁面圖片 10/10 |
| https://www.wikidata.org/w/api.php?action=wbgetentities&ids=Q34413\|Q160495\|Q131569\|Q43653\|Q1032296&props=claims&format=json | 回應約 31 萬字元以上（單一人物就非常大）→ 不適合用戶端批次查詢 |
| https://query.wikidata.org/sparql （10 個 QID 的 P31／P625 查詢） | P625 5/10；P31 可區分 battle、terrorist attack、assassination、human spaceflight 等 |
| https://zh.wikipedia.org/w/api.php?action=parse&page=1990%E5%B9%B4&prop=sections&format=json&formatversion=2 | 大事记、出生各有 1～12 月子節；逝世沒有分月 |
| https://zh.wikipedia.org/w/api.php?action=parse&page=1990%E5%B9%B4&prop=wikitext&section=13&format=json&formatversion=2 | 12 月 8 則，每行以 `[[12月N日]]——` 開頭 |
| https://en.wikipedia.org/w/api.php?action=parse&page=1990&prop=sections&format=json&formatversion=2 | Events 有 January～December 子節；Births and deaths 沒有拆節 |
| https://en.wikipedia.org/w/api.php?action=parse&page=1990&prop=wikitext&section=13&format=json&formatversion=2 | 12 月 24 則，分布在 16 天，每行以 `[[December N]]` 開頭 |

### 政策與文件

| 網址 | 重點 |
| --- | --- |
| https://wikitech.wikimedia.org/wiki/API_Portal/Deprecation | api.wikimedia.org 端點自 2026-07 起逐步淘汰；feed 的等價端點是 rest_v1 |
| https://www.mediawiki.org/wiki/RESTBase/deprecation | RESTBase 應淘汰並移除（2019 年決策），頁面沒有列出端點清單 |
| https://www.mediawiki.org/wiki/RESTBase/service_migration | 只列出 Parsoid HTML 的新路徑；沒有 feed 的狀態 |
| https://www.mail-archive.com/wikitech-l@lists.wikimedia.org/msg96531.html | 2025-02-06 公告移除 `/page/related` |
| https://phabricator.wikimedia.org/T336761 | onthisday 搬遷到 wikifeeds，2023-06-14 Resolved，比對「No diffs」 |
| https://www.mediawiki.org/wiki/Wikimedia_APIs/Changelog | 2026 年速率限制分階段強制（3/12、3/31、4 月底）；Attribution API beta（4/20）；沒有 feed 相關異動 |
| https://www.mediawiki.org/wiki/Wikimedia_APIs/Rate_limits | 只有 IP 10 次／分；合規 UA 200 次／分；429＋Retry-After；併發 ≤3（頁面最後編輯 2026-11-08） |
| https://www.mediawiki.org/wiki/Wikimedia_REST_API | 註明 RESTBase「being deprecated」；沒有列出端點層級的時程 |
| https://foundation.wikimedia.org/wiki/Policy:Wikimedia_Foundation_User-Agent_Policy | UA 格式為 `<client>/<version> (<contact>) <library>/<version>`；不合規可能被擋（403） |
| https://www.mediawiki.org/wiki/Attribution_API | `v0-beta`，可能隨時變更，原預計 2026-09 推出 v1 |
| https://developers.google.com/ml-kit/genai | Gemini Nano 只支援特定機型；只能在前景執行；有每個 App 的配額；中文支援沒有明確列出 |
| https://developer.android.com/develop/ui/views/notifications/notification-permission | Android 13 以上新安裝預設關閉通知；建議在使用者情境中再請求 |
| https://developer.android.com/jetpack/androidx/releases/wear-tiles （經搜尋結果） | Tiles 1.6.x、`Material3TileService` |

> 備註：feed 回應過大，WebFetch 只讀到前 100,000 字元（另外讀了部分末段 offset），所以覆蓋率是**分段抽樣**，不是全量統計。實作 #10、#11 之前，建議寫一個小腳本抓一整個月的 zh／en `events`，算出全量的覆蓋率再做最後決定。
