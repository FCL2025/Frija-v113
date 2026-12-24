/* Author: Xterminator
	NPC Name: 		Trainer Frod
	Map(s): 		Victoria Road : Pet-Walking Road (100000202)
	Description: 		Pet Trainer
*/
var status = 0;

function start() {
    status = -1;
    action(1, 0, 0);
}

function action(mode, type, selection) {
    if (status >= 0 && mode == 0) {
	cm.dispose();
	return;
    }
    if (mode == 1)
	status++;
    else
	status--;
    if (status == 0) {
	if (cm.haveItem(4031035)) {
	    cm.sendNext("咦，這不是我哥哥的信嗎！大概又在罵我沒有認真工作吧... 嗯？啊，原來你是聽了我哥哥的建議，帶著寵物一路訓練到這裡來的啊？真不錯！既然你這麼辛苦來到這裡，我就幫你提高和寵物之間的親密度吧。");
	} else {
	    cm.sendOk("哥哥要我照顧這裡的寵物障礙路線，不過... 既然離他這麼遠，我就忍不住想偷懶一下... 呵呵，反正沒看到他的人影，乾脆再休息個幾分鐘好了。");
	    cm.dispose();
	}
    } else if (status == 1) {
	if (cm.getPlayer().getPet(0) == null) {
	    cm.sendNextPrev("嗯...你真的沒有帶寵物來？快離開這兒！");
	} else {
	    cm.gainItem(4031035, -1);
	    cm.gainClosenessAll(2);
	    cm.sendNextPrev("怎麼樣？是不是覺得和寵物更親近了呢？如果有時間，再帶寵物來這裡訓練吧... 當然，要先得到我哥哥的同意。");
	}
	cm.dispose();
    }
}