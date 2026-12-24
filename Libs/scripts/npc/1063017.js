// 長相奇怪的石像 (910510100) -> 傀儡師洞窟 (910510202)
// 任務 21734 要打倒人偶師 9300346，地圖本身不會出現這隻怪物，所以在這裡召喚
var map = 910510202;

function action(mode, type, selection) {
	if (cm.isQuestActive(21734)) {
		if (cm.getPlayerCount(map) > 0) {
			cm.sendOk("目前裡面有人，請稍後再試。");
			cm.dispose();
			return;
		}
		cm.resetMap(map);
		cm.spawnMobOnMap(9300346, 1, 97, 246, map);
	}
	cm.warp(map, 0);
	cm.dispose();
}
