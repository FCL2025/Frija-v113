/*
	我的角色資料。
*/
function start() {
	var p = cm.getPlayer();
	cm.sendSimple("#e#h ##n 的資料\r\n\r\n"
		+ "等級：#b" + p.getLevel() + "#k\r\n"
		+ "名聲：#b" + p.getFame() + "#k\r\n"
		+ "楓幣：#b" + p.getMeso() + "#k\r\n"
		+ "CASH：#b" + p.getCSPoints(1) + "#k\r\n"
		+ "楓葉點數：#b" + p.getCSPoints(2) + "#k\r\n"
		+ "所在地圖：#b#m" + cm.getMapId() + "##k\r\n"
		+ "頻道：#b" + cm.getChannelNumber() + "#k\r\n"
		+ "\r\n#L999#回到功能選單#l");
}

function action(mode, type, selection) {
	if (mode == 1 && selection == 999) {
		cm.openCustom("01_拍賣選單/拍賣選單");
		return;
	}
	cm.dispose();
}
