# Frija v113

Frija 是台服（TWMS）v113 私服的伺服器端，免費、開源。

名字取自北歐神話的 Frija，她是奧丁的妻子，而本專案源自 OdinMS。她的名字和英文的 free、friend 同源，原意都是「愛」。

**Java 和資料庫（MySQL）都已經附在下載的壓縮檔裡，不需要另外安裝。**
第一次架設的話，可以看[附截圖的新手教學](https://maplepstutorial.com/article/frija-v113-setup-guide)。

- [架設步驟](#架設步驟)
- [常用設定](#常用設定)
- [讓其他電腦連線](#讓其他電腦連線)
- [設定 GM](#設定-gm選用)
- [管理面板](#管理面板)
- [更新到最新版](#更新到最新版)
- [備份](#備份)
- [資料庫升級](#資料庫升級)
- [常見問題](#常見問題)
- [從原始碼架設](#從原始碼架設)（要修改程式的人）

## 事前準備

- 64 位元的 Windows 10 或 11
- 建議至少 8 GB 記憶體，伺服器會使用最多 4 GB
- 約 6 GB 的硬碟空間

## 架設步驟

### 1. 下載

| 項目 | 下載 | 說明 |
|---|---|---|
| 伺服器 | [Frija-v113](https://github.com/FCL2025/Frija-v113/releases/latest) | 下載 Assets 裡的 `Frija-v113-v*.zip`，不是 `Source code` |
| 遊戲客戶端 | [v113.7z](https://archive.org/download/twms-maplestory/v113.7z) | 台服 v113，用 [7-Zip](https://www.7-zip.org/) 解壓縮 |
| 登入器 | [Frija-TMSLauncher](https://github.com/FCL2025/Frija-TMSLauncher/releases/latest) | 讓客戶端連到你的伺服器 |

### 2. 啟動伺服器

1. 把伺服器解壓縮到**沒有中文的路徑**，例如 `C:\Frija-v113`。不要直接在壓縮檔裡執行。
2. 執行 `Start.bat`。
3. 第一次會跳出視窗，選擇遊戲客戶端的 `MapleStory.exe`。伺服器會從客戶端轉換需要的 WZ 資料，
   並建立資料庫和設定檔，需要多等一下。客戶端不會被修改。

看到下面這一行就代表開服完成：

```
Loaded Complete ::: 啟動完成於 ...
```

關服時請在伺服器視窗按 **Ctrl+C**，等視窗自己關閉。伺服器會先存檔再結束，直接關掉視窗可能來不及存檔。

### 3. 連線進遊戲

台服客戶端原本只會連官方伺服器，而且帶有 HackShield 和 CRC 檢查，直接開 `MapleStory.exe` 連不進私服，
所以需要登入器。傷害上限、傷害字型、HP 與 MP 上限等功能也需要它才會生效。

1. 把登入器壓縮檔裡的 `Launcher.exe`、`Hook.dll` 和 `Hook.ini` 放進客戶端資料夾，和 `MapleStory.exe` 同一層。
2. 執行 `Launcher.exe`，並同意系統管理員權限。之後都從這裡進遊戲。
3. 在登入畫面輸入一組**還不存在**的帳號與密碼，就會自動建立帳號並登入。

伺服器和遊戲在同一台電腦時，不用修改任何設定。登入器的其他設定、功能和常見問題請看
[登入器的說明](https://github.com/FCL2025/Frija-TMSLauncher#readme)。

## 常用設定

用記事本開啟 `Settings.ini`，它會在第一次啟動時自動建立。存檔後幾秒內就會套用，大多不用重新啟動。

| 設定 | 說明 |
|---|---|
| `tms.Exp` / `tms.Meso` / `tms.Drop` | 經驗、楓幣、掉寶倍率 |
| `tms.Count` | 頻道數量，預設 3 |
| `tms.ServerName` | 伺服器名稱 |
| `tms.MaxDamage` | 每一擊的傷害上限，預設 199999，最高 999999999999999。超過 199999 需要使用 [Frija-TMSLauncher](https://github.com/FCL2025/Frija-TMSLauncher) |
| `tms.MaxLevel` | 角色能升到的最高等級，預設 200，最高 999。200 等以上每一級需要 2,147,483,647 經驗值，皇家騎士團仍是 120。超過 200 需要使用 [Frija-TMSLauncher](https://github.com/FCL2025/Frija-TMSLauncher) |
| `tms.DoubleJump` / `tms.NoMeleeSwing` / `tms.NoActionLock` / `tms.PrimaryStatOnly` | 登入器的玩法開關：二段跳、近戰不揮空、攻擊後立刻操作、能力值只點主屬。`true` 開啟，`false` 關閉，只對使用 Frija-TMSLauncher 的玩家有效 |
| `tms.SameSexMarriage` | `true` 時相同性別的角色也可以求婚和結婚，預設 `false`。女性角色求婚需要 Frija-TMSLauncher |
| `tms.NoSkillJobLimit` | `true` 時一、二、三轉的技能點數沒有用完，也可以直接加後面轉職的技能，預設 `false`。需要 Frija-TMSLauncher |
| `tms.NoCashGenderLimit` | `true` 時角色可以穿另一個性別的點數裝備，商城也能購買、試穿和送禮，預設 `false`。需要 Frija-TMSLauncher |
| `tms.AutoSkill` | `true` 時技能視窗的增益和召喚技能會多一個「自動」按鈕，玩家開啟後，效果消失時會自動再施放，城鎮裡會暫停，預設 `false`。需要 Frija-TMSLauncher 和 `UI2.wz` |
| `tms.JumpAttack` | 全職業跳打。`true` 時所有職業都能在跳躍時使用普通攻擊和施放技能，預設 `false`。需要 Frija-TMSLauncher |
| `tms.NewCharFullSlots` | `true` 時新創的角色背包每一欄都是 96 格，帳號的倉庫也擴充到 48 格，不用再購買擴充，預設 `false`。已有的角色背包不變 |
| `tms.PetNoHunger` | `true` 時寵物的飢餓度不會下降，預設 `false` |
| `tms.AuctionMenu` | `true` 時按下拍賣按鈕會開啟功能選單，有傳送、倉庫、商店、宅配、獎勵和造型，預設 `true`。`false` 時顯示目前暫停使用。見[自訂腳本](#自訂腳本) |
| `tms.MobMaplePoints` | 打怪掉落的點數種類，`true` = 楓葉點數，`false` = CASH，預設 `false`。機率和多寡在管理面板「掉寶」頁的「打怪點數」設定 |
| `tms.MobPointsDailyLimit` | 每個帳號每天能從打怪拿到的點數上限，每天午夜重新計算，`0` = 不限制（預設） |
| `tms.AutoRegister` | `true` 時，登入還不存在的帳號就會自動註冊 |
| `tms.IP` | 客戶端要連線的 IP，見[讓其他電腦連線](#讓其他電腦連線) |

存檔時請保持 UTF-8 編碼（Windows 記事本預設就是）。`tms.Url`、`tms.User` 和 `tms.Pass` 是資料庫的連線設定，
第一次啟動時已經自動填好，請不要修改。

## 讓其他電腦連線

1. 把 `Settings.ini` 的 `tms.IP` 改成伺服器這台電腦的區網 IP 或公網 IP。
2. 把對方客戶端資料夾裡 `Hook.ini` 的 `ServerAddr` 改成同一個位址。`LoginServerPort` 請維持 `8484`。
3. 在防火牆開放以下 TCP 埠。透過網際網路連線時，分享器也要轉發這些埠。

| 埠 | 用途 |
|---|---|
| 8484 | 登入 |
| 8586 起，每個頻道一個 | 頻道（3 個頻道就是 8586、8587、8588） |
| 8596 | 購物商城 |

從伺服器本機註冊的帳號數量不限；從其他電腦連線，每個 IP 只能自動註冊一個帳號。

## 設定 GM（選用）

GM 等級 `3` 是管理員，可以在遊戲內使用 `!` 開頭的 GM 指令。有兩種設定方式：

- **管理面板**：開啟 <http://127.0.0.1:8080/> →「玩家」→ 在角色上按右鍵 →「GM 等級」→ 選 `3`。第一個 GM 請用這個方式。
- **遊戲內指令**（需要已經是 GM）：`!setgm 角色名稱 3`。

角色在線上時立即生效，離線則下次登入生效。

## 管理面板

伺服器開著時，用瀏覽器開啟 <http://127.0.0.1:8080/>，可以管理玩家、倍率、掉寶、商店、商城、道具效果（穿著裝備，或把道具放在背包、倉庫，就能讓野外地圖的怪物變多、重生變快、讓寵物從遠處撿東西，或獲得額外的技能）、轉蛋機（獎品、機率、轉蛋券和等級限制）、強化合成（可以製作的道具、條件和材料）和腳本，在「登入器功能」設定傷害上限和二段跳等玩法開關，也可以在「GM 指令」查詢每個 `!` 指令的用途。

面板只能從伺服器本機開啟，預設不需要登入。需要的話，可以在 `Settings.ini` 的 `tms.PanelToken` 設定登入用的 Token。

## 轉蛋機

管理面板的「轉蛋機」頁可以設定每台機台的獎品、數量、機率、轉蛋券和等級限制，存檔後立刻生效。機率留空的獎品會平分剩下的機率，所以只要替稀有獎品填機率。

一個 NPC 就是一台轉蛋機。要新增機台，在面板選一個 NPC 並放好獎品再啟用。地圖上沒有這個 NPC 時，用 GM 角色站到想放的位置，輸入 `!pnpc <NPC 代碼>`。

## 強化合成

管理面板的「強化合成」頁可以修改、停用或新增玩家用「強化合成」技能製作的道具，包含職業、等級、手續費、材料、製作數量和隨機結果，不用修改 WZ。存檔後立刻生效，玩家重新開啟製作視窗就會看到新的清單。

玩家需要使用最新版的 [Frija-TMSLauncher](https://github.com/FCL2025/Frija-TMSLauncher)，否則視窗仍會顯示遊戲原本的清單。伺服器一律以面板的設定為準。

## 自訂腳本

自己的腳本放在 `Libs/scripts/custom`，依功能分資料夾，資料夾用「編號_中文」命名。也可以在管理面板「腳本」頁的「自訂」新增和修改。

| 資料夾 | 內容 |
|---|---|
| `01_拍賣選單` | 按拍賣按鈕開啟的功能選單，要增減功能就改檔案開頭的 `menu` |
| `02_傳送` | 城鎮、練功地圖和 Boss 入口，地點和費用寫在檔案開頭 |
| `03_倉庫`、`04_商店`、`05_宅配` | 隨身倉庫、商店、宅配與精靈商人 |
| `06_獎勵` | 每個帳號只能領一次的獎勵，內容寫在檔案開頭 |
| `07_造型` | 髮型、髮色、臉型和瞳孔顏色 |
| `08_轉蛋機` | 所有轉蛋機共用的對話，獎品在面板設定 |
| `09_角色` | 角色資料 |
| `10_清除道具` | 刪除背包裡不要的道具，包括點裝 |

- 腳本裡用 `cm.openCustom("02_傳送/傳送")` 可以換到另一支腳本，之後不要再呼叫 `cm.dispose()`。
- `cm.claimOnce("名稱")` 記錄這個帳號領過某份獎勵，第一次傳回 `true`，之後都是 `false`。
- `01_拍賣選單` 和 `08_轉蛋機` 的資料夾和檔名是固定的，不能改名。
- 用其他編輯器修改時，檔案要存成 BIG5（ANSI）編碼。編輯器用 UTF-8 開啟會顯示亂碼，請用面板的「腳本」頁修改。
- 腳本存檔後立刻生效，不用輸入指令或重開伺服器。正在進行的對話會用舊版跑完。只有 `Libs/scripts/event` 的事件腳本例外：在面板存檔會自動套用，用其他編輯器修改後要輸入 `!reloadevents`。
- `07_造型` 可以自動產生：在面板「腳本」頁按「腳本生成」。它會檢查伺服器 `wz` 裡有哪些造型，再產生最新版的腳本。`cost` 和 `PER_GROUP` 會保留，其他自己改過的內容會被換掉，原本的檔案備份在 `backup/scripts`。玩家的客戶端也要有同樣的造型。

## 更新到最新版

v1.0.4 以上每次執行 `Start.bat` 時會自動檢查。有新版本就從 GitHub 下載並安裝，完成後接著開服。連不上 GitHub 時，會直接用目前的版本開服。

**v1.0.3 以前**的版本要先手動更新一次：先關服，再執行 `Update.bat`。

- 更新前會先把資料庫備份到 `backup` 資料夾。帳號、角色和 WZ 資料都不會改變。
- 你改過或自己加入的檔案（`Libs` 資料夾）不會被蓋掉。如果新版也改了同一個檔案，仍然使用你的版本，新版的內容放在 `backup\new-新版本`。
- `Settings.ini` 裡的內容不會改變，只會在最後面加入新版才有的設定。
- 更新中斷時，再執行一次 `Start.bat` 就會繼續完成。
- 不想自動更新時，在 `Settings.ini` 設定 `tms.AutoUpdate = false`。之後有新版本時只會顯示提示，要更新時先關服，再執行 `Update.bat`。

## 備份

先關服，再複製這些：

- `data` 資料夾：資料庫，所有帳號和角色都在裡面
- `Settings.ini`
- 你自己改過的 `Libs\scripts`

`data` 和 `Settings.ini` 要一起保留，因為資料庫的密碼是第一次啟動時隨機產生的。備份包含所有帳號資料，請不要傳給別人。

**回到更新前的狀態**（會失去更新之後的進度）：從 [Releases](https://github.com/FCL2025/Frija-v113/releases)
下載舊版，解壓縮到新的資料夾，把現在的 `wz` 和 `Settings.ini` 複製過去，再把 `backup` 裡的
`data-舊版本-日期.zip` 解壓縮到新的資料夾，讓 `data` 和 `Start.bat` 放在一起。
開服前先在 `Settings.ini` 設定 `tms.AutoUpdate = false`，否則會再次更新。

## 資料庫升級

資料庫有自己的版本，記錄在 `schema_version` 資料表。新版伺服器需要修改資料庫時，會在啟動時自動處理，
帳號和角色都會保留：

1. 把整個資料庫備份到 `backup` 資料夾，檔名像 `twmsv113-20261220-183000-v0.sql`，最後的數字是升級前的版本。
2. 依序執行還沒做過的升級，並在視窗裡列出每一項，例如 `[資料庫] 已升級到第 4 版：...`。
3. 繼續開服。資料庫已經是最新版時，不會備份，也不會顯示任何訊息。

- 備份失敗、升級失敗，或資料庫的版本比伺服器新時，伺服器會顯示原因並停止啟動，不會用不完整的資料庫開服。
  升級失敗時，排除原因後重新啟動，就會從失敗的那一項繼續。
- 自動備份使用 MySQL 內附的 `mysqldump`，所以只有 MySQL 和伺服器在同一台電腦時才會備份。
  資料庫在別台電腦的話，更新前請自己備份。
- `backup` 裡的檔案不會自動刪除，確認新版正常後可以自己刪掉。它包含所有帳號資料，請不要傳給別人。

## 常見問題

**出現「資料庫不支援含有中文的資料夾路徑」**
把整個資料夾移到英文路徑，例如 `C:\Frija-v113`。放在桌面時，Windows 的使用者名稱是中文也會出現這個訊息。

**出現「埠 8484 已經被占用」**
伺服器可能已經開著，或電腦裡還有另一個私服在執行。先把它關掉，找不到時重新開機再試一次。

**出現「資料庫無法啟動」**
原因寫在 `data\mysql\mysql.log`。

**想重新轉換 WZ 資料，或開服的電腦沒有客戶端**
刪掉 `wz` 裡的資料夾，再執行 `Start.bat`，就會重新轉換。沒有客戶端時，把客戶端的 Character、Etc、Item、Map、
Mob、Quest、Reactor、Skill、String 這 9 個 `.wz` 檔複製到任意一個資料夾，在視窗裡選其中一個就可以。

客戶端如果有 `Character2.wz` 這類編號 2～99 的分割檔，會一起轉換。之後才加入的分割檔，要刪掉 `wz` 裡的所有資料夾再重新轉換。

**出現「伺服器無法啟動」和「升級」或「第幾版」的訊息**
資料庫沒有升級完成，或換回了舊版伺服器。見[資料庫升級](#資料庫升級)。

**遊戲無法連到登入伺服器**
確認伺服器視窗還開著，而且已經出現 `Loaded Complete`。再確認 `Hook.ini` 的 `ServerAddr` 正確，
以及你是從 `Launcher.exe` 進遊戲。

**可以登入，但選頻道後斷線或連不上**
`tms.IP` 填錯，或防火牆沒有開放頻道的埠。

## 從原始碼架設

只有要修改伺服器程式時才需要。一般使用請下載上面的壓縮檔。

### 需要安裝

| 項目 | 版本 | 說明 |
|---|---|---|
| JDK | **25**（LTS）以上 | [Eclipse Temurin 25](https://adoptium.net/temurin/releases/?version=25&os=windows&arch=x64&package=jdk) 或 [Oracle JDK 25](https://www.oracle.com/java/technologies/downloads/#java25)。必須是 **JDK**，不是 JRE |
| MySQL | 8.0 以上 | [MySQL Community Server](https://dev.mysql.com/downloads/mysql/)，記下 root 密碼 |
| Git | 最新版 | [Git for Windows](https://git-scm.com/download/win) |
| Node.js | 20 以上（選用） | [Node.js](https://nodejs.org/)，只有管理面板需要 |

電腦裡裝了不只一個 Java 時，請把環境變數 `JAVA_HOME` 設成 JDK 25 的安裝資料夾（例如 `C:\Program Files\Java\jdk-25`）。

### 準備與啟動

1. 下載專案：

   ```
   git clone https://github.com/FCL2025/Frija-v113.git
   ```

2. 照下一節準備 WZ 資料。
3. 複製設定檔 `copy Settings.ini.example Settings.ini`，並填入 MySQL 的帳號密碼：

   ```
   tms.User          = root
   tms.Pass          = 你的MySQL密碼
   ```

4. 要使用管理面板的話，在 `panel` 資料夾執行一次 `npm install`。
5. 執行 `Launcher.bat`。程式碼有變動時會先自動編譯，再啟動伺服器。

不需要手動建立或匯入資料庫。第一次啟動會從 `sql\twmsv113.sql` 建立資料庫 `twmsv113`，之後缺少的資料表和欄位也會自動補上。

### 準備 WZ 資料

如果已經用壓縮檔版開過服，直接把它的 `wz` 資料夾複製到專案根目錄就可以。否則請用 [WZ Dumper](https://github.com/Xterminatorz/WZ-Dumper/releases) 把 v113 台服客戶端的 `.wz` 檔
轉換成 XML：

1. 在專案根目錄建立 `wz` 資料夾。
2. 開啟 WZ Dumper，在 `File/Folder` 那一行按 **Select Folder**，選遊戲客戶端的資料夾。
3. 在 `Output` 那一行按 **Select Folder**，選剛才建立的 `wz` 資料夾。
4. 其他選項都不要勾，按 **Dump**，等到顯示 `Finished dumping all WZ Files`。
5. 1.10 版會少掉 `Map.wz` 裡的 `Map` 資料夾。如果 `wz\Map.wz\` 裡直接看到 `Map0`～`Map9`，
   請在裡面建立一個 `Map` 資料夾，把 `Map0`～`Map9` 和 `AreaCode.img.xml` 移進去，
   變成 `wz\Map.wz\Map\Map0\`。

完成後每個 `X.wz` 都是一個**資料夾**，裡面是 `.img.xml` 檔，例如：

```
wz\Base.wz\
wz\Character.wz\
wz\Effect.wz\
wz\Etc.wz\
wz\Item.wz\
wz\Map.wz\
wz\Mob.wz\
wz\Morph.wz\
wz\Npc.wz\
wz\Quest.wz\
wz\Reactor.wz\
wz\Skill.wz\
wz\Sound.wz\
wz\String.wz\
wz\TamingMob.wz\
wz\UI.wz\
```

客戶端如果有編號的 WZ 檔，例如放新版髮型與臉型的 `Character2.wz`，也要轉成 `wz\Character2.wz\`，伺服器會和 `Character.wz` 一起讀取。

伺服器執行中更新 `wz` 裡的檔案，幾秒後會自動重新讀取，不用重新啟動；也可以用 `!reloadwz` 立刻全部重讀。只有已經載入的地圖例外，要用 `!reloadmap <地圖代碼>` 或重新啟動。

### 更新原始碼

先關服，再於專案根目錄執行 `git pull`。下次啟動 `Launcher.bat` 時會自動重新編譯並升級資料庫。
`Settings.ini` 和 `wz\` 不在版本控制裡，不會被改到。有使用管理面板的話，更新後請到 `panel` 資料夾再執行一次 `npm install`。

**`git pull` 出現 `Your local changes ... would be overwritten`**
代表你改過專案裡的檔案（例如腳本）。可以先把修改收起來，更新完再放回去：

```
git stash
git pull
git stash pop
```

### 還原資料庫

**還原備份**（會失去備份之後的所有進度）：先關服，換回備份當時的伺服器版本，再刪掉現在的資料庫並匯入備份：

```
mysql -u root -p -e "DROP DATABASE twmsv113; CREATE DATABASE twmsv113 DEFAULT CHARACTER SET big5 COLLATE big5_chinese_ci"
mysql -u root -p --default-character-set=utf8mb4 twmsv113 -e "source backup/twmsv113-20261220-183000-v0.sql"
```

如果找不到 `mysql` 指令，它在 MySQL 安裝資料夾的 `bin` 裡。

### 編譯與啟動的問題

**啟動後停在開頭，很久都沒有進展**
MySQL 的帳號密碼錯誤，或 MySQL 服務沒有啟動。帳密錯誤時伺服器不會立刻報錯，而是安靜地重試約
30 分鐘。請檢查 `Settings.ini` 的 `tms.User` / `tms.Pass`。

**一啟動就自己結束，訊息提到 `auth_server_channel_ip`**
伺服器連不上資料庫，所以沒辦法自動建立資料庫。請確認 MySQL 服務已經啟動，以及 `Settings.ini` 的
`tms.User` / `tms.Pass` 正確，且這個帳號有建立資料庫的權限（用 root 即可）。

**出現 `ERROR: no JDK found` 或 `that is a JRE, not a JDK`**
沒有安裝 JDK 25，或 `JAVA_HOME` 指到了錯誤的位置。

**出現 `error: release version 25 not supported`**
找到的 JDK 比 25 舊。請安裝 JDK 25，並把 `JAVA_HOME` 指向它。
