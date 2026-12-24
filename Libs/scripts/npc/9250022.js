/*
 * Yai bua - Fortune Teller
 */
var reward = -1;
var itemList = new Array(2022216, 2022217, 2022218, 2022219, 2022220, 2022221, 2022222, 2022223);

function start() {
    cm.sendSimple("嘿，要不要來占卜一下啊？雖然說是迷信，不過有時候可是準得很喔。\r\n#b#L0#好啊！我來試試運氣！#l\r\n#L1#哪裡可以拿到#t5310000#？#l#k");
}

function action(mode, type, selection) {
    if (selection == 1) {
	cm.sendOk("#b#t5310000##k就在#b購物商城#k裡，和許多有趣的道具放在一起喔...");
    } else {
	if (!cm.haveItem(5310000, 1)) {
	    cm.sendOk("每占卜一次需要 1 個#b#t5310000##k，不過你身上好像沒有#b#t5310000##k... 到#b購物商城#k就可以找到，拿到之後再來找我吧。");
	} else {
	    reward = itemList[Math.floor(Math.random() * itemList.length)];
	    if (cm.canHold(reward)) {
		cm.gainItem(5310000, -1);
		cm.gainItem(reward, 1);
		cm.sendNext("讓我瞧瞧... 你抽到的是#v"+reward+"##b#t"+reward+"##k。你的守護幸運星正在閃閃發亮，這段時間做什麼事都會有好結果的。怎麼樣，喜歡嗎？如果不滿意，隨時可以再來占卜一次喔~");
	    } else {
		cm.sendOk("請先把消耗欄空出一些空間，再來試一次吧。");
	    }
	}
    }
    cm.dispose();
}