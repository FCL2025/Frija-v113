/*
	清除道具：刪除背包裡不要的道具，包括不能丟在地上的點裝。刪除後無法復原。

	一次只能刪一格，刪除前會再確認一次。上鎖的道具不會出現在清單裡，
	召喚中的寵物也不會。一次要清很多格可以用指令 @清除道具。
*/
var tabs = ["裝備", "消耗", "裝飾", "其他", "特殊"];
var PER_PAGE = 24; // 一頁幾格，太多會超過對話框能顯示的長度

var Flag = Packages.client.inventory.ItemFlag;

var next = null; // 收到回答後要執行的函式
var tab = 0;     // 1 = 裝備 ... 5 = 特殊
var page = 0;
var slot = 0;
var itemId = 0;
var amount = 0;

function start() {
	var text = "#e清除道具#n\r\n刪除的道具#r無法復原#k，請小心選擇。#b\r\n";
	for (var i = 0; i < tabs.length; i++) {
		text += "#L" + (i + 1) + "#" + tabs[i] + "欄#l\r\n";
	}
	next = chooseTab;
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

function chooseTab(selection) {
	if (selection == 999) {
		cm.openCustom("01_拍賣選單/拍賣選單");
	} else if (selection >= 1 && selection <= tabs.length) {
		tab = selection;
		page = 0;
		showItems("");
	} else {
		cm.dispose();
	}
}

function canRemove(item) {
	if (item == null || Flag.LOCK.check(item.getFlag())) {
		return false;
	}
	var pet = item.getPet();
	return pet == null || !pet.getSummoned();
}

function showItems(message) {
	var inventory = cm.getInventory(tab);
	var slots = [];
	for (var i = 1; i <= inventory.getSlotLimit(); i++) {
		if (canRemove(inventory.getItem(i))) {
			slots.push(i);
		}
	}
	page = Math.max(0, Math.min(page, Math.ceil(slots.length / PER_PAGE) - 1));
	var text = message + "#e" + tabs[tab - 1] + "欄#n\r\n";
	text += slots.length > 0 ? "要刪除哪一個？#b\r\n" : "沒有可以刪除的道具。\r\n";
	var last = Math.min(slots.length, (page + 1) * PER_PAGE);
	for (var j = page * PER_PAGE; j < last; j++) {
		var item = inventory.getItem(slots[j]);
		text += "#L" + slots[j] + "##v" + item.getItemId() + "# #t" + item.getItemId() + "#"
			+ (item.getQuantity() > 1 ? " x " + item.getQuantity() : "") + "#l\r\n";
	}
	text += "\r\n#k";
	if (page > 0) {
		text += "#L997#上一頁#l\r\n";
	}
	if (last < slots.length) {
		text += "#L998#下一頁#l\r\n";
	}
	next = chooseItem;
	cm.sendSimple(text + "#L999#選別的欄位#l");
}

function chooseItem(selection) {
	if (selection == 999) {
		start();
		return;
	}
	if (selection == 997 || selection == 998) {
		page += selection == 998 ? 1 : -1;
		showItems("");
		return;
	}
	var item = selection >= 1 && selection <= cm.getInventory(tab).getSlotLimit() ? cm.getInventory(tab).getItem(selection) : null;
	if (!canRemove(item)) {
		cm.dispose();
		return;
	}
	slot = selection;
	itemId = item.getItemId();
	amount = item.getQuantity();
	next = remove;
	cm.sendYesNo("確定要刪除這個道具嗎？\r\n\r\n#v" + itemId + "# #b#t" + itemId + "##k x " + amount
		+ "\r\n\r\n#r刪除後無法復原。#k");
}

function remove(selection) {
	// 確認視窗開著的時候背包可能變了，和剛才選的不一樣就不刪
	var item = cm.getInventory(tab).getItem(slot);
	if (!canRemove(item) || item.getItemId() != itemId || item.getQuantity() != amount) {
		end("背包裡的道具已經改變，沒有刪除任何東西。");
		return;
	}
	cm.removeSlot(tab, slot, amount);
	showItems("已刪除 #b#t" + itemId + "##k x " + amount + "。\r\n\r\n");
}
