/* Kedrick
	Fishking King NPC
*/

var status = -1;
var sel;

function action(mode, type, selection) {
    if (mode == 1) {
	status++;
    } else {
	status--;
    }

    if (status == 0) {
	cm.sendSimple("你想做什麼？#b\r\n#L0#前往捕魚地圖#l\r\n#L1#購買#t2270008##l#k");
    } else if (status == 1) {
		if (selection == 0) {
			cm.warp(cm.getMapId() == 970020000 ? 970020005 : 970020000, 0);
			cm.dispose();
		} else {
			cm.sendYesNo("120 個#b#t2270008##k需要 300,000 楓幣，你要購買嗎？");
		}
    } else if (status == 2) {
	    if (cm.canHold(2270008,120) && cm.getMeso() >= 300000) {
		if (!cm.haveItem(2270008)) {
		    cm.gainMeso(-300000);
		    cm.gainItem(2270008, 120);
		    cm.sendNext("祝你捕魚愉快~");
		} else {
		    cm.sendNext("你身上已經有#b#t2270008##k了。");
		}
	    } else {
		cm.sendOk("請確認楓幣是否足夠，以及消耗欄是否有空位。");
	    }
	    cm.safeDispose();
    }
}