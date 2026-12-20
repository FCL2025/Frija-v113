# Frija v113

Frija 是台服（TWMS）v113 私服的伺服器端，免費、開源。

名字取自北歐神話的 Frija，她是奧丁的妻子，而本專案源自 OdinMS。她的名字和英文的 free、friend 同源，原意都是「愛」。

這份文件只說明如何把伺服器架起來。

## 事前準備

| 項目 | 版本 | 下載 | 說明 |
|---|---|---|---|
| Windows | 10 / 11 | | 啟動腳本 `Launcher.bat` 是批次檔 |
| JDK | **25**（LTS）以上 | [Eclipse Temurin 25](https://adoptium.net/temurin/releases/?version=25&os=windows&arch=x64&package=jdk)／[Oracle JDK 25](https://www.oracle.com/java/technologies/downloads/#java25) | 必須是 **JDK**，不是 JRE（啟動前會自動編譯）。建議裝長期支援版 25，Oracle JDK 或任一 OpenJDK 25 發行版皆可 |
| MySQL | 8.0 以上 | [MySQL Community Server](https://dev.mysql.com/downloads/mysql/) | |
| 遊戲客戶端 | v113 台服 | [v113.7z](https://archive.org/download/twms-maplestory/v113.7z) | 用 [7-Zip](https://www.7-zip.org/) 解壓縮。需能連到你的伺服器 IP，**不包含在專案裡** |
| WZ 資料 | v113 台服 | 從上面的客戶端匯出 | 匯出成 XML 格式，**不包含在專案裡**，需自行準備，見[第 3 步](#3-放入-wz-資料) |
| 登入器 | 最新版 | [Frija-TMSLauncher](https://github.com/FCL2025/Frija-TMSLauncher/releases/latest) | 讓客戶端連到你的伺服器，見[第 6 步](#6-連線進遊戲) |
| Node.js | 20 以上（選用） | [Node.js](https://nodejs.org/) | 只有網頁管理面板需要，不裝也能正常開服 |
| Git | 最新版（選用） | [Git for Windows](https://git-scm.com/download/win) | 用來下載專案，之後一行指令就能更新，見[更新到最新版](#更新到最新版) |

伺服器以 4 GB 記憶體啟動，建議機器至少有 8 GB。

## 架設步驟

### 1. 安裝 JDK 25

安裝完成後，開一個新的命令提示字元確認版本：

```
java -version
```

要看到 `25`（或更新的版本）。如果電腦裡裝了不只一個 Java，請把系統環境變數 `JAVA_HOME` 設成 JDK 25
的安裝資料夾（例如 `C:\Program Files\Java\jdk-25`）。

### 2. 安裝 MySQL

安裝 MySQL 8，記下 root 密碼，並確認 MySQL 服務已經啟動。

**不需要手動建立或匯入資料庫。** 伺服器每次啟動時都會自己檢查：資料庫 `twmsv113`、
資料表、欄位缺什麼就補什麼，第一次啟動會從 `sql\twmsv113.sql` 把整個資料庫建好。
之後更新到新版時，資料庫也會自動升級，見[資料庫升級](#資料庫升級)。

### 3. 放入 WZ 資料

用 [WZ Dumper](https://github.com/Xterminatorz/WZ-Dumper/releases) 把 v113 台服客戶端的 `.wz` 檔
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

### 4. 建立設定檔

在專案根目錄複製範本：

```
copy Settings.ini.example Settings.ini
```

打開 `Settings.ini`，**至少**要填 MySQL 的帳號密碼：

```
tms.User          = root
tms.Pass          = 你的MySQL密碼
```

其他常用設定：

| 設定 | 說明 |
|---|---|
| `tms.IP` | 客戶端要連線的 IP。只在本機玩填 `127.0.0.1`；要給其他電腦連線，填這台主機的區網 IP 或公網 IP |
| `tms.Count` | 頻道數量，預設 3 |
| `tms.Exp` / `tms.Meso` / `tms.Drop` | 經驗、楓幣、掉寶倍率 |
| `tms.MaxDamage` | 每一擊的傷害上限，預設 199999，最高 999999999999999。超過 199999 需要使用 [Frija-TMSLauncher](https://github.com/FCL2025/Frija-TMSLauncher) |
| `tms.ServerName` | 伺服器名稱 |

存檔時請保持 UTF-8 編碼（Windows 記事本預設就是）。

伺服器開著的時候也可以直接改這個檔案：存檔後幾秒內就會自動套用，不用重啟——
包括頻道數、各頻道的埠、倍率、資料庫帳密等。唯一的例外是 `tms.Url`（資料庫連線網址），
改了要重啟伺服器才會生效。

### 5. 啟動伺服器

雙擊專案根目錄的 `Launcher.bat`。第一次會先編譯（約 10 秒），接著啟動伺服器並自動建立資料庫。
看到下面這一行就代表開服完成：

```
Loaded Complete ::: 啟動完成於 ...
```

關服時請在伺服器視窗按 **Ctrl+C**，伺服器會先存檔再結束；直接關掉視窗可能來不及存檔。

### 6. 連線進遊戲

台服客戶端原本只會連官方伺服器，而且帶有 HackShield 和 CRC 檢查，直接開
`MapleStory.exe` 連不進私服。請搭配本專案的登入器
[**Frija-TMSLauncher**](https://github.com/FCL2025/Frija-TMSLauncher)（基於 zhyonc 的
[TMSLauncher](https://github.com/zhyonc/TMSLauncher)）。
它會把客戶端的連線導向你的伺服器、拿掉 HackShield 和 CRC 檢查，
傷害上限、傷害字型、HP 與 MP 上限等功能也需要它才會生效。

1. 安裝 [Visual C++ Redistributable x86](https://aka.ms/vs/17/release/vc_redist.x86.exe)。
2. 到 [Releases](https://github.com/FCL2025/Frija-TMSLauncher/releases/latest) 下載 `Frija-TMSLauncher-v*.zip`，
   把裡面的 `Launcher.exe`、`Hook.dll` 和 `Hook.ini` 放進客戶端資料夾（和 `MapleStory.exe` 同一層）。
3. 用記事本開啟 `Hook.ini`，把 `ServerAddr` 改成伺服器的 IP 或網域。伺服器和客戶端在同一台電腦時，
   維持預設的 `127.0.0.1` 就可以。改完存檔，不需要重新編譯。
4. 之後都從 `Launcher.exe` 進遊戲，需要同意系統管理員權限。

`Hook.ini` 的 `LoginServerPort` 請維持 `8484`。其他設定、功能和常見問題請看
[登入器的說明](https://github.com/FCL2025/Frija-TMSLauncher#readme)。

選頻道和進商城時，登入器會照伺服器回傳的 `tms.IP` 連線；只有 `tms.IP` 是 `127.0.0.1` 時，
才改連 `ServerAddr`。所以 `tms.IP` 照第 4 步填就可以。

連線需要的埠和帳號：

- 登入伺服器固定在 **8484** 埠。
- 要讓其他電腦連線，防火牆需開放以下 TCP 埠（只在本機玩不用開）：

  | 埠 | 用途 |
  |---|---|
  | 8484 | 登入 |
  | 8586 起，每個頻道一個 | 頻道（3 個頻道就是 8586、8587、8588） |
  | 8596 | 購物商城 |

- `Settings.ini` 的 `tms.AutoRegister = true` 時，在登入畫面輸入一組**還不存在**的帳號與密碼，
  就會自動建立帳號並登入。從伺服器本機連線（127.0.0.1）註冊的帳號數量不限；
  從其他 IP 連線，每個 IP 只能自動註冊一個帳號。

## 設定 GM（選用）

GM 等級 `3` 是管理員，可以在遊戲內使用 `!` 開頭的 GM 指令。角色在線上或離線都可以改，以下任一種方式：

- **管理面板**（見下一節）：「玩家」→ 在角色上按右鍵 → 「GM 等級」→ 選 `3`。角色在線上時立即生效，離線則下次登入生效。
- **遊戲內指令**（需要已經是 GM）：`!setgm 角色名稱 3`。對方在線上時立即生效，離線則下次登入生效。
- **資料庫**（角色要離線）：

  ```sql
  UPDATE twmsv113.characters SET gm = 3 WHERE name = '角色名稱';
  ```

第一個 GM 請用管理面板或資料庫來設定。

## 管理面板（選用）

需要先安裝 Node.js 20 以上，然後只要做一次：

```
cd panel
npm install
```

之後照常啟動 `Launcher.bat`，它會自動建置面板。伺服器開好後，用瀏覽器開
<http://127.0.0.1:8080/>，登入用的 Token 會印在伺服器視窗裡。面板只能從伺服器本機開啟。

## 更新到最新版

**先關服**（在伺服器視窗按 Ctrl+C），然後在專案根目錄開啟命令提示字元，執行：

```
git pull
```

這樣就完成了。下次啟動 `Launcher.bat` 時會自動重新編譯，並把資料庫升級到新版，不用自己處理 SQL。

- `Settings.ini` 和 `wz\` 不在版本控制裡，`git pull` 不會改到它們，設定和 WZ 資料都會保留。
- 有使用管理面板的話，更新後請到 `panel` 資料夾再執行一次 `npm install`。

**還沒用 git 下載過專案**
先安裝 [Git for Windows](https://git-scm.com/download/win)，再執行：

```
git clone https://github.com/FCL2025/Frija-v113.git
```

用 GitHub「Download ZIP」下載的資料夾沒有 git 紀錄，無法用 `git pull` 更新。請改用上面的指令重新下載一份，
再把舊資料夾的 `Settings.ini` 和 `wz\` 複製過去。

**`git pull` 出現 `Your local changes ... would be overwritten`**
代表你改過專案裡的檔案（例如腳本）。可以先把修改收起來，更新完再放回去：

```
git stash
git pull
git stash pop
```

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

**還原備份**（會失去備份之後的所有進度）：先關服，換回備份當時的伺服器版本，再刪掉現在的資料庫並匯入備份：

```
mysql -u root -p -e "DROP DATABASE twmsv113; CREATE DATABASE twmsv113 DEFAULT CHARACTER SET big5 COLLATE big5_chinese_ci"
mysql -u root -p --default-character-set=utf8mb4 twmsv113 -e "source backup/twmsv113-20261220-183000-v0.sql"
```

如果找不到 `mysql` 指令，它在 MySQL 安裝資料夾的 `bin` 裡。

## 常見問題

**啟動後停在開頭，很久都沒有進展**
MySQL 的帳號密碼錯誤，或 MySQL 服務沒有啟動。帳密錯誤時伺服器不會立刻報錯，而是安靜地重試約
30 分鐘。請檢查 `Settings.ini` 的 `tms.User` / `tms.Pass`。

**一啟動就自己結束，訊息提到 `auth_server_channel_ip`**
伺服器連不上資料庫，所以沒辦法自動建立資料庫。請確認 MySQL 服務已經啟動，以及 `Settings.ini` 的
`tms.User` / `tms.Pass` 正確，且這個帳號有建立資料庫的權限（用 root 即可）。

**出現「伺服器無法啟動」和「升級」或「第幾版」的訊息**
資料庫沒有升級完成，或換回了舊版伺服器。見[資料庫升級](#資料庫升級)。

**出現 `ERROR: no JDK found` 或 `that is a JRE, not a JDK`**
沒有安裝 JDK 25，或 `JAVA_HOME` 指到了錯誤的位置。請重做第 1 步。

**出現 `error: release version 25 not supported`**
找到的 JDK 比 25 舊。請安裝 JDK 25，並把 `JAVA_HOME` 指向它。

**可以登入，但選頻道後斷線或連不上**
`tms.IP` 填錯，或防火牆沒有開放頻道的埠。
