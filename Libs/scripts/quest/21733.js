/*
 * 任務 21733「奇怪的情報收集」：資料商店裡的是假的特魯，打倒傀儡師之後才見得到真的特魯。
 * portal/enterInfo 把人送到 910400000，npc/1204005 叫出傀儡師，打倒後 21762 的記錄是 2。
 * 經驗值 WZ 沒有寫（Act 是空的），參考開源的國際服腳本 (Cosmic)。
 */
var status = -1;

function start(mode, type, selection) {
    if (mode == 1) {
        status++;
    } else {
        if (status == 1) {
            qm.sendNext("說什麼啊？ 急什麼！ 不要說廢話，快點過來！");
            qm.dispose();
            return;
        }
        status--;
    }
    if (status == 0) {
        qm.sendSimple("喂，在那裡？ 有急事！ \n#b#L0#(喂…？ #p1002104#好像一直叫我英雄大人啊…)#l\n#k");
    } else if (status == 1) {
        qm.askAcceptDecline("有很重要的情報！ 快來到#b#m104000004##k ！");
    } else if (status == 2) {
        qm.forceStartQuest();
        qm.sendNext("真的很急！ 儘量快點來！");
        qm.dispose();
    } else {
        qm.dispose();
    }
}

function end(mode, type, selection) {
    // 伺服器不檢查 infoex
    if (qm.getQuestRecord(21762).getCustomData() != "2") {
        qm.sendNext("#b#m104000004##k好像不太對勁，先去看看發生了什麼事吧。");
        qm.dispose();
        return;
    }
    if (mode == 1) {
        status++;
    } else {
        status--;
    }
    if (status == 0) {
        qm.sendNext("真是好險，英雄大人！剛才跟你說話的是由黑色翅膀變身的假#p1002104#，是#o9300345#為了引出英雄大人而設下的陷阱！");
    } else if (status == 1) {
        qm.sendNextPrev("雖然打敗了#o9300345#，可惜還是讓他跑掉了……我是在接收#p1201000#解讀出來的技能時被陷害的，不過幸好保住了技能。英雄大人，請收下這個吧。");
    } else if (status == 2) {
        qm.forceCompleteQuest();
        qm.gainExp(8000);
        qm.teachSkill(21100000, 0); // 精準之矛，已學的等級會保留
        qm.aranTutInstructionalBubble("Effect/BasicEff.img/AranGetSkill");
        qm.sendNext("#b(想起了精準之矛技能！)#k");
        qm.dispose();
    } else {
        qm.dispose();
    }
}
