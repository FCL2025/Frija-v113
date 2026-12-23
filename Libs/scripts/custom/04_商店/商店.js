/*
	隨身商店。

	要增減商店，改下面的 shops。每一行是 [顯示的文字, 商店編號]，
	編號就是管理面板「商店」頁的 shopid，賣什麼和價格也在那裡改。
*/
var shops = [
	["雜貨", 6],
	["藥水", 95],
	["武器", 74],
	["防具", 75],
	["卷軸", 36]
];

function start() {
	var text = "#e隨身商店#n\r\n想買什麼呢？#b\r\n";
	for (var i = 0; i < shops.length; i++) {
		text += "#L" + i + "#" + shops[i][0] + "#l\r\n";
	}
	cm.sendSimple(text + "\r\n#k#L999#回到功能選單#l");
}

function action(mode, type, selection) {
	if (mode == 1 && selection == 999) {
		cm.openCustom("01_拍賣選單/拍賣選單");
		return;
	}
	cm.dispose();
	if (mode == 1 && shops[selection]) {
		cm.openShop(shops[selection][1]);
	}
}
