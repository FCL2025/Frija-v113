/*
	更換髮型與臉型。cost 是每次更換的楓幣，0 = 免費。

	在管理面板「腳本」頁按「腳本生成」，會依伺服器的 wz 重新產生這個檔案。
	只有 cost 和 PER_GROUP 的設定會保留，原本的檔案備份在 backup/scripts。

	三組依序是男生、女生和共用的造型，所有角色都能互選。
	只能列出客戶端真的有的造型：加入客戶端沒有的代碼，角色一出現就會閃退。
	髮型寫黑色的代碼（個位數 0），髮色 0 到 7 由程式自動加上。
	臉型寫基本代碼（百位數 0），瞳孔顏色 0 到 7 由程式自動加上。
	顏色不齊全的造型要寫在 fewColors，格式是 代碼: [有的顏色]。
*/
var cost = 0;

var hairs = [
	[
		30000, 30010, 30020, 30030, 30040, 30050, 30060, 30070, 30080, 30090,
		30100, 30110, 30120, 30130, 30140, 30150, 30160, 30170, 30180, 30190,
		30200, 30210, 30220, 30230, 30240, 30250, 30260, 30270, 30280, 30290,
		30300, 30310, 30320, 30330, 30340, 30350, 30360, 30370, 30400, 30410,
		30420, 30440, 30450, 30460, 30470, 30480, 30490, 30510, 30520, 30530,
		30540, 30550, 30560, 30570, 30580, 30590, 30600, 30610, 30620, 30630,
		30640, 30650, 30660, 30670, 30680, 30700, 30710, 30720, 30730, 30740,
		30750, 30760, 30770, 30790, 30800, 30810, 30820, 30830, 30840, 30850,
		30860, 30870, 30880, 30890, 30900, 30910, 30920, 30930, 30940, 30950,
		30990, 33000, 33030, 33080, 33090
	],
	[
		31000, 31010, 31020, 31030, 31040, 31050, 31060, 31070, 31080, 31090,
		31100, 31110, 31120, 31130, 31140, 31150, 31160, 31170, 31180, 31190,
		31200, 31210, 31220, 31230, 31240, 31250, 31260, 31270, 31280, 31290,
		31300, 31310, 31320, 31330, 31340, 31350, 31400, 31410, 31420, 31440,
		31450, 31460, 31470, 31480, 31490, 31510, 31520, 31530, 31540, 31550,
		31560, 31570, 31580, 31590, 31600, 31610, 31620, 31630, 31640, 31650,
		31670, 31680, 31690, 31700, 31710, 31720, 31730, 31740, 31750, 31760,
		31770, 31780, 31790, 31800, 31810, 31820, 31830, 31840, 31850, 31860,
		31870, 31880, 31890, 31910, 31920, 31930, 31940, 31950, 34000, 34010,
		34040, 34090, 34100
	],
	[]
];
var faces = [
	[
		20000, 20001, 20002, 20003, 20004, 20005, 20006, 20007, 20008, 20009,
		20010, 20011, 20012, 20013, 20014, 20015, 20016, 20017, 20018, 20019,
		20020, 20021, 20022, 20023, 20024, 20025, 20027, 20028, 20029
	],
	[
		21000, 21001, 21002, 21003, 21004, 21005, 21006, 21007, 21008, 21009,
		21010, 21011, 21012, 21013, 21014, 21015, 21016, 21017, 21018, 21019,
		21020, 21021, 21022, 21023, 21024, 21026, 21027
	],
	[]
];
var fewColors = {
	30010: [0], 30070: [0], 30080: [0], 30090: [0]
};
var PER_GROUP = 100; // 預覽視窗一次放幾個，最多 127

var GENDERS = ["男生", "女生", "共用"];

// 圖示來自客戶端的 Effect.wz/CharacterEff.img，只能用裡面真的有的圖
var EFF = "#fEffect/CharacterEff.img/";
var ICONS = [EFF + "1112902/0/0#", EFF + "1112903/0/0#", EFF + "1112904/0/0#"]; // 藍、粉紅、彩虹愛心
var SPARKLE = EFF + "1112901/1/0#";
var STAR = EFF + "1112904/2/0#";
var LINE = line();

var next = null;
var back = null;  // 換好之後回到哪一頁
var hair = true;  // 正在選髮型還是臉型
var gender = 0;
var styles = [];  // 目前預覽視窗裡的造型

function start() {
	showMain("");
}

// 六種顏色的小星星排成的分隔線
function line() {
	var text = "";
	for (var i = 0; i < 18; i++) {
		text += EFF + "1052203/" + (i % 6) + "/0#  ";
	}
	return text + "\r\n";
}

function title(text, note) {
	return STAR + " #e#d" + text + "#k#n " + STAR + "  " + note + "\r\n" + LINE;
}

function showMain(message) {
	next = chooseKind;
	back = showMain;
	cm.sendSimple(title("造型設計", cost > 0 ? "每次 #r" + cost + "#k 楓幣" : "免費更換") + message
		+ "#e髮型#n\r\n#b" + options(hairs, 0, "髮型", 10, "更換髮色") + "#k" + LINE
		+ "#e臉型#n\r\n#b" + options(faces, 5, "臉型", 11, "瞳孔顏色") + "#k" + LINE
		+ "#L999#回到功能選單#l");
}

// 兩個一排；沒有造型的那一組不顯示
function options(looks, first, name, colorOption, colorName) {
	var items = [];
	for (var i = 0; i < looks.length; i++) {
		if (looks[i].length > 0) {
			items.push("#L" + (first + i) + "#" + ICONS[i] + " " + GENDERS[i] + name + "#l");
		}
	}
	items.push("#L" + colorOption + "#" + SPARKLE + " " + colorName + "#l");
	return rows(items);
}

function rows(items) {
	var text = "";
	for (var i = 0; i < items.length; i++) {
		text += items[i] + (i % 2 == 0 && i + 1 < items.length ? "      " : "\r\n");
	}
	return text + "\r\n"; // 客戶端只在選項上方留空，下方要自己補
}

function action(mode, type, selection) {
	if (mode != 1) {
		cm.dispose();
		return;
	}
	next(selection);
}

function chooseKind(selection) {
	if (selection == 999) {
		cm.openCustom("01_拍賣選單/拍賣選單");
	} else if (selection == 10) {
		previewColors(true);
	} else if (selection == 11) {
		previewColors(false);
	} else if (selection >= 0 && (selection < 5 ? hairs[selection] : faces[selection - 5])) {
		hair = selection < 5;
		gender = hair ? selection : selection - 5;
		if (list().length > PER_GROUP) {
			showGroups("");
		} else {
			previewGroup(0); // 只有一段，不用選
		}
	} else {
		cm.dispose();
	}
}

function list() {
	return hair ? hairs[gender] : faces[gender];
}

function name() {
	return GENDERS[gender] + (hair ? "髮型" : "臉型");
}

function range(group) {
	return (group * PER_GROUP + 1) + " - " + Math.min((group + 1) * PER_GROUP, list().length);
}

function showGroups(message) {
	var all = list();
	var current = Math.floor(all.indexOf(baseOf(now())) / PER_GROUP); // 不在這份清單裡就是 -1
	var items = [];
	for (var i = 0; i * PER_GROUP < all.length; i++) {
		var text = range(i);
		var item = "#L" + i + "#" + (i == current ? SPARKLE + " #r" + text + "#b" : ICONS[gender] + " " + text) + "#l";
		// 補到一樣寬，第二欄才會對齊
		for (var n = text.length; n < 11; n++) {
			item += " ";
		}
		items.push(item);
	}
	next = previewGroup;
	back = showGroups;
	cm.sendSimple(title(name(), "共 #r" + all.length + "#k 種") + message + "選一段來預覽：\r\n#b" + rows(items) + "#k"
		+ (current >= 0 ? SPARKLE + " 你現在的" + (hair ? "髮型" : "臉型") + "在紅色這一段\r\n" : "")
		+ LINE + "#L999#回上一頁#l");
}

// 目前的髮型或臉型
function now() {
	return hair ? cm.getPlayer().getHair() : cm.getPlayer().getFace();
}

// 去掉顏色的代碼
function baseOf(look) {
	return hair ? Math.floor(look / 10) * 10 : Math.floor(look / 1000) * 1000 + look % 100;
}

// 這個造型有的顏色
function colorsOf(base) {
	return fewColors[base] || [0, 1, 2, 3, 4, 5, 6, 7];
}

// 換髮型時保留原本的髮色，換臉型時保留原本的瞳孔顏色；沒有那個顏色就用第一種
function withColor(base, color) {
	var colors = colorsOf(base);
	return base + (colors.indexOf(color) >= 0 ? color : colors[0]) * (hair ? 1 : 100);
}

function previewGroup(selection) {
	if (selection == 999) {
		showMain("");
		return;
	}
	var group = list().slice(selection * PER_GROUP, (selection + 1) * PER_GROUP);
	var color = hair ? now() % 10 : Math.floor(now() / 100) % 10;
	for (var i = 0; i < group.length; i++) {
		group[i] = withColor(group[i], color);
	}
	preview(name() + " " + range(selection), group);
}

function previewColors(ofHair) {
	hair = ofHair;
	var base = baseOf(now());
	var all = colorsOf(base);
	if (all.length < 2) {
		showMain("#r你現在的" + (hair ? "髮型" : "臉型") + "只有一種顏色。#k\r\n\r\n");
		return;
	}
	var colors = [];
	for (var i = 0; i < all.length; i++) {
		colors.push(base + all[i] * (hair ? 1 : 100));
	}
	preview(hair ? "更換髮色" : "瞳孔顏色", colors);
}

function preview(what, looks) {
	if (looks.length == 0) {
		cm.dispose();
		return;
	}
	styles = looks;
	next = wear;
	cm.sendStyle(what + "\r\n用左右箭頭預覽，選好按確定。", styles);
}

function wear(selection) {
	var look = styles[selection];
	if (!look) {
		cm.dispose();
		return;
	}
	if (cost > 0) {
		if (cm.getMeso() < cost) {
			back("#r你的楓幣不足 " + cost + "。#k\r\n\r\n");
			return;
		}
		cm.gainMeso(-cost);
	}
	if (hair) {
		cm.setHair(look);
	} else {
		cm.setFace(look);
	}
	back("#r換好了！#k可以繼續挑選。\r\n\r\n");
}
