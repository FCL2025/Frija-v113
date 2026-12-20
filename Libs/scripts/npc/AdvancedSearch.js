/*
	檢索工具：!sea [item|map] [名稱或 ID]
	選道具或地圖 → 輸入名稱或 ID → 點選結果 → 拿道具或傳送

	由 AdminDebugCommands.Sea 開啟，searchType（0 = 沒有指定）與 searchText 由指令帶入。
*/
var LABELS = ["", "道具", "地圖"];
var ITEM = 1, MAP = 2;

var step;
var kind;
var text;
var picked;

function start() {
	kind = searchType;
	text = clean(searchText);
	if (kind == 0) {
		step = "menu";
		cm.sendSimple("要找什麼？#b" + option(ITEM) + option(MAP));
	} else {
		search();
	}
}

// # 在對話裡是代碼
function clean(s) {
	return String(s).replace(/#/g, "").trim();
}

function option(i) {
	return "\r\n#L" + i + "#" + LABELS[i] + (text == "" ? "" : "「" + text + "」" + cm.searchCount(i, text) + " 筆") + "#l";
}

function askText(message) {
	step = "text";
	cm.sendGetText(message + "請輸入" + LABELS[kind] + "的名稱或 ID：");
}

function search() {
	if (text == "") {
		askText("");
		return;
	}
	var list = cm.searchList(kind, text);
	if (list == "") {
		askText("找不到「" + text + "」。\r\n");
		return;
	}
	step = "result";
	cm.sendSimple(LABELS[kind] + "「" + text + "」共 " + cm.searchCount(kind, text) + " 筆#b" + list);
}

function action(mode, type, selection) {
	if (mode != 1) {
		cm.dispose();
	} else if (step == "menu" && (selection == ITEM || selection == MAP)) {
		kind = selection;
		search();
	} else if (step == "text") {
		text = clean(cm.getText());
		search();
	} else if (step == "result") {
		picked = selection;
		choose();
	} else if (step == "quantity") {
		giveItem(selection);
	} else {
		cm.dispose();
	}
}

function choose() {
	if (!cm.searchExists(kind, picked)) {
		cm.sendOk("ID " + picked + " 只有名稱，遊戲裡沒有它的資料。");
		cm.dispose();
	} else if (kind == MAP) {
		cm.dispose();
		cm.warp(picked, 0);
	} else if (Math.floor(picked / 10000) == 500) {
		// 寵物需要另外建立資料，直接給的話無法使用
		cm.sendOk("寵物請從購物商城取得。");
		cm.dispose();
	} else if (picked < 2000000) {
		giveItem(1);
	} else {
		step = "quantity";
		cm.sendGetNumber("#b#z" + picked + "##k (" + picked + ")\r\n請輸入數量：", 1, 1, 30000);
	}
}

function giveItem(quantity) {
	if (cm.canHold(picked, quantity)) {
		cm.gainItem(picked, quantity);
	} else {
		cm.sendOk("背包空間不足。");
	}
	cm.dispose();
}
