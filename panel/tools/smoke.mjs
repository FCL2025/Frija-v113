// 管理面板的煙霧測試：用 CDP 驅動無頭 Chrome，對著「正在執行的伺服器」跑一遍。
//
//   node panel/tools/smoke.mjs [token] [http://127.0.0.1:8080/]
//
// 伺服器設了 tms.PanelToken 才需要給 token（要指定 baseUrl 又沒有 token 時，token 寫 ""）。
// 登入（有 token 時）→ 走過每個分頁 → 實際按下倍率 / 廣播 / reload / 設定編輯（改完會改回去）→ 登出，
// 期間收集 console 錯誤與 4xx/5xx 回應，並把每個畫面截圖到 panel/tools/shots/。
// 只用 Node 24 內建的 fetch 與 WebSocket，沒有任何依賴。這個 repo 沒有測試套件，
// 這支腳本是最接近的東西。

import { spawn } from 'node:child_process'
import { existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const HERE = path.dirname(fileURLToPath(import.meta.url))
const TOKEN = process.argv[2] || null
const BASE = (process.argv[3] ?? 'http://127.0.0.1:8080/').replace(/\/?$/, '/')
const AUTH = TOKEN ? { Authorization: 'Bearer ' + TOKEN } : {}
const CHROME = [
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
  'C:/Program Files (x86)/Google/Chrome/Application/chrome.exe',
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
  '/usr/bin/google-chrome',
  '/usr/bin/chromium',
].find((p) => existsSync(p))
if (!CHROME) {
  console.error('找不到 Chrome / Edge')
  process.exit(2)
}
const PORT = 9333
const SHOTS = path.join(HERE, 'shots')
const PROFILE = path.join(HERE, '.chrome-profile')
rmSync(PROFILE, { recursive: true, force: true })
mkdirSync(SHOTS, { recursive: true })
const INI = path.join(HERE, '..', '..', 'Settings.ini')
const iniBefore = readFileSync(INI)

const chrome = spawn(CHROME, [
  '--headless=new', `--remote-debugging-port=${PORT}`, `--user-data-dir=${PROFILE}`,
  '--window-size=1400,900', '--no-first-run', '--no-default-browser-check', '--disable-gpu', 'about:blank',
], { stdio: 'ignore' })
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

let page
for (let i = 0; i < 50 && !page; i++) {
  try {
    page = (await (await fetch(`http://127.0.0.1:${PORT}/json`)).json()).find((t) => t.type === 'page')
  } catch { /* not up yet */ }
  if (!page) await sleep(200)
}
if (!page) {
  chrome.kill()
  throw new Error('devtools not reachable')
}
const ws = new WebSocket(page.webSocketDebuggerUrl)
await new Promise((res, rej) => { ws.onopen = res; ws.onerror = rej })

let seq = 0
const pending = new Map()
const errors = []
ws.onmessage = (ev) => {
  const m = JSON.parse(ev.data)
  if (m.id && pending.has(m.id)) {
    const p = pending.get(m.id)
    pending.delete(m.id)
    m.error ? p.rej(new Error(m.error.message)) : p.res(m.result)
    return
  }
  if (m.method === 'Runtime.exceptionThrown') errors.push('[exception] ' + (m.params.exceptionDetails.exception?.description ?? m.params.exceptionDetails.text))
  if (m.method === 'Runtime.consoleAPICalled' && (m.params.type === 'error' || m.params.type === 'warning')) {
    errors.push(`[console.${m.params.type}] ` + m.params.args.map((a) => a.value ?? a.description ?? JSON.stringify(a)).join(' '))
  }
  if (m.method === 'Network.loadingFailed') errors.push('[network] ' + m.params.errorText)
  if (m.method === 'Network.responseReceived' && m.params.response.status >= 400 && !m.params.response.url.endsWith('/api/ping')) {
    errors.push(`[http ${m.params.response.status}] ${m.params.response.url}`)
  }
}
const send = (method, params = {}) => new Promise((res, rej) => {
  const id = ++seq
  pending.set(id, { res, rej })
  ws.send(JSON.stringify({ id, method, params }))
})
const ev = async (expression) => {
  const r = await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true })
  if (r.exceptionDetails) throw new Error('eval failed: ' + (r.exceptionDetails.exception?.description ?? r.exceptionDetails.text))
  return r.result.value
}
const shot = async (name) => writeFileSync(path.join(SHOTS, name + '.png'), Buffer.from((await send('Page.captureScreenshot', { format: 'png' })).data, 'base64'))
const text = () => ev('document.body.innerText')
const go = async (hash, wait = 1800) => { await ev(`location.hash = ${JSON.stringify(hash)}`); await sleep(wait); return text() }
// React 受控輸入要用原生 setter 再派發 input 事件才會更新 state
const setInput = (sel, val) => ev(`(() => { const i = ${sel}; const proto = i.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype; Object.getOwnPropertyDescriptor(proto, 'value').set.call(i, ${JSON.stringify(val)}); i.dispatchEvent(new Event('input', { bubbles: true })) })()`)
const clickButton = (txt) => ev(`(() => { const b = [...document.querySelectorAll('button')].find((b) => b.textContent.trim().includes(${JSON.stringify(txt)})); if (!b) return false; b.click(); return true })()`)
// Radix 的 Tabs 聽的是 pointer 事件，不是 click
const clickTab = (txt) => ev(`(() => { const el = [...document.querySelectorAll('[role=tab]')].find((x) => x.textContent.includes(${JSON.stringify(txt)})); if (!el) return false; for (const t of ['pointerdown', 'mousedown', 'pointerup', 'mouseup', 'click']) el.dispatchEvent(new MouseEvent(t, { bubbles: true, button: 0, buttons: t.endsWith('down') ? 1 : 0 })); return true })()`)
const api = async (p) => (await fetch(BASE.replace(/\/$/, '') + p, { headers: AUTH })).json()

const results = []
const check = (name, ok, extra = '') => { results.push(`${ok ? 'PASS' : 'FAIL'} ${name}${extra ? ' — ' + extra : ''}`) }

try {
  await send('Page.enable'); await send('Runtime.enable'); await send('Network.enable')
  await send('Emulation.setDeviceMetricsOverride', { width: 1400, height: 900, deviceScaleFactor: 1, mobile: false })

  // --- 登入 ---------------------------------------------------------------
  await send('Page.navigate', { url: BASE }); await sleep(1200)
  await ev('localStorage.clear()'); await send('Page.reload'); await sleep(1500)
  let t = await text()
  if (TOKEN) {
    check('登入頁', /Token/.test(t))
    await shot('01-login')
    await setInput(`document.querySelector('input')`, 'wrong-token'); await ev(`document.querySelector('form').requestSubmit()`); await sleep(800)
    check('錯誤 token 被拒', /Token 錯誤/.test(await text()))
    await setInput(`document.querySelector('input')`, TOKEN); await ev(`document.querySelector('form').requestSubmit()`); await sleep(2500)
    t = await text()
  } else {
    await sleep(1000)
    t = await text()
    check('不需登入：直接進主畫面、沒有登出按鈕', !/tms\.PanelToken/.test(t) && !/登出/.test(t))
  }
  check('登入後進儀表板', /線上人數/.test(t) && /頻道數/.test(t))
  const ping = await api('/api/ping')
  check('中文伺服器名稱顯示正確', t.includes(ping.serverName), ping.serverName)
  await shot('02-dashboard')

  // --- 唯讀分頁 -----------------------------------------------------------
  const channels = await api('/api/channels')
  t = await go('channels')
  check('頻道表列數正確', channels.every((c) => t.includes(c.ip)), `${channels.length} 個頻道`)
  await shot('03-channels')
  t = await go('players')
  const players = await api('/api/players')
  check('玩家', players.length === 0 ? /還沒有任何角色/.test(t) : t.includes(`共 ${players.length.toLocaleString()} 個角色`) && players.filter((p) => p.online).slice(0, 50).every((p) => t.includes(p.name)), `${players.length} 個角色`)
  await shot('04-players')
  if (players.length > 0) {
    // 只開選單，不改玩家的資料
    await ev(`(() => { const tr = document.querySelector('tbody tr'); const r = tr.getBoundingClientRect(); tr.dispatchEvent(new MouseEvent('contextmenu', { bubbles: true, cancelable: true, button: 2, clientX: r.x + 40, clientY: r.y + 10 })) })()`); await sleep(500)
    t = await text()
    check('玩家：右鍵選單', /編輯角色/.test(t) && /GM 等級/.test(t) && /踢下線/.test(t))
    await shot('04-players-menu')
    await send('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 }); await sleep(300)
  }
  t = await go('logs')
  check('日誌分頁', /日誌/.test(t))
  await shot('05-logs')

  t = await go('commands')
  const commands = await api('/api/commands')
  check('GM 指令', commands.length > 0 && commands.every((c) => t.includes(c.name) && t.includes(c.description)), `${commands.length} 個指令`)
  await shot('05-commands')

  // --- 遊戲設置 -----------------------------------------------------------
  t = await go('game')
  const exp0 = channels[0]?.expRate ?? 1
  const expVal = await ev(`document.getElementById('rate-exp')?.value`)
  check('倍率表單預填線上值', expVal === String(exp0), `value=${expVal}`)
  check('GM 自動隱身開關', await ev(`document.getElementById('gm-auto-hide')?.getAttribute('role') === 'switch'`))
  check('新角色欄位全開開關', await ev(`document.getElementById('new-char-full-slots')?.getAttribute('role') === 'switch'`))
  await go('launcher'); await shot('06-launcher')
  check('傷害上限表單', Number(await ev(`document.getElementById('max-damage')?.value`)) >= 1)
  await go('game')
  await shot('06-game')

  await setInput(`document.getElementById('rate-exp')`, String(exp0 + 1)); await sleep(100)
  check('倍率：按下套用', await clickButton('套用並保存')); await sleep(1500)
  check('倍率：三態顯示「已套用且已保存」', /已套用且已保存/.test(await text()))
  check('倍率：每個頻道都變了', (await api('/api/channels')).every((c) => c.expRate === exp0 + 1))
  check('倍率：寫回 ini', new RegExp(`tms\\.Exp\\s+= ${exp0 + 1}\\r?\\n`).test(readFileSync(INI, 'utf8')))
  await shot('07-rates-applied')
  await setInput(`document.getElementById('rate-exp')`, String(exp0)); await clickButton('套用並保存'); await sleep(1200)
  check('倍率：改回原值', (await api('/api/channels')).every((c) => c.expRate === exp0))

  // --- 即時操作 -----------------------------------------------------------
  t = await go('actions')
  check('七組 reload', (t.match(/重載/g) || []).length >= 7)
  check('關機警語', /面板無法重新啟動伺服器/.test(t))
  await shot('06-actions')

  await setInput(`document.getElementById('broadcast-message')`, '面板煙霧測試廣播'); await sleep(100)
  check('廣播：送出', await clickButton('送出')); await sleep(1200)
  check('廣播：結果', /已送給 \d+ 位玩家/.test(await text()))

  await ev(`(() => { const li = [...document.querySelectorAll('li')].find((l) => l.textContent.includes('掉寶') && l.querySelector('button')); li.querySelector('button').click() })()`); await sleep(1500)
  check('reload 掉寶：完成', /完成 · \d+ ms/.test(await text()))
  await shot('08-actions-after')

  // --- 設定檔 -------------------------------------------------------------
  t = await go('settings', 2200)
  check('設定：列出項目', /tms\.Url/.test(t) && /tms\.Exp/.test(t))
  check('設定：密碼不外流', /不會離開伺服器/.test(t) && !/tms\.Pass[\s\S]{0,60}(root|password)/.test(t))
  await shot('09-settings')
  const limit0 = (await api('/api/status')).userLimit
  await ev(`(() => { const row = document.querySelector('[data-setting="tms.UserLimit"]'); row.querySelector('button').click() })()`); await sleep(400)
  await setInput(`document.querySelector('[data-setting="tms.UserLimit"] input')`, String(limit0 + 50)); await sleep(100)
  check('設定：保存（立即生效）', await clickButton('保存（立即生效）')); await sleep(1500)
  check('設定：三態顯示「已套用且已保存」', /已套用且已保存/.test(await text()))
  check('設定：UserLimit 線上生效', (await api('/api/status')).userLimit === limit0 + 50)
  await shot('10-settings-edited')
  await ev(`(() => { const row = document.querySelector('[data-setting="tms.UserLimit"]'); row.querySelector('button').click() })()`); await sleep(400)
  await setInput(`document.querySelector('[data-setting="tms.UserLimit"] input')`, String(limit0)); await clickButton('保存（立即生效）'); await sleep(1200)
  check('設定：改回原值', (await api('/api/status')).userLimit === limit0)

  // --- 腳本 ---------------------------------------------------------------
  t = await go('scripts', 3000)
  check('腳本：分類與數量', /NPC/.test(t) && /傳送點/.test(t))
  await ev(`document.querySelector('ul button')?.click()`); await sleep(2500)
  const cm = await ev(`document.querySelector('.cm-content')?.textContent?.slice(0, 200) ?? ''`)
  check('腳本：編輯器載入內容', cm.length > 20, cm.slice(0, 50).replace(/\n/g, ' | '))
  await shot('11-scripts-editor')
  await setInput(`[...document.querySelectorAll('input')].find((x) => x.placeholder.includes('全文搜尋'))`, 'importPackage'); await sleep(2500)
  check('腳本：全文搜尋', /處命中/.test(await text()))
  await shot('12-scripts-search')
  await setInput(`[...document.querySelectorAll('input')].find((x) => x.placeholder.includes('全文搜尋'))`, ''); await sleep(500)
  check('腳本：切到傳送點分頁', await clickTab('傳送點')); await sleep(800)
  await setInput(`[...document.querySelectorAll('input')].find((x) => x.placeholder.includes('依檔名過濾'))`, 'gh17'); await sleep(600)
  // gh17.js 是 Phase 7 修回 BIG5 的九支之一：現在要能正常開，而且不再掛「不是合法的 BIG5」警語。
  const openedRepaired = await ev(`(() => { const b = [...document.querySelectorAll('ul button')].find((b) => b.textContent.includes('gh17.js')); if (!b) return false; b.click(); return true })()`); await sleep(2000)
  if (openedRepaired) check('腳本：修好的傳送點不再被標示為壞檔', !/不是合法的 BIG5/.test(await text()))
  const gh17 = await api('/api/scripts/file/portal/gh17.js')
  check('腳本：gh17.js 讀回 encodingOk', gh17.encodingOk === true && gh17.detectedEncoding === 'BIG5')
  await shot('13-scripts-repaired-portal')
  // 編碼守門：塞一個 BIG5 寫不出來的字元，存檔必須被擋下並指出位置，而且不能碰到檔案。
  const guard = await fetch(BASE.replace(/\/$/, '') + '/api/scripts/file/portal/gh17.js', {
    method: 'PUT', headers: { ...AUTH, 'Content-Type': 'application/json' },
    body: JSON.stringify({ content: gh17.content + '\r\n// \u{1F600}\r\n' }),
  })
  const guardBody = await guard.json()
  check('腳本：BIG5 編不出來的字元被擋下', guard.status === 400 && /無法以 BIG5 儲存/.test(guardBody.error ?? '')
    && Array.isArray(guardBody.details?.unencodable) && guardBody.details.unencodable[0]?.codePoint === 'U+1F600',
    guardBody.error ?? '')
  const gh17After = await api('/api/scripts/file/portal/gh17.js')
  check('腳本：被擋下的存檔沒有動到檔案', gh17After.modified === gh17.modified && gh17After.size === gh17.size)


  // --- 帳號與角色 ---------------------------------------------------------
  t = await go('accounts', 2500)
  check('帳號：分頁載入', /帳號與角色/.test(t) && /IP 封鎖/.test(t))
  const accounts = await api('/api/accounts?size=1')
  if (accounts.total > 0) {
    const acc = accounts.items[0]
    check('帳號：表格有資料', t.includes(acc.name), acc.name)
    await ev(`[...document.querySelectorAll('td button')].find((b) => b.textContent.trim() === ${JSON.stringify(acc.name)})?.click()`); await sleep(1500)
    t = await text()
    // innerText 不保證 flex 子元素之間有空白，所以名稱與標題之間允許任意空白
    check('帳號：對話框開啟', t.replace(/\s+/g, '').includes('帳號' + acc.name) && /封鎖狀態/.test(t))
    await shot('15-account-dialog')
    // points +1 → 儲存 → 還原
    await setInput(`document.getElementById('acc-points')`, String(acc.points + 1)); await sleep(100)
    check('帳號：儲存', await clickButton('儲存')); await sleep(1500)
    check('帳號：寫入結果', (await text()).replace(/\s+/g, '').includes('已寫入points'))
    check('帳號：資料庫已更新', (await api('/api/accounts/' + acc.id)).account.points === acc.points + 1)
    await setInput(`document.getElementById('acc-points')`, String(acc.points)); await clickButton('儲存'); await sleep(1200)
    check('帳號：還原', (await api('/api/accounts/' + acc.id)).account.points === acc.points)
    await ev(`document.querySelector('[role=dialog] button[aria-label], [role=dialog] [data-slot="dialog-close"]')?.click()`); await sleep(500)
    await ev(`document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))`); await sleep(500)
  } else {
    check('帳號：空狀態', /沒有符合的帳號/.test(t))
  }
  check('角色：切換分頁', await clickTab('角色')); await sleep(2000)
  t = await text()
  const chars = await api('/api/characters?size=1')
  if (chars.total > 0) {
    const chr = chars.items[0]
    check('角色：表格有資料', t.includes(chr.name), chr.name)
    await ev(`[...document.querySelectorAll('td button')].find((b) => b.textContent.trim() === ${JSON.stringify(chr.name)})?.click()`); await sleep(1500)
    t = await text()
    check('角色：對話框開啟', /角色 /.test(t) && /最大 HP/.test(t))
    await shot('16-character-dialog')
    if (!chr.online) {
      await setInput(`document.getElementById('chr-fame')`, String(chr.fame + 1)); await sleep(100)
      check('角色：儲存', await clickButton('儲存')); await sleep(1500)
      check('角色：寫入結果', (await text()).replace(/\s+/g, '').includes('已寫入fame'))
      await setInput(`document.getElementById('chr-fame')`, String(chr.fame)); await clickButton('儲存'); await sleep(1200)
      const restored = await api('/api/characters/' + chr.id)
      check('角色：還原', restored.fame === chr.fame)
      check('角色：GM 等級沒有被改到', restored.gm === chr.gm, `${chr.gm} → ${restored.gm}`)
    } else {
      check('角色：線上角色拒絕編輯', /儲存會被拒絕/.test(t))
    }
    await ev(`document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))`); await sleep(500)
  }
  check('IP 封鎖：切換分頁', await clickTab('IP 封鎖')); await sleep(1500)
  await setInput(`[...document.querySelectorAll('input')].find((x) => x.placeholder.includes('IP'))`, '10.255.255.254'); await sleep(100)
  check('IP 封鎖：新增', await clickButton('新增封鎖')); await sleep(1500)
  t = await text()
  check('IP 封鎖：列表顯示', /\/10\.255\.255\.254/.test(t))
  await shot('17-ip-bans')
  const banId = (await api('/api/bans/ip')).items.find((b) => b.value === '/10.255.255.254')?.id
  await ev(`(() => { const li = [...document.querySelectorAll('li')].find((l) => l.textContent.includes('/10.255.255.254')); li?.querySelector('button')?.click() })()`); await sleep(1500)
  check('IP 封鎖：解除', !(await api('/api/bans/ip')).items.some((b) => b.id === banId))


  // --- 掉寶與商店 ---------------------------------------------------------
  t = await go('data', 2500)
  check('掉寶：分頁載入', /全域掉寶/.test(t))
  // 用名稱搜尋框選一隻怪：打字 → 等下拉 → 點第一個
  await setInput(`[...document.querySelectorAll('input[role=combobox]')][0]`, '嫩寶'); await sleep(1200)
  const picked = await ev(`(() => { const o = document.querySelector('[role=listbox] [role=option]'); if (!o) return null; const name = o.textContent; o.dispatchEvent(new MouseEvent('mousedown', { bubbles: true })); return name })()`); await sleep(1500)
  check('掉寶：名稱搜尋選到怪物', !!picked, picked ?? '')
  t = await text()
  check('掉寶：表格有資料', /嫩寶/.test(t) && /%/.test(t))
  await shot('18-drops')
  // 新增一筆 → 刪除
  const before = (await api('/api/drops?mob=100100&size=200')).total
  check('掉寶：開新增對話框', await clickButton('新增掉寶')); await sleep(800)
  await setInput(`[...document.querySelectorAll('[role=dialog] input[role=combobox]')][0]`, '紅色藥水'); await sleep(1200)
  await ev(`document.querySelector('[role=dialog] [role=listbox] [role=option]')?.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))`); await sleep(400)
  await setInput(`document.getElementById('drop-chance')`, '4321'); await sleep(100)
  check('掉寶：存檔', await clickButton('存檔並重載掉寶')); await sleep(1800)
  const after = await api('/api/drops?mob=100100&size=200')
  check('掉寶：新增成功', after.total === before + 1, `${before} → ${after.total}`)
  const added = after.items.find((d) => d.chance === 4321 && d.itemid === 2000000)
  if (added) {
    await ev(`(() => { const tr = [...document.querySelectorAll('tr')].find((r) => r.textContent.includes('#' + ${added.id}) || r.firstElementChild?.textContent?.trim() === String(${added.id})); const b = tr && [...tr.querySelectorAll('button')].find((x) => x.title === '刪除'); window.confirm = () => true; b?.click() })()`); await sleep(1500)
    check('掉寶：刪除成功', (await api('/api/drops?mob=100100&size=200')).total === before)
  }
  check('全域掉寶：切換分頁', await clickTab('全域掉寶')); await sleep(1500)
  check('全域掉寶：列表', /新增全域掉寶/.test(await text()))

  // --- 打怪點數 -----------------------------------------------------------
  const tiers = async () => (await api('/api/drops/global')).filter((d) => d.itemid === 0)
  const tiersBefore = (await tiers()).length
  check('打怪點數：切換分頁', await clickTab('打怪點數')); await sleep(1500)
  check('打怪點數：開新增對話框', await clickButton('新增區間')); await sleep(800)
  await setInput(`document.getElementById('points-min')`, '30'); await setInput(`document.getElementById('points-max')`, '20'); await sleep(200)
  check('打怪點數：最少大於最多被擋下', /最少不能大於最多/.test(await text()) && await ev(`document.querySelector('[role=dialog] button[type=submit]').disabled`))
  await setInput(`document.getElementById('points-max')`, '70'); await setInput(`document.getElementById('points-chance')`, '2.5'); await sleep(200)
  await shot('23-mob-points-dialog')
  check('打怪點數：存檔', await clickButton('存檔並生效')); await sleep(1500)
  const tier = (await tiers()).find((d) => d.minimum_quantity === 30 && d.maximum_quantity === 70)
  check('打怪點數：新增成功', tier?.chance === 25000 && /30 – 70 點/.test(await text()))
  await shot('24-mob-points')
  await ev(`window.confirm = () => true`)
  await ev(`[...document.querySelectorAll('tr')].find((r) => r.textContent.includes('30 – 70 點'))?.querySelector('button[title="刪除"]')?.click()`); await sleep(1200)
  check('打怪點數：刪除並還原', (await tiers()).length === tiersBefore)
  await go('shops', 2000)
  await ev(`document.querySelector('ul button')?.click()`); await sleep(1500)
  t = await text()
  check('商店：品項表格', /加入道具/.test(t) && /position/.test(t))
  await shot('19-shops')
  await go('cashshop', 2000)
  await setInput(`[...document.querySelectorAll('input')].find((x) => x.placeholder.includes('SN'))`, '潛水鏡'); await sleep(1500)
  t = await text()
  check('商城：搜尋結果', /潛水鏡/.test(t) && /共 \d+ 筆/.test(t))
  await shot('20-cashshop')

  // --- 道具效果 -----------------------------------------------------------
  t = await go('equipeffects', 2000)
  check('道具效果：分頁載入', /新增道具/.test(t) && /生怪速率/.test(t))
  const effects = await api('/api/equip-effects')
  const equip = (await api('/api/names/items?q=帽&limit=200')).find((h) => Math.floor(h.id / 1000000) === 1 && !effects.some((e) => e.itemid === h.id))
  check('道具效果：開新增對話框', await clickButton('新增道具')); await sleep(800)
  await setInput(`document.querySelector('[role=dialog] input[role=combobox]')`, String(equip.id)); await sleep(1200)
  await ev(`document.querySelector('[role=dialog] [role=listbox] [role=option]')?.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))`); await sleep(400)
  await setInput(`document.getElementById('effect-count')`, '1.25'); await sleep(200)
  check('道具效果：兩位小數被擋下', /最多一位小數/.test(await text()) && await ev(`document.querySelector('[role=dialog] button[type=submit]').disabled`))
  await setInput(`document.getElementById('effect-count')`, '1.5')
  await setInput(`document.getElementById('effect-speed')`, '1.2'); await sleep(200)
  t = await text()
  check('道具效果：預覽數量與秒數', /→ 38 隻/.test(t) && /→ 每 7.5 秒/.test(t))
  await ev(`document.getElementById('effect-pet').click()`); await sleep(300)
  await setInput(`document.getElementById('effect-pet-range')`, '3000'); await sleep(200)
  check('道具效果：吸取範圍過大被擋下', /請輸入 50 到 2000/.test(await text()) && await ev(`document.querySelector('[role=dialog] button[type=submit]').disabled`))
  await setInput(`document.getElementById('effect-pet-range')`, '450'); await sleep(200)
  const dialogBlocked = `document.querySelector('[role=dialog] button[type=submit]').disabled`
  await ev(`document.getElementById('effect-skill').click()`); await sleep(300)
  check('道具效果：沒有輸入技能代碼時提示', /請輸入技能代碼/.test(await text()) && await ev(dialogBlocked))
  await setInput(`document.getElementById('effect-skill-code')`, '99999999'); await sleep(1000)
  check('道具效果：錯誤的技能代碼被擋下', /找不到這個技能代碼/.test(await text()) && await ev(dialogBlocked))
  await setInput(`document.getElementById('effect-skill-code')`, '4100000'); await sleep(1000)
  check('道具效果：被動技能被擋下', /這是被動技能/.test(await text()) && await ev(dialogBlocked))
  await setInput(`document.getElementById('effect-skill-code')`, '4111006'); await sleep(1000)
  t = await text()
  check('道具效果：預覽技能名稱', /二段跳/.test(t) && /最高 20 級/.test(t) && !(await ev(dialogBlocked)))
  await setInput(`document.getElementById('effect-skill-level')`, '21'); await sleep(200)
  check('道具效果：技能等級過高被擋下', /等級請輸入 1 到 20/.test(await text()) && await ev(dialogBlocked))
  await shot('21a-equip-skill-error')
  await setInput(`document.getElementById('effect-skill-level')`, '15'); await sleep(200)
  await shot('21-equip-effect-dialog')
  check('道具效果：存檔', await clickButton('存檔並生效')); await sleep(1500)
  const saved = (await api('/api/equip-effects')).find((e) => e.itemid === equip.id)
  check('道具效果：裝備預設只有穿著時生效', saved?.in_bag === false && saved?.in_storage === false)
  check('道具效果：新增成功', saved?.mob_count === 1.5 && saved?.spawn_speed === 1.2 && saved?.pet_loot_range === 450 && (await text()).includes('每 7.5 秒'), equip.name)
  check('道具效果：附加技能', saved?.skillid === 4111006 && saved?.skill_level === 15 && saved?.skillName === '二段跳' && (await text()).includes('Lv. 15'))
  await ev(`window.confirm = () => true`)
  // 不能穿的道具：預設放在背包生效，兩個位置都關掉就不能存檔
  const leaf = (await api('/api/names/items?q=楓葉&limit=200')).find((h) => Math.floor(h.id / 1000000) === 4 && !effects.some((e) => e.itemid === h.id))
  await clickButton('新增道具'); await sleep(800)
  await setInput(`document.querySelector('[role=dialog] input[role=combobox]')`, String(leaf.id)); await sleep(1200)
  await ev(`document.querySelector('[role=dialog] [role=listbox] [role=option]')?.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))`); await sleep(400)
  await setInput(`document.getElementById('effect-count')`, '1.5'); await sleep(200)
  const placeOn = (id) => ev(`document.getElementById('${id}')?.getAttribute('aria-checked') === 'true'`)
  check('道具效果：道具預設放在背包生效', await placeOn('effect-bag') && !(await placeOn('effect-storage')) && !(await ev(`!!document.getElementById('effect-worn')`)) && !(await ev(dialogBlocked)))
  await ev(`document.getElementById('effect-bag').click()`); await sleep(200)
  check('道具效果：沒有生效位置被擋下', /請至少開啟一個生效位置/.test(await text()) && await ev(dialogBlocked))
  await shot('21b-item-effect-no-place')
  await ev(`document.getElementById('effect-storage').click()`); await sleep(200)
  await clickButton('存檔並生效'); await sleep(1500)
  const stored = (await api('/api/equip-effects')).find((e) => e.itemid === leaf.id)
  check('道具效果：只在倉庫生效', stored?.in_bag === false && stored?.in_storage === true, leaf.name)
  await shot('22-equip-effects')
  await clickTab('其他道具'); await sleep(300)
  t = await text()
  check('道具效果：分類篩選', t.includes(String(leaf.id)) && !t.includes(String(equip.id)))
  await clickTab('全部'); await sleep(300)
  for (const id of [equip.id, leaf.id]) {
    await ev(`[...document.querySelectorAll('tr')].find((r) => r.textContent.includes('${id}'))?.querySelector('button[title="刪除"]')?.click()`); await sleep(1200)
  }
  check('道具效果：刪除並還原', (await api('/api/equip-effects')).length === effects.length)

  // --- 轉蛋機 -------------------------------------------------------------
  t = await go('gachapon', 2500)
  const machines = await api('/api/gachapon')
  check('轉蛋機：清單', machines.length > 0 && machines.every((m) => t.includes(m.name)), `${machines.length} 台`)
  await shot('25-gachapon')
  const pickName = async (selector, q) => {
    await setInput(selector, q); await sleep(1200)
    await ev(`document.querySelector('[role=listbox] [role=option]')?.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))`); await sleep(500)
  }
  const npc = (await api('/api/names/npcs?q=瑪麗&limit=200')).find((h) => !machines.some((m) => m.npcid === h.id))
  check('轉蛋機：開新增對話框', await clickButton('新增轉蛋機')); await sleep(800)
  await pickName(`document.querySelector('[role=dialog] input[role=combobox]')`, String(npc.id))
  await setInput(`document.getElementById('gacha-new-name')`, '測試轉蛋機'); await sleep(200)
  await ev(`document.querySelector('[role=dialog] button[type=submit]').click()`); await sleep(2000)
  check('轉蛋機：新增成功，預設停用', (await api('/api/gachapon')).find((m) => m.npcid === npc.id)?.enabled === false)
  const addPrize = `[...document.querySelectorAll('input[role=combobox]')].at(-1)`
  await pickName(addPrize, '2000000')
  await pickName(addPrize, '1302000')
  const chance = (id) => `[...document.querySelectorAll('tr')].find((r) => r.textContent.includes('${id}')).querySelector('input[placeholder=平分]')`
  await setInput(chance(1302000), '120'); await sleep(300)
  check('轉蛋機：錯誤的機率被擋下', /機率不正確/.test(await text()))
  await setInput(chance(1302000), '100'); await sleep(300)
  check('轉蛋機：沒有剩下的機率被擋下', /沒有剩下的機率/.test(await text()))
  await setInput(chance(1302000), '1.5'); await sleep(300)
  check('轉蛋機：平分剩下的機率', /其餘 98.5% 由 1 個獎品平分/.test(await text()))
  await ev(`document.getElementById('gacha-enabled').click()`); await sleep(200)
  await shot('26-gachapon-editor')
  check('轉蛋機：存檔', await clickButton('存檔並生效')); await sleep(1800)
  const machine = await api('/api/gachapon/' + npc.id)
  check('轉蛋機：存檔成功', machine.enabled && machine.prizes.length === 2 && machine.prizes.find((p) => p.itemid === 1302000)?.chance === 15000
    && machine.prizes.find((p) => p.itemid === 2000000)?.chance === null && /已存檔並生效/.test(await text()))
  await ev(`window.confirm = () => true`)
  await clickButton('刪除這台'); await sleep(1800)
  check('轉蛋機：刪除並還原', (await api('/api/gachapon')).length === machines.length)

  // --- 強化合成 -----------------------------------------------------------
  t = await go('maker', 3000)
  const recipes = await api('/api/maker')
  const original = recipes.find((r) => r.original && !r.changed && r.equip && r.materials.length > 0 && r.itemName)
  check('強化合成：清單', recipes.length > 700 && t.includes(`${recipes.length.toLocaleString('en-US')} 個配方`), `${recipes.length} 個`)
  await setInput(`document.getElementById('maker-search')`, String(original.itemid)); await sleep(500)
  await ev(`document.querySelector('[aria-label="配方清單"] button').click()`); await sleep(500)
  await setInput(`document.getElementById('maker-level')`, '77'); await sleep(200)
  await shot('27-maker')
  check('強化合成：存檔', await clickButton('存檔並生效')); await sleep(1800)
  let maker = (await api('/api/maker')).find((r) => r.itemid === original.itemid)
  check('強化合成：修改成功，其他欄位不變', maker.changed && maker.enabled && maker.req_level === 77 && maker.meso === original.meso
    && JSON.stringify(maker.materials) === JSON.stringify(original.materials) && /已存檔並生效/.test(await text()))
  await ev(`window.confirm = () => true`)
  await clickButton('還原成原本的配方'); await sleep(1800)
  maker = (await api('/api/maker')).find((r) => r.itemid === original.itemid)
  check('強化合成：還原', JSON.stringify(maker) === JSON.stringify(original))
  const wanted = [2000000, 1302000].find((id) => !recipes.some((r) => r.itemid === id))
  await setInput(`document.getElementById('maker-search')`, ''); await sleep(300)
  await pickName(`document.querySelector('input[placeholder^="輸入道具或裝備"]')`, String(wanted))
  check('強化合成：沒有材料時不能存檔', /至少要有一種材料/.test(await text()))
  await pickName(`document.querySelector('input[placeholder^="加入材料"]')`, '4000000')
  check('強化合成：新增', await clickButton('存檔並生效')); await sleep(1800)
  maker = (await api('/api/maker')).find((r) => r.itemid === wanted)
  check('強化合成：新增成功', maker?.enabled && !maker.original && maker.materials[0]?.itemid === 4000000, String(wanted))
  await shot('28-maker-new')
  await clickButton('刪除這個配方'); await sleep(1800)
  check('強化合成：刪除並還原', (await api('/api/maker')).length === recipes.length)

  // --- 自訂腳本 -----------------------------------------------------------
  await go('scripts', 2500)
  check('自訂腳本：切換分頁', await clickTab('自訂')); await sleep(1200)
  check('自訂腳本：資料夾裡的檔案', (await text()).includes('01_拍賣選單/拍賣選單.js'))
  check('自訂腳本：開新增對話框', await clickButton('新增腳本')); await sleep(800)
  await setInput(`document.getElementById('script-folder')`, '99_煙霧測試'); await setInput(`document.getElementById('script-name')`, '測試'); await sleep(200)
  await ev(`document.querySelector('[role=dialog] button[type=submit]').click()`); await sleep(2500)
  const custom = path.join(HERE, '..', '..', 'Libs', 'scripts', 'custom', '99_煙霧測試')
  try {
    const file = await api('/api/scripts/file/custom/' + encodeURIComponent('99_煙霧測試/測試.js'))
    check('自訂腳本：新增並開啟', file.encodingOk && file.content.includes('cm.openCustom') && /存檔（Ctrl\+S）/.test(await text()))
    await shot('27-custom-script')
  } finally {
    rmSync(custom, { recursive: true, force: true })
  }

  // --- 腳本生成（只開對話框，生成會改到正式的腳本） ---------------------
  check('腳本生成：開對話框', await clickButton('腳本生成')); await sleep(1000)
  check('腳本生成：造型', (await text()).includes('custom/07_造型/造型.js'))
  await shot('29-script-generator')

  // --- 深色模式與登出 -----------------------------------------------------
  await ev(`document.querySelector('button[aria-label*="深色"]')?.click()`); await sleep(500)
  await go('dashboard', 1500); await shot('14-dashboard-dark')
  if (TOKEN) {
    await clickButton('登出'); await sleep(800)
    t = await text()
    check('登出回到登入頁', /Token/.test(t) && !/線上人數/.test(t))
  }
} finally {
  ws.close()
  chrome.kill()
  // Chrome 要一會兒才放開 profile 目錄；清不掉就留著，下次開始時會再清一次
  await Promise.race([new Promise((r) => chrome.once('exit', r)), sleep(3000)])
  try { rmSync(PROFILE, { recursive: true, force: true }) } catch { /* ignore */ }
}

const iniAfter = readFileSync(INI)
check('Settings.ini 位元組完全還原', Buffer.compare(iniBefore, iniAfter) === 0)

console.log(results.join('\n'))
console.log('\n瀏覽器錯誤：' + (errors.length ? '\n' + errors.join('\n') : '無'))
console.log(`截圖：${SHOTS}`)
process.exit(results.some((r) => r.startsWith('FAIL')) || errors.length ? 1 : 0)
