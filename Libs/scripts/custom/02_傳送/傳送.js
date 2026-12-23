/*
	地圖傳送。

	要增減地點，改下面的 places。每一行是 [地圖代碼, 說明]，說明可以留空，
	地圖名稱由客戶端自動顯示。cost 是每次傳送的楓幣，0 = 免費。
*/
var cost = 0;

var FREE_MARKET = 910000000;
var GACHAPON_HOUSE = 749050400;

var places = [
	["城鎮：維多利亞島周邊", [
		[100000000, ""], [101000000, ""], [102000000, ""], [103000000, ""],
		[104000000, ""], [105040300, ""], [120000000, ""], [110000000, ""],
		[130000000, ""], [140000000, ""], [300000000, ""]
	]],
	["城鎮：冰原雪域、玩具城、神木村等", [
		[200000000, ""], [211000000, ""], [220000000, ""], [221000000, ""],
		[222000000, ""], [230000000, ""], [240000000, ""], [250000000, ""],
		[251000000, ""], [260000000, ""], [261000000, ""], [270000100, ""]
	]],
	["城鎮：世界旅行", [
		[740000000, ""], [741000000, ""], [742000000, ""], [701000000, ""],
		[702000000, ""], [800000000, ""], [801000000, ""], [500000000, ""],
		[540000000, ""], [550000000, ""], [551000000, ""], [600000000, ""],
		[680000000, ""]
	]],
	["練功地圖", [
		[104040000, "怪物約 1-7 級"],
		[103000101, "怪物約 15 級"],
		[105050000, "怪物約 22-24 級"],
		[220010500, "怪物約 30-32 級"],
		[200010000, "怪物約 35 級"],
		[250010000, "怪物約 40 級"],
		[220040000, "怪物約 41 級"],
		[251010000, "怪物約 47 級"],
		[211040000, "怪物約 55-58 級"],
		[105040306, "怪物約 58-59 級"],
		[541020000, "怪物約 85 級"],
		[240010500, "怪物約 85-88 級"],
		[240020100, "怪物約 88 級"],
		[270010100, "怪物約 80-91 級"],
		[230040000, "怪物約 90-92 級"],
		[551030100, "怪物約 94 級"],
		[230040400, "怪物約 90-102 級"],
		[240040500, "怪物約 103 級"]
	]],
	["Boss 入口", [
		[105100100, "巴洛古"],
		[220080000, "拉圖斯"],
		[211042300, "殘暴炎魔"],
		[230040410, "海怒斯"],
		[240040700, "闇黑龍王"],
		[270040100, "皮卡啾"],
		[541020700, "克雷塞爾"],
		[801040000, "昭和村"],
		[925020000, "武陵道場"]
	]]
];

var next = null; // 收到回答後要執行的函式
var group = -1;

function start() {
	var text = "#e地圖傳送#n" + (cost > 0 ? "（每次 " + cost + " 楓幣）" : "（免費）") + "\r\n想去哪裡？#b\r\n";
	text += "#L100#自由市場#l\r\n#L101#轉蛋屋#l\r\n";
	for (var i = 0; i < places.length; i++) {
		text += "#L" + i + "#" + places[i][0] + "#l\r\n";
	}
	next = chooseGroup;
	cm.sendSimple(text + "\r\n#k#L999#回到功能選單#l");
}

function action(mode, type, selection) {
	if (mode != 1) {
		cm.dispose();
		return;
	}
	next(selection);
}

function chooseGroup(selection) {
	if (selection == 999) {
		cm.openCustom("01_拍賣選單/拍賣選單");
	} else if (selection == 100) {
		go(FREE_MARKET, "FREE_MARKET");
	} else if (selection == 101) {
		go(GACHAPON_HOUSE, "Gachapon");
	} else if (places[selection]) {
		group = selection;
		showPlaces();
	} else {
		cm.dispose();
	}
}

function showPlaces() {
	var list = places[group][1];
	var text = "#e" + places[group][0] + "#n\r\n#b";
	for (var i = 0; i < list.length; i++) {
		text += "#L" + i + "##m" + list[i][0] + "#" + (list[i][1] != "" ? "　" + list[i][1] : "") + "#l\r\n";
	}
	next = choosePlace;
	cm.sendSimple(text + "\r\n#k#L999#回上一頁#l");
}

function choosePlace(selection) {
	if (selection == 999) {
		start();
	} else if (places[group][1][selection]) {
		go(places[group][1][selection][0], null);
	} else {
		cm.dispose();
	}
}

// 副本、活動和監獄地圖不能用選單離開
function canLeave() {
	var map = cm.getPlayer().getMap();
	var id = map.getId();
	if (id >= 910000000 && id <= 910000022 || id == GACHAPON_HOUSE || id == 925020000 || id == 925020001) {
		return true; // 自由市場、轉蛋屋、武陵道場大廳
	}
	if (id >= 900000000 || id >= 180000000 && id < 190000000) {
		return false;
	}
	// 斷線會被送到別張地圖的，都是副本或 Boss 房間。Boss 入口例外
	var forced = map.getForcedReturnId();
	return forced == 999999999 || forced == id || isListed(id);
}

function isListed(id) {
	for (var i = 0; i < places.length; i++) {
		for (var j = 0; j < places[i][1].length; j++) {
			if (places[i][1][j][0] == id) {
				return true;
			}
		}
	}
	return false;
}

// saved 是出口傳送點要讀的紀錄，讓玩家能從那裡回到原本的地圖
function go(mapId, saved) {
	if (cm.getMapId() == mapId) {
		cm.sendOk("你已經在 #b#m" + mapId + "##k 了。");
		cm.dispose();
		return;
	}
	if (cm.getPlayer().getEventInstance() != null || !canLeave()) {
		cm.sendOk("這張地圖不能使用傳送，請先從原本的出口離開。");
		cm.dispose();
		return;
	}
	if (cost > 0) {
		if (cm.getMeso() < cost) {
			cm.sendOk("你的楓幣不足 " + cost + "。");
			cm.dispose();
			return;
		}
		cm.gainMeso(-cost);
	}
	// 自由市場和轉蛋屋之間來回時，保留最初的地圖
	var here = cm.getMapId();
	if (saved != null && here != GACHAPON_HOUSE && !(here >= 910000000 && here <= 910000022)) {
		cm.saveLocation(saved);
	}
	cm.dispose();
	cm.warp(mapId, 0);
}
