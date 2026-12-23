/*
	獎勵領取：每個帳號每份獎勵只能領一次，刪掉角色重建也不能再領。

	要新增獎勵，複製一整段 { ... } 再改內容：
	  name         顯示的名稱
	  id           領取紀錄的名稱，每份獎勵都要不同。用過就不要再改，否則玩家可以重領
	  minLevel     幾等以上才能領，0 = 不限制
	  maplePoints  楓葉點數，不送就寫 0
	  items        每一行是 [道具代碼, 數量]，有期限的加上天數：[道具代碼, 數量, 天數]
*/
var rewards = [
	{
		name: "新手獎勵",
		id: "newbie",
		minLevel: 0,
		maplePoints: 1000,
		items: [
			[2000002, 100], // 白色藥水
			[2000006, 100], // 活力藥水
			[2030000, 10],  // 回家卷軸
			[5220000, 3]    // 轉蛋券
		]
	}
];

var next = null;
var reward = null;

function start() {
	var text = "#e獎勵領取#n\r\n每個帳號每份獎勵只能領一次。#b\r\n";
	for (var i = 0; i < rewards.length; i++) {
		text += "#L" + i + "#" + rewards[i].name + (cm.hasClaimed(rewards[i].id) ? "（已領取）" : "") + "#l\r\n";
	}
	next = showReward;
	cm.sendSimple(text + "\r\n#k#L999#回到功能選單#l");
}

function action(mode, type, selection) {
	if (mode != 1) {
		cm.dispose();
		return;
	}
	next(selection);
}

function end(text) {
	cm.sendOk(text);
	cm.dispose();
}

function showReward(selection) {
	if (selection == 999) {
		cm.openCustom("01_拍賣選單/拍賣選單");
		return;
	}
	reward = rewards[selection];
	if (!reward) {
		cm.dispose();
	} else if (cm.hasClaimed(reward.id)) {
		end("這個帳號已經領過 #b" + reward.name + "#k 了。");
	} else if (cm.getPlayer().getLevel() < reward.minLevel) {
		end("#b" + reward.name + "#k 要 " + reward.minLevel + " 等以上才能領取。");
	} else {
		var text = "#e" + reward.name + "#n\r\n\r\n";
		for (var i = 0; i < reward.items.length; i++) {
			var item = reward.items[i];
			text += "#v" + item[0] + "# #b#t" + item[0] + "##k x " + item[1] + (item[2] ? "（" + item[2] + " 天）" : "") + "\r\n";
		}
		if (reward.maplePoints > 0) {
			text += "#b楓葉點數#k " + reward.maplePoints + " 點\r\n";
		}
		next = claim;
		cm.sendYesNo(text + "\r\n要現在領取嗎？");
	}
}

// 每種道具至少要有一格，先確認全部放得下，避免只領到一半
function hasRoom() {
	var need = {};
	for (var i = 0; i < reward.items.length; i++) {
		var tab = Math.floor(reward.items[i][0] / 1000000);
		var slots = tab == 1 ? reward.items[i][1] : Math.ceil(reward.items[i][1] / 100);
		need[tab] = (need[tab] || 0) + slots;
	}
	for (var t in need) {
		if (cm.getInventory(parseInt(t)).getNumFreeSlot() < need[t]) {
			return false;
		}
	}
	return true;
}

function claim(selection) {
	if (!hasRoom()) {
		end("背包空間不足，請先整理再來領取。");
		return;
	}
	if (!cm.claimOnce(reward.id)) {
		end("這個帳號已經領過 #b" + reward.name + "#k 了。");
		return;
	}
	for (var i = 0; i < reward.items.length; i++) {
		var item = reward.items[i];
		if (item[2]) {
			cm.gainItemPeriod(item[0], item[1], item[2]);
		} else {
			cm.gainItem(item[0], item[1]);
		}
	}
	if (reward.maplePoints > 0) {
		cm.getPlayer().modifyCSPoints(2, reward.maplePoints, true); // 2 = 楓葉點數
	}
	cm.getPlayer().saveToDB(false, false);
	end("領取完成，祝你遊戲愉快！");
}
