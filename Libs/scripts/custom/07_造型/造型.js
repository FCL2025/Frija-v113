/*
	更換髮型與臉型。cost 是每次更換的楓幣，0 = 免費。

	第一組是男生造型，第二組是女生造型，所有角色都能互選。
	只能列出客戶端真的有的造型：加入客戶端沒有的代碼，角色一出現就會閃退。
	髮型寫黑色的代碼（個位數 0），髮色 0 到 7 由程式自動加上。
	臉型寫基本代碼，瞳孔顏色 0 到 7（百位數）由程式自動加上。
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
	]
];
var oneColorHairs = [30010, 30070, 30080, 30090]; // 只有一種顏色的髮型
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
	]
];
var PER_GROUP = 20; // 預覽視窗一次放幾個

var next = null;
var hair = true;  // 正在選髮型還是臉型
var gender = 0;
var styles = [];  // 目前預覽視窗裡的造型

function start() {
	showMain("");
}

function showMain(message) {
	next = chooseKind;
	cm.sendSimple("#e更換髮型與臉型#n" + (cost > 0 ? "（每次 " + cost + " 楓幣）" : "（免費）") + "\r\n" + message + "想換哪一個？#b\r\n"
		+ "#L0#男生髮型#l\r\n#L1#女生髮型#l\r\n#L2#髮色#l\r\n\r\n"
		+ "#L3#男生臉型#l\r\n#L4#女生臉型#l\r\n#L5#瞳孔顏色#l\r\n"
		+ "\r\n#k#L999#回到功能選單#l");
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
	} else if (selection == 2) {
		previewColors(true);
	} else if (selection == 5) {
		previewColors(false);
	} else if (selection >= 0 && selection <= 4) {
		hair = selection < 2;
		gender = hair ? selection : selection - 3;
		showGroups();
	} else {
		cm.dispose();
	}
}

function list() {
	return hair ? hairs[gender] : faces[gender];
}

function showGroups() {
	var all = list();
	var text = "#e" + (gender == 0 ? "男生" : "女生") + (hair ? "髮型" : "臉型") + "#n（共 " + all.length + " 種）\r\n選一組來預覽：#b\r\n";
	for (var i = 0; i * PER_GROUP < all.length; i++) {
		text += "#L" + i + "#第 " + (i * PER_GROUP + 1) + " - " + Math.min((i + 1) * PER_GROUP, all.length) + " 種#l\r\n";
	}
	next = previewGroup;
	cm.sendSimple(text + "\r\n#k#L999#回上一頁#l");
}

// 換髮型時保留原本的髮色，換臉型時保留原本的瞳孔顏色
function hairWithColor(base, color) {
	return oneColorHairs.indexOf(base) >= 0 || color > 7 ? base : base + color;
}

function previewGroup(selection) {
	if (selection == 999) {
		showMain("");
		return;
	}
	var group = list().slice(selection * PER_GROUP, (selection + 1) * PER_GROUP);
	var hairColor = cm.getPlayer().getHair() % 10;
	var eyeColor = Math.floor(cm.getPlayer().getFace() / 100) % 10;
	for (var i = 0; i < group.length; i++) {
		group[i] = hair ? hairWithColor(group[i], hairColor) : group[i] + (eyeColor > 7 ? 0 : eyeColor * 100);
	}
	preview(group);
}

function previewColors(ofHair) {
	hair = ofHair;
	var now = hair ? cm.getPlayer().getHair() : cm.getPlayer().getFace();
	var base = hair ? Math.floor(now / 10) * 10 : Math.floor(now / 1000) * 1000 + now % 100;
	if (hair && oneColorHairs.indexOf(base) >= 0) {
		showMain("#r你現在的髮型只有一種顏色。#k\r\n");
		return;
	}
	var colors = [];
	for (var i = 0; i < 8; i++) {
		colors.push(base + i * (hair ? 1 : 100));
	}
	preview(colors);
}

function preview(looks) {
	if (looks.length == 0) {
		cm.dispose();
		return;
	}
	styles = looks;
	next = wear;
	cm.sendStyle("用左右箭頭預覽，選好按確定。", styles);
}

function wear(selection) {
	var look = styles[selection];
	if (!look) {
		cm.dispose();
		return;
	}
	if (cost > 0) {
		if (cm.getMeso() < cost) {
			showMain("#r你的楓幣不足 " + cost + "。#k\r\n");
			return;
		}
		cm.gainMeso(-cost);
	}
	if (hair) {
		cm.setHair(look);
	} else {
		cm.setFace(look);
	}
	showMain("#b換好了！#k\r\n");
}
