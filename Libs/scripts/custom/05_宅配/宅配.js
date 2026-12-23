/*
	宅配，以及領回精靈商人收攤後留下的道具和楓幣。
*/
function start() {
	cm.sendSimple("#e宅配與精靈商人#n\r\n需要什麼服務呢？#b\r\n"
		+ "#L0#宅配#l\r\n#L1#領回精靈商人的道具#l\r\n"
		+ "\r\n#k#L999#回到功能選單#l");
}

function action(mode, type, selection) {
	if (mode == 1 && selection == 999) {
		cm.openCustom("01_拍賣選單/拍賣選單");
		return;
	}
	cm.dispose();
	if (mode == 1 && selection == 0) {
		cm.openDuey();
	} else if (mode == 1 && selection == 1) {
		cm.openMerchantItemStore();
	}
}
