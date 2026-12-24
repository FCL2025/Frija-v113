/*
	拍賣選單：按遊戲中的「拍賣」按鈕開啟。
	要先在管理面板的「遊戲設置」打開「拍賣按鈕選單」（Settings.ini 的 tms.AuctionMenu）。
	這個檔案的資料夾和檔名是固定的，不要改名。

	要增減功能，改下面的 menu 就好。每一行是 [顯示的文字, "資料夾/檔名"]，
	檔案放在 Libs/scripts/custom 底下，不用寫 .js。
	選項會照順序顯示，刪掉一行就會隱藏那個功能。
*/
var menu = [
	["領取獎勵", "06_獎勵/獎勵"],
	["地圖傳送", "02_傳送/傳送"],
	["隨身倉庫", "03_倉庫/倉庫"],
	["隨身商店", "04_商店/商店"],
	["宅配與精靈商人", "05_宅配/宅配"],
	["更換髮型與臉型", "07_造型/造型"],
	["我的角色資料", "09_角色/角色資料"],
	["清除道具", "10_清除道具/清除道具"]
];

function start() {
	var text = "#e功能選單#n\r\n你好，#b#h ##k！想要做什麼呢？#b\r\n\r\n";
	for (var i = 0; i < menu.length; i++) {
		text += "#L" + i + "#" + menu[i][0] + "#l\r\n";
	}
	cm.sendSimple(text);
}

function action(mode, type, selection) {
	if (mode != 1 || !menu[selection]) {
		cm.dispose();
		return;
	}
	// 換到另一支腳本，之後不可以再呼叫 cm.dispose()
	cm.openCustom(menu[selection][1]);
}
