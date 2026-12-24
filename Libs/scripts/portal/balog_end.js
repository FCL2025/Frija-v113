function enter(pi) {
	if (!pi.canHold(4001261, 1)) {
		pi.playerMessage(5, "請空出一格其他欄位");
		return false;
	}
	pi.gainExpR(pi.getPlayer().getMapId() == 105100301 ? 260000 : 520000);
	pi.gainNX(pi.getPlayer().getMapId() == 105100301 ? 2000 : 3000);
	pi.gainItem(4001261, 1);
	if (pi.isQuestActive(2244)) { // 崔斯坦的繼承人：阻止 200 次巴洛古的復活
		var record = pi.getQuestRecord(2244);
		var count = (parseInt(record.getCustomData()) || 0) + 1;
		record.setCustomData(String(count));
		pi.playerMessage(5, "阻止巴洛古的復活：" + Math.min(count, 200) + " / 200");
	}
	pi.warp(105100100, 0);
	pi.playPortalSE();
}
