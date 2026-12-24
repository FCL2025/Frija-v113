/*
 * 浦藍西斯（火獨眼獸洞穴裡的傀儡師，910510001）
 * 任務 21731「消滅傀儡師！」（狂狼勇士）打倒 9300344，任務 20730「狩獵玩偶！」（皇家騎士團）打倒 9300285。
 * 兩隻怪物都沒有放在地圖上，在這裡叫出來。入口是 npc/1063011 的暗號。
 */
var status = -1;
var quest = 0;
var mob = 0;

function start() {
    action(1, 0, 0);
}

function action(mode, type, selection) {
    if (mode == 1) {
        status++;
    } else {
        status--;
    }
    if (status == 0) {
        if (cm.isQuestActive(21731)) {
            quest = 21731;
            mob = 9300344;
        } else if (cm.isQuestActive(20730)) {
            quest = 20730;
            mob = 9300285;
        } else {
            cm.sendOk("沒事別來妨礙我。");
            cm.dispose();
            return;
        }
        if (cm.getQuestRecord(quest).getMobKills(mob) > 0) {
            // 傀儡師的文件沒有掉落資料，打倒之後在這裡拿
            if (quest == 21731 && !cm.haveItem(4032322)) {
                if (cm.canHold(4032322, 1)) {
                    cm.gainItem(4032322, 1);
                    cm.sendOk("#b(傀儡師逃走了……找到了他丟下的#t4032322#。)#k");
                } else {
                    cm.sendOk("其他欄空間不足，請先整理一下背包。");
                }
            } else {
                cm.sendOk("#b(傀儡師已經逃走了。)#k");
            }
            cm.dispose();
            return;
        }
        if (cm.haveMonster(mob)) {
            cm.dispose();
            return;
        }
        cm.sendNextS("我是#p1204001#黑色翅膀的成員，你怎麼敢來打擾我呢?? 你害我的老毛病又犯了，我發誓要效忠於黑魔法師，要是我抓住你了，我會讓你付出代價的！", 9);
    } else if (status == 1) {
        cm.sendNextPrevS("#b(黑色翅膀? 他們是誰? 而怎麼會又跟黑魔法師扯到關係，也許該報告才對。)#k", 3);
    } else if (status == 2) {
        if (!cm.haveMonster(mob)) {
            cm.spawnMob(mob, 600, 240);
            if (quest == 21731) {
                cm.playerMessage(5, "打倒傀儡師之後，再點一次浦藍西斯，找找看有沒有留下線索。");
            }
        }
        cm.dispose();
    } else {
        cm.dispose();
    }
}
